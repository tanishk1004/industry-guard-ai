package com.example.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.SignalProcessingEngine
import com.example.model.IndustrialMachine
import com.example.model.UiState
import com.example.ui.components.ErrorStatePanel
import com.example.ui.components.KpiTile
import com.example.ui.components.LoadingStatePanel
import com.example.ui.components.ProvenanceBanner
import com.example.ui.components.ScadaCard
import com.example.ui.components.StatusChip
import com.example.ui.components.TelemetryComparisonChart
import com.example.ui.components.statusColor
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialBlue
import com.example.ui.theme.IndustrialNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusSlate
import com.example.ui.theme.StatusPurple
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel
import com.example.viewmodel.WorkspaceRoute
import kotlin.math.sin

@Composable
fun CommandCenterScreen(
    viewModel: IndustrialViewModel,
    onNavigate: (WorkspaceRoute) -> Unit
) {
    val context = LocalContext.current
    val machinesState by viewModel.machinesState.collectAsStateWithLifecycle()
    val incidentsState by viewModel.incidentsState.collectAsStateWithLifecycle()
    val workOrdersState by viewModel.workOrdersState.collectAsStateWithLifecycle()
    val agentStates by viewModel.agentStates.collectAsStateWithLifecycle()
    val pipelineState by viewModel.pipelineState.collectAsStateWithLifecycle()
    val selectedCode by viewModel.selectedMachineCode.collectAsStateWithLifecycle()
    val tick by viewModel.liveTickCounter.collectAsStateWithLifecycle()

    val machines = (machinesState as? UiState.Success)?.data.orEmpty()
    val incidents = (incidentsState as? UiState.Success)?.data.orEmpty()
    val workOrders = (workOrdersState as? UiState.Success)?.data.orEmpty()

    val healthyCount = machines.count { it.operationalState == "RUNNING" && it.riskLevel == "LOW" }
    val attentionCount = machines.count { it.operationalState == "WARNING" || it.operationalState == "CRITICAL" }
    val activeIncidents = incidents.count { it.status != "VERIFIED_RESOLVED" && it.status != "REJECTED" }
    val highRiskCount = machines.count { it.riskLevel in listOf("HIGH", "CRITICAL") }
    val pendingOrders = workOrders.count { it.approvalStatus == "PENDING_APPROVAL" || it.approvalStatus == "APPROVED" }

    val focusMachine = remember(machines, selectedCode, tick) {
        val base = machines.firstOrNull { it.code == selectedCode } ?: machines.firstOrNull()
        base?.let { m ->
            val jitter = sin(tick * 0.9) * 0.12
            m.copy(
                temperatureC = m.temperatureC + jitter * 2.0,
                vibrationMmS = (m.vibrationMmS + jitter * 0.25).coerceAtLeast(0.1)
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(6.dp))
            ProvenanceBanner(
                isSimulated = true,
                label = "SIMULATED PLANT TELEMETRY (simulation_flag=true) • Live Firestore sync active • Human-approved maintenance only"
            )
        }

        // End-to-End Repeatable Demo Banner
        item {
            ScadaCard(borderColor = ElectricCyan.copy(alpha = 0.45f)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("HACKSPARK End-to-End Scenario", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                            Text(
                                "Simulate M001 DE bearing fault -> run 10 Gemini AI agents -> map to 3D Failure X-Ray -> human-approved repair -> AGT-10 verification.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    if (pipelineState is UiState.Loading) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ElectricCyan, strokeWidth = 2.dp)
                            Text("Running 10-Agent LangGraph-style Gemini investigation...", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        }
                    } else if (pipelineState is UiState.Error) {
                        ErrorStatePanel((pipelineState as UiState.Error).message)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.img_motor_inspection_sample_1797063165248)
                                viewModel.launchRepeatableBearingDemo(bmp)
                            },
                            enabled = pipelineState !is UiState.Loading,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                            modifier = Modifier.weight(1f).testTag("launch_demo_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Run Bearing Demo", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onNavigate(WorkspaceRoute.AI_FAILURE_XRAY) },
                            modifier = Modifier.weight(1f).testTag("open_xray_shortcut")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp), tint = ElectricCyan)
                            Spacer(Modifier.size(6.dp))
                            Text("3D X-Ray", color = ElectricCyan, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { viewModel.resetDemoWorkspace() },
                            modifier = Modifier.testTag("reset_demo_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset demo factory", tint = TextSecondary)
                        }
                    }
                }
            }
        }

        // Top 6 KPIs (2 rows of 3)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiTile("Total Assets", "${machines.size}", ElectricCyan, "M001–M003+", Modifier.weight(1f))
                    KpiTile("Healthy", "$healthyCount", StatusGreen, "ISO Zone A", Modifier.weight(1f))
                    KpiTile("Attention", "$attentionCount", StatusAmber, "Warn/Crit", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiTile("Incidents", "$activeIncidents", StatusRed, "Open/Active", Modifier.weight(1f))
                    KpiTile("High Risk", "$highRiskCount", StatusPurple, "Priority", Modifier.weight(1f))
                    KpiTile("Work Orders", "$pendingOrders", IndustrialBlue, "Pending Gate", Modifier.weight(1f))
                }
            }
        }

        // Equipment Health Distribution + Focus Machine Telemetry Trend
        item {
            if (machinesState is UiState.Loading) {
                LoadingStatePanel("Syncing plant telemetry from Firestore...")
            } else if (machinesState is UiState.Error) {
                ErrorStatePanel((machinesState as UiState.Error).message)
            } else if (focusMachine != null) {
                ScadaCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Focus Telemetry: ${focusMachine.code} ${focusMachine.name}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("Scenario: ${focusMachine.activeScenario} • simulation_flag=${focusMachine.simulationFlag}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            StatusChip(focusMachine.operationalState)
                        }

                        val series = SignalProcessingEngine.buildTelemetrySeries(focusMachine, includeForecast = true)
                        TelemetryComparisonChart(
                            points = series,
                            valueSelector = { it.vibrationMmS },
                            unitLabel = "mm/s RMS",
                            observedColor = ElectricCyan,
                            predictedColor = StatusPurple
                        )
                        TelemetryComparisonChart(
                            points = series,
                            valueSelector = { it.temperatureC },
                            unitLabel = "°C",
                            observedColor = StatusAmber,
                            predictedColor = StatusRed
                        )
                    }
                }
            }
        }

        // Status Distribution & Agent Activity Summary
        item {
            ScadaCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val total = machines.size.coerceAtLeast(1).toFloat()
                    val gFrac = healthyCount / total
                    val aFrac = machines.count { it.operationalState == "WARNING" } / total
                    val rFrac = machines.count { it.operationalState == "CRITICAL" } / total
                    Box(modifier = Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.size(80.dp)) {
                            val stroke = Stroke(width = 14f, cap = StrokeCap.Butt)
                            var startAngle = -90f
                            val slices = listOf(
                                gFrac * 360f to StatusGreen,
                                aFrac * 360f to StatusAmber,
                                rFrac * 360f to StatusRed
                            )
                            drawArc(StatusSlate.copy(alpha = 0.25f), 0f, 360f, false, style = stroke, topLeft = Offset(7f, 7f), size = Size(size.width - 14f, size.height - 14f))
                            slices.forEach { (sweep, col) ->
                                if (sweep > 0f) {
                                    drawArc(col, startAngle, sweep, false, style = stroke, topLeft = Offset(7f, 7f), size = Size(size.width - 14f, size.height - 14f))
                                    startAngle += sweep
                                }
                            }
                        }
                        Text("${machines.size}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("10-Agent Orchestration Activity", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        val completed = agentStates.count { it.status.name == "COMPLETED" }
                        val skipped = agentStates.count { it.status.name == "SKIPPED" }
                        Text("Completed: $completed/10 • Skipped (Absent Modality): $skipped", style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                        Text("Tap any machine below to inspect its 3D Twin & telemetry.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }

        // Machine Status Table / Cards
        item {
            Text("Plant Equipment Status", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }

        items(machines, key = { it.id.ifBlank { it.code } }) { m ->
            MachineStatusRowCard(
                machine = m,
                isSelected = m.code == selectedCode,
                onClick = {
                    viewModel.selectMachine(m.code)
                    onNavigate(WorkspaceRoute.AI_FAILURE_XRAY)
                }
            )
        }

        // Factory Activity Feed
        item {
            Text("Recent Factory Activity Feed", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (incidents.isEmpty() && workOrders.isEmpty()) {
                        Text("No incidents logged yet. Trigger 'Run Bearing Demo' or use Multimodal Lab.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    } else {
                        incidents.take(4).forEach { inc ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${inc.incidentCode} (${inc.machineId}): ${inc.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusChip(inc.status)
                            }
                        }
                        workOrders.take(3).forEach { wo ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${wo.orderCode} (${wo.machineId}): ${wo.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusChip(wo.approvalStatus)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun MachineStatusRowCard(
    machine: IndustrialMachine,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val border = if (isSelected) ElectricCyan else statusColor(machine.operationalState).copy(alpha = 0.45f)
    ScadaCard(
        borderColor = border,
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("machine_card_${machine.code}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${machine.code} • ${machine.name}", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text("${machine.machineType} • ${machine.manufacturer} ${machine.modelNumber}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                StatusChip(machine.operationalState)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricMini("Health", "${machine.healthScore.toInt()}%", statusColor(machine.riskLevel))
                MetricMini("Temp", "${"%.1f".format(machine.temperatureC)}°C", TextPrimary)
                MetricMini("Vib", "${"%.2f".format(machine.vibrationMmS)} mm/s", TextPrimary)
                MetricMini("RPM", "${machine.rpm.toInt()}", TextPrimary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Scenario: ${machine.activeScenario}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text("Tap for 3D X-Ray →", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
            }
        }
    }
}

@Composable
private fun MetricMini(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
    }
}
