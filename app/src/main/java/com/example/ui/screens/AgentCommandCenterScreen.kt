package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AgentNodeState
import com.example.model.AgentRunStatus
import com.example.model.UiState
import com.example.ui.components.ErrorStatePanel
import com.example.ui.components.ProvenanceBanner
import com.example.ui.components.ScadaCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialBlue
import com.example.ui.theme.IndustrialBorder
import com.example.ui.theme.IndustrialGraphite
import com.example.ui.theme.IndustrialNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusPurple
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel
import com.example.viewmodel.WorkspaceRoute

@Composable
fun AgentCommandCenterScreen(
    viewModel: IndustrialViewModel,
    onNavigate: (WorkspaceRoute) -> Unit
) {
    val agents by viewModel.agentStates.collectAsStateWithLifecycle()
    val pipelineState by viewModel.pipelineState.collectAsStateWithLifecycle()
    var selectedAgentId by remember { mutableStateOf("AGT-06") }

    val selectedAgent = agents.firstOrNull { it.agentId == selectedAgentId } ?: agents.first()

    val anim = rememberInfiniteTransition(label = "agentFlow")
    val flowPhase by anim.animateFloat(
        initialValue = 0f,
        targetValue = 40f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "flowPhase"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ProvenanceBanner(
                isSimulated = true,
                label = "10-Agent LangGraph-Style DAG Orchestration via Firebase AI Logic • Absent modalities report SKIPPED"
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { viewModel.runMultimodalInvestigation() },
                    enabled = pipelineState !is UiState.Loading,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                    modifier = Modifier.weight(1f).testTag("agent_retry_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text(if (pipelineState is UiState.Loading) "Orchestrating..." else "Execute / Retry Pipeline")
                }
                OutlinedButton(onClick = { onNavigate(WorkspaceRoute.INCIDENTS) }) {
                    Text("View Hypotheses", color = ElectricCyan)
                }
            }
        }

        if (pipelineState is UiState.Error) {
            item { ErrorStatePanel((pipelineState as UiState.Error).message) }
        }

        // Visual Agent Communication DAG Graph
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Collaborative Agent Communication Graph", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .background(IndustrialGraphite, RoundedCornerShape(10.dp))
                            .border(1.dp, IndustrialBorder, RoundedCornerShape(10.dp))
                    ) {
                        val w = size.width
                        val h = size.height
                        val s1Positions = (0..4).map { i -> Offset(w * 0.14f, h * (0.12f + i * 0.19f)) }
                        val fusionPos = Offset(w * 0.40f, h * 0.50f)
                        val rootPos = Offset(w * 0.60f, h * 0.30f)
                        val riskPos = Offset(w * 0.60f, h * 0.70f)
                        val maintPos = Offset(w * 0.80f, h * 0.38f)
                        val verifPos = Offset(w * 0.88f, h * 0.72f)

                        val allPos = s1Positions + listOf(fusionPos, rootPos, riskPos, maintPos, verifPos)
                        val isRunning = pipelineState is UiState.Loading

                        // Draw edges S1 -> Fusion
                        s1Positions.forEachIndexed { idx, p ->
                            val active = agents[idx].status == AgentRunStatus.COMPLETED || agents[idx].status == AgentRunStatus.RUNNING
                            drawLine(
                                color = if (active) ElectricCyan else IndustrialBorder,
                                start = p,
                                end = fusionPos,
                                strokeWidth = if (active) 3f else 1.5f,
                                pathEffect = if (isRunning || active) PathEffect.dashPathEffect(floatArrayOf(10f, 8f), -flowPhase) else null
                            )
                        }
                        // Fusion -> Root & Risk -> Maint -> Verif
                        val edges = listOf(
                            fusionPos to rootPos,
                            fusionPos to riskPos,
                            rootPos to riskPos,
                            rootPos to maintPos,
                            riskPos to maintPos,
                            maintPos to verifPos
                        )
                        edges.forEach { (a, b) ->
                            drawLine(
                                color = IndustrialBlue.copy(alpha = 0.8f),
                                start = a,
                                end = b,
                                strokeWidth = 2.6f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), -flowPhase)
                            )
                        }

                        // Nodes
                        allPos.forEachIndexed { idx, pos ->
                            val st = agents[idx].status
                            val col = when (st) {
                                AgentRunStatus.COMPLETED -> StatusGreen
                                AgentRunStatus.RUNNING -> ElectricCyan
                                AgentRunStatus.SKIPPED -> StatusSlate
                                AgentRunStatus.ERROR -> StatusRed
                                AgentRunStatus.IDLE -> StatusPurple.copy(alpha = 0.7f)
                            }
                            if (agents[idx].agentId == selectedAgentId) {
                                drawCircle(ElectricCyan.copy(alpha = 0.25f), radius = 20f, center = pos)
                            }
                            drawCircle(IndustrialNavy, radius = 13f, center = pos)
                            drawCircle(col, radius = 11f, center = pos)
                        }
                    }
                    Text("Stage 1 (Left 5): Perception • Stage 2 (Middle 4): Fusion/Root-Cause/Risk/Maint • Stage 3 (Right): Verification", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        // Selected Agent Detail Card
        item {
            ScadaCard(borderColor = ElectricCyan.copy(alpha = 0.6f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${selectedAgent.agentId} • ${selectedAgent.name}", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                        StatusChip(selectedAgent.status.name)
                    }
                    Text("Role: ${selectedAgent.roleLabel} • Latency: ${selectedAgent.executionTimeMs} ms • Conf: ${(selectedAgent.confidence * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text("Input: ${selectedAgent.inputSummary}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Output: ${selectedAgent.outputSummary}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    if (selectedAgent.findings.isNotBlank()) {
                        Text("Findings: ${selectedAgent.findings}", style = MaterialTheme.typography.bodySmall, color = StatusAmber)
                    }
                    if (selectedAgent.evidenceRefs.isNotEmpty()) {
                        Text("Evidence Refs: ${selectedAgent.evidenceRefs.joinToString()}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    }
                }
            }
        }

        items(agents, key = { it.agentId }) { agent ->
            AgentRowCard(
                agent = agent,
                selected = agent.agentId == selectedAgentId,
                onClick = { selectedAgentId = agent.agentId }
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AgentRowCard(
    agent: AgentNodeState,
    selected: Boolean,
    onClick: () -> Unit
) {
    ScadaCard(
        borderColor = if (selected) ElectricCyan else IndustrialBorder,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${agent.agentId} • ${agent.name}", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(agent.outputSummary, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2)
            }
            StatusChip(agent.status.name)
        }
    }
}
