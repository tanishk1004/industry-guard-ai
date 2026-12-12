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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.IndustrialMachine
import com.example.model.UiState
import com.example.ui.components.ScadaCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialCard
import com.example.ui.theme.IndustrialNavy
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel
import com.example.viewmodel.WorkspaceRoute

@Composable
fun MachineManagementScreen(
    viewModel: IndustrialViewModel,
    onNavigate: (WorkspaceRoute) -> Unit
) {
    val machinesState by viewModel.machinesState.collectAsStateWithLifecycle()
    val machines = (machinesState as? UiState.Success)?.data.orEmpty()

    var query by remember { mutableStateOf("") }
    var editingMachine by remember { mutableStateOf<IndustrialMachine?>(null) }
    var isCreateMode by remember { mutableStateOf(false) }

    val filtered = remember(machines, query) {
        if (query.isBlank()) machines
        else machines.filter {
            it.code.contains(query, ignoreCase = true) ||
                it.name.contains(query, ignoreCase = true) ||
                it.machineType.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter by ID, name, or type") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        isCreateMode = true
                        editingMachine = IndustrialMachine(
                            code = "M00${machines.size + 1}",
                            name = "Auxiliary Fan Unit",
                            machineType = "Industrial Fan",
                            manufacturer = "ABB",
                            modelNumber = "M3BP-160"
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                    modifier = Modifier.testTag("add_machine_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Add")
                }
            }
        }

        items(filtered, key = { it.id.ifBlank { it.code } }) { m ->
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${m.code} — ${m.name}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("${m.machineType} • ${m.manufacturer} (${m.modelNumber})", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        StatusChip(m.operationalState)
                    }
                    Text(
                        "Factory: ${m.factoryName} • Installed: ${m.installedDate} • Hours: ${m.operatingHours.toInt()} h",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.selectMachine(m.code)
                                onNavigate(WorkspaceRoute.DIGITAL_TWIN_3D)
                            }
                        ) {
                            Text("3D Profile", color = ElectricCyan)
                        }
                        Row {
                            IconButton(onClick = {
                                isCreateMode = false
                                editingMachine = m
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit ${m.code}", tint = ElectricCyan)
                            }
                            if (m.code !in listOf("M001", "M002", "M003")) {
                                IconButton(onClick = { viewModel.deleteMachine(m.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete ${m.code}", tint = StatusRed)
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    val draft = editingMachine
    if (draft != null) {
        MachineEditDialog(
            initial = draft,
            isCreate = isCreateMode,
            onDismiss = { editingMachine = null },
            onSave = { updated ->
                viewModel.upsertMachine(updated, isCreate = isCreateMode)
                editingMachine = null
            }
        )
    }
}

@Composable
private fun MachineEditDialog(
    initial: IndustrialMachine,
    isCreate: Boolean,
    onDismiss: () -> Unit,
    onSave: (IndustrialMachine) -> Unit
) {
    var code by remember { mutableStateOf(initial.code) }
    var name by remember { mutableStateOf(initial.name) }
    var type by remember { mutableStateOf(initial.machineType) }
    var manufacturer by remember { mutableStateOf(initial.manufacturer) }
    var model by remember { mutableStateOf(initial.modelNumber) }
    var hours by remember { mutableStateOf(initial.operatingHours.toInt().toString()) }

    AlertDialog(
        containerColor = IndustrialCard,
        onDismissRequest = onDismiss,
        title = { Text(if (isCreate) "Register Equipment" else "Edit ${initial.code}", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Machine Code") }, enabled = isCreate, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Machine Name") }, singleLine = true)
                OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("Machine Type") }, singleLine = true)
                OutlinedTextField(value = manufacturer, onValueChange = { manufacturer = it }, label = { Text("Manufacturer") }, singleLine = true)
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model Number") }, singleLine = true)
                OutlinedTextField(value = hours, onValueChange = { hours = it }, label = { Text("Operating Hours") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            code = code.trim().ifBlank { "M999" },
                            name = name.trim().ifBlank { "Industrial Asset" },
                            machineType = type.trim().ifBlank { "Electric Motor" },
                            manufacturer = manufacturer.trim().ifBlank { "Generic" },
                            modelNumber = model.trim().ifBlank { "STD-1" },
                            operatingHours = hours.toDoubleOrNull() ?: initial.operatingHours
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
