package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.UiState
import com.example.ui.components.ProvenanceBanner
import com.example.ui.components.ScadaCard
import com.example.ui.components.StatusChip
import com.example.ui.components.statusColor
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialBorder
import com.example.ui.theme.IndustrialCard
import com.example.ui.theme.IndustrialGraphite
import com.example.ui.theme.IndustrialNavy
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel
import com.example.viewmodel.WorkspaceRoute
import kotlin.math.hypot

@Composable
fun FactoryMonitorScreen(
    viewModel: IndustrialViewModel,
    onNavigate: (WorkspaceRoute) -> Unit
) {
    val machinesState by viewModel.machinesState.collectAsStateWithLifecycle()
    val incidentsState by viewModel.incidentsState.collectAsStateWithLifecycle()
    val selectedCode by viewModel.selectedMachineCode.collectAsStateWithLifecycle()

    val machines = (machinesState as? UiState.Success)?.data.orEmpty()
    val incidents = (incidentsState as? UiState.Success)?.data.orEmpty()
    val selectedMachine = machines.firstOrNull { it.code == selectedCode } ?: machines.firstOrNull()

    val pulseTransition = rememberInfiniteTransition(label = "floorPulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
        label = "pulse"
    )

    var nodePositions by remember { mutableStateOf<Map<String, Offset>>(emptyMap()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ProvenanceBanner(true, "Interactive 2D SCADA Floor Plan • Tap any bay or machine node to inspect live/simulated state")

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(IndustrialGraphite, RoundedCornerShape(16.dp))
                .border(1.dp, IndustrialBorder, RoundedCornerShape(16.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(machines, nodePositions) {
                        detectTapGestures { tap ->
                            val hit = nodePositions.entries.minByOrNull {
                                hypot(it.value.x - tap.x, it.value.y - tap.y)
                            }
                            if (hit != null && hypot(hit.value.x - tap.x, hit.value.y - tap.y) <= 95f) {
                                viewModel.selectMachine(hit.key)
                            }
                        }
                    }
            ) {
                val w = size.width
                val h = size.height

                // Floor grid
                for (i in 1..6) {
                    drawLine(IndustrialBorder.copy(alpha = 0.25f), Offset(w * i / 7f, 0f), Offset(w * i / 7f, h), 1f)
                }
                for (j in 1..4) {
                    drawLine(IndustrialBorder.copy(alpha = 0.25f), Offset(0f, h * j / 5f), Offset(w, h * j / 5f), 1f)
                }

                // Bay zones
                drawRoundRect(
                    color = IndustrialCard,
                    topLeft = Offset(w * 0.05f, h * 0.12f),
                    size = Size(w * 0.90f, h * 0.76f),
                    cornerRadius = CornerRadius(18f, 18f),
                    style = Stroke(2f)
                )

                val p1 = Offset(w * 0.22f, h * 0.36f) // M001
                val p2 = Offset(w * 0.50f, h * 0.62f) // M002
                val p3 = Offset(w * 0.78f, h * 0.38f) // M003

                val positions = mutableMapOf<String, Offset>()
                machines.forEachIndexed { idx, m ->
                    val pos = when (idx) {
                        0 -> p1
                        1 -> p2
                        2 -> p3
                        else -> Offset(w * (0.2f + (idx % 3) * 0.3f), h * 0.75f)
                    }
                    positions[m.code] = pos
                }
                nodePositions = positions

                // Connectivity lines (conveyor & coolant lines)
                drawLine(
                    color = ElectricCyan.copy(alpha = 0.55f),
                    start = p1,
                    end = p2,
                    strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), pulse * 20f)
                )
                drawLine(
                    color = ElectricCyan.copy(alpha = 0.55f),
                    start = p2,
                    end = p3,
                    strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), pulse * 20f)
                )

                // Draw machine nodes
                machines.forEach { m ->
                    val pos = positions[m.code] ?: return@forEach
                    val col = statusColor(m.operationalState)
                    val isSel = m.code == selectedCode
                    drawCircle(col.copy(alpha = 0.22f * pulse), radius = if (isSel) 54f else 42f, center = pos)
                    drawCircle(IndustrialNavy, radius = 32f, center = pos)
                    drawCircle(col, radius = 32f, center = pos, style = Stroke(width = if (isSel) 6f else 3.5f))
                    drawCircle(col, radius = 11f, center = pos)
                }
            }

            // Station Labels overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                machines.take(3).forEach { m ->
                    Text(
                        text = "${m.code}: ${m.machineType}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (m.code == selectedCode) ElectricCyan else TextSecondary
                    )
                }
            }
        }

        // Quick station selector buttons for accessibility
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            machines.forEach { m ->
                OutlinedButton(
                    onClick = { viewModel.selectMachine(m.code) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(m.code, color = if (m.code == selectedCode) ElectricCyan else TextPrimary)
                }
            }
        }

        if (selectedMachine != null) {
            val machineIncidents = incidents.filter { it.machineId == selectedMachine.code }
            ScadaCard(borderColor = statusColor(selectedMachine.operationalState).copy(alpha = 0.6f)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${selectedMachine.code} • ${selectedMachine.name}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("${selectedMachine.factoryName} • ${selectedMachine.operatingHours.toInt()} hrs", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        StatusChip(selectedMachine.operationalState)
                    }
                    Text(
                        "Health: ${selectedMachine.healthScore.toInt()}%  |  Temp: ${"%.1f".format(selectedMachine.temperatureC)}°C  |  Vib: ${"%.2f".format(selectedMachine.vibrationMmS)} mm/s  |  RPM: ${selectedMachine.rpm.toInt()}  |  Current: ${"%.1f".format(selectedMachine.currentA)} A",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    Text("Active Incidents: ${machineIncidents.size} • Scenario: ${selectedMachine.activeScenario}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onNavigate(WorkspaceRoute.AI_FAILURE_XRAY) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Open 3D Failure X-Ray")
                        }
                        OutlinedButton(
                            onClick = { onNavigate(WorkspaceRoute.MULTIMODAL_LAB) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Multimodal Lab", color = ElectricCyan)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
