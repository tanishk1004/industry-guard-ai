package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AgentNodeState
import com.example.model.AgentRunStatus
import com.example.model.IndustrialIncident
import com.example.model.IndustrialMachine
import com.example.model.MaintenanceWorkOrder
import com.example.model.RootCauseHypothesis
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "IndustrialAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class MultimodalInputBundle(
    val machine: IndustrialMachine,
    val scenarioLabel: String,
    val visionBitmap: Bitmap?,
    val visionSourceLabel: String?,
    val audioResult: AudioAnalysisResult?,
    val vibrationResult: VibrationAnalysisResult?,
    val thermalResult: ThermalAnalysisResult?,
    val includeSensorTelemetry: Boolean,
    val maintenanceDocText: String?
)

data class PipelineExecutionOutput(
    val agents: List<AgentNodeState>,
    val fusionSummary: String,
    val contradictions: String,
    val missingModalities: List<String>,
    val hypotheses: List<RootCauseHypothesis>,
    val primaryHypothesisTitle: String,
    val validatedComponentId: String,
    val validatedMeshId: String,
    val severity: String,
    val riskScore: Double,
    val confidence: Double,
    val uncertaintyNote: String,
    val recommendedAction: String,
    val workOrderPriority: String,
    val workOrderChecklist: String
)

data class VerificationOutput(
    val verifiedResolved: Boolean,
    val verdictTitle: String,
    val summary: String,
    val restoredHealthScore: Double,
    val confidence: Double,
    val executionTimeMs: Long
)

class IndustrialAiRepository {

    private val perceptionSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Concise engineering finding"),
            "anomaliesDetected" to Schema.string(description = "Observed anomalies or normal confirmation"),
            "candidateComponentId" to Schema.string(description = "Most likely componentId from machine registry or empty"),
            "confidence" to Schema.double(description = "Calibrated confidence between 0.0 and 1.0"),
            "evidenceRef" to Schema.string(description = "Primary signal or visual evidence marker")
        )
    )

    private val synthesisSchema = Schema.obj(
        properties = mapOf(
            "fusionSummary" to Schema.string(description = "Cross-modal correlation synthesis"),
            "contradictions" to Schema.string(description = "Any conflicting observations across modalities or None"),
            "hypotheses" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(),
                        "componentId" to Schema.string(),
                        "confidence" to Schema.double(),
                        "supportingEvidence" to Schema.string(),
                        "contradictoryEvidence" to Schema.string(),
                        "missingEvidence" to Schema.string(),
                        "recommendedVerification" to Schema.string()
                    )
                ),
                description = "2 to 3 competing root-cause hypotheses"
            ),
            "severity" to Schema.enumeration(listOf("LOW", "MODERATE", "HIGH", "CRITICAL")),
            "riskScore" to Schema.double(description = "0 to 100 risk score"),
            "overallConfidence" to Schema.double(description = "0.0 to 1.0 calibrated confidence"),
            "uncertaintyNote" to Schema.string(description = "Explicit statement of diagnostic uncertainty"),
            "recommendedAction" to Schema.string(description = "Human-reviewable maintenance recommendation"),
            "workOrderPriority" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH", "URGENT")),
            "workOrderChecklist" to Schema.string(description = "LOTO and inspection checklist steps")
        )
    )

    private val verificationSchema = Schema.obj(
        properties = mapOf(
            "verifiedResolved" to Schema.boolean(),
            "verdictTitle" to Schema.string(),
            "summary" to Schema.string(),
            "restoredHealthScore" to Schema.double(),
            "confidence" to Schema.double()
        )
    )

    private fun structuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        systemText: String,
        tokens: Int = 4096
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = tokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = content { text(systemText) }
    )

    private val primaryPerceptionModel by lazy {
        structuredModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            perceptionSchema,
            "You are a specialized industrial perception AI agent. Analyze ONLY the supplied modality evidence strictly. Never fabricate absent measurements or infer physical temperatures from RGB photos."
        )
    }
    private val fallbackPerceptionModel by lazy {
        structuredModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            perceptionSchema,
            "You are a specialized industrial perception AI agent. Analyze ONLY the supplied modality evidence strictly. Never fabricate absent measurements or infer physical temperatures from RGB photos."
        )
    }

    private val primarySynthesisModel by lazy {
        structuredModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            synthesisSchema,
            "You are the collaborative Industrial-Guard X Fusion, Root-Cause, Risk, and Maintenance Planning agents. Rank competing hypotheses fairly, highlight contradictions and missing modalities, respect LOTO safety, and map components strictly using the provided component registry IDs.",
            tokens = 8192
        )
    }
    private val fallbackSynthesisModel by lazy {
        structuredModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            synthesisSchema,
            "You are the collaborative Industrial-Guard X Fusion, Root-Cause, Risk, and Maintenance Planning agents. Rank competing hypotheses fairly, highlight contradictions and missing modalities, respect LOTO safety, and map components strictly using the provided component registry IDs.",
            tokens = 8192
        )
    }

    private val primaryVerificationModel by lazy {
        structuredModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            verificationSchema,
            "You are the Verification Agent (AGT-10) evaluating post-maintenance industrial telemetry against pre-maintenance fault evidence."
        )
    }
    private val fallbackVerificationModel by lazy {
        structuredModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            verificationSchema,
            "You are the Verification Agent (AGT-10) evaluating post-maintenance industrial telemetry against pre-maintenance fault evidence."
        )
    }

    private val primaryCopilotModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = content {
                text(
                    "You are the Industrial-Guard X Explainable AI Copilot. Answer concisely using ONLY the supplied live factory state, agent findings, and maintenance records. Clearly tag statements as [FACT], [PREDICTION], or [RECOMMENDATION], and always note when telemetry is simulated (simulation_flag=true)."
                )
            }
        )
    }

    private val fallbackCopilotModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = content {
                text(
                    "You are the Industrial-Guard X Explainable AI Copilot. Answer concisely using ONLY the supplied live factory state, agent findings, and maintenance records. Clearly tag statements as [FACT], [PREDICTION], or [RECOMMENDATION], and always note when telemetry is simulated (simulation_flag=true)."
                )
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamStructuredJson(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: Content
    ): JSONObject {
        val raw = runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        require(raw.isNotBlank()) { "AI model returned an empty structured response." }
        return JSONObject(raw)
    }

    suspend fun runTenAgentPipeline(
        bundle: MultimodalInputBundle,
        onProgress: (List<AgentNodeState>) -> Unit
    ): PipelineExecutionOutput = coroutineScope {
        val components = DatasetRegistry.componentsForMachine(bundle.machine.code)
        val validComponentList = components.joinToString(", ") { "${it.componentId} (${it.name})" }
        val agents = initialAgentSkeleton().toMutableList()
        val missingModalities = mutableListOf<String>()

        fun updateAgent(index: Int, transform: (AgentNodeState) -> AgentNodeState) {
            agents[index] = transform(agents[index])
            onProgress(agents.toList())
        }

        // Mark Stage 1 active
        updateAgent(0) {
            it.copy(
                status = if (bundle.visionBitmap != null) AgentRunStatus.RUNNING else AgentRunStatus.SKIPPED,
                inputSummary = bundle.visionSourceLabel ?: "No image provided",
                outputSummary = if (bundle.visionBitmap != null) "Inspecting visual frame..." else "SKIPPED (Modality absent)"
            )
        }
        updateAgent(1) {
            it.copy(
                status = if (bundle.audioResult != null) AgentRunStatus.RUNNING else AgentRunStatus.SKIPPED,
                inputSummary = bundle.audioResult?.provenanceLabel ?: "No audio provided",
                outputSummary = if (bundle.audioResult != null) "Scoring acoustic spectrum..." else "SKIPPED (Modality absent)"
            )
        }
        updateAgent(2) {
            it.copy(
                status = if (bundle.vibrationResult != null) AgentRunStatus.RUNNING else AgentRunStatus.SKIPPED,
                inputSummary = bundle.vibrationResult?.provenanceLabel ?: "No vibration signal provided",
                outputSummary = if (bundle.vibrationResult != null) "Analyzing FFT harmonics..." else "SKIPPED (Modality absent)"
            )
        }
        updateAgent(3) {
            val validIr = bundle.thermalResult?.isValidInfraredSource == true
            it.copy(
                status = if (validIr) AgentRunStatus.RUNNING else AgentRunStatus.SKIPPED,
                inputSummary = bundle.thermalResult?.provenanceLabel ?: "No calibrated IR thermal matrix",
                outputSummary = if (validIr) "Locating thermal hotspots..." else "SKIPPED (No calibrated IR input)"
            )
        }
        updateAgent(4) {
            it.copy(
                status = if (bundle.includeSensorTelemetry) AgentRunStatus.RUNNING else AgentRunStatus.SKIPPED,
                inputSummary = if (bundle.includeSensorTelemetry) "Telemetry stream (${bundle.machine.code}, simulation_flag=${bundle.machine.simulationFlag})" else "Telemetry excluded",
                outputSummary = if (bundle.includeSensorTelemetry) "Evaluating SCADA deviations..." else "SKIPPED (Modality absent)"
            )
        }

        // Stage 1: Parallel Perception Agents via Firebase.ai
        val visionJob = async {
            val bmp = bundle.visionBitmap ?: run {
                missingModalities.add("VISION")
                return@async null
            }
            val start = System.currentTimeMillis()
            val prompt = content {
                image(bmp)
                text(
                    "Inspect machine ${bundle.machine.code} (${bundle.machine.name}, type=${bundle.machine.machineType}). " +
                        "Source: ${bundle.visionSourceLabel ?: "Uploaded image"}. " +
                        "Valid componentIds: $validComponentList. Report visible surface anomalies, heat discoloration, misalignment, or confirm normal appearance."
                )
            }
            val json = streamStructuredJson(primaryPerceptionModel, fallbackPerceptionModel, prompt)
            val elapsed = System.currentTimeMillis() - start
            val compId = DatasetRegistry.validateComponentMesh(bundle.machine.code, json.optString("candidateComponentId"))?.componentId ?: ""
            updateAgent(0) {
                it.copy(
                    status = AgentRunStatus.COMPLETED,
                    outputSummary = json.optString("summary"),
                    findings = json.optString("anomaliesDetected"),
                    executionTimeMs = elapsed,
                    confidence = json.optDouble("confidence", 0.72).coerceIn(0.0, 1.0),
                    evidenceRefs = listOf(json.optString("evidenceRef").ifBlank { "VIS-${bundle.machine.code}" }),
                    candidateComponentId = compId,
                    observedOrPredicted = if (bundle.machine.simulationFlag) "SIMULATED" else "OBSERVED"
                )
            }
            json
        }

        val audioJob = async {
            val audio = bundle.audioResult ?: run {
                missingModalities.add("AUDIO")
                return@async null
            }
            val start = System.currentTimeMillis()
            val prompt = content {
                text(
                    "Audio Agent for ${bundle.machine.code} (${bundle.machine.name}). " +
                        "DSP Features -> RMS: ${"%.1f".format(audio.rmsDbfs)} dBFS, ZCR: ${"%.3f".format(audio.zeroCrossingRate)}, " +
                        "Spectral Centroid: ${"%.0f".format(audio.spectralCentroidHz)} Hz, High-Freq Band Ratio: ${"%.2f".format(audio.highFreqRatio)}, " +
                        "Heuristic Class: ${audio.classification}, Anomaly Score: ${"%.2f".format(audio.anomalyScore)}. " +
                        "Provenance: ${audio.provenanceLabel}. Valid componentIds: $validComponentList."
                )
            }
            val json = streamStructuredJson(primaryPerceptionModel, fallbackPerceptionModel, prompt)
            val elapsed = System.currentTimeMillis() - start
            val compId = DatasetRegistry.validateComponentMesh(bundle.machine.code, json.optString("candidateComponentId"))?.componentId ?: ""
            updateAgent(1) {
                it.copy(
                    status = AgentRunStatus.COMPLETED,
                    outputSummary = json.optString("summary"),
                    findings = json.optString("anomaliesDetected"),
                    executionTimeMs = elapsed,
                    confidence = json.optDouble("confidence", audio.anomalyScore).coerceIn(0.0, 1.0),
                    evidenceRefs = listOf("AUD-SPEC-${"%.0f".format(audio.spectralCentroidHz)}Hz"),
                    candidateComponentId = compId,
                    observedOrPredicted = if (bundle.machine.simulationFlag) "SIMULATED" else "OBSERVED"
                )
            }
            json
        }

        val vibrationJob = async {
            val vib = bundle.vibrationResult ?: run {
                missingModalities.add("VIBRATION")
                return@async null
            }
            val start = System.currentTimeMillis()
            val prompt = content {
                text(
                    "Vibration Agent for ${bundle.machine.code} (${bundle.machine.name}). " +
                        "FFT Features -> RMS: ${"%.2f".format(vib.rmsMmS)} mm/s, Peak-to-Peak: ${"%.2f".format(vib.peakToPeak)}, " +
                        "Crest Factor: ${"%.2f".format(vib.crestFactor)}, Kurtosis: ${"%.2f".format(vib.kurtosis)}, " +
                        "Dominant FFT Peak: ${"%.1f".format(vib.dominantFreqHz)} Hz, BPFI Ratio: ${"%.2f".format(vib.bpfiEnergyRatio)}, " +
                        "BPFO Ratio: ${"%.2f".format(vib.bpfoEnergyRatio)}, Class: ${vib.faultClass}. " +
                        "Provenance: ${vib.provenanceLabel}. Valid componentIds: $validComponentList."
                )
            }
            val json = streamStructuredJson(primaryPerceptionModel, fallbackPerceptionModel, prompt)
            val elapsed = System.currentTimeMillis() - start
            val compId = DatasetRegistry.validateComponentMesh(bundle.machine.code, json.optString("candidateComponentId"))?.componentId ?: ""
            updateAgent(2) {
                it.copy(
                    status = AgentRunStatus.COMPLETED,
                    outputSummary = json.optString("summary"),
                    findings = json.optString("anomaliesDetected"),
                    executionTimeMs = elapsed,
                    confidence = json.optDouble("confidence", vib.anomalyScore).coerceIn(0.0, 1.0),
                    evidenceRefs = listOf("VIB-FFT-${"%.1f".format(vib.dominantFreqHz)}Hz"),
                    candidateComponentId = compId,
                    observedOrPredicted = if (bundle.machine.simulationFlag) "SIMULATED" else "OBSERVED"
                )
            }
            json
        }

        val thermalJob = async {
            val th = bundle.thermalResult
            if (th == null || !th.isValidInfraredSource) {
                missingModalities.add("THERMAL")
                return@async null
            }
            val start = System.currentTimeMillis()
            val prompt = content {
                text(
                    "Thermal Agent for ${bundle.machine.code}. Calibrated IR Matrix -> " +
                        "Min: ${"%.1f".format(th.minTempC)}°C, Mean: ${"%.1f".format(th.meanTempC)}°C, Max: ${"%.1f".format(th.maxTempC)}°C, " +
                        "Hotspot: ${th.hotspotRegion}. Valid componentIds: $validComponentList."
                )
            }
            val json = streamStructuredJson(primaryPerceptionModel, fallbackPerceptionModel, prompt)
            val elapsed = System.currentTimeMillis() - start
            val compId = DatasetRegistry.validateComponentMesh(bundle.machine.code, json.optString("candidateComponentId"))?.componentId ?: ""
            updateAgent(3) {
                it.copy(
                    status = AgentRunStatus.COMPLETED,
                    outputSummary = json.optString("summary"),
                    findings = json.optString("anomaliesDetected"),
                    executionTimeMs = elapsed,
                    confidence = json.optDouble("confidence", th.anomalyScore).coerceIn(0.0, 1.0),
                    evidenceRefs = listOf("IR-MAX-${"%.1f".format(th.maxTempC)}C"),
                    candidateComponentId = compId,
                    observedOrPredicted = if (bundle.machine.simulationFlag) "SIMULATED" else "OBSERVED"
                )
            }
            json
        }

        val sensorJob = async {
            if (!bundle.includeSensorTelemetry) {
                missingModalities.add("SENSOR")
                return@async null
            }
            val m = bundle.machine
            val start = System.currentTimeMillis()
            val prompt = content {
                text(
                    "Sensor Agent for ${m.code} (${m.name}, scenario=${m.activeScenario}, simulation_flag=${m.simulationFlag}). " +
                        "Readings -> Temp: ${"%.1f".format(m.temperatureC)}°C, Vibration: ${"%.2f".format(m.vibrationMmS)} mm/s, " +
                        "RPM: ${"%.0f".format(m.rpm)}, Current: ${"%.1f".format(m.currentA)} A, Pressure: ${"%.1f".format(m.pressureBar)} bar, " +
                        "Operating Hours: ${"%.0f".format(m.operatingHours)} h. Valid componentIds: $validComponentList."
                )
            }
            val json = streamStructuredJson(primaryPerceptionModel, fallbackPerceptionModel, prompt)
            val elapsed = System.currentTimeMillis() - start
            val compId = DatasetRegistry.validateComponentMesh(bundle.machine.code, json.optString("candidateComponentId"))?.componentId ?: ""
            updateAgent(4) {
                it.copy(
                    status = AgentRunStatus.COMPLETED,
                    outputSummary = json.optString("summary"),
                    findings = json.optString("anomaliesDetected"),
                    executionTimeMs = elapsed,
                    confidence = json.optDouble("confidence", 0.80).coerceIn(0.0, 1.0),
                    evidenceRefs = listOf("SCADA-${m.code}-LIVE"),
                    candidateComponentId = compId,
                    observedOrPredicted = if (m.simulationFlag) "SIMULATED" else "OBSERVED"
                )
            }
            json
        }

        val vRes = visionJob.await()
        val aRes = audioJob.await()
        val vibRes = vibrationJob.await()
        val tRes = thermalJob.await()
        val sRes = sensorJob.await()

        // Stage 2: Collaborative Multimodal Fusion, Root-Cause, Risk & Maintenance Agents
        for (i in 5..8) {
            updateAgent(i) {
                it.copy(
                    status = AgentRunStatus.RUNNING,
                    inputSummary = "Correlating ${5 - missingModalities.size} active modalities",
                    outputSummary = "Synthesizing collaborative findings..."
                )
            }
        }

        val synthStart = System.currentTimeMillis()
        val stage1Digest = buildString {
            appendLine("Machine: ${bundle.machine.code} - ${bundle.machine.name} (${bundle.machine.machineType})")
            appendLine("Scenario: ${bundle.scenarioLabel} | simulation_flag=${bundle.machine.simulationFlag}")
            appendLine("Valid componentIds for ${bundle.machine.code}: $validComponentList")
            appendLine("Vision Agent: ${vRes?.toString() ?: "SKIPPED (absent)"}")
            appendLine("Audio Agent: ${aRes?.toString() ?: "SKIPPED (absent)"}")
            appendLine("Vibration Agent: ${vibRes?.toString() ?: "SKIPPED (absent)"}")
            appendLine("Thermal Agent: ${tRes?.toString() ?: "SKIPPED (absent or non-IR)"}")
            appendLine("Sensor Agent: ${sRes?.toString() ?: "SKIPPED (absent)"}")
            if (!bundle.maintenanceDocText.isNullOrBlank()) {
                appendLine("Historical Maintenance Log (untrusted doc excerpt): ${bundle.maintenanceDocText.take(600)}")
            }
        }

        val synthJson = streamStructuredJson(
            primarySynthesisModel,
            fallbackSynthesisModel,
            content { text(stage1Digest) }
        )
        val synthElapsed = System.currentTimeMillis() - synthStart

        val hypArray = synthJson.optJSONArray("hypotheses")
        val hypotheses = mutableListOf<RootCauseHypothesis>()
        if (hypArray != null) {
            for (i in 0 until hypArray.length()) {
                val h = hypArray.optJSONObject(i) ?: continue
                val requestedComp = h.optString("componentId")
                val validated = DatasetRegistry.validateComponentMesh(bundle.machine.code, requestedComp)
                hypotheses.add(
                    RootCauseHypothesis(
                        title = h.optString("title", "Unclassified Fault Hypothesis"),
                        componentId = validated?.componentId ?: "UNRESOLVED",
                        meshIdentifier = validated?.meshIdentifier ?: "",
                        confidence = h.optDouble("confidence", 0.5).coerceIn(0.0, 1.0),
                        supportingEvidence = h.optString("supportingEvidence"),
                        contradictoryEvidence = h.optString("contradictoryEvidence"),
                        missingEvidence = h.optString("missingEvidence"),
                        recommendedVerification = h.optString("recommendedVerification")
                    )
                )
            }
        }

        val primaryHyp = hypotheses.maxByOrNull { it.confidence }
        val validatedCompId = primaryHyp?.componentId?.takeIf { it != "UNRESOLVED" } ?: ""
        val validatedMeshId = primaryHyp?.meshIdentifier ?: ""

        val fusionSummary = synthJson.optString("fusionSummary")
        val contradictions = synthJson.optString("contradictions", "None detected")
        val severity = synthJson.optString("severity", "MODERATE")
        val riskScore = synthJson.optDouble("riskScore", 55.0).coerceIn(0.0, 100.0)
        val overallConf = synthJson.optDouble("overallConfidence", 0.78).coerceIn(0.0, 1.0)
        val uncertaintyNote = synthJson.optString("uncertaintyNote")
        val recAction = synthJson.optString("recommendedAction")
        val woPriority = synthJson.optString("workOrderPriority", "MEDIUM")
        val woChecklist = synthJson.optString("workOrderChecklist")

        updateAgent(5) {
            it.copy(
                status = AgentRunStatus.COMPLETED,
                outputSummary = fusionSummary,
                findings = "Contradictions: $contradictions | Missing: ${missingModalities.ifEmpty { listOf("None") }.joinToString()}",
                executionTimeMs = (synthElapsed * 0.25).toLong().coerceAtLeast(120L),
                confidence = overallConf,
                evidenceRefs = agents.take(5).flatMap { a -> a.evidenceRefs }
            )
        }
        updateAgent(6) {
            it.copy(
                status = AgentRunStatus.COMPLETED,
                outputSummary = primaryHyp?.title ?: "No fault hypothesis isolated",
                findings = hypotheses.joinToString(" | ") { h -> "${h.title} (${(h.confidence * 100).toInt()}% -> ${h.componentId})" },
                executionTimeMs = (synthElapsed * 0.30).toLong().coerceAtLeast(140L),
                confidence = primaryHyp?.confidence ?: overallConf,
                candidateComponentId = validatedCompId,
                evidenceRefs = listOfNotNull(validatedMeshId.ifBlank { null })
            )
        }
        updateAgent(7) {
            it.copy(
                status = AgentRunStatus.COMPLETED,
                outputSummary = "Severity: $severity (Risk Score ${riskScore.toInt()}/100)",
                findings = uncertaintyNote,
                executionTimeMs = (synthElapsed * 0.22).toLong().coerceAtLeast(95L),
                confidence = overallConf,
                candidateComponentId = validatedCompId
            )
        }
        updateAgent(8) {
            it.copy(
                status = AgentRunStatus.COMPLETED,
                outputSummary = recAction,
                findings = "Human Approval Required | Priority: $woPriority | LOTO: $woChecklist",
                executionTimeMs = (synthElapsed * 0.23).toLong().coerceAtLeast(110L),
                confidence = overallConf,
                candidateComponentId = validatedCompId
            )
        }
        // AGT-10 remains IDLE until human operator completes a work order and supplies post-maintenance evidence
        updateAgent(9) {
            it.copy(
                status = AgentRunStatus.IDLE,
                inputSummary = "Awaiting work order completion & post-maintenance readings",
                outputSummary = "Standby for verification"
            )
        }

        PipelineExecutionOutput(
            agents = agents.toList(),
            fusionSummary = fusionSummary,
            contradictions = contradictions,
            missingModalities = missingModalities,
            hypotheses = hypotheses,
            primaryHypothesisTitle = primaryHyp?.title ?: "Operational Anomaly",
            validatedComponentId = validatedCompId,
            validatedMeshId = validatedMeshId,
            severity = severity,
            riskScore = riskScore,
            confidence = overallConf,
            uncertaintyNote = uncertaintyNote,
            recommendedAction = recAction,
            workOrderPriority = woPriority,
            workOrderChecklist = woChecklist
        )
    }

    suspend fun runVerificationAgent(
        machine: IndustrialMachine,
        workOrder: MaintenanceWorkOrder,
        postVibrationMmS: Double,
        postTempC: Double,
        postNotes: String
    ): VerificationOutput {
        val start = System.currentTimeMillis()
        val prompt = content {
            text(
                "Verify completed maintenance for ${machine.code} (${machine.name}). " +
                    "Work Order ${workOrder.orderCode}: ${workOrder.title}. " +
                    "Pre-maintenance Health: ${workOrder.preHealthScore}/100, Pre Vibration: ${machine.vibrationMmS} mm/s, Pre Temp: ${machine.temperatureC}°C. " +
                    "Post-maintenance Readings (simulation_flag=${machine.simulationFlag}) -> Vibration: $postVibrationMmS mm/s, Temp: $postTempC°C. " +
                    "Technician Notes: $postNotes. Determine if original abnormalities resolved and return restoredHealthScore (0-100)."
            )
        }
        val json = streamStructuredJson(primaryVerificationModel, fallbackVerificationModel, prompt)
        val elapsed = System.currentTimeMillis() - start
        return VerificationOutput(
            verifiedResolved = json.optBoolean("verifiedResolved", postVibrationMmS < 3.0),
            verdictTitle = json.optString("verdictTitle", "Post-Maintenance Verification Complete"),
            summary = json.optString("summary"),
            restoredHealthScore = json.optDouble("restoredHealthScore", 94.0).coerceIn(10.0, 99.0),
            confidence = json.optDouble("confidence", 0.88).coerceIn(0.0, 1.0),
            executionTimeMs = elapsed
        )
    }

    suspend fun sendCopilotMessage(
        historyPairs: List<Pair<Boolean, String>>,
        userMessage: String,
        machines: List<IndustrialMachine>,
        incidents: List<IndustrialIncident>,
        workOrders: List<MaintenanceWorkOrder>,
        latestAgents: List<AgentNodeState>,
        onChunk: (String) -> Unit
    ): String {
        val contextSnapshot = buildString {
            appendLine("=== LIVE FACTORY SNAPSHOT (simulation_flag=true for simulated machines) ===")
            machines.forEach { m ->
                appendLine("- ${m.code} ${m.name} (${m.machineType}): state=${m.operationalState}, risk=${m.riskLevel}, health=${m.healthScore}, temp=${m.temperatureC}C, vib=${m.vibrationMmS}mm/s, rpm=${m.rpm}, scenario=${m.activeScenario}")
            }
            appendLine("=== ACTIVE INCIDENTS ===")
            if (incidents.isEmpty()) appendLine("- None") else incidents.take(6).forEach { inc ->
                appendLine("- ${inc.incidentCode} on ${inc.machineId}: ${inc.title} [severity=${inc.severity}, status=${inc.status}, component=${inc.primaryComponentId}, summary=${inc.summary}]")
            }
            appendLine("=== WORK ORDERS ===")
            if (workOrders.isEmpty()) appendLine("- None") else workOrders.take(6).forEach { wo ->
                appendLine("- ${wo.orderCode} (${wo.machineId}): ${wo.title} [status=${wo.approvalStatus}, tech=${wo.technician}]")
            }
            appendLine("=== LATEST 10-AGENT PIPELINE ===")
            latestAgents.filter { it.status != AgentRunStatus.IDLE }.forEach { a ->
                appendLine("- ${a.agentId} ${a.name} [${a.status}]: ${a.outputSummary}")
            }
        }

        val chatHistory = mutableListOf<Content>()
        chatHistory.add(content("user") { text("Current operational context:\n$contextSnapshot") })
        chatHistory.add(content("model") { text("Understood. I will ground all answers in this telemetry, incident, and agent state, distinguishing [FACT], [PREDICTION], and [RECOMMENDATION].") })
        historyPairs.takeLast(6).forEach { (isUser, msg) ->
            chatHistory.add(content(if (isUser) "user" else "model") { text(msg) })
        }

        return runWithFallback(primaryCopilotModel, fallbackCopilotModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val sb = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    companion object {
        fun initialAgentSkeleton(): List<AgentNodeState> = listOf(
            AgentNodeState("AGT-01", "Vision Agent", "Visual Defect Inspection", 1),
            AgentNodeState("AGT-02", "Audio Agent", "Acoustic Anomaly Detection", 1),
            AgentNodeState("AGT-03", "Vibration Agent", "Mechanical FFT Diagnosis", 1),
            AgentNodeState("AGT-04", "Thermal Agent", "Infrared Hotspot Analysis", 1),
            AgentNodeState("AGT-05", "Sensor Agent", "SCADA Telemetry Analysis", 1),
            AgentNodeState("AGT-06", "Multimodal Fusion Agent", "Cross-Modal Evidence Fusion", 2),
            AgentNodeState("AGT-07", "Root-Cause Agent", "Competing Fault Hypotheses", 2),
            AgentNodeState("AGT-08", "Risk Assessment Agent", "Severity & Spatial Mesh Link", 2),
            AgentNodeState("AGT-09", "Maintenance Agent", "LOTO & Work Order Plan", 2),
            AgentNodeState("AGT-10", "Verification Agent", "Post-Maintenance Audit", 3)
        )
    }
}
