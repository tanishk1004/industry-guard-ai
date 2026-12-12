package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DatasetRegistry
import com.example.data.SignalProcessingEngine
import com.example.model.UiState
import com.example.twin3d.Machine3DCanvas
import com.example.twin3d.TwinViewMode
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FailureSimulationScreen(
    viewModel: IndustrialViewModel,
    onNavigate: (WorkspaceRoute) -> Unit
) {
    val machinesState by viewModel.machinesState.collectAsStateWithLifecycle()
    val selectedMachineCode by viewModel.selectedMachineCode.collectAsStateWithLifecycle()

    val machines = (machinesState as? UiState.Success)?.data.orEmpty()
    val machine = machines.firstOrNull { it.code == selectedMachineCode } ?: machines.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(IndustrialNavy),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ProvenanceBanner(
                isSimulated = true,
                label = "Failure Simulation Lab: Every injected anomaly sets simulation_flag=true and updates Firestore telemetry for controlled testing."
            )
        }

        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = ElectricCyan)
                        Text("Target Machine for Fault Injection", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        machines.forEach { m ->
                            FilterChip(
                                selected = m.code == machine?.code,
                                onClick = { viewModel.selectMachine(m.code) },
                                label = { Text("${m.code} (${m.operationalState})") },
                                modifier = Modifier.testTag("sim_machine_${m.code}")
                            )
                        }
                    }
                    if (machine != null) {
                        Text(
                            text = "Current Baseline: ${machine.activeScenario} • Health ${machine.healthScore.toInt()}% • Temp ${"%.1f".format(machine.temperatureC)}°C • Vib ${"%.2f".format(machine.vibrationMmS)} mm/s • RPM ${machine.rpm.toInt()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricCyan
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.runMultimodalInvestigation()
                                onNavigate(WorkspaceRoute.AGENT_CENTER)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                            modifier = Modifier.weight(1f).testTag("sim_run_agents_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Investigate Current")
                        }
                        OutlinedButton(
                            onClick = { onNavigate(WorkspaceRoute.AI_FAILURE_XRAY) },
                            modifier = Modifier.weight(1f).testTag("sim_open_xray_button")
                        ) {
                            Text("Inspect 3D X-Ray")
                        }
                    }
                }
            }
        }

        items(SignalProcessingEngine.simulationPresets.size) { idx ->
            val preset = SignalProcessingEngine.simulationPresets[idx]
            val isActive = machine?.activeScenario == preset.label
            ScadaCard(borderColor = if (isActive) ElectricCyan else IndustrialBorder) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(preset.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        StatusChip(label = preset.riskLevel)
                    }
                    Text(preset.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(
                        text = "Target Health: ${preset.targetHealth.toInt()}% | ΔTemp: ${preset.deltaTempC}°C | ΔVib: ${preset.deltaVibrationMmS} mm/s | RPM x${preset.rpmFactor}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                    Button(
                        onClick = {
                            if (machine != null) viewModel.applySimulationScenario(machine, preset)
                        },
                        enabled = machine != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isActive) StatusGreen else ElectricCyan,
                            contentColor = IndustrialNavy
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("inject_preset_${preset.id}")
                    ) {
                        Text(if (isActive) "Active on ${machine?.code} (Re-apply)" else "Inject '${preset.label}' on ${machine?.code ?: "Asset"}")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaintenanceTrainingScreen(
    viewModel: IndustrialViewModel
) {
    val sessionsState by viewModel.trainingSessionsState.collectAsStateWithLifecycle()
    val scenarios = DatasetRegistry.trainingScenarios
    var scenarioIdx by remember { mutableIntStateOf(0) }
    val scenario = scenarios[scenarioIdx]

    var selectedTwinComponent by remember(scenario.id) { mutableStateOf("") }
    val checkedSteps = remember(scenario.id) { mutableStateListOf<Int>() }
    var selectedDecision by remember(scenario.id) { mutableIntStateOf(-1) }
    var feedbackBanner by remember(scenario.id) { mutableStateOf<String?>(null) }

    val trainingHistory = ((sessionsState as? UiState.Success)?.data.orEmpty()).filter { it.sessionType == "TRAINING" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(IndustrialNavy),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ProvenanceBanner(
                isSimulated = true,
                label = "Educational Training Simulation Only — Follow plant LOTO & zero-energy SOPs before servicing physical machinery."
            )
        }

        // Scenario selector
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                scenarios.forEachIndexed { idx, spec ->
                    FilterChip(
                        selected = idx == scenarioIdx,
                        onClick = { scenarioIdx = idx },
                        label = { Text("${spec.machineCode}: ${spec.title.substringBefore(" (")}") },
                        modifier = Modifier.testTag("training_scenario_${spec.id}")
                    )
                }
            }
        }

        // Brief & Safety Reminders
        item {
            ScadaCard(borderColor = StatusAmber.copy(alpha = 0.55f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.School, contentDescription = null, tint = ElectricCyan)
                        Text(scenario.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Text("Objective: ${scenario.learningObjective}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Suspected Problem: ${scenario.suspectedProblem}", style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                    Text("Evidence: ${scenario.evidencePrompt}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)

                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = StatusRed.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, StatusRed.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = StatusRed, modifier = Modifier.size(16.dp))
                                Text("LOTO & Safety Reminders", style = MaterialTheme.typography.labelMedium, color = StatusRed, fontWeight = FontWeight.Bold)
                            }
                            scenario.safetyReminders.forEach { rem ->
                                Text("• $rem", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Interactive 3D component localization check
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Step 1: Tap the suspect component on the ${scenario.machineCode} 3D Twin (Selected: ${selectedTwinComponent.ifBlank { "None" }})",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan
                )
                Machine3DCanvas(
                    machineCode = scenario.machineCode,
                    selectedComponentId = selectedTwinComponent.ifBlank { null },
                    isolatedComponentId = null,
                    hiddenComponentIds = emptySet(),
                    viewMode = TwinViewMode.X_RAY,
                    explodeFraction = 0.35f,
                    wireframeMode = false,
                    cutawayMode = false,
                    showSensorPins = true,
                    componentOverlays = mapOf(scenario.targetComponentId to com.example.model.ComponentHealthOverlay.CRITICAL),
                    onComponentSelected = { selectedTwinComponent = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .testTag("training_3d_canvas")
                )
            }
        }

        // Checklist & Decision
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Step 2: Inspection Procedure Checklist", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    scenario.requiredSteps.forEachIndexed { idx, stepText ->
                        val checked = idx in checkedSteps
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) checkedSteps.remove(idx) else checkedSteps.add(idx)
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { if (it) checkedSteps.add(idx) else checkedSteps.remove(idx) },
                                colors = CheckboxDefaults.colors(checkedColor = ElectricCyan)
                            )
                            Text(stepText, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }

                    Text("Step 3: Engineering Decision", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    scenario.decisionOptions.forEachIndexed { idx, opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(IndustrialGraphite, RoundedCornerShape(8.dp))
                                .clickable { selectedDecision = idx }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("training_decision_$idx"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedDecision == idx,
                                onClick = { selectedDecision = idx },
                                colors = RadioButtonDefaults.colors(selectedColor = ElectricCyan)
                            )
                            Text(opt, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }

                    Button(
                        onClick = {
                            var score = 0.0
                            if (selectedTwinComponent == scenario.targetComponentId) score += 35.0
                            score += (checkedSteps.size.toDouble() / scenario.requiredSteps.size.coerceAtLeast(1)) * 25.0
                            if (selectedDecision == scenario.correctDecisionIndex) score += 40.0
                            val rounded = score.coerceIn(0.0, 100.0)
                            feedbackBanner = buildString {
                                append("Evaluation Score: ${rounded.toInt()}% • ")
                                append(if (selectedTwinComponent == scenario.targetComponentId) "Component target matched. " else "Expected target component '${scenario.targetComponentId}'. ")
                                append(if (selectedDecision == scenario.correctDecisionIndex) "LOTO-compliant decision selected." else "Review LOTO safety option before proceeding.")
                            }
                            viewModel.submitTrainingSession(
                                sessionType = "TRAINING",
                                scenarioId = scenario.id,
                                scenarioTitle = scenario.title,
                                machineId = scenario.machineCode,
                                selectedComponents = listOfNotNull(selectedTwinComponent.ifBlank { null }),
                                notes = feedbackBanner.orEmpty(),
                                score = rounded
                            )
                        },
                        enabled = selectedDecision >= 0,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                        modifier = Modifier.fillMaxWidth().testTag("training_submit_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Submit Training Evaluation")
                    }

                    if (feedbackBanner != null) {
                        Text(
                            text = feedbackBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusGreen
                        )
                    }
                }
            }
        }

        if (trainingHistory.isNotEmpty()) {
            item {
                Text("Completed Training Assessments", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            }
            items(trainingHistory.size) { idx ->
                val ses = trainingHistory[idx]
                ScadaCard {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ses.scenarioTitle, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                            StatusChip(label = "${ses.score.toInt()}%")
                        }
                        Text(ses.notes, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }
    }
}
