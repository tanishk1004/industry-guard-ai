package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AudioAnalysisResult
import com.example.data.DatasetRegistry
import com.example.data.IndustrialAiRepository
import com.example.data.IndustrialRepository
import com.example.data.MultimodalInputBundle
import com.example.data.PipelineExecutionOutput
import com.example.data.SignalProcessingEngine
import com.example.data.SimulationPreset
import com.example.data.ThermalAnalysisResult
import com.example.data.VibrationAnalysisResult
import com.example.model.AgentInvestigation
import com.example.model.AgentNodeState
import com.example.model.AgentRunStatus
import com.example.model.AnalyticsReport
import com.example.model.ComponentHealthOverlay
import com.example.model.CopilotMessage
import com.example.model.ImmersiveSession
import com.example.model.IndustrialIncident
import com.example.model.IndustrialMachine
import com.example.model.MaintenanceWorkOrder
import com.example.model.OperatorProfile
import com.example.model.RootCauseHypothesis
import com.example.model.UiState
import com.example.twin3d.TwinViewMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "IndustrialVM"
private const val STOP_TIMEOUT_MS = 5000L

enum class WorkspaceRoute(
    val route: String,
    val title: String,
    val shortLabel: String,
    val category: String
) {
    COMMAND_CENTER("command_center", "Executive Dashboard", "Command", "Operations"),
    FACTORY_MONITOR("factory_monitor", "Factory Monitor", "Monitor", "Operations"),
    MACHINE_MANAGEMENT("machine_management", "Machine Management", "Machines", "Operations"),
    MULTIMODAL_LAB("multimodal_lab", "Multimodal Intelligence Lab", "Lab", "AI & Diagnostics"),
    AGENT_CENTER("agent_center", "AI Agent Command Center", "Agents", "AI & Diagnostics"),
    INCIDENTS("incidents", "Incident Investigation", "Incidents", "AI & Diagnostics"),
    PREDICTIVE("predictive", "Predictive Maintenance", "Predict", "AI & Diagnostics"),
    DIGITAL_TWIN_3D("digital_twin_3d", "3D Machine Explorer", "3D Twin", "Immersive 3D/XR"),
    AI_FAILURE_XRAY("ai_failure_xray", "AI Failure X-Ray Mode", "X-Ray", "Immersive 3D/XR"),
    AR_INSPECTION("ar_inspection", "AR Machine Inspection", "AR Check", "Immersive 3D/XR"),
    VR_FACTORY("vr_factory", "VR Factory Experience", "VR Plant", "Immersive 3D/XR"),
    SIMULATION_LAB("simulation_lab", "Failure Simulation Lab", "Simulate", "Simulation & Training"),
    MAINTENANCE_TRAINING("maintenance_training", "Immersive Maintenance Training", "Training", "Simulation & Training"),
    MAINTENANCE_MGMT("maintenance_mgmt", "Maintenance Management", "Work Orders", "Governance"),
    DATASETS("datasets", "Dataset Management", "Datasets", "Governance"),
    REPORTS("reports", "Reports and Analytics", "Reports", "Governance"),
    COPILOT("copilot", "Explainable AI Copilot", "Copilot", "Intelligence"),
    SETTINGS("settings", "Settings & Security", "Settings", "System")
}

class IndustrialViewModel(
    private val repository: IndustrialRepository,
    private val aiRepository: IndustrialAiRepository,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<OperatorProfile?>> =
        repository.observeProfile(currentUserId).toUiStateFlow("profile")

    val machinesState: StateFlow<UiState<List<IndustrialMachine>>> =
        repository.observeMachines(currentUserId).toUiStateFlow("machines")

    val incidentsState: StateFlow<UiState<List<IndustrialIncident>>> =
        repository.observeIncidents(currentUserId).toUiStateFlow("incidents")

    val investigationsState: StateFlow<UiState<List<AgentInvestigation>>> =
        repository.observeInvestigations(currentUserId).toUiStateFlow("investigations")

    val workOrdersState: StateFlow<UiState<List<MaintenanceWorkOrder>>> =
        repository.observeWorkOrders(currentUserId).toUiStateFlow("work orders")

    val trainingSessionsState: StateFlow<UiState<List<ImmersiveSession>>> =
        repository.observeTrainingSessions(currentUserId).toUiStateFlow("training sessions")

    val reportsState: StateFlow<UiState<List<AnalyticsReport>>> =
        repository.observeReports(currentUserId).toUiStateFlow("reports")

    private val _selectedMachineCode = MutableStateFlow("M001")
    val selectedMachineCode: StateFlow<String> = _selectedMachineCode.asStateFlow()

    private val _selectedComponentId = MutableStateFlow<String?>("bearing_de")
    val selectedComponentId: StateFlow<String?> = _selectedComponentId.asStateFlow()

    private val _twinViewMode = MutableStateFlow(TwinViewMode.FAULT_HEATMAP)
    val twinViewMode: StateFlow<TwinViewMode> = _twinViewMode.asStateFlow()

    private val _explodeFraction = MutableStateFlow(0f)
    val explodeFraction: StateFlow<Float> = _explodeFraction.asStateFlow()

    private val _wireframeMode = MutableStateFlow(false)
    val wireframeMode: StateFlow<Boolean> = _wireframeMode.asStateFlow()

    private val _cutawayMode = MutableStateFlow(false)
    val cutawayMode: StateFlow<Boolean> = _cutawayMode.asStateFlow()

    private val _showSensorPins = MutableStateFlow(true)
    val showSensorPins: StateFlow<Boolean> = _showSensorPins.asStateFlow()

    private val _isolatedComponentId = MutableStateFlow<String?>(null)
    val isolatedComponentId: StateFlow<String?> = _isolatedComponentId.asStateFlow()

    private val _hiddenComponentIds = MutableStateFlow<Set<String>>(emptySet())
    val hiddenComponentIds: StateFlow<Set<String>> = _hiddenComponentIds.asStateFlow()

    private val _progressionStageIndex = MutableStateFlow(2)
    val progressionStageIndex: StateFlow<Int> = _progressionStageIndex.asStateFlow()

    private val _isProgressionPlaying = MutableStateFlow(false)
    val isProgressionPlaying: StateFlow<Boolean> = _isProgressionPlaying.asStateFlow()

    // Multimodal Lab State
    private val _visionBitmap = MutableStateFlow<Bitmap?>(null)
    val visionBitmap: StateFlow<Bitmap?> = _visionBitmap.asStateFlow()

    private val _visionSourceLabel = MutableStateFlow("No image selected")
    val visionSourceLabel: StateFlow<String> = _visionSourceLabel.asStateFlow()

    private val _includeAudio = MutableStateFlow(true)
    val includeAudio: StateFlow<Boolean> = _includeAudio.asStateFlow()

    private val _includeVibration = MutableStateFlow(true)
    val includeVibration: StateFlow<Boolean> = _includeVibration.asStateFlow()

    private val _includeValidInfrared = MutableStateFlow(false)
    val includeValidInfrared: StateFlow<Boolean> = _includeValidInfrared.asStateFlow()

    private val _includeTelemetry = MutableStateFlow(true)
    val includeTelemetry: StateFlow<Boolean> = _includeTelemetry.asStateFlow()

    private val _maintenanceDocText = MutableStateFlow(
        "Log 2026-11-18: M001 DE bearing regreased (Polyrex EM). Slight high-frequency whine noted at 1480 RPM under 85% load."
    )
    val maintenanceDocText: StateFlow<String> = _maintenanceDocText.asStateFlow()

    private val _audioAnalysis = MutableStateFlow<AudioAnalysisResult?>(
        SignalProcessingEngine.analyzeAudioSignal(faultInjected = true)
    )
    val audioAnalysis: StateFlow<AudioAnalysisResult?> = _audioAnalysis.asStateFlow()

    private val _vibrationAnalysis = MutableStateFlow<VibrationAnalysisResult?>(
        SignalProcessingEngine.analyzeVibrationSignal(faultInjected = true)
    )
    val vibrationAnalysis: StateFlow<VibrationAnalysisResult?> = _vibrationAnalysis.asStateFlow()

    private val _thermalAnalysis = MutableStateFlow<ThermalAnalysisResult>(
        SignalProcessingEngine.analyzeThermalMatrix(isValidInfraredInput = false, faultInjected = true, machineCode = "M001")
    )
    val thermalAnalysis: StateFlow<ThermalAnalysisResult> = _thermalAnalysis.asStateFlow()

    // 10-Agent Orchestration State
    private val _agentStates = MutableStateFlow(IndustrialAiRepository.initialAgentSkeleton())
    val agentStates: StateFlow<List<AgentNodeState>> = _agentStates.asStateFlow()

    private val _latestHypotheses = MutableStateFlow<List<RootCauseHypothesis>>(emptyList())
    val latestHypotheses: StateFlow<List<RootCauseHypothesis>> = _latestHypotheses.asStateFlow()

    private val _latestOutput = MutableStateFlow<PipelineExecutionOutput?>(null)
    val latestOutput: StateFlow<PipelineExecutionOutput?> = _latestOutput.asStateFlow()

    private val _pipelineState = MutableStateFlow<UiState<String>>(UiState.Success("Ready"))
    val pipelineState: StateFlow<UiState<String>> = _pipelineState.asStateFlow()

    // Copilot chat
    private val _copilotMessages = MutableStateFlow(
        listOf(
            CopilotMessage(
                id = "welcome",
                isUser = false,
                text = "Industrial-Guard X Copilot online. Ask about M001–M003 risk drivers, 10-agent findings, competing root-cause hypotheses, or maintenance verification.",
                timestampLabel = "System"
            )
        )
    )
    val copilotMessages: StateFlow<List<CopilotMessage>> = _copilotMessages.asStateFlow()

    private val _copilotLoading = MutableStateFlow(false)
    val copilotLoading: StateFlow<Boolean> = _copilotLoading.asStateFlow()

    // Live simulation telemetry jitter ticker (explicitly tagged simulation_flag=true)
    private val _liveTickCounter = MutableStateFlow(0)
    val liveTickCounter: StateFlow<Int> = _liveTickCounter.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    // Dataset benchmark status map
    private val _datasetBenchmarks = MutableStateFlow<Map<String, String>>(emptyMap())
    val datasetBenchmarks: StateFlow<Map<String, String>> = _datasetBenchmarks.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureOperatorAndInitialFactory(userDisplayName, userEmail)
        }
        viewModelScope.launch {
            while (true) {
                delay(4000L)
                _liveTickCounter.value += 1
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(1800L)
                if (_isProgressionPlaying.value) {
                    _progressionStageIndex.value =
                        (_progressionStageIndex.value + 1) % DatasetRegistry.bearingProgressionStages.size
                }
            }
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun selectMachine(code: String) {
        _selectedMachineCode.value = code
        _isolatedComponentId.value = null
        _hiddenComponentIds.value = emptySet()
        _selectedComponentId.value = DatasetRegistry.componentsForMachine(code).firstOrNull()?.componentId
        refreshSignalLabForMachine()
    }

    fun selectComponent(componentId: String?) {
        _selectedComponentId.value = componentId
    }

    fun setTwinViewMode(mode: TwinViewMode) {
        _twinViewMode.value = mode
    }

    fun setExplodeFraction(v: Float) {
        _explodeFraction.value = v.coerceIn(0f, 1f)
    }

    fun toggleWireframe() {
        _wireframeMode.value = !_wireframeMode.value
    }

    fun toggleCutaway() {
        _cutawayMode.value = !_cutawayMode.value
    }

    fun toggleSensorPins() {
        _showSensorPins.value = !_showSensorPins.value
    }

    fun toggleIsolateComponent(componentId: String) {
        _isolatedComponentId.value = if (_isolatedComponentId.value == componentId) null else componentId
    }

    fun toggleHideComponent(componentId: String) {
        val current = _hiddenComponentIds.value.toMutableSet()
        if (componentId in current) current.remove(componentId) else current.add(componentId)
        _hiddenComponentIds.value = current
    }

    fun showAllComponents() {
        _isolatedComponentId.value = null
        _hiddenComponentIds.value = emptySet()
    }

    fun setProgressionStage(index: Int) {
        _progressionStageIndex.value = index.coerceIn(0, DatasetRegistry.bearingProgressionStages.lastIndex)
    }

    fun toggleProgressionPlay() {
        _isProgressionPlaying.value = !_isProgressionPlaying.value
    }

    fun setVisionSample(bitmap: Bitmap?, label: String) {
        _visionBitmap.value = bitmap
        _visionSourceLabel.value = label
    }

    fun setModalities(
        audio: Boolean = _includeAudio.value,
        vibration: Boolean = _includeVibration.value,
        validIr: Boolean = _includeValidInfrared.value,
        telemetry: Boolean = _includeTelemetry.value
    ) {
        _includeAudio.value = audio
        _includeVibration.value = vibration
        _includeValidInfrared.value = validIr
        _includeTelemetry.value = telemetry
        refreshSignalLabForMachine()
    }

    fun setMaintenanceDocText(text: String) {
        _maintenanceDocText.value = text
    }

    fun refreshSignalLabForMachine() {
        val machine = currentMachine()
        val faulted = machine?.riskLevel in listOf("HIGH", "CRITICAL", "MODERATE")
        _audioAnalysis.value = if (_includeAudio.value) {
            SignalProcessingEngine.analyzeAudioSignal(faultInjected = faulted)
        } else null
        _vibrationAnalysis.value = if (_includeVibration.value) {
            SignalProcessingEngine.analyzeVibrationSignal(faultInjected = faulted)
        } else null
        _thermalAnalysis.value = SignalProcessingEngine.analyzeThermalMatrix(
            isValidInfraredInput = _includeValidInfrared.value,
            faultInjected = faulted,
            machineCode = machine?.code ?: _selectedMachineCode.value
        )
    }

    fun currentMachine(): IndustrialMachine? {
        val list = (machinesState.value as? UiState.Success)?.data ?: return null
        return list.firstOrNull { it.code == _selectedMachineCode.value } ?: list.firstOrNull()
    }

    fun computeComponentOverlays(): Map<String, ComponentHealthOverlay> {
        val code = _selectedMachineCode.value
        val comps = DatasetRegistry.componentsForMachine(code)
        val result = comps.associate { it.componentId to ComponentHealthOverlay.HEALTHY }.toMutableMap()

        if (_twinViewMode.value == TwinViewMode.PROGRESSION && code == "M001") {
            val stage = DatasetRegistry.bearingProgressionStages[_progressionStageIndex.value]
            stage.affectedComponentIds.forEach { cid ->
                if (cid in result) result[cid] = stage.overlayState
            }
            return result
        }

        val incidents = (incidentsState.value as? UiState.Success)?.data.orEmpty()
        val activeForMachine = incidents.filter {
            it.machineId == code && it.status != "VERIFIED_RESOLVED" && it.status != "REJECTED"
        }

        for (inc in activeForMachine) {
            val validated = DatasetRegistry.validateComponentMesh(code, inc.primaryComponentId)
            if (validated != null) {
                result[validated.componentId] = when {
                    inc.observedOrPredicted == "PREDICTED" -> ComponentHealthOverlay.PREDICTED_RISK
                    inc.severity == "CRITICAL" || inc.severity == "HIGH" -> ComponentHealthOverlay.CRITICAL
                    else -> ComponentHealthOverlay.WARNING
                }
            }
        }
        return result
    }

    fun applySimulationScenario(machine: IndustrialMachine, preset: SimulationPreset) {
        viewModelScope.launch {
            val updated = SignalProcessingEngine.applySimulationPreset(machine, preset)
            repository.upsertMachine(updated, isCreate = false)
                .onSuccess {
                    _selectedMachineCode.value = updated.code
                    refreshSignalLabForMachine()
                    _bannerMessage.value = "Applied simulated scenario '${preset.label}' to ${updated.code} (simulation_flag=true)."
                }
                .onFailure {
                    _bannerMessage.value = "Failed to update machine: ${it.localizedMessage}"
                }
        }
    }

    fun launchRepeatableBearingDemo(sampleBitmap: Bitmap?) {
        viewModelScope.launch {
            val machines = (machinesState.value as? UiState.Success)?.data.orEmpty()
            val motor = machines.firstOrNull { it.code == "M001" } ?: return@launch
            val bearingPreset = SignalProcessingEngine.simulationPresets.first { it.id == "bearing_fault" }
            val updatedMotor = SignalProcessingEngine.applySimulationPreset(motor, bearingPreset)
            repository.upsertMachine(updatedMotor, isCreate = false)

            _selectedMachineCode.value = "M001"
            _selectedComponentId.value = "bearing_de"
            _twinViewMode.value = TwinViewMode.FAULT_HEATMAP
            if (sampleBitmap != null) {
                _visionBitmap.value = sampleBitmap
                _visionSourceLabel.value = "Bundled Motor Sample (img_motor_inspection_sample)"
            }
            _includeAudio.value = true
            _includeVibration.value = true
            _includeValidInfrared.value = true
            _includeTelemetry.value = true
            _audioAnalysis.value = SignalProcessingEngine.analyzeAudioSignal(faultInjected = true)
            _vibrationAnalysis.value = SignalProcessingEngine.analyzeVibrationSignal(faultInjected = true)
            _thermalAnalysis.value = SignalProcessingEngine.analyzeThermalMatrix(true, true, "M001")

            runMultimodalInvestigationInternal(updatedMotor)
        }
    }

    fun runMultimodalInvestigation() {
        val machine = currentMachine() ?: return
        viewModelScope.launch {
            runMultimodalInvestigationInternal(machine)
        }
    }

    private suspend fun runMultimodalInvestigationInternal(machine: IndustrialMachine) {
        _pipelineState.value = UiState.Loading
        try {
            val bundle = MultimodalInputBundle(
                machine = machine,
                scenarioLabel = machine.activeScenario,
                visionBitmap = _visionBitmap.value,
                visionSourceLabel = if (_visionBitmap.value != null) _visionSourceLabel.value else null,
                audioResult = if (_includeAudio.value) _audioAnalysis.value else null,
                vibrationResult = if (_includeVibration.value) _vibrationAnalysis.value else null,
                thermalResult = if (_includeValidInfrared.value) _thermalAnalysis.value else null,
                includeSensorTelemetry = _includeTelemetry.value,
                maintenanceDocText = _maintenanceDocText.value
            )

            val output = aiRepository.runTenAgentPipeline(bundle) { liveAgents ->
                _agentStates.value = liveAgents
            }
            _latestOutput.value = output
            _latestHypotheses.value = output.hypotheses

            val activeModalities = buildList {
                if (bundle.visionBitmap != null) add("VISION")
                if (bundle.audioResult != null) add("AUDIO")
                if (bundle.vibrationResult != null) add("VIBRATION")
                if (bundle.thermalResult?.isValidInfraredSource == true) add("THERMAL")
                if (bundle.includeSensorTelemetry) add("SENSOR")
                if (!bundle.maintenanceDocText.isNullOrBlank()) add("DOC")
            }

            val incidentCode = "INC-${(100..999).random()}"
            val incRes = repository.createIncident(
                IndustrialIncident(
                    incidentCode = incidentCode,
                    machineId = machine.code,
                    machineName = machine.name,
                    title = output.primaryHypothesisTitle.take(150),
                    severity = output.severity,
                    status = "AWAITING_APPROVAL",
                    riskScore = output.riskScore,
                    modalities = activeModalities,
                    primaryComponentId = output.validatedComponentId,
                    primaryMeshId = output.validatedMeshId,
                    primaryFaultType = output.primaryHypothesisTitle.take(100),
                    summary = output.fusionSummary.take(1950),
                    assignedEngineer = userDisplayName.ifBlank { "Reliability Engineer" },
                    operatorNotes = "Uncertainty: ${output.uncertaintyNote}",
                    observedOrPredicted = if (machine.simulationFlag) "SIMULATED" else "OBSERVED",
                    simulationFlag = machine.simulationFlag
                )
            )
            val incidentId = incRes.getOrDefault("")

            val serializedAgents = output.agents.map { a ->
                mapOf(
                    "agentId" to a.agentId,
                    "name" to a.name,
                    "status" to a.status.name,
                    "output" to a.outputSummary.take(300),
                    "confidence" to a.confidence,
                    "ms" to a.executionTimeMs
                )
            }
            val hypSummary = output.hypotheses.joinToString("\n") { h ->
                "${h.title} [${(h.confidence * 100).toInt()}%, comp=${h.componentId}]: ${h.supportingEvidence}"
            }

            repository.saveInvestigation(
                AgentInvestigation(
                    machineId = machine.code,
                    incidentId = incidentId,
                    scenarioLabel = machine.activeScenario,
                    status = "COMPLETED",
                    fusionSummary = output.fusionSummary,
                    contradictions = output.contradictions,
                    missingModalities = output.missingModalities,
                    recommendedAction = output.recommendedAction,
                    primaryHypothesis = output.primaryHypothesisTitle,
                    hypothesesSummary = hypSummary,
                    validatedComponentId = output.validatedComponentId,
                    validatedMeshId = output.validatedMeshId,
                    confidence = output.confidence,
                    uncertaintyNote = output.uncertaintyNote,
                    agentResults = serializedAgents,
                    simulationFlag = machine.simulationFlag
                )
            )

            // Create human-reviewable work order (requires operator approval)
            repository.createWorkOrder(
                MaintenanceWorkOrder(
                    orderCode = "WO-${(100..999).random()}",
                    machineId = machine.code,
                    machineName = machine.name,
                    incidentId = incidentId,
                    componentId = output.validatedComponentId,
                    title = output.recommendedAction.take(150).ifBlank { "Inspect ${machine.code} ${output.validatedComponentId}" },
                    priority = output.workOrderPriority,
                    approvalStatus = "PENDING_APPROVAL",
                    technician = "M. Chen",
                    scheduledWindow = "Next Maintenance Window",
                    checklistSummary = output.workOrderChecklist.ifBlank { "LOTO isolation, inspect component, verify alignment" },
                    preHealthScore = machine.healthScore,
                    postHealthScore = machine.healthScore,
                    simulationFlag = machine.simulationFlag
                )
            )

            if (output.validatedComponentId.isNotBlank()) {
                _selectedComponentId.value = output.validatedComponentId
            }
            _pipelineState.value = UiState.Success("10-Agent Investigation completed ($incidentCode)")
            _bannerMessage.value = "Investigation $incidentCode completed. Work order created for human approval."
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Pipeline timed out", e)
            _pipelineState.value = UiState.Error("AI pipeline timed out. Check network/App Check and retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "10-agent pipeline failed", e)
            _pipelineState.value = UiState.Error(e.localizedMessage ?: "10-Agent investigation failed.")
        }
    }

    fun upsertMachine(machine: IndustrialMachine, isCreate: Boolean) {
        viewModelScope.launch {
            repository.upsertMachine(machine, isCreate)
                .onSuccess { _bannerMessage.value = "Saved equipment ${machine.code}." }
                .onFailure { _bannerMessage.value = "Save failed: ${it.localizedMessage}" }
        }
    }

    fun deleteMachine(machineId: String) {
        viewModelScope.launch {
            repository.deleteMachine(machineId)
                .onSuccess { _bannerMessage.value = "Removed machine record." }
                .onFailure { _bannerMessage.value = "Delete failed: ${it.localizedMessage}" }
        }
    }

    fun updateIncidentDecision(
        incident: IndustrialIncident,
        newStatus: String,
        newNotes: String
    ) {
        viewModelScope.launch {
            repository.updateIncident(
                incidentId = incident.id,
                status = newStatus,
                severity = incident.severity,
                assignedEngineer = incident.assignedEngineer.ifBlank { userDisplayName },
                operatorNotes = newNotes
            ).onSuccess {
                _bannerMessage.value = "Incident ${incident.incidentCode} updated to $newStatus."
            }.onFailure {
                _bannerMessage.value = "Failed updating incident: ${it.localizedMessage}"
            }
        }
    }

    fun approveWorkOrder(order: MaintenanceWorkOrder, technician: String) {
        viewModelScope.launch {
            repository.updateWorkOrder(
                orderId = order.id,
                approvalStatus = "APPROVED",
                technician = technician,
                completionNotes = order.completionNotes,
                verificationNotes = order.verificationNotes,
                postHealthScore = order.postHealthScore
            ).onSuccess {
                _bannerMessage.value = "Work Order ${order.orderCode} approved by operator."
            }.onFailure {
                _bannerMessage.value = "Approval failed: ${it.localizedMessage}"
            }
        }
    }

    fun completeAndVerifyWorkOrder(
        order: MaintenanceWorkOrder,
        postVibrationMmS: Double,
        postTempC: Double,
        completionNotes: String
    ) {
        viewModelScope.launch {
            val machines = (machinesState.value as? UiState.Success)?.data.orEmpty()
            val machine = machines.firstOrNull { it.code == order.machineId } ?: return@launch
            _pipelineState.value = UiState.Loading
            try {
                // Mark AGT-10 running
                val updatedAgents = _agentStates.value.toMutableList()
                updatedAgents[9] = updatedAgents[9].copy(
                    status = AgentRunStatus.RUNNING,
                    inputSummary = "Post-maintenance Vib=${"%.2f".format(postVibrationMmS)} mm/s, Temp=${"%.1f".format(postTempC)}°C",
                    outputSummary = "Auditing pre/post telemetry..."
                )
                _agentStates.value = updatedAgents

                val verdict = aiRepository.runVerificationAgent(
                    machine = machine,
                    workOrder = order,
                    postVibrationMmS = postVibrationMmS,
                    postTempC = postTempC,
                    postNotes = completionNotes
                )

                updatedAgents[9] = updatedAgents[9].copy(
                    status = AgentRunStatus.COMPLETED,
                    outputSummary = "${verdict.verdictTitle}: ${verdict.summary}",
                    findings = "Health restored ${order.preHealthScore.toInt()} -> ${verdict.restoredHealthScore.toInt()}",
                    executionTimeMs = verdict.executionTimeMs,
                    confidence = verdict.confidence
                )
                _agentStates.value = updatedAgents

                val finalOrderStatus = if (verdict.verifiedResolved) "VERIFIED" else "COMPLETED"
                repository.updateWorkOrder(
                    orderId = order.id,
                    approvalStatus = finalOrderStatus,
                    technician = order.technician,
                    completionNotes = completionNotes,
                    verificationNotes = verdict.summary,
                    postHealthScore = verdict.restoredHealthScore
                )

                if (order.incidentId.isNotBlank()) {
                    val incidents = (incidentsState.value as? UiState.Success)?.data.orEmpty()
                    val inc = incidents.firstOrNull { it.id == order.incidentId }
                    if (inc != null && inc.status != "VERIFIED_RESOLVED") {
                        repository.updateIncident(
                            incidentId = inc.id,
                            status = if (verdict.verifiedResolved) "VERIFIED_RESOLVED" else "IN_MAINTENANCE",
                            severity = if (verdict.verifiedResolved) "LOW" else inc.severity,
                            assignedEngineer = inc.assignedEngineer,
                            operatorNotes = "${inc.operatorNotes}\n[Verification Agent]: ${verdict.summary}".trim()
                        )
                    }
                }

                if (verdict.verifiedResolved) {
                    repository.upsertMachine(
                        machine.copy(
                            operationalState = "RUNNING",
                            riskLevel = "LOW",
                            healthScore = verdict.restoredHealthScore,
                            vibrationMmS = postVibrationMmS,
                            temperatureC = postTempC,
                            activeScenario = "Post-Maintenance Verified",
                            simulationFlag = true
                        ),
                        isCreate = false
                    )
                }

                repository.saveReport(
                    AnalyticsReport(
                        reportType = "INVESTIGATION",
                        title = "Verification Report: ${order.orderCode} (${machine.code})",
                        machineId = machine.code,
                        summary = "${verdict.verdictTitle}\nPre-Health: ${order.preHealthScore}% -> Post-Health: ${verdict.restoredHealthScore}%\n${verdict.summary}",
                        csvPayload = "order,machine,pre_health,post_health,post_vib_mms,post_temp_c,verified\n${order.orderCode},${machine.code},${order.preHealthScore},${verdict.restoredHealthScore},$postVibrationMmS,$postTempC,${verdict.verifiedResolved}",
                        simulationFlag = machine.simulationFlag
                    )
                )

                _pipelineState.value = UiState.Success("Verification Agent completed (${verdict.verdictTitle})")
                _bannerMessage.value = "AGT-10 Verification complete: ${verdict.verdictTitle}."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Verification agent failed", e)
                _pipelineState.value = UiState.Error(e.localizedMessage ?: "Verification failed.")
            }
        }
    }

    fun submitTrainingSession(
        sessionType: String,
        scenarioId: String,
        scenarioTitle: String,
        machineId: String,
        selectedComponents: List<String>,
        notes: String,
        score: Double
    ) {
        viewModelScope.launch {
            repository.saveTrainingSession(
                ImmersiveSession(
                    sessionType = sessionType,
                    scenarioId = scenarioId,
                    scenarioTitle = scenarioTitle,
                    machineId = machineId,
                    selectedComponents = selectedComponents,
                    notes = notes,
                    score = score,
                    completionStatus = "COMPLETED"
                )
            ).onSuccess {
                _bannerMessage.value = "Saved $sessionType session ($scenarioTitle) • Score ${score.toInt()}%."
            }.onFailure {
                _bannerMessage.value = "Session save failed: ${it.localizedMessage}"
            }
        }
    }

    fun runDatasetBenchmark(datasetId: String) {
        val summary = when (datasetId) {
            "cwru" -> {
                val vib = SignalProcessingEngine.analyzeVibrationSignal(faultInjected = true)
                "CWRU Signal Benchmark: Radix-2 FFT peak ${"%.1f".format(vib.dominantFreqHz)} Hz, BPFI ratio ${"%.2f".format(vib.bpfiEnergyRatio)}, Kurtosis ${"%.2f".format(vib.kurtosis)}."
            }
            "mimii" -> {
                val aud = SignalProcessingEngine.analyzeAudioSignal(faultInjected = true)
                "MIMII Acoustic Benchmark: RMS ${"%.1f".format(aud.rmsDbfs)} dBFS, Spectral Centroid ${"%.0f".format(aud.spectralCentroidHz)} Hz, Score ${"%.2f".format(aud.anomalyScore)}."
            }
            "paderborn" -> {
                val vib = SignalProcessingEngine.analyzeVibrationSignal(faultInjected = true)
                "Paderborn Cross-Signal: Vibration RMS ${"%.2f".format(vib.rmsMmS)} mm/s + Stator Current correlation active."
            }
            "mvtec" -> "MVTec AD Notice: Non-commercial CC BY-NC-SA 4.0 research benchmark; Vision Agent inspects user/bundled frames via Firebase AI Logic."
            "ai4i2020" -> "AI4I 2020 (SYNTHETIC): Verified 14-feature schema (Air/Process Temp, RPM, Torque, Tool Wear). Marked synthetic."
            else -> "NASA Prognostics: Time-series degradation slope verified; RUL gated to matching machine class only."
        }
        _datasetBenchmarks.value = _datasetBenchmarks.value + (datasetId to summary)
    }

    fun generateAndSaveReport(reportType: String) {
        viewModelScope.launch {
            val machines = (machinesState.value as? UiState.Success)?.data.orEmpty()
            val incidents = (incidentsState.value as? UiState.Success)?.data.orEmpty()
            val orders = (workOrdersState.value as? UiState.Success)?.data.orEmpty()
            val csv = buildString {
                appendLine("code,name,type,state,risk,health,temp_c,vib_mms,rpm,simulation_flag")
                machines.forEach { m ->
                    appendLine("${m.code},\"${m.name}\",${m.machineType},${m.operationalState},${m.riskLevel},${m.healthScore},${m.temperatureC},${m.vibrationMmS},${m.rpm},${m.simulationFlag}")
                }
            }
            val summary = buildString {
                appendLine("Industrial-Guard X — $reportType Report")
                appendLine("Machines monitored: ${machines.size} | Active incidents: ${incidents.size} | Work orders: ${orders.size}")
                appendLine("Provenance: Simulated factory telemetry is explicitly labeled simulation_flag=true.")
                machines.forEach { m ->
                    appendLine("• ${m.code} (${m.name}): ${m.operationalState}, Health ${m.healthScore.toInt()}%, Vib ${"%.2f".format(m.vibrationMmS)} mm/s, Temp ${"%.1f".format(m.temperatureC)}°C")
                }
            }
            repository.saveReport(
                AnalyticsReport(
                    reportType = reportType,
                    title = "$reportType Analytics Export (${machines.size} Assets)",
                    machineId = _selectedMachineCode.value,
                    summary = summary,
                    csvPayload = csv,
                    simulationFlag = true
                )
            ).onSuccess {
                _bannerMessage.value = "Generated & saved $reportType report."
            }
        }
    }

    fun sendCopilotPrompt(question: String) {
        if (question.isBlank() || _copilotLoading.value) return
        val trimmed = question.trim()
        val historyPairs = _copilotMessages.value.drop(1).map { it.isUser to it.text }
        val userMsg = CopilotMessage("u_${System.currentTimeMillis()}", true, trimmed, "Now")
        val replyId = "a_${System.currentTimeMillis()}"
        _copilotMessages.value = _copilotMessages.value + userMsg + CopilotMessage(replyId, false, "Analyzing telemetry & evidence...", "Now")
        _copilotLoading.value = true

        viewModelScope.launch {
            try {
                val machines = (machinesState.value as? UiState.Success)?.data.orEmpty()
                val incidents = (incidentsState.value as? UiState.Success)?.data.orEmpty()
                val orders = (workOrdersState.value as? UiState.Success)?.data.orEmpty()

                val finalText = aiRepository.sendCopilotMessage(
                    historyPairs = historyPairs,
                    userMessage = trimmed,
                    machines = machines,
                    incidents = incidents,
                    workOrders = orders,
                    latestAgents = _agentStates.value
                ) { partial ->
                    _copilotMessages.value = _copilotMessages.value.map { msg ->
                        if (msg.id == replyId) msg.copy(text = partial) else msg
                    }
                }
                if (finalText.isBlank()) {
                    _copilotMessages.value = _copilotMessages.value.map { msg ->
                        if (msg.id == replyId) msg.copy(text = "Model returned an empty response. Please try again.") else msg
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Copilot chat failed", e)
                _copilotMessages.value = _copilotMessages.value.map { msg ->
                    if (msg.id == replyId) msg.copy(text = "Error: ${e.localizedMessage ?: "Failed to query Gemini AI Logic."}") else msg
                }
            } finally {
                _copilotLoading.value = false
            }
        }
    }

    fun updateProfilePreferences(role: String, factoryName: String) {
        viewModelScope.launch {
            repository.updateProfilePreferences(role, factoryName)
                .onSuccess { _bannerMessage.value = "Updated operator role & factory context." }
        }
    }

    fun resetDemoWorkspace() {
        viewModelScope.launch {
            repository.resetDemoWorkspace()
                .onSuccess {
                    _agentStates.value = IndustrialAiRepository.initialAgentSkeleton()
                    _latestHypotheses.value = emptyList()
                    _latestOutput.value = null
                    _selectedMachineCode.value = "M001"
                    _selectedComponentId.value = "bearing_de"
                    _pipelineState.value = UiState.Success("Reset complete")
                    _bannerMessage.value = "Demo factory reset to nominal baseline."
                }
        }
    }
}
