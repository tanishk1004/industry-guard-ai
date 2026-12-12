package com.example

import com.example.data.DatasetRegistry
import com.example.data.SignalProcessingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SignalProcessingAndRegistryTest {

    @Test
    fun radix2FftDetectsInjectedBearingBpfiPeak() {
        val faulted = SignalProcessingEngine.analyzeVibrationSignal(faultInjected = true)
        val healthy = SignalProcessingEngine.analyzeVibrationSignal(faultInjected = false)

        assertTrue("Faulted RMS should exceed healthy RMS", faulted.rmsMmS > healthy.rmsMmS)
        assertTrue("BPFI ratio should be significant when fault injected", faulted.bpfiEnergyRatio > 0.30)
        assertEquals(64, faulted.fftMagnitudes.size)
    }

    @Test
    fun audioEngineDetectsHighFrequencyAnomaly() {
        val faulted = SignalProcessingEngine.analyzeAudioSignal(faultInjected = true)
        val healthy = SignalProcessingEngine.analyzeAudioSignal(faultInjected = false)

        assertTrue(faulted.spectralCentroidHz > healthy.spectralCentroidHz)
        assertTrue(faulted.anomalyScore > healthy.anomalyScore)
    }

    @Test
    fun thermalEngineBlocksTemperatureInferenceOnRgbImages() {
        val rgbBlocked = SignalProcessingEngine.analyzeThermalMatrix(
            isValidInfraredInput = false,
            faultInjected = true,
            machineCode = "M001"
        )
        assertFalse(rgbBlocked.isValidInfraredSource)
        assertEquals(0.0, rgbBlocked.maxTempC, 0.001)
        assertTrue(rgbBlocked.thermalMatrix.isEmpty())

        val validIr = SignalProcessingEngine.analyzeThermalMatrix(
            isValidInfraredInput = true,
            faultInjected = true,
            machineCode = "M001"
        )
        assertTrue(validIr.isValidInfraredSource)
        assertTrue(validIr.maxTempC > 70.0)
        assertEquals(8, validIr.thermalMatrix.size)
    }

    @Test
    fun componentRegistryValidatesKnownAndRejectsUnknownMeshes() {
        val valid = DatasetRegistry.validateComponentMesh("M001", "bearing_de")
        assertNotNull(valid)
        assertEquals("mesh_motor_bearing_de", valid?.meshIdentifier)

        val invalid = DatasetRegistry.validateComponentMesh("M001", "nonexistent_part")
        assertNull(invalid)
    }
}
