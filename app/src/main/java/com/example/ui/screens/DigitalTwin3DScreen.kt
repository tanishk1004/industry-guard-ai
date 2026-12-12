package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DatasetRegistry
import com.example.model.ComponentHealthOverlay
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
import com.example.ui.theme.StatusPurple
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel
import com.example.viewmodel.WorkspaceRoute

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DigitalTwin3DScreen(
    viewModel: IndustrialViewModel,
    xRayPrimaryMode: Boolean,
    onNavigate: (WorkspaceRoute) -> Unit
) {
    val selectedMachineCode by viewModel.selectedMachineCode.collectAsStateWithLifecycle()
    val selectedComponentId by viewModel.selectedComponentId.collectAsStateWithLifecycle()
    val twinViewMode by viewModel.twinViewMode.collectAsStateWithLifecycle()
    val explodeFraction by viewModel.explodeFraction.collectAsStateWithLifecycle()
    val wireframeMode by viewModel.wireframeMode.collectAsStateWithLifecycle()
    val cutawayMode by viewModel.cutawayMode.collectAsStateWithLifecycle()
    val showSensorPins by viewModel.showSensorPins.collectAsStateWithLifecycle()
    val isolatedComponentId by viewModel.isolatedComponentId.collectAsStateWithLifecycle()
    val hiddenComponentIds by viewModel.hiddenComponentIds.collectAsStateWithLifecycle()
    val progressionStageIndex by viewModel.progressionStageIndex.collectAsStateWithLifecycle()
    val isProgressionPlaying by viewModel.isProgressionPlaying.collectAsStateWithLifecycle()

    val machinesState by viewModel.machinesState.collectAsStateWithLifecycle()
    val incidentsState by viewModel.incidentsState.collectAsStateWithLifecycle()
    val hypotheses by viewModel.latestHypotheses.collectAsStateWithLifecycle()

    LaunchedEffect(xRayPrimaryMode) {
        if (xRayPrimaryMode && twinViewMode == TwinViewMode.NORMAL) {
            viewModel.setTwinViewMode(TwinViewMode.FAULT_HEATMAP)
        }
    }

    val machines = (machinesState as? UiState.Success)?.data.orEmpty()
    val machine = machines.firstOrNull { it.code == selectedMachineCode } ?: machines.firstOrNull()
    val components = DatasetRegistry.componentsForMachine(selectedMachineCode)
    val selectedComp = components.firstOrNull { it.componentId == selectedComponentId } ?: components.firstOrNull()
    val overlays = viewModel.computeComponentOverlays()
    val incidents = (incidentsState as? UiState.Success)?.data.orEmpty()
    val activeIncident = incidents.firstOrNull {
        it.machineId == selectedMachineCode && it.status != "VERIFIED_RESOLVED" && it.status != "REJECTED"
    }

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
                label = if (xRayPrimaryMode) {
                    "AI Failure X-Ray Mode: Translucent outer shell + AI fault heatmap + component provenance tags."
                } else {
                    "Interactive Procedural 3D Twin • Tap any component mesh or marker to inspect evidence."
                }
            )
        }

        // Machine selector row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("M001" to "M001 Motor", "M002" to "M002 Pump", "M003" to "M003 Conveyor").forEach { (code, label) ->
                    val selected = selectedMachineCode == code
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectMachine(code) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.20f),
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("twin_select_$code")
                    )
                }
            }
        }

        // 3D Viewport
        item {
            Machine3DCanvas(
                machineCode = selectedMachineCode,
                selectedComponentId = selectedComp?.componentId,
                isolatedComponentId = isolatedComponentId,
                hiddenComponentIds = hiddenComponentIds,
                viewMode = twinViewMode,
                explodeFraction = explodeFraction,
                wireframeMode = wireframeMode,
                cutawayMode = cutawayMode,
                showSensorPins = showSensorPins,
                componentOverlays = overlays,
                onComponentSelected = { cid -> viewModel.selectComponent(cid) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(330.dp)
                    .testTag("machine_3d_canvas")
            )
        }

        // View mode chips
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "X-Ray & Visualization Modes",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TwinViewMode.entries.forEach { mode ->
                            FilterChip(
                                selected = twinViewMode == mode,
                                onClick = { viewModel.setTwinViewMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                                    selectedLabelColor = ElectricCyan
                                ),
                                modifier = Modifier.testTag("twin_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    // Explode slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Exploded Separation: ${(explodeFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        if (isolatedComponentId != null || hiddenComponentIds.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { viewModel.showAllComponents() },
                                modifier = Modifier.testTag("twin_show_all_button")
                            ) {
                                Text("Show All Parts")
                            }
                        }
                    }
                    Slider(
                        value = explodeFraction,
                        onValueChange = { viewModel.setExplodeFraction(it) },
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("twin_explode_slider")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = wireframeMode,
                            onClick = { viewModel.toggleWireframe() },
                            label = { Text("Wireframe") },
                            modifier = Modifier.testTag("twin_wireframe_toggle")
                        )
                        FilterChip(
                            selected = cutawayMode,
                            onClick = { viewModel.toggleCutaway() },
                            label = { Text("Cutaway") },
                            modifier = Modifier.testTag("twin_cutaway_toggle")
                        )
                        FilterChip(
                            selected = showSensorPins,
                            onClick = { viewModel.toggleSensorPins() },
                            label = { Text("Sensor Pins") },
                            modifier = Modifier.testTag("twin_pins_toggle")
                        )
                    }
                }
            }
        }

        // Failure Progression Timeline Player
        if (twinViewMode == TwinViewMode.PROGRESSION || selectedMachineCode == "M001") {
            val stage = DatasetRegistry.bearingProgressionStages[progressionStageIndex]
            item {
                ScadaCard(borderColor = StatusPurple.copy(alpha = 0.5f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Failure Progression Timeline",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StatusPurple
                                )
                                Text(
                                    text = "${stage.label} (${stage.timestampLabel})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            StatusChip(label = stage.observedOrPredicted)
                        }

                        Text(
                            text = "${stage.evidenceSummary} (Vib ${stage.vibrationMmS} mm/s • Temp ${stage.temperatureC}°C)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "Uncertainty: ${stage.uncertaintyNote}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusAmber
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    viewModel.setTwinViewMode(TwinViewMode.PROGRESSION)
                                    viewModel.toggleProgressionPlay()
                                },
                                modifier = Modifier.testTag("progression_play_button")
                            ) {
                                Icon(
                                    imageVector = if (isProgressionPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isProgressionPlaying) "Pause progression" else "Play progression",
                                    tint = ElectricCyan
                                )
                            }
                            IconButton(
                                onClick = {
                                    viewModel.setTwinViewMode(TwinViewMode.PROGRESSION)
                                    viewModel.setProgressionStage(
                                        (progressionStageIndex + 1) % DatasetRegistry.bearingProgressionStages.size
                                    )
                                },
                                modifier = Modifier.testTag("progression_step_button")
                            ) {
                                Icon(Icons.Default.SkipNext, contentDescription = "Next progression stage", tint = ElectricCyan)
                            }
                            Slider(
                                value = progressionStageIndex.toFloat(),
                                onValueChange = {
                                    viewModel.setTwinViewMode(TwinViewMode.PROGRESSION)
                                    viewModel.setProgressionStage(it.toInt())
                                },
                                valueRange = 0f..DatasetRegistry.bearingProgressionStages.lastIndex.toFloat(),
                                steps = DatasetRegistry.bearingProgressionStages.size - 2,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("progression_slider")
                            )
                        }
                    }
                }
            }
        }

        // Before / After Maintenance Comparison panel when mode is BEFORE_AFTER
        if (twinViewMode == TwinViewMode.BEFORE_AFTER && machine != null) {
            item {
                ScadaCard(borderColor = ElectricCyan.copy(alpha = 0.5f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Before vs. After Maintenance Health", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                        Text(
                            text = "Current Live State: ${machine.operationalState} • Health ${machine.healthScore.toInt()}% • Vib ${"%.2f".format(machine.vibrationMmS)} mm/s • Temp ${"%.1f".format(machine.temperatureC)}°C",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Target Verified Baseline: RUNNING • Health ≥ 92% • Vib ≤ 1.8 mm/s • Temp ≤ 54°C (simulation_flag=${machine.simulationFlag})",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusGreen
                        )
                    }
                }
            }
        }

        // Selected Component Inspection Card
        if (selectedComp != null) {
            val compOverlay = overlays[selectedComp.componentId] ?: ComponentHealthOverlay.HEALTHY
            val isIsolated = isolatedComponentId == selectedComp.componentId
            val isHidden = selectedComp.componentId in hiddenComponentIds
            val linkedHyp = hypotheses.firstOrNull { it.componentId == selectedComp.componentId }

            item {
                ScadaCard(borderColor = ElectricCyan.copy(alpha = 0.6f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedComp.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = "${selectedComp.componentType} • id=${selectedComp.componentId} • mesh=${selectedComp.meshIdentifier}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                            }
                            StatusChip(label = compOverlay.name)
                        }

                        Text(selectedComp.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(
                            text = "Mapped Sensors: ${selectedComp.associatedSensors.joinToString()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )

                        if (activeIncident != null && activeIncident.primaryComponentId == selectedComp.componentId) {
                            Surface(
                                color = StatusRed.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, StatusRed.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Active Linked Incident: ${activeIncident.incidentCode} (${activeIncident.observedOrPredicted})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StatusRed,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(activeIncident.title, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                    Text(activeIncident.summary, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }

                        if (linkedHyp != null) {
                            Text(
                                text = "Root-Cause Hypothesis (${(linkedHyp.confidence * 100).toInt()}%): ${linkedHyp.supportingEvidence}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusAmber
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.toggleIsolateComponent(selectedComp.componentId) },
                                modifier = Modifier.weight(1f).testTag("component_isolate_button")
                            ) {
                                Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isIsolated) "Unisolate" else "Isolate")
                            }
                            OutlinedButton(
                                onClick = { viewModel.toggleHideComponent(selectedComp.componentId) },
                                modifier = Modifier.weight(1f).testTag("component_hide_button")
                            ) {
                                Icon(
                                    imageVector = if (isHidden) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isHidden) "Unhide" else "Hide")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onNavigate(WorkspaceRoute.AGENT_CENTER) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                                modifier = Modifier.weight(1f).testTag("twin_open_agents_button")
                            ) {
                                Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Agent Trace")
                            }
                            OutlinedButton(
                                onClick = { onNavigate(WorkspaceRoute.MAINTENANCE_MGMT) },
                                modifier = Modifier.weight(1f).testTag("twin_open_workorders_button")
                            ) {
                                Text("Work Orders")
                            }
                        }
                    }
                }
            }
        }

        // Component Hierarchy Tree
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Layers, contentDescription = null, tint = ElectricCyan)
                        Text(
                            text = "Component Hierarchy ($selectedMachineCode — ${components.size} Sub-Assemblies)",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                    }
                    components.forEach { spec ->
                        val ov = overlays[spec.componentId] ?: ComponentHealthOverlay.HEALTHY
                        val isSel = selectedComp?.componentId == spec.componentId
                        val isHidden = spec.componentId in hiddenComponentIds
                        val border = if (isSel) ElectricCyan else IndustrialBorder
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isSel) ElectricCyan.copy(alpha = 0.12f) else IndustrialGraphite,
                                    RoundedCornerShape(10.dp)
                                )
                                .border(1.dp, border, RoundedCornerShape(10.dp))
                                .clickable { viewModel.selectComponent(spec.componentId) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("tree_component_${spec.componentId}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (spec.parentComponentId != null) "↳ ${spec.name}" else spec.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isHidden) TextSecondary else TextPrimary
                                )
                                Text(
                                    text = "${spec.componentType} • Sensors: ${spec.associatedSensors.joinToString()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            StatusChip(label = if (isHidden) "HIDDEN" else ov.name)
                        }
                    }
                }
            }
        }
    }
}
