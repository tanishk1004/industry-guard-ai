package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.UiState
import com.example.ui.components.LoadingStatePanel
import com.example.ui.components.ScadaCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel
import com.example.viewmodel.WorkspaceRoute

@Composable
fun IncidentInvestigationScreen(
    viewModel: IndustrialViewModel,
    onNavigate: (WorkspaceRoute) -> Unit
) {
    val incidentsState by viewModel.incidentsState.collectAsStateWithLifecycle()
    val hypotheses by viewModel.latestHypotheses.collectAsStateWithLifecycle()
    val latestOutput by viewModel.latestOutput.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (latestOutput != null && hypotheses.isNotEmpty()) {
            item {
                Text("Competing Root-Cause Hypotheses", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
            }
            items(hypotheses) { h ->
                ScadaCard(borderColor = ElectricCyan.copy(alpha = 0.45f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(h.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                            StatusChip("${(h.confidence * 100).toInt()}% Conf", ElectricCyan)
                        }
                        Text("Validated Mesh Component: ${h.componentId} (${h.meshIdentifier.ifBlank { "Unresolved" }})", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Text("Supporting: ${h.supportingEvidence}", style = MaterialTheme.typography.bodySmall, color = StatusGreen)
                        Text("Contradicting: ${h.contradictoryEvidence}", style = MaterialTheme.typography.bodySmall, color = StatusAmber)
                        Text("Missing: ${h.missingEvidence}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text("Verify Next: ${h.recommendedVerification}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
            }
        }

        item {
            Text("Incident Investigation Log", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }

        when (val st = incidentsState) {
            is UiState.Loading -> item { LoadingStatePanel("Loading incidents...") }
            is UiState.Error -> item { Text(st.message, color = StatusRed) }
            is UiState.Success -> {
                if (st.data.isEmpty()) {
                    item {
                        ScadaCard {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("No active incidents.", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("Run an investigation in Multimodal Lab or launch the Bearing Demo from Executive Dashboard.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                } else {
                    items(st.data, key = { it.id }) { inc ->
                        var noteDraft by remember(inc.id, inc.operatorNotes) { mutableStateOf(inc.operatorNotes) }
                        ScadaCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${inc.incidentCode} • ${inc.machineId} (${inc.machineName})", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text(inc.title, style = MaterialTheme.typography.bodyMedium, color = ElectricCyan)
                                    }
                                    StatusChip(inc.status)
                                }
                                Text("Severity: ${inc.severity} • Risk Score: ${inc.riskScore.toInt()}/100 • Modalities: ${inc.modalities.joinToString()} • ${inc.observedOrPredicted}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Text(inc.summary, style = MaterialTheme.typography.bodySmall, color = TextPrimary)

                                if (inc.status != "VERIFIED_RESOLVED") {
                                    OutlinedTextField(
                                        value = noteDraft,
                                        onValueChange = { noteDraft = it },
                                        label = { Text("Engineer Notes") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            onClick = { viewModel.updateIncidentDecision(inc, "IN_MAINTENANCE", noteDraft) },
                                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Approve Plan") }
                                        OutlinedButton(
                                            onClick = { viewModel.updateIncidentDecision(inc, "ESCALATED", noteDraft) },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Escalate", color = StatusAmber) }
                                        OutlinedButton(
                                            onClick = { viewModel.updateIncidentDecision(inc, "REJECTED", noteDraft) }
                                        ) { Text("Reject", color = StatusRed) }
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.selectMachine(inc.machineId)
                                        if (inc.primaryComponentId.isNotBlank()) viewModel.selectComponent(inc.primaryComponentId)
                                        onNavigate(WorkspaceRoute.AI_FAILURE_XRAY)
                                    }
                                ) {
                                    Text("Inspect in 3D AI Failure X-Ray →", color = ElectricCyan)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
