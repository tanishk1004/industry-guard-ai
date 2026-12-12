package com.example.data

import com.example.model.IndustrialMachine
import com.example.model.TelemetryPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class VibrationAnalysisResult(
    val rmsMmS: Double,
    val peakToPeak: Double,
    val crestFactor: Double,
    val kurtosis: Double,
    val dominantFreqHz: Double,
    val bpfoEnergyRatio: Double,
    val bpfiEnergyRatio: Double,
    val waveform: List<Float>,
    val fftMagnitudes: List<Float>,
    val fftFreqStepHz: Double,
    val faultClass: String,
    val anomalyScore: Double,
    val provenanceLabel: String
)

data class AudioAnalysisResult(
    val rmsDbfs: Double,
    val zeroCrossingRate: Double,
    val spectralCentroidHz: Double,
    val highFreqRatio: Double,
    val anomalyScore: Double,
    val classification: String,
    val waveform: List<Float>,
    val spectrogramRows: List<List<Float>>,
    val provenanceLabel: String
)

data class ThermalAnalysisResult(
    val minTempC: Double,
    val maxTempC: Double,
    val meanTempC: Double,
    val hotspotRegion: String,
    val thermalMatrix: List<List<Float>>,
    val isValidInfraredSource: Boolean,
    val anomalyScore: Double,
    val provenanceLabel: String
)

data class SimulationPreset(
    val id: String,
    val label: String,
    val description: String,
    val targetHealth: Double,
    val deltaTempC: Double,
    val deltaVibrationMmS: Double,
    val rpmFactor: Double,
    val deltaCurrentA: Double,
    val deltaPressureBar: Double,
    val operationalState: String,
    val riskLevel: String
)

object SignalProcessingEngine {

    val simulationPresets = listOf(
        SimulationPreset(
            id = "baseline",
            label = "Baseline Normal",
            description = "Nominal steady-state industrial operation within ISO 10816-3 Zone A limits.",
            targetHealth = 95.0,
            deltaTempC = 0.0,
            deltaVibrationMmS = 0.0,
            rpmFactor = 1.0,
            deltaCurrentA = 0.0,
            deltaPressureBar = 0.0,
            operationalState = "RUNNING",
            riskLevel = "LOW"
        ),
        SimulationPreset(
            id = "bearing_fault",
            label = "Drive-End Bearing Fault",
            description = "Simulated inner-race spalling on DE bearing (BPFI harmonic surge + acoustic whine + thermal friction).",
            targetHealth = 58.0,
            deltaTempC = 22.5,
            deltaVibrationMmS = 6.8,
            rpmFactor = 0.96,
            deltaCurrentA = 5.4,
            deltaPressureBar = 0.0,
            operationalState = "WARNING",
            riskLevel = "HIGH"
        ),
        SimulationPreset(
            id = "motor_overheat",
            label = "Stator Overheating",
            description = "Simulated cooling fan blockage causing rapid winding and housing temperature rise.",
            targetHealth = 52.0,
            deltaTempC = 38.0,
            deltaVibrationMmS = 1.9,
            rpmFactor = 0.93,
            deltaCurrentA = 8.2,
            deltaPressureBar = 0.0,
            operationalState = "CRITICAL",
            riskLevel = "CRITICAL"
        ),
        SimulationPreset(
            id = "acoustic_anomaly",
            label = "Abnormal Acoustic Whine",
            description = "High-frequency cavitation / lubrication starvation signature in 3.2-6.4 kHz band.",
            targetHealth = 71.0,
            deltaTempC = 9.0,
            deltaVibrationMmS = 3.1,
            rpmFactor = 0.98,
            deltaCurrentA = 2.6,
            deltaPressureBar = -1.4,
            operationalState = "WARNING",
            riskLevel = "MODERATE"
        ),
        SimulationPreset(
            id = "reduced_rpm",
            label = "Reduced RPM & Slip",
            description = "Coupling slip and mechanical drag reducing shaft speed by 22%.",
            targetHealth = 66.0,
            deltaTempC = 11.0,
            deltaVibrationMmS = 4.2,
            rpmFactor = 0.78,
            deltaCurrentA = 6.5,
            deltaPressureBar = -1.8,
            operationalState = "WARNING",
            riskLevel = "HIGH"
        ),
        SimulationPreset(
            id = "combined_fault",
            label = "Combined Multi-Fault",
            description = "Simultaneous bearing degradation, shaft misalignment, and thermal escalation.",
            targetHealth = 38.0,
            deltaTempC = 41.0,
            deltaVibrationMmS = 9.4,
            rpmFactor = 0.85,
            deltaCurrentA = 10.5,
            deltaPressureBar = 2.6,
            operationalState = "CRITICAL",
            riskLevel = "CRITICAL"
        ),
        SimulationPreset(
            id = "shutdown",
            label = "Emergency Shutdown",
            description = "Simulated protective interlock trip: zero RPM, zero current, residual heat.",
            targetHealth = 44.0,
            deltaTempC = 14.0,
            deltaVibrationMmS = -1.2,
            rpmFactor = 0.0,
            deltaCurrentA = -18.0,
            deltaPressureBar = -6.0,
            operationalState = "OFFLINE",
            riskLevel = "HIGH"
        )
    )

    fun applySimulationPreset(machine: IndustrialMachine, preset: SimulationPreset): IndustrialMachine {
        val baseTemp = when (machine.code) {
            "M001" -> 51.0
            "M002" -> 47.0
            else -> 42.0
        }
        val baseVib = when (machine.code) {
            "M001" -> 1.3
            "M002" -> 1.6
            else -> 1.1
        }
        val baseRpm = when (machine.code) {
            "M001" -> 1480.0
            "M002" -> 2900.0
            else -> 320.0
        }
        val baseCurrent = when (machine.code) {
            "M001" -> 18.2
            "M002" -> 22.5
            else -> 9.4
        }
        val basePressure = if (machine.code == "M002") 6.5 else 0.0

        return machine.copy(
            operationalState = preset.operationalState,
            riskLevel = preset.riskLevel,
            healthScore = preset.targetHealth.coerceIn(5.0, 99.0),
            temperatureC = (baseTemp + preset.deltaTempC).coerceIn(18.0, 145.0),
            vibrationMmS = (baseVib + preset.deltaVibrationMmS).coerceAtLeast(0.05),
            rpm = (baseRpm * preset.rpmFactor).coerceAtLeast(0.0),
            currentA = (baseCurrent + preset.deltaCurrentA).coerceAtLeast(0.0),
            pressureBar = if (basePressure > 0.0) (basePressure + preset.deltaPressureBar).coerceAtLeast(0.0) else 0.0,
            activeScenario = preset.label,
            simulationFlag = true
        )
    }

    /**
     * Generates deterministic synthetic vibration signal aligned with CWRU bearing characteristic frequencies
     * (1X shaft = 24.7 Hz @ 1480 RPM, BPFI = 134 Hz, BPFO = 88 Hz) and runs a real Cooley-Tukey Radix-2 FFT.
     */
    fun analyzeVibrationSignal(
        customSamples: List<Float>? = null,
        samplingRateHz: Double = 2048.0,
        faultInjected: Boolean = true,
        provenanceLabel: String = "Simulated Deterministic CWRU-Aligned Signal (simulation_flag=true)"
    ): VibrationAnalysisResult {
        val n = 256
        val samples = if (!customSamples.isNullOrEmpty()) {
            List(n) { idx -> customSamples[idx % customSamples.size] }
        } else {
            List(n) { i ->
                val t = i / samplingRateHz
                val shaft1x = 1.2 * sin(2.0 * PI * 24.7 * t)
                val faultBurst = if (faultInjected) {
                    4.8 * sin(2.0 * PI * 134.0 * t) +
                        2.9 * sin(2.0 * PI * 268.0 * t) +
                        1.6 * cos(2.0 * PI * 88.0 * t)
                } else {
                    0.35 * sin(2.0 * PI * 49.4 * t)
                }
                val microNoise = 0.25 * sin(2.0 * PI * 412.0 * t + i * 0.3)
                (shaft1x + faultBurst + microNoise).toFloat()
            }
        }

        val mean = samples.map { it.toDouble() }.average()
        val centered = samples.map { it - mean }
        val rms = sqrt(centered.map { it * it }.average())
        val minVal = samples.minOrNull()?.toDouble() ?: 0.0
        val maxVal = samples.maxOrNull()?.toDouble() ?: 0.0
        val peakToPeak = maxVal - minVal
        val peak = maxOf(abs(minVal), abs(maxVal))
        val crestFactor = if (rms > 1e-6) peak / rms else 1.0
        val variance = centered.map { it * it }.average().coerceAtLeast(1e-9)
        val kurtosis = centered.map { it.pow(4.0) }.average() / (variance * variance)

        val mags = computeRadix2FftMagnitudes(samples)
        val freqStep = samplingRateHz / n
        val halfBins = mags.take(n / 2)
        val peakBin = halfBins.indices.drop(1).maxByOrNull { halfBins[it] } ?: 1
        val dominantFreqHz = peakBin * freqStep

        val totalEnergy = halfBins.sum().coerceAtLeast(1e-5f)
        val bpfoEnergy = halfBins.filterIndexed { idx, _ -> (idx * freqStep) in 75.0..105.0 }.sum()
        val bpfiEnergy = halfBins.filterIndexed { idx, _ -> (idx * freqStep) in 120.0..280.0 }.sum()
        val bpfoRatio = (bpfoEnergy / totalEnergy).toDouble().coerceIn(0.0, 1.0)
        val bpfiRatio = (bpfiEnergy / totalEnergy).toDouble().coerceIn(0.0, 1.0)

        val anomalyScore = ((rms / 8.0) * 0.55 + bpfiRatio * 0.45).coerceIn(0.05, 0.99)
        val faultClass = when {
            rms > 4.5 && bpfiRatio > 0.32 -> "Inner Race Bearing Degradation (BPFI Peak)"
            rms > 3.8 && bpfoRatio > 0.28 -> "Outer Race Bearing Wear (BPFO Peak)"
            rms > 3.2 -> "Mechanical Imbalance / Misalignment"
            else -> "Healthy Nominal Vibration"
        }

        return VibrationAnalysisResult(
            rmsMmS = rms,
            peakToPeak = peakToPeak,
            crestFactor = crestFactor,
            kurtosis = kurtosis,
            dominantFreqHz = dominantFreqHz,
            bpfoEnergyRatio = bpfoRatio,
            bpfiEnergyRatio = bpfiRatio,
            waveform = samples.take(128),
            fftMagnitudes = halfBins.take(64),
            fftFreqStepHz = freqStep,
            faultClass = faultClass,
            anomalyScore = anomalyScore,
            provenanceLabel = provenanceLabel
        )
    }

    /**
     * Computes real Radix-2 Cooley-Tukey FFT magnitudes on N=256 samples.
     */
    fun computeRadix2FftMagnitudes(input: List<Float>): List<Float> {
        val n = input.size
        require(n > 0 && (n and (n - 1)) == 0) { "FFT length must be power of two" }
        val real = DoubleArray(n) { input[it].toDouble() }
        val imag = DoubleArray(n) { 0.0 }

        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val angle = -2.0 * PI / len
            val wLenR = cos(angle)
            val wLenI = sin(angle)
            var i = 0
            while (i < n) {
                var wR = 1.0
                var wI = 0.0
                for (k in 0 until len / 2) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + len / 2] * wR - imag[i + k + len / 2] * wI
                    val vI = real[i + k + len / 2] * wI + imag[i + k + len / 2] * wR
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + len / 2] = uR - vR
                    imag[i + k + len / 2] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }

        return List(n) { idx ->
            (sqrt(real[idx] * real[idx] + imag[idx] * imag[idx]) / (n / 2.0)).toFloat()
        }
    }

    fun analyzeAudioSignal(
        pcmSamples: FloatArray? = null,
        sampleRateHz: Int = 16000,
        faultInjected: Boolean = true,
        provenanceLabel: String = "Simulated MIMII-Aligned Acoustic Profile (simulation_flag=true)"
    ): AudioAnalysisResult {
        val n = 256
        val samples = if (pcmSamples != null && pcmSamples.isNotEmpty()) {
            List(n) { idx -> pcmSamples[idx % pcmSamples.size] }
        } else {
            List(n) { i ->
                val t = i.toDouble() / sampleRateHz
                val baseHum = 0.28 * sin(2.0 * PI * 120.0 * t)
                val anomaly = if (faultInjected) {
                    0.55 * sin(2.0 * PI * 3650.0 * t) + 0.32 * sin(2.0 * PI * 5200.0 * t)
                } else {
                    0.06 * sin(2.0 * PI * 480.0 * t)
                }
                (baseHum + anomaly).toFloat().coerceIn(-1f, 1f)
            }
        }

        val rms = sqrt(samples.map { it * it.toDouble() }.average()).coerceAtLeast(1e-6)
        val rmsDbfs = 20.0 * kotlin.math.log10(rms)
        var zeroCrossings = 0
        for (i in 1 until samples.size) {
            if ((samples[i - 1] >= 0f && samples[i] < 0f) || (samples[i - 1] < 0f && samples[i] >= 0f)) {
                zeroCrossings++
            }
        }
        val zcr = zeroCrossings.toDouble() / samples.size

        val fft = computeRadix2FftMagnitudes(samples).take(n / 2)
        val freqStep = sampleRateHz.toDouble() / n
        val magSum = fft.sum().toDouble().coerceAtLeast(1e-6)
        val weightedSum = fft.mapIndexed { idx, m -> idx * freqStep * m }.sum()
        val spectralCentroid = weightedSum / magSum

        val highBandEnergy = fft.filterIndexed { idx, _ -> idx * freqStep >= 2500.0 }.sum()
        val highFreqRatio = (highBandEnergy / magSum).coerceIn(0.0, 1.0)
        val anomalyScore = ((highFreqRatio * 0.65) + (zcr * 1.4).coerceAtMost(0.35)).coerceIn(0.05, 0.99)

        val classification = when {
            anomalyScore >= 0.62 -> "Anomalous High-Frequency Bearing Whine / Grinding"
            anomalyScore >= 0.40 -> "Moderate Acoustic Harmonics Shift"
            else -> "Normal Acoustic Envelope"
        }

        val spectrogramRows = List(8) { row ->
            List(16) { col ->
                val base = fft[(col * 4).coerceAtMost(fft.lastIndex)]
                val modulation = 0.75f + 0.25f * sin((row + col) * 0.7f)
                (base * modulation * 2.2f).coerceIn(0.05f, 1f)
            }
        }

        return AudioAnalysisResult(
            rmsDbfs = rmsDbfs,
            zeroCrossingRate = zcr,
            spectralCentroidHz = spectralCentroid,
            highFreqRatio = highFreqRatio,
            anomalyScore = anomalyScore,
            classification = classification,
            waveform = samples.take(128),
            spectrogramRows = spectrogramRows,
            provenanceLabel = provenanceLabel
        )
    }

    fun analyzeThermalMatrix(
        isValidInfraredInput: Boolean,
        faultInjected: Boolean,
        machineCode: String
    ): ThermalAnalysisResult {
        if (!isValidInfraredInput) {
            return ThermalAnalysisResult(
                minTempC = 0.0,
                maxTempC = 0.0,
                meanTempC = 0.0,
                hotspotRegion = "Physical temperatures NOT inferred: source is ordinary RGB (no calibrated IR radiometric metadata).",
                thermalMatrix = emptyList(),
                isValidInfraredSource = false,
                anomalyScore = 0.0,
                provenanceLabel = "RGB Input Guard Active (Temperature Inference Blocked)"
            )
        }
        val base = if (machineCode == "M001") 48f else 44f
        val peakBoost = if (faultInjected) 34f else 7f
        val matrix = List(8) { r ->
            List(10) { c ->
                val distSq = ((r - 3.5f) * (r - 3.5f) + (c - 6.5f) * (c - 6.5f)) / 10f
                val hotspot = peakBoost * kotlin.math.exp(-distSq)
                (base + hotspot + ((r + c) % 3) * 0.8f)
            }
        }
        val flat = matrix.flatten()
        val maxT = flat.maxOrNull()?.toDouble() ?: base.toDouble()
        val minT = flat.minOrNull()?.toDouble() ?: base.toDouble()
        val meanT = flat.average()
        val score = ((maxT - 55.0) / 45.0).coerceIn(0.08, 0.98)

        return ThermalAnalysisResult(
            minTempC = minT,
            maxTempC = maxT,
            meanTempC = meanT,
            hotspotRegion = if (faultInjected) "Drive-End Bearing Cap (Zone R4-C7): +${peakBoost.toInt()}°C delta" else "Uniform stator heat dissipation",
            thermalMatrix = matrix,
            isValidInfraredSource = true,
            anomalyScore = score,
            provenanceLabel = "Calibrated Radiometric IR Matrix Simulation (simulation_flag=true)"
        )
    }

    fun buildTelemetrySeries(machine: IndustrialMachine, includeForecast: Boolean = true): List<TelemetryPoint> {
        val observed = (0 until 12).map { i ->
            val progress = i / 11f
            val wave = sin(i * 0.7f)
            val temp = (machine.temperatureC.toFloat() - 6f * (1f - progress) + wave * 1.4f).coerceAtLeast(20f)
            val vib = (machine.vibrationMmS.toFloat() - 1.2f * (1f - progress) + abs(wave) * 0.35f).coerceAtLeast(0.2f)
            val health = (machine.healthScore.toFloat() + 5f * (1f - progress) - wave * 0.8f).coerceIn(5f, 99f)
            TelemetryPoint(
                tickLabel = "T-${11 - i}m",
                temperatureC = temp,
                vibrationMmS = vib,
                rpm = machine.rpm.toFloat(),
                healthScore = health,
                isPredicted = false,
                simulationFlag = machine.simulationFlag
            )
        }
        if (!includeForecast) return observed
        val degradationSlope = if (machine.riskLevel in listOf("HIGH", "CRITICAL")) 2.4f else 0.45f
        val predicted = (1..6).map { step ->
            val predVib = (machine.vibrationMmS.toFloat() + step * (degradationSlope * 0.32f)).coerceAtMost(20f)
            val predTemp = (machine.temperatureC.toFloat() + step * (degradationSlope * 1.1f)).coerceAtMost(130f)
            val predHealth = (machine.healthScore.toFloat() - step * degradationSlope * 1.9f).coerceIn(5f, 99f)
            TelemetryPoint(
                tickLabel = "+${step * 4}h",
                temperatureC = predTemp,
                vibrationMmS = predVib,
                rpm = machine.rpm.toFloat(),
                healthScore = predHealth,
                isPredicted = true,
                simulationFlag = machine.simulationFlag
            )
        }
        return observed + predicted
    }
}
