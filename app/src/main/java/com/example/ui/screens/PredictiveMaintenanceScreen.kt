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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SignalProcessingEngine
import com.example.model.UiState
import com.example.ui.components.ProvenanceBanner
import com.example.ui.components.ScadaCard
import com.example.ui.components.StatusChip
import com.example.ui.components.TelemetryComparisonChart
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusPurple
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel

@Composable
fun PredictiveMaintenanceScreen(
    viewModel: IndustrialViewModel
) {
    val machinesState by viewModel.machinesState.collectAsStateWithLifecycle()
    val selectedCode by viewModel.selectedMachineCode.collectAsStateWithLifecycle()
    val machines = (machinesState as? UiState.Success)?.data.orEmpty()
    val active = machines.firstOrNull { it.code == selectedCode } ?: machines.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ProvenanceBanner(
                isSimulated = true,
                label = "Observed historical values (solid) are strictly separated from forecasted trajectories (dashed)"
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                machines.take(3).forEach { m ->
                    OutlinedButton(
                        onClick = { viewModel.selectMachine(m.code) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(m.code, color = if (m.code == selectedCode) ElectricCyan else TextSecondary)
                    }
                }
            }
        }

        if (active != null) {
            item {
                val points = SignalProcessingEngine.buildTelemetrySeries(active, includeForecast = true)
                ScadaCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Health Degradation Trajectory: ${active.code}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            StatusChip(active.riskLevel)
                        }
                        TelemetryComparisonChart(
                            points = points,
                            valueSelector = { it.healthScore },
                            unitLabel = "% Health",
                            observedColor = StatusGreen,
                            predictedColor = StatusPurple
                        )
                        TelemetryComparisonChart(
                            points = points,
                            valueSelector = { it.vibrationMmS },
                            unitLabel = "mm/s",
                            observedColor = ElectricCyan,
                            predictedColor = StatusAmber
                        )
                    }
                }
            }
        }

        // Model Architecture & RUL Gating Transparency
        item {
            ScadaCard(borderColor = StatusPurple.copy(alpha = 0.5f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Predictive Model Suite & Honest Limitations", style = MaterialTheme.typography.titleMedium, color = StatusPurple)
                    Text(
                        "• Remaining Useful Life (RUL) Policy: Numeric RUL estimation is ENABLED ONLY when a validated run-to-failure target (e.g., NASA C-MAPSS / PRONOSTIA FEMTO) matches the asset class. For simulated plant telemetry without run-to-failure labels, only anomaly scoring & short-horizon trend projection are reported.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    ModelCardRow("Random Forest (CWRU / AI4I)", "Tabular fault-mode classification & SHAP attribution", "Active Pipeline")
                    ModelCardRow("XGBoost Classifier", "Multi-class failure mode risk scoring", "Active Pipeline")
                    ModelCardRow("Isolation Forest", "Unsupervised multivariate telemetry outlier scoring", "Active Pipeline")
                    ModelCardRow("LSTM Sequence Model", "Run-to-failure degradation curve (NASA PCoE gated)", "Target-Gated")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ModelCardRow(name: String, role: String, status: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(role, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        StatusChip(status, ElectricCyan)
    }
}
