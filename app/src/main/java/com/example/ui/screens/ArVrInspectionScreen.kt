package com.example.ui.screens

import android.Manifest
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Vrpano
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DatasetRegistry
import com.example.model.UiState
import com.example.twin3d.Machine3DCanvas
import com.example.twin3d.TwinViewMode
import com.example.ui.components.ProvenanceBanner
import com.example.ui.components.ScadaCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialBorder
import com.example.ui.theme.IndustrialNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.IndustrialViewModel
import com.example.viewmodel.WorkspaceRoute

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArInspectionScreen(
    viewModel: IndustrialViewModel,
    onNavigate: (WorkspaceRoute) -> Unit
) {
    val context = LocalContext.current
    val selectedMachineCode by viewModel.selectedMachineCode.collectAsStateWithLifecycle()
    val selectedComponentId by viewModel.selectedComponentId.collectAsStateWithLifecycle()
    val sessionsState by viewModel.trainingSessionsState.collectAsStateWithLifecycle()

    val hasCameraHw = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    val hasGyro = remember {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
    }
    var cameraPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var attachedPhotoUri by remember { mutableStateOf<String?>(null) }
    var inspectionNotes by remember {
        mutableStateOf("Verified Drive-End bearing housing thermal discoloration and coupling guard alignment.")
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraPermissionGranted = granted
        permissionMessage = if (granted) {
            "Camera hardware permission granted. Note: Spatial ARCore surface tracking is unavailable without ARCore depth runtime; displaying interactive 3D spatial twin fallback."
        } else {
            "Camera permission denied. Continuing with interactive 3D spatial inspection fallback."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachedPhotoUri = uri.lastPathSegment ?: uri.toString()
        }
    }

    val overlays = viewModel.computeComponentOverlays()
    val components = DatasetRegistry.componentsForMachine(selectedMachineCode)
    val selectedComp = components.firstOrNull { it.componentId == selectedComponentId } ?: components.firstOrNull()
    val arSessions = ((sessionsState as? UiState.Success)?.data.orEmpty()).filter { it.sessionType == "AR_INSPECTION" }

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
                label = "Honest AR Capability Disclosure: Live ARCore world-plane anchoring is not active in standard Android preview. Real camera permission & spatial 3D twin inspection fallback are provided."
            )
        }

        // Device Capability Card
        item {
            ScadaCard(borderColor = StatusAmber.copy(alpha = 0.5f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.ViewInAr, contentDescription = null, tint = ElectricCyan)
                        Text("Device Spatial & Camera Diagnostics", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    Text(
                        text = "Camera Hardware: ${if (hasCameraHw) "Present" else "Not detected"} • Gyroscope: ${if (hasGyro) "Present" else "Unavailable"} • ARCore Anchoring: Fallback Active",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Text(
                        text = permissionMessage
                            ?: if (cameraPermissionGranted) "CAMERA permission granted. Using calibrated 3D overlay inspection workspace."
                            else "Camera permission not yet requested. Request camera access or proceed directly with the 3D spatial twin.",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (cameraPermissionGranted) StatusGreen else StatusAmber
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                            modifier = Modifier.weight(1f).testTag("ar_request_camera_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (cameraPermissionGranted) "Camera Checked" else "Check Camera Access")
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("ar_pick_photo_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Attach Photo")
                        }
                    }
                    if (attachedPhotoUri != null) {
                        Text(
                            text = "Attached Field Photo Evidence: $attachedPhotoUri",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
            }
        }

        // Spatial 3D Inspection Fallback Canvas
        item {
            Machine3DCanvas(
                machineCode = selectedMachineCode,
                selectedComponentId = selectedComp?.componentId,
                isolatedComponentId = null,
                hiddenComponentIds = emptySet(),
                viewMode = TwinViewMode.FAULT_HEATMAP,
                explodeFraction = 0.2f,
                wireframeMode = false,
                cutawayMode = false,
                showSensorPins = true,
                componentOverlays = overlays,
                onComponentSelected = { viewModel.selectComponent(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .testTag("ar_fallback_3d_canvas")
            )
        }

        // Field Tagging & Save Inspection Session
        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Field Inspection Tagging & Notes", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("M001", "M002", "M003").forEach { code ->
                            FilterChip(
                                selected = selectedMachineCode == code,
                                onClick = { viewModel.selectMachine(code) },
                                label = { Text(code) },
                                modifier = Modifier.testTag("ar_machine_$code")
                            )
                        }
                    }
                    Text(
                        text = "Tagged Component: ${selectedComp?.name ?: "None"} (${selectedComp?.componentId ?: "-"})",
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricCyan
                    )
                    OutlinedTextField(
                        value = inspectionNotes,
                        onValueChange = { inspectionNotes = it },
                        label = { Text("Field Inspection Observations") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ar_notes_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.submitTrainingSession(
                                    sessionType = "AR_INSPECTION",
                                    scenarioId = "ar_${selectedMachineCode.lowercase()}",
                                    scenarioTitle = "Field Spatial Check ($selectedMachineCode)",
                                    machineId = selectedMachineCode,
                                    selectedComponents = listOfNotNull(selectedComp?.componentId),
                                    notes = buildString {
                                        append(inspectionNotes.trim())
                                        if (attachedPhotoUri != null) append(" | Photo: $attachedPhotoUri")
                                    },
                                    score = 100.0
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                            modifier = Modifier.weight(1f).testTag("ar_save_session_button")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Inspection")
                        }
                        OutlinedButton(
                            onClick = { onNavigate(WorkspaceRoute.AI_FAILURE_XRAY) },
                            modifier = Modifier.weight(1f).testTag("ar_open_xray_button")
                        ) {
                            Text("Open X-Ray")
                        }
                    }
                }
            }
        }

        if (arSessions.isNotEmpty()) {
            item {
                Text("Saved Field Inspection Logs", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            }
            items(arSessions.size) { idx ->
                val ses = arSessions[idx]
                ScadaCard {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ses.scenarioTitle, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            StatusChip(label = ses.completionStatus)
                        }
                        Text("Machine ${ses.machineId} • Components: ${ses.selectedComponents.joinToString()}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Text(ses.notes, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun VrFactoryScreen(
    viewModel: IndustrialViewModel,
    onNavigate: (WorkspaceRoute) -> Unit
) {
    val context = LocalContext.current
    val machinesState by viewModel.machinesState.collectAsStateWithLifecycle()
    val machines = (machinesState as? UiState.Success)?.data.orEmpty()

    val isVrHeadset = remember {
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_VR_HEADSET
    }

    val stations = listOf(
        Triple("M001", "Bay 1: Drive Motor Alpha", "Inspect 3-phase motor DE bearing, thermal fins, and shaft coupling alignment."),
        Triple("M002", "Bay 2: Coolant Pump Bravo", "Inspect centrifugal volute casing, suction/discharge flanges, and mechanical seal."),
        Triple("M003", "Bay 3: Main Line Conveyor", "Inspect geared drive motor, helical bevel gearbox, and pillow-block rollers.")
    )
    var stationIdx by remember { mutableIntStateOf(0) }
    val (machineCode, bayTitle, bayBrief) = stations[stationIdx]
    val activeMachine = machines.firstOrNull { it.code == machineCode }
    val overlays = viewModel.computeComponentOverlays()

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
                label = if (isVrHeadset) {
                    "VR Headset Runtime Detected • Guided Factory Bay Walkthrough Active."
                } else {
                    "VR Headset Not Detected: Automatically running Desktop/Touch 3D Factory Walkthrough fallback."
                }
            )
        }

        item {
            ScadaCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Vrpano, contentDescription = null, tint = ElectricCyan)
                        Text("Plant A — Interactive 3-Bay Walkthrough", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        stations.forEachIndexed { idx, (code, _, _) ->
                            FilterChip(
                                selected = stationIdx == idx,
                                onClick = {
                                    stationIdx = idx
                                    viewModel.selectMachine(code)
                                },
                                label = { Text("Bay ${idx + 1}: $code") },
                                modifier = Modifier.testTag("vr_station_$code")
                            )
                        }
                    }
                    Text(bayTitle, style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Text(bayBrief, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    if (activeMachine != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusChip(label = activeMachine.operationalState)
                            Text(
                                text = "Health ${activeMachine.healthScore.toInt()}% • Temp ${"%.1f".format(activeMachine.temperatureC)}°C • Vib ${"%.2f".format(activeMachine.vibrationMmS)} mm/s",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        item {
            Machine3DCanvas(
                machineCode = machineCode,
                selectedComponentId = null,
                isolatedComponentId = null,
                hiddenComponentIds = emptySet(),
                viewMode = TwinViewMode.FAULT_HEATMAP,
                explodeFraction = 0.15f,
                wireframeMode = false,
                cutawayMode = false,
                showSensorPins = true,
                componentOverlays = overlays,
                onComponentSelected = { viewModel.selectComponent(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .testTag("vr_walkthrough_canvas")
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        viewModel.submitTrainingSession(
                            sessionType = "VR_WALKTHROUGH",
                            scenarioId = "vr_${machineCode.lowercase()}",
                            scenarioTitle = "3D Plant Walkthrough — $bayTitle",
                            machineId = machineCode,
                            selectedComponents = DatasetRegistry.componentsForMachine(machineCode).map { it.componentId }.take(3),
                            notes = "Completed station safety & sensor walkthrough in 3D touch mode (headset_present=$isVrHeadset).",
                            score = 100.0
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = IndustrialNavy),
                    modifier = Modifier.weight(1f).testTag("vr_complete_walkthrough_button")
                ) {
                    Text("Log Walkthrough")
                }
                OutlinedButton(
                    onClick = { onNavigate(WorkspaceRoute.MAINTENANCE_TRAINING) },
                    modifier = Modifier.weight(1f).testTag("vr_open_training_button")
                ) {
                    Text("Open Training")
                }
            }
        }
    }
}
