package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.UiState
import com.example.ui.components.LoadingStatePanel
import com.example.ui.components.ProvenanceBanner
import com.example.ui.components.ScadaCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialBorder
import com.example.ui.theme.IndustrialCard
import com.example.ui.theme.IndustrialGraphite
import com.example.ui.theme.IndustrialNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CopilotScreen(
    viewModel: IndustrialViewModel
) {
    val messages by viewModel.copilotMessages.collectAsStateWithLifecycle()
    val loading by viewModel.copilotLoading.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val starters = listOf(
        "Why is M001 at risk?",
        "Which agents detected abnormalities?",
        "What evidence supports the bearing problem?",
        "Did maintenance resolve the incident?"
    )

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IndustrialNavy)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ProvenanceBanner(
            isSimulated = true,
            label = "Explainable AI Copilot (Firebase AI Logic) • Grounded in live Firestore telemetry, incidents, and 10-agent logs."
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            starters.forEachIndexed { idx, prompt ->
                Surface(
                    color = IndustrialCard,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .border(1.dp, IndustrialBorder, RoundedCornerShape(10.dp))
                        .clickable(enabled = !loading) { viewModel.sendCopilotPrompt(prompt) }
                        .testTag("copilot_starter_$idx")
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val alignEnd = msg.isUser
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (alignEnd) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (alignEnd) ElectricCyan.copy(alpha = 0.18f) else IndustrialCard,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth(0.90f)
                            .border(
                                1.dp,
                                if (alignEnd) ElectricCyan.copy(alpha = 0.5f) else IndustrialBorder,
                                RoundedCornerShape(14.dp)
                            )
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Chat,
                                        contentDescription = null,
                                        tint = if (alignEnd) ElectricCyan else StatusGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (alignEnd) "Operator" else "Industrial-Guard Copilot",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (alignEnd) ElectricCyan else StatusGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(msg.timestampLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask Copilot about risk, evidence, or LOTO...") },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("copilot_input")
            )
            IconButton(
                onClick = {
                    val q = input
                    input = ""
                    viewModel.sendCopilotPrompt(q)
                },
                enabled = input.isNotBlank() && !loading,
                modifier = Modifier
                    .size(48.dp)
                    .background(ElectricCyan.copy(alpha = if (input.isNotBlank() && !loading) 0.2f else 0.08f), RoundedCornerShape(12.dp))
                    .testTag("copilot_send_button")
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = ElectricCyan)
                } else {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt to Copilot", tint = ElectricCyan)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsAnalyticsScreen(
    viewModel: IndustrialViewModel
) {
    val context = LocalContext.current
    val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()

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
                label = "Audit-Ready Analytics & CSV Exports • Reports are immutable once archived in Firestore."
            )
        }

        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Analytics, contentDescription = null, tint = ElectricCyan)
                        Text("Generate New Plant Report", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("INVESTIGATION", "MACHINE_HEALTH", "PREDICTIVE", "AGENT_PERFORMANCE").forEach { rType ->
                            Button(
                                onClick = { viewModel.generateAndSaveReport(rType) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                                modifier = Modifier.testTag("generate_report_${rType.lowercase()}")
                            ) {
                                Text(rType.replace('_', ' '))
                            }
                        }
                    }
                }
            }
        }

        when (val state = reportsState) {
            is UiState.Loading -> item { LoadingStatePanel("Loading saved reports...") }
            is UiState.Error -> item {
                Text("Failed loading reports: ${state.message}", color = StatusRed, style = MaterialTheme.typography.bodyMedium)
            }
            is UiState.Success -> {
                val reports = state.data
                if (reports.isEmpty()) {
                    item {
                        ScadaCard {
                            Text(
                                text = "No archived reports yet. Generate an analytics or verification report above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(reports.size) { idx ->
                        val rpt = reports[idx]
                        ScadaCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(rpt.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                    StatusChip(label = rpt.reportType)
                                }
                                Text(rpt.summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                if (rpt.csvPayload.isNotBlank()) {
                                    Surface(
                                        color = IndustrialGraphite,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = rpt.csvPayload.lines().take(5).joinToString("\n"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricCyan,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val payload = "${rpt.title}\n\n${rpt.summary}\n\nCSV:\n${rpt.csvPayload}"
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, rpt.title)
                                            putExtra(Intent.EXTRA_TEXT, payload)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Export Industrial Report"))
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("export_report_$idx")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export Summary & CSV")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSecurityScreen(
    viewModel: IndustrialViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data

    var selectedRole by remember(profile?.role) { mutableStateOf(profile?.role ?: "Lead Reliability Engineer") }
    var selectedFactory by remember(profile?.selectedFactory) { mutableStateOf(profile?.selectedFactory ?: "Plant A — Smart Assembly") }
    val dbId = remember { context.getString(R.string.firestore_database_id) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(IndustrialNavy),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = ElectricCyan)
                        Text("Operator Account & Governance", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Text("Name: ${profile?.displayName ?: "Authenticated Operator"}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("Email: ${profile?.email ?: "-"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("User ID: ${profile?.userId ?: "-"}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)

                    Spacer(Modifier.height(4.dp))
                    Text("Active Role", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Lead Reliability Engineer", "Maintenance Technician", "Plant Operator").forEach { role ->
                            FilterChip(
                                selected = selectedRole == role,
                                onClick = { selectedRole = role },
                                label = { Text(role) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = selectedFactory,
                        onValueChange = { selectedFactory = it },
                        label = { Text("Assigned Plant / Line") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_factory_input")
                    )

                    Button(
                        onClick = { viewModel.updateProfilePreferences(selectedRole, selectedFactory) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                        modifier = Modifier.fillMaxWidth().testTag("settings_save_profile_button")
                    ) {
                        Text("Save Operator Preferences")
                    }
                }
            }
        }

        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Security, App Check & Safety Guardrails", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("• Authentication: Google Sign-In via Jetpack Credential Manager (zero-trust per-user Firestore isolation).", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("• AI Runtime: Firebase AI Logic + Firebase App Check active (no raw API keys embedded).", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("• Firestore Database ID: $dbId", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Text("• Human Safety Gate: Autonomous equipment shutdown is disabled; all work orders require operator approval & LOTO verification.", style = MaterialTheme.typography.bodySmall, color = StatusAmber)
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { viewModel.resetDemoWorkspace() },
                    modifier = Modifier.fillMaxWidth().testTag("settings_reset_demo_button")
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Reset Demo Plant to Nominal Baseline")
                }

                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed, contentColor = TextPrimary),
                    modifier = Modifier.fillMaxWidth().testTag("settings_sign_out_button")
                ) {
                    Icon(Icons.Default.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}
