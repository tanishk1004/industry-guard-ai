package com.example.data

import com.example.model.FailureProgressionStage
import com.example.model.ComponentHealthOverlay
import com.example.model.IndustrialDatasetSpec
import com.example.model.MachineComponentSpec
import com.example.model.TrainingScenarioSpec

object DatasetRegistry {

    val datasets: List<IndustrialDatasetSpec> = listOf(
        IndustrialDatasetSpec(
            id = "mimii",
            name = "MIMII & MIMII DUE Industrial Sound",
            officialUrl = "https://zenodo.org/records/3384388",
            modality = "Audio (Acoustic Anomaly)",
            sampleCountNote = "Valves, Pumps, Fans, Slide Rails (Normal & Abnormal + Domain Shift DUE)",
            fileFormats = listOf("WAV", "Log-Mel Spectrogram", "MFCC"),
            licence = "CC BY-SA 4.0",
            modelsSupported = listOf("CNN Audio Classifier", "Autoencoder Anomaly Score", "YAMNet Embeddings"),
            isSynthetic = false,
            provenanceWarning = "Real acoustic benchmark. Requires external dataset import for full corpus; in-app benchmark runs on deterministic acoustic waveform extraction."
        ),
        IndustrialDatasetSpec(
            id = "cwru",
            name = "CWRU Bearing Vibration Dataset",
            officialUrl = "https://engineering.case.edu/bearingdatacenter",
            modality = "Vibration Signals",
            sampleCountNote = "12 kHz & 48 kHz Drive-End / Fan-End Bearing Faults (Healthy, Inner/Outer Race, Ball)",
            fileFormats = listOf("MAT", "CSV"),
            licence = "Academic Research Public Access",
            modelsSupported = listOf("Random Forest", "1D CNN", "LSTM Sequence"),
            isSynthetic = false,
            provenanceWarning = "Real vibration benchmark. Do not claim external corpus scores without importing .mat/.csv recordings."
        ),
        IndustrialDatasetSpec(
            id = "paderborn",
            name = "Paderborn Bearing Multimodal Dataset",
            officialUrl = "https://mb.uni-paderborn.de/en/kat/research/bearing-datacenter",
            modality = "Vibration + Motor Current + Torque + Temp",
            sampleCountNote = "26 Damaged + 6 Healthy Bearings (Synchronized Cross-Signal)",
            fileFormats = listOf("MAT", "CSV"),
            licence = "Academic Research Licence",
            modelsSupported = listOf("Cross-Signal Fusion Classifier", "Random Forest"),
            isSynthetic = false,
            provenanceWarning = "Evaluates whether synchronized vibration + stator current improves bearing diagnosis over vibration alone."
        ),
        IndustrialDatasetSpec(
            id = "mvtec",
            name = "MVTec AD & MVTec AD 2 Visual Inspection",
            officialUrl = "https://www.mvtec.com/research-teaching/datasets/mvtec-ad",
            modality = "Visual Surface Defect Detection",
            sampleCountNote = "15 Industrial Categories (5,354 high-res images + AD 2 benchmark)",
            fileFormats = listOf("PNG", "JPG", "TIFF"),
            licence = "CC BY-NC-SA 4.0 (Non-Commercial Research ONLY)",
            modelsSupported = listOf("PatchCore Localization", "EfficientNet", "ResNet"),
            isSynthetic = false,
            provenanceWarning = "NON-COMMERCIAL RESEARCH ONLY (CC BY-NC-SA 4.0). Do not deploy commercially without separate MVTec licence."
        ),
        IndustrialDatasetSpec(
            id = "ai4i2020",
            name = "AI4I 2020 Predictive Maintenance",
            officialUrl = "https://archive.ics.uci.edu/dataset/601/ai4i+2020+predictive+maintenance+dataset",
            modality = "Structured Telemetry (10,000 records, 14 features)",
            sampleCountNote = "10,000 rows: Air/Process Temp, RPM, Torque, Tool Wear, 5 Failure Modes",
            fileFormats = listOf("CSV"),
            licence = "CC BY 4.0 (UCI Repository)",
            modelsSupported = listOf("Random Forest", "XGBoost", "Logistic Regression", "SHAP Explainability"),
            isSynthetic = true,
            provenanceWarning = "SYNTHETIC DATASET: Suitable for structured tabular pipeline prototyping only, NOT proof of real-time multimodal plant performance."
        ),
        IndustrialDatasetSpec(
            id = "nasa_pcoe",
            name = "NASA Prognostics Repository (IMS / FEMTO / C-MAPSS / Milling)",
            officialUrl = "https://www.nasa.gov/intelligent-systems-division/discovery-and-systems-health/pcoe/pcoe-data-set-repository/",
            modality = "Run-to-Failure Degradation Time-Series",
            sampleCountNote = "IMS Bearings, PRONOSTIA/FEMTO Bearings, C-MAPSS Turbofan, Milling",
            fileFormats = listOf("CSV", "TXT", "MAT"),
            licence = "NASA Open Data / Public Domain",
            modelsSupported = listOf("Isolation Forest", "LSTM RUL Sequence", "Gradient Degradation Tracker"),
            isSynthetic = false,
            provenanceWarning = "RUL estimation is enabled ONLY when a validated run-to-failure target matches the specific machine class. Unrelated machine types are never combined."
        )
    )

    val componentRegistry: List<MachineComponentSpec> = listOf(
        // M001 Electric Motor (9 independently selectable components)
        MachineComponentSpec("motor_housing", "M001", "Fin-Cooled Stator Housing", "Enclosure", "mesh_motor_housing", null, listOf("TEMP-01"), "Cast aluminum ribbed frame dissipating stator heat."),
        MachineComponentSpec("motor_stator", "M001", "Three-Phase Stator Windings", "Electromagnetic", "mesh_motor_stator", "motor_housing", listOf("CURR-01", "TEMP-02"), "Copper stator coils carrying 3-phase excitation current."),
        MachineComponentSpec("motor_rotor", "M001", "Squirrel-Cage Rotor Core", "Rotating Assembly", "mesh_motor_rotor", "motor_shaft", listOf("RPM-01"), "Laminated silicon steel rotor generating shaft torque."),
        MachineComponentSpec("motor_shaft", "M001", "Main Drive Shaft", "Mechanical", "mesh_motor_shaft", null, listOf("RPM-01", "VIB-02"), "Precision alloy shaft transmitting torque to coupling."),
        MachineComponentSpec("bearing_de", "M001", "Drive-End Bearing (6308-2Z)", "Rolling Bearing", "mesh_motor_bearing_de", "motor_shaft", listOf("VIB-01", "AUD-01", "TEMP-03"), "Primary radial/axial load bearing at drive end."),
        MachineComponentSpec("bearing_nde", "M001", "Non-Drive-End Bearing (6208-2Z)", "Rolling Bearing", "mesh_motor_bearing_nde", "motor_shaft", listOf("VIB-03"), "Floating support bearing at fan end."),
        MachineComponentSpec("cooling_fan", "M001", "Cooling Fan & Shroud", "Thermal Management", "mesh_motor_fan", "motor_shaft", listOf("TEMP-01", "AUD-02"), "Impeller fan forcing airflow across housing fins."),
        MachineComponentSpec("terminal_box", "M001", "HV Terminal Box", "Electrical", "mesh_motor_terminal", "motor_housing", listOf("CURR-01"), "Top-mounted three-phase power junction box."),
        MachineComponentSpec("base_coupling", "M001", "Mounting Base & Jaw Coupling", "Structural", "mesh_motor_base", null, listOf("VIB-02"), "Rigid foot mount and flexible shaft coupling."),

        // M002 Industrial Centrifugal Pump (7 independently selectable components)
        MachineComponentSpec("pump_casing", "M002", "Volute Pump Casing", "Pressure Vessel", "mesh_pump_casing", null, listOf("PRES-01", "TEMP-04"), "Spiral volute housing converting velocity head to pressure."),
        MachineComponentSpec("pump_impeller", "M002", "Closed Centrifugal Impeller", "Hydraulic", "mesh_pump_impeller", "pump_shaft", listOf("PRES-01", "AUD-03"), "Curved-vane impeller susceptible to cavitation erosion."),
        MachineComponentSpec("pump_shaft", "M002", "Pump Drive Shaft", "Mechanical", "mesh_pump_shaft", null, listOf("RPM-02", "VIB-04"), "Stainless steel shaft linking coupling to impeller."),
        MachineComponentSpec("pump_bearings", "M002", "Duplex Thrust Bearings", "Rolling Bearing", "mesh_pump_bearings", "pump_shaft", listOf("VIB-04", "TEMP-05"), "Angular-contact bearing pair absorbing hydraulic thrust."),
        MachineComponentSpec("pump_seal", "M002", "Mechanical Shaft Seal", "Sealing", "mesh_pump_seal", "pump_casing", listOf("PRES-01", "TEMP-05"), "Silicon-carbide face seal preventing fluid leakage."),
        MachineComponentSpec("pump_ports", "M002", "Suction & Discharge Flanges", "Piping Interface", "mesh_pump_ports", "pump_casing", listOf("PRES-01"), "DN100 suction and DN80 discharge manifolds."),
        MachineComponentSpec("pump_base", "M002", "Skid Base & Spacer Coupling", "Structural", "mesh_pump_base", null, listOf("VIB-04"), "Grouted steel skid and spacer coupling."),

        // M003 Conveyor System (7 independently selectable components)
        MachineComponentSpec("conv_belt", "M003", "Reinforced Conveyor Belt", "Transport", "mesh_conv_belt", null, listOf("SPD-01"), "3-ply nitrile industrial belt carrying assembly pallets."),
        MachineComponentSpec("conv_motor", "M003", "Conveyor Drive Motor", "Drive Unit", "mesh_conv_motor", "conv_gearbox", listOf("CURR-02", "TEMP-06"), "Geared induction motor driving head pulley."),
        MachineComponentSpec("conv_pulley", "M003", "Head Drive Pulley", "Mechanical", "mesh_conv_pulley", "conv_frame", listOf("RPM-03"), "Lagged steel drum pulley transferring traction."),
        MachineComponentSpec("conv_idlers", "M003", "Carrier Idler Rollers", "Rolling Support", "mesh_conv_idlers", "conv_frame", listOf("VIB-05", "AUD-04"), "Low-friction steel rollers supporting loaded belt."),
        MachineComponentSpec("conv_bearings", "M003", "Pillow-Block Bearings", "Rolling Bearing", "mesh_conv_bearings", "conv_pulley", listOf("VIB-05", "TEMP-07"), "Self-aligning spherical roller pillow blocks."),
        MachineComponentSpec("conv_gearbox", "M003", "Helical Bevel Gearbox", "Power Transmission", "mesh_conv_gearbox", "conv_frame", listOf("TEMP-06", "AUD-04"), "Oil-bath reduction gearbox coupling motor to pulley."),
        MachineComponentSpec("conv_frame", "M003", "Structural Channel Frame", "Structural", "mesh_conv_frame", null, listOf("VIB-05"), "Heavy-gauge bolted side channels and floor legs.")
    )

    fun componentsForMachine(machineCode: String): List<MachineComponentSpec> =
        componentRegistry.filter { it.machineCode == machineCode }

    fun validateComponentMesh(machineCode: String, componentId: String): MachineComponentSpec? =
        componentRegistry.firstOrNull { it.machineCode == machineCode && it.componentId == componentId }

    val bearingProgressionStages: List<FailureProgressionStage> = listOf(
        FailureProgressionStage(
            stageIndex = 0,
            label = "Stage 0: Baseline Nominal",
            timestampLabel = "T-48h (Observed Baseline)",
            affectedComponentIds = emptyList(),
            overlayState = ComponentHealthOverlay.HEALTHY,
            observedOrPredicted = "OBSERVED",
            evidenceSummary = "Vibration RMS 1.3 mm/s (ISO Zone A), housing 51°C, smooth 1X shaft spectrum.",
            uncertaintyNote = "Baseline verified across 4,120 operating hours.",
            vibrationMmS = 1.3,
            temperatureC = 51.0
        ),
        FailureProgressionStage(
            stageIndex = 1,
            label = "Stage 1: Early Acoustic & Ultrasonic Indicator",
            timestampLabel = "T-18h (Simulated Early Fault)",
            affectedComponentIds = listOf("bearing_de"),
            overlayState = ComponentHealthOverlay.WARNING,
            observedOrPredicted = "SIMULATED",
            evidenceSummary = "Subtle 3.6 kHz acoustic spike (+8 dB) and kurtosis rise from 2.9 to 4.1 at Drive-End.",
            uncertaintyNote = "Early micro-spalling vs. transient grease starvation (confidence 68%).",
            vibrationMmS = 2.9,
            temperatureC = 56.5
        ),
        FailureProgressionStage(
            stageIndex = 2,
            label = "Stage 2: Developing DE Bearing Degradation",
            timestampLabel = "T-0h (Current Investigation)",
            affectedComponentIds = listOf("bearing_de"),
            overlayState = ComponentHealthOverlay.CRITICAL,
            observedOrPredicted = "SIMULATED",
            evidenceSummary = "BPFI 134 Hz harmonic dominant; RMS 8.1 mm/s; DE bearing cap +22.5°C delta.",
            uncertaintyNote = "High consistency across Vibration + Audio + Telemetry; visual inspection confirms heat tint.",
            vibrationMmS = 8.1,
            temperatureC = 73.5
        ),
        FailureProgressionStage(
            stageIndex = 3,
            label = "Stage 3: Predicted Shaft Alignment Stress",
            timestampLabel = "T+16h (Forecasted Path)",
            affectedComponentIds = listOf("bearing_de", "motor_shaft", "base_coupling"),
            overlayState = ComponentHealthOverlay.PREDICTED_RISK,
            observedOrPredicted = "PREDICTED",
            evidenceSummary = "If unaddressed, bearing clearance growth may induce 2X shaft misalignment & coupling fatigue.",
            uncertaintyNote = "Predicted propagation path assuming continuous 1480 RPM load (+/- 8h window).",
            vibrationMmS = 11.4,
            temperatureC = 84.0
        ),
        FailureProgressionStage(
            stageIndex = 4,
            label = "Stage 4: Elevated Stator Thermal Risk",
            timestampLabel = "T+32h (Forecasted Escalation)",
            affectedComponentIds = listOf("bearing_de", "motor_shaft", "motor_rotor", "motor_stator"),
            overlayState = ComponentHealthOverlay.PREDICTED_RISK,
            observedOrPredicted = "PREDICTED",
            evidenceSummary = "Mechanical drag elevates phase current (+35%), risking stator insulation thermal class limit.",
            uncertaintyNote = "Illustrative prognostic scenario; not a guaranteed physical sequence.",
            vibrationMmS = 14.8,
            temperatureC = 99.0
        ),
        FailureProgressionStage(
            stageIndex = 5,
            label = "Stage 5: Potential Interlock Trip / Shutdown",
            timestampLabel = "T+48h (Simulated Worst Case)",
            affectedComponentIds = listOf("bearing_de", "motor_shaft", "motor_rotor", "motor_stator", "motor_housing"),
            overlayState = ComponentHealthOverlay.CRITICAL,
            observedOrPredicted = "SIMULATED",
            evidenceSummary = "Overcurrent / vibration trip (>15 mm/s) triggers unplanned line stoppage.",
            uncertaintyNote = "Preventable via scheduled bearing replacement and alignment verification.",
            vibrationMmS = 16.5,
            temperatureC = 112.0
        )
    )

    val trainingScenarios: List<TrainingScenarioSpec> = listOf(
        TrainingScenarioSpec(
            id = "trn_bearing_m001",
            title = "Bearing Inspection & Fault Isolation (M001)",
            machineCode = "M001",
            targetComponentId = "bearing_de",
            learningObjective = "Identify the Drive-End bearing mesh, inspect multimodal BPFI evidence, and select a compliant LOTO action.",
            suspectedProblem = "Suspected inner-race degradation on M001 Drive-End Bearing (6308-2Z).",
            requiredSteps = listOf(
                "Locate and select Drive-End Bearing (6308-2Z) in the 3D Explorer",
                "Inspect vibration FFT & acoustic evidence supplied in scenario",
                "Use Exploded View to verify shaft/bearing clearance geometry",
                "Confirm LOTO electrical isolation & zero-energy verification",
                "Select the appropriate engineering decision"
            ),
            safetyReminders = listOf(
                "Educational simulation only — do NOT service live equipment.",
                "Always execute Lockout/Tagout (LOTO) and verify 0V before removing coupling guards.",
                "Allow bearing housing to cool below 45°C before manual inspection."
            ),
            evidencePrompt = "Telemetry: 8.1 mm/s RMS | FFT Peak: 134 Hz (BPFI) | Acoustic High-Freq Ratio: 68% | DE Cap Delta: +22.5°C",
            decisionOptions = listOf(
                "Continue continuous full-load operation for 30 days",
                "Schedule LOTO inspection, replace 6308-2Z DE bearing, and re-verify alignment",
                "Bypass thermal overload relay to prevent trips"
            ),
            correctDecisionIndex = 1
        ),
        TrainingScenarioSpec(
            id = "trn_overheat_m001",
            title = "Motor Overheating Investigation (M001)",
            machineCode = "M001",
            targetComponentId = "cooling_fan",
            learningObjective = "Distinguish cooling airflow obstruction from winding short circuits using housing/stator inspection.",
            suspectedProblem = "Rapid temperature climb on stator housing with stable vibration.",
            requiredSteps = listOf(
                "Select Cooling Fan & Shroud in 3D view",
                "Review thermal delta & phase current symmetry",
                "Confirm LOTO before clearing fan intake shroud"
            ),
            safetyReminders = listOf(
                "Verify fan rotor is mechanically locked before clearing debris.",
                "Use rated PPE and infrared thermometer from safe standoff distance."
            ),
            evidencePrompt = "Stator Temp: 91°C | Vibration: 1.9 mm/s (Normal) | Current Balance: Symmetric",
            decisionOptions = listOf(
                "Perform LOTO, clear fan shroud obstruction, and monitor cool-down curve",
                "Spray cold water directly onto cast frame",
                "Increase supply voltage by 10%"
            ),
            correctDecisionIndex = 0
        ),
        TrainingScenarioSpec(
            id = "trn_cavitation_m002",
            title = "Pump Cavitation & Seal Check (M002)",
            machineCode = "M002",
            targetComponentId = "pump_impeller",
            learningObjective = "Trace discharge pressure drop and broadband acoustic crackling to impeller cavitation.",
            suspectedProblem = "Suction starvation causing impeller cavitation and mechanical seal stress.",
            requiredSteps = listOf(
                "Select Closed Centrifugal Impeller in M002 3D Twin",
                "Inspect pressure drop & acoustic spectrogram",
                "Select corrective hydraulic verification step"
            ),
            safetyReminders = listOf(
                "Isolate suction and discharge valves and depressurize volute casing before opening."
            ),
            evidencePrompt = "Discharge Pressure: 3.8 bar (down 42%) | Broadband Acoustic Noise | Impeller Zone",
            decisionOptions = listOf(
                "Inspect suction strainer & NPSH margin under controlled depressurization",
                "Run pump dry to clear airlock",
                "Tighten mechanical seal bolts while running"
            ),
            correctDecisionIndex = 0
        ),
        TrainingScenarioSpec(
            id = "trn_conveyor_m003",
            title = "Conveyor Pillow-Block & Gearbox Check (M003)",
            machineCode = "M003",
            targetComponentId = "conv_bearings",
            learningObjective = "Identify abnormal roller/pillow-block friction along the conveyor drive head.",
            suspectedProblem = "Elevated pillow-block bearing temperature and belt tracking drift.",
            requiredSteps = listOf(
                "Select Pillow-Block Bearings on M003 3D Twin",
                "Verify torque/current load increase",
                "Choose compliant maintenance intervention"
            ),
            safetyReminders = listOf(
                "Lock out conveyor drive isolator and pull emergency E-stop before touching rollers."
            ),
            evidencePrompt = "Gearbox/Pillow Temp: 74°C | Drive Current: +31% | Belt Drift: +12mm",
            decisionOptions = listOf(
                "LOTO conveyor drive, inspect pillow-block lubrication & belt tension",
                "Manually push belt back while running",
                "Remove safety side guards permanently"
            ),
            correctDecisionIndex = 0
        )
    )
}
