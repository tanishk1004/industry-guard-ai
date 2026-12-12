package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.model.UiState
import com.example.ui.components.LoadingStatePanel
import com.example.ui.components.ProvenanceBanner
import com.example.ui.components.ScadaCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialBorder
import com.example.ui.theme.IndustrialNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaintenanceManagementScreen(
    viewModel: IndustrialViewModel
) {
    val ordersState by viewModel.workOrdersState.collectAsStateWithLifecycle()
    val pipelineState by viewModel.pipelineState.collectAsStateWithLifecycle()

    val techMap = remember { mutableStateMapOf<String, String>() }
    val postVibMap = remember { mutableStateMapOf<String, String>() }
    val postTempMap = remember { mutableStateMapOf<String, String>() }
    val notesMap = remember { mutableStateMapOf<String, String>() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(IndustrialNavy),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ProvenanceBanner(
                isSimulated = false,
                label = "Human-Approved Maintenance Governance: Work orders require explicit operator approval before execution and AGT-10 post-maintenance verification."
            )
        }

        if (pipelineState is UiState.Loading) {
            item { LoadingStatePanel("Running Verification Agent (AGT-10) via Firebase AI Logic...") }
        }

        when (val state = ordersState) {
            is UiState.Loading -> item { LoadingStatePanel("Loading maintenance work orders...") }
            is UiState.Error -> item {
                Text("Error: ${state.message}", color = StatusRed, style = MaterialTheme.typography.bodyMedium)
            }
            is UiState.Success -> {
                val orders = state.data
                if (orders.isEmpty()) {
                    item {
                        ScadaCard {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("No Maintenance Work Orders Yet", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    text = "Run a 10-Agent Investigation on the Command Center or Multimodal Lab to generate a human-reviewable work order.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(orders.size) { idx ->
                        val order = orders[idx]
                        val selectedTech = techMap[order.id] ?: order.technician.ifBlank { "M. Chen" }
                        val vibInput = postVibMap[order.id] ?: "1.3"
                        val tempInput = postTempMap[order.id] ?: "51.0"
                        val compNotes = notesMap[order.id] ?: "Replaced Drive-End 6308-2Z bearing, regreased housing, and laser-aligned coupling."

                        ScadaCard(
                            borderColor = when (order.approvalStatus) {
                                "VERIFIED" -> StatusGreen.copy(alpha = 0.6f)
                                "APPROVED" -> ElectricCyan.copy(alpha = 0.6f)
                                else -> StatusAmber.copy(alpha = 0.6f)
                            }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.Build, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                        Text("${order.orderCode} • ${order.machineId}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    }
                                    StatusChip(label = order.approvalStatus)
                                }

                                Text(order.title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "Priority: ${order.priority} • Component: ${order.componentId.ifBlank { "General" }} • Window: ${order.scheduledWindow}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = "Checklist: ${order.checklistSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )

                                if (order.approvalStatus == "PENDING_APPROVAL") {
                                    Text("Assign Technician & Approve Execution", style = MaterialTheme.typography.labelMedium, color = StatusAmber)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("M. Chen", "R. Patel", "S. Alvarez").forEach { tech ->
                                            FilterChip(
                                                selected = selectedTech == tech,
                                                onClick = { techMap[order.id] = tech },
                                                label = { Text(tech) }
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = { viewModel.approveWorkOrder(order, selectedTech) },
                                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                                        modifier = Modifier.fillMaxWidth().testTag("approve_wo_${order.orderCode}")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Approve Work Order ($selectedTech)")
                                    }
                                } else if (order.approvalStatus == "APPROVED" || order.approvalStatus == "IN_PROGRESS") {
                                    Text(
                                        text = "Technician: ${order.technician} • Pre-Health: ${order.preHealthScore.toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ElectricCyan
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = vibInput,
                                            onValueChange = { postVibMap[order.id] = it },
                                            label = { Text("Post Vib (mm/s)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("wo_post_vib_${order.orderCode}")
                                        )
                                        OutlinedTextField(
                                            value = tempInput,
                                            onValueChange = { postTempMap[order.id] = it },
                                            label = { Text("Post Temp (°C)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("wo_post_temp_${order.orderCode}")
                                        )
                                    }
                                    OutlinedTextField(
                                        value = compNotes,
                                        onValueChange = { notesMap[order.id] = it },
                                        label = { Text("Technician Completion Notes") },
                                        minLines = 2,
                                        modifier = Modifier.fillMaxWidth().testTag("wo_notes_${order.orderCode}")
                                    )
                                    Button(
                                        onClick = {
                                            viewModel.completeAndVerifyWorkOrder(
                                                order = order,
                                                postVibrationMmS = vibInput.toDoubleOrNull() ?: 1.3,
                                                postTempC = tempInput.toDoubleOrNull() ?: 51.0,
                                                completionNotes = compNotes
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = StatusGreen, contentColor = IndustrialNavy),
                                        modifier = Modifier.fillMaxWidth().testTag("verify_wo_${order.orderCode}")
                                    ) {
                                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Complete & Run Verification Agent (AGT-10)")
                                    }
                                } else {
                                    Surface(
                                        color = StatusGreen.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().border(1.dp, StatusGreen.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = "Verified Health Restoration: ${order.preHealthScore.toInt()}% → ${order.postHealthScore.toInt()}%",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = StatusGreen,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (order.completionNotes.isNotBlank()) {
                                                Text("Technician Notes: ${order.completionNotes}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                            }
                                            if (order.verificationNotes.isNotBlank()) {
                                                Text("AGT-10 Audit: ${order.verificationNotes}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DatasetManagementScreen(
    viewModel: IndustrialViewModel
) {
    val benchmarks by viewModel.datasetBenchmarks.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(IndustrialNavy),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ProvenanceBanner(
                isSimulated = false,
                label = "Dataset Registry & Licence Governance: External benchmark corpora are never claimed as tested unless imported or verified via in-app DSP routines."
            )
        }

        items(DatasetRegistry.datasets.size) { idx ->
            val ds = DatasetRegistry.datasets[idx]
            val benchOutput = benchmarks[ds.id]
            val isWarn = ds.isSynthetic || ds.id == "mvtec" || ds.id == "nasa_pcoe"

            ScadaCard(borderColor = if (isWarn) StatusAmber.copy(alpha = 0.45f) else IndustrialBorder) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Dataset, contentDescription = null, tint = ElectricCyan)
                            Text(ds.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        StatusChip(label = if (ds.isSynthetic) "SYNTHETIC" else ds.licence.substringBefore(" "))
                    }

                    Text("Modality: ${ds.modality}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    Text("Scope: ${ds.sampleCountNote}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("Formats: ${ds.fileFormats.joinToString()} • Models: ${ds.modelsSupported.joinToString()}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    Text("Licence: ${ds.licence}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text("Source URL: ${ds.officialUrl}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)

                    Surface(
                        color = StatusAmber.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(16.dp))
                            Text(ds.provenanceWarning, style = MaterialTheme.typography.labelSmall, color = StatusAmber)
                        }
                    }

                    if (benchOutput != null) {
                        Surface(
                            color = StatusGreen.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = benchOutput,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusGreen,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.runDatasetBenchmark(ds.id) },
                        modifier = Modifier.fillMaxWidth().testTag("benchmark_dataset_${ds.id}")
                    ) {
                        Text("Run In-App Signal / Schema Benchmark")
                    }
                }
            }
        }
    }
}
