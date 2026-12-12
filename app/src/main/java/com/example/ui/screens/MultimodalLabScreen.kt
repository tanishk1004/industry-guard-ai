package com.example.ui.screens

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.UiState
import com.example.ui.components.ErrorStatePanel
import com.example.ui.components.ProvenanceBanner
import com.example.ui.components.ScadaCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialBorder
import com.example.ui.theme.IndustrialGraphite
import com.example.ui.theme.IndustrialNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel
import com.example.viewmodel.WorkspaceRoute

@Composable
fun MultimodalLabScreen(
    viewModel: IndustrialViewModel,
    onNavigate: (WorkspaceRoute) -> Unit
) {
    val context = LocalContext.current
    val machinesState by viewModel.machinesState.collectAsStateWithLifecycle()
    val selectedCode by viewModel.selectedMachineCode.collectAsStateWithLifecycle()
    val visionBitmap by viewModel.visionBitmap.collectAsStateWithLifecycle()
    val visionSource by viewModel.visionSourceLabel.collectAsStateWithLifecycle()
    val includeAudio by viewModel.includeAudio.collectAsStateWithLifecycle()
    val includeVib by viewModel.includeVibration.collectAsStateWithLifecycle()
    val includeIr by viewModel.includeValidInfrared.collectAsStateWithLifecycle()
    val includeTelemetry by viewModel.includeTelemetry.collectAsStateWithLifecycle()
    val audioRes by viewModel.audioAnalysis.collectAsStateWithLifecycle()
    val vibRes by viewModel.vibrationAnalysis.collectAsStateWithLifecycle()
    val thermalRes by viewModel.thermalAnalysis.collectAsStateWithLifecycle()
    val docText by viewModel.maintenanceDocText.collectAsStateWithLifecycle()
    val pipelineState by viewModel.pipelineState.collectAsStateWithLifecycle()

    val machines = (machinesState as? UiState.Success)?.data.orEmpty()
    val activeMachine = machines.firstOrNull { it.code == selectedCode } ?: machines.firstOrNull()

    // Zero-permission Android Photo Picker (Google Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                viewModel.setVisionSample(bmp, "User Photo Picker Image")
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ProvenanceBanner(
                isSimulated = true,
                label = "6-Modality Investigation Lab • Missing modalities are skipped cleanly (never fabricated)"
            )
        }

        // Unified Action Bar
        item {
            ScadaCard(borderColor = ElectricCyan.copy(alpha = 0.55f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Target Asset: ${activeMachine?.code ?: "M001"} (${activeMachine?.name ?: ""})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Active Modalities will invoke Stage 1 Perception + Stage 2 Fusion/Root-Cause/Risk/Maintenance Agents", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        machines.take(3).forEach { m ->
                            OutlinedButton(
                                onClick = { viewModel.selectMachine(m.code) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(m.code, color = if (m.code == selectedCode) ElectricCyan else TextSecondary)
                            }
                        }
                    }

                    if (pipelineState is UiState.Error) {
                        ErrorStatePanel((pipelineState as UiState.Error).message)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { viewModel.runMultimodalInvestigation() },
                            enabled = pipelineState !is UiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                            modifier = Modifier.weight(1f).testTag("run_multimodal_button")
                        ) {
                            if (pipelineState is UiState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = IndustrialNavy, strokeWidth = 2.dp)
                                Spacer(Modifier.size(8.dp))
                                Text("Running 10 Agents...")
                            } else {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.size(6.dp))
                                Text("RUN MULTIMODAL INVESTIGATION")
                            }
                        }
                        OutlinedButton(onClick = { onNavigate(WorkspaceRoute.AGENT_CENTER) }) {
                            Text("Graph", color = ElectricCyan)
                        }
                    }
                }
            }
        }

        // Panel 1: Vision Input
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = ElectricCyan)
                        Text("1. Vision Input (Photo Picker / Sample)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    Text("Source: $visionSource", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    if (visionBitmap != null) {
                        Image(
                            bitmap = visionBitmap!!.asImageBitmap(),
                            contentDescription = "Selected equipment inspection frame",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, ElectricCyan.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Pick Photo", color = ElectricCyan) }
                        OutlinedButton(
                            onClick = {
                                val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.img_motor_inspection_sample_1797063165248)
                                viewModel.setVisionSample(bmp, "Bundled Motor Sample (img_motor_inspection_sample)")
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Load Motor Sample", color = TextPrimary) }
                        if (visionBitmap != null) {
                            OutlinedButton(onClick = { viewModel.setVisionSample(null, "Cleared (Modality Absent)") }) {
                                Text("Clear", color = StatusRed)
                            }
                        }
                    }
                }
            }
        }

        // Panel 2: Audio Input (Waveform + Spectrogram)
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AudioFile, contentDescription = null, tint = ElectricCyan)
                            Text("2. Audio Input (MIMII-Aligned DSP)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        Switch(checked = includeAudio, onCheckedChange = { viewModel.setModalities(audio = it) })
                    }
                    if (includeAudio && audioRes != null) {
                        val a = audioRes!!
                        Text("Class: ${a.classification} • Score: ${"%.2f".format(a.anomalyScore)} • Centroid: ${"%.0f".format(a.spectralCentroidHz)} Hz", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        WaveformBox(a.waveform, ElectricCyan)
                        SpectrogramGrid(a.spectrogramRows)
                    } else {
                        Text("Audio modality disabled — Audio Agent will report SKIPPED.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        // Panel 3: Thermal Input (Strict IR Guard)
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Thermostat, contentDescription = null, tint = StatusAmber)
                            Text("3. Thermal IR Input (Calibrated Guard)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        Switch(checked = includeIr, onCheckedChange = { viewModel.setModalities(validIr = it) })
                    }
                    if (thermalRes.isValidInfraredSource && thermalRes.thermalMatrix.isNotEmpty()) {
                        Text("${thermalRes.hotspotRegion} • Max ${"%.1f".format(thermalRes.maxTempC)}°C", style = MaterialTheme.typography.labelSmall, color = StatusAmber)
                        ThermalHeatmapGrid(thermalRes.thermalMatrix)
                    } else {
                        StatusChip("RGB Guard: No Physical °C Inferred", StatusAmber)
                        Text(thermalRes.hotspotRegion, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        // Panel 4: Vibration Input (Waveform + Radix-2 FFT)
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Waves, contentDescription = null, tint = StatusGreen)
                            Text("4. Vibration Signal (CWRU-Aligned FFT)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        Switch(checked = includeVib, onCheckedChange = { viewModel.setModalities(vibration = it) })
                    }
                    if (includeVib && vibRes != null) {
                        val v = vibRes!!
                        Text("RMS: ${"%.2f".format(v.rmsMmS)} mm/s • Kurtosis: ${"%.2f".format(v.kurtosis)} • FFT Peak: ${"%.1f".format(v.dominantFreqHz)} Hz", style = MaterialTheme.typography.labelSmall, color = StatusGreen)
                        Text("Diagnosis: ${v.faultClass}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        WaveformBox(v.waveform, StatusGreen)
                        FftBarChart(v.fftMagnitudes)
                    } else {
                        Text("Vibration modality disabled — Vibration Agent will report SKIPPED.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }

        // Panel 5: Sensor Telemetry Input
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Sensors, contentDescription = null, tint = ElectricCyan)
                            Text("5. Real-Time SCADA Sensor Stream", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        Switch(checked = includeTelemetry, onCheckedChange = { viewModel.setModalities(telemetry = it) })
                    }
                    if (activeMachine != null && includeTelemetry) {
                        Text(
                            "Mapped Channels -> TEMP: ${"%.1f".format(activeMachine.temperatureC)}°C | VIB: ${"%.2f".format(activeMachine.vibrationMmS)} mm/s | RPM: ${activeMachine.rpm.toInt()} | CURR: ${"%.1f".format(activeMachine.currentA)} A",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            }
        }

        // Panel 6: Maintenance Documents Input
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Description, contentDescription = null, tint = TextSecondary)
                        Text("6. Maintenance Log / Operational Record", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    OutlinedTextField(
                        value = docText,
                        onValueChange = { viewModel.setMaintenanceDocText(it) },
                        label = { Text("Historical Maintenance Excerpt (Treated as Untrusted Context)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun WaveformBox(samples: List<Float>, color: Color) {
    if (samples.isEmpty()) return
    val maxAmp = samples.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(0.1f) ?: 1f
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(IndustrialGraphite, RoundedCornerShape(8.dp))
            .border(1.dp, IndustrialBorder, RoundedCornerShape(8.dp))
            .padding(6.dp)
    ) {
        val midY = size.height / 2f
        val step = size.width / (samples.size - 1).coerceAtLeast(1)
        val path = Path()
        samples.forEachIndexed { idx, v ->
            val x = idx * step
            val y = midY - (v / maxAmp) * (size.height * 0.44f)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawLine(IndustrialBorder, Offset(0f, midY), Offset(size.width, midY), 1f)
        drawPath(path, color = color, style = Stroke(width = 2.2f))
    }
}

@Composable
private fun FftBarChart(mags: List<Float>) {
    if (mags.isEmpty()) return
    val maxM = mags.maxOrNull()?.coerceAtLeast(0.05f) ?: 1f
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .background(IndustrialGraphite, RoundedCornerShape(8.dp))
            .border(1.dp, IndustrialBorder, RoundedCornerShape(8.dp))
            .padding(6.dp)
    ) {
        val barW = size.width / mags.size
        mags.forEachIndexed { idx, m ->
            val bh = (m / maxM) * size.height
            val col = if (m > maxM * 0.65f) StatusRed else ElectricCyan
            drawRect(
                color = col,
                topLeft = Offset(idx * barW, size.height - bh),
                size = Size((barW * 0.75f).coerceAtLeast(1.5f), bh)
            )
        }
    }
}

@Composable
private fun SpectrogramGrid(rows: List<List<Float>>) {
    if (rows.isEmpty()) return
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, IndustrialBorder, RoundedCornerShape(8.dp))
    ) {
        val cellH = size.height / rows.size
        val cellW = size.width / rows.first().size
        rows.forEachIndexed { r, row ->
            row.forEachIndexed { c, v ->
                val color = when {
                    v > 0.7f -> StatusRed
                    v > 0.4f -> StatusAmber
                    else -> ElectricCyan.copy(alpha = (v + 0.15f).coerceIn(0.1f, 0.8f))
                }
                drawRect(color, Offset(c * cellW, r * cellH), Size(cellW + 0.5f, cellH + 0.5f))
            }
        }
    }
}

@Composable
private fun ThermalHeatmapGrid(matrix: List<List<Float>>) {
    val minT = matrix.flatten().minOrNull() ?: 40f
    val maxT = (matrix.flatten().maxOrNull() ?: 90f).coerceAtLeast(minT + 1f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, IndustrialBorder, RoundedCornerShape(8.dp))
    ) {
        val cellH = size.height / matrix.size
        val cellW = size.width / matrix.first().size
        matrix.forEachIndexed { r, row ->
            row.forEachIndexed { c, temp ->
                val norm = ((temp - minT) / (maxT - minT)).coerceIn(0f, 1f)
                val col = Color(
                    red = norm,
                    green = (1f - kotlin.math.abs(norm - 0.5f) * 2f) * 0.65f,
                    blue = (1f - norm) * 0.85f
                )
                drawRect(col, Offset(c * cellW, r * cellH), Size(cellW + 0.5f, cellH + 0.5f))
            }
        }
    }
}
