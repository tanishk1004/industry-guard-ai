package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class OperatorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "Lead Reliability Engineer",
    val selectedFactory: String = "Plant A — Smart Assembly",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IndustrialMachine(
    @DocumentId val id: String = "",
    val userId: String = "",
    val code: String = "",
    val name: String = "",
    val machineType: String = "",
    val manufacturer: String = "",
    val modelNumber: String = "",
    val factoryName: String = "Plant A — Smart Assembly",
    val operationalState: String = "RUNNING",
    val riskLevel: String = "LOW",
    val healthScore: Double = 95.0,
    val temperatureC: Double = 48.0,
    val vibrationMmS: Double = 1.3,
    val rpm: Double = 1480.0,
    val currentA: Double = 18.0,
    val pressureBar: Double = 0.0,
    val operatingHours: Double = 3200.0,
    val installedDate: String = "2024-03-14",
    val activeScenario: String = "Baseline Normal",
    val simulationFlag: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IndustrialIncident(
    @DocumentId val id: String = "",
    val userId: String = "",
    val incidentCode: String = "",
    val machineId: String = "",
    val machineName: String = "",
    val title: String = "",
    val severity: String = "MODERATE",
    val status: String = "OPEN",
    val riskScore: Double = 50.0,
    val modalities: List<String> = emptyList(),
    val primaryComponentId: String = "",
    val primaryMeshId: String = "",
    val primaryFaultType: String = "",
    val summary: String = "",
    val assignedEngineer: String = "",
    val operatorNotes: String = "",
    val observedOrPredicted: String = "SIMULATED",
    val simulationFlag: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AgentInvestigation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val machineId: String = "",
    val incidentId: String = "",
    val scenarioLabel: String = "",
    val status: String = "COMPLETED",
    val fusionSummary: String = "",
    val contradictions: String = "",
    val missingModalities: List<String> = emptyList(),
    val recommendedAction: String = "",
    val primaryHypothesis: String = "",
    val hypothesesSummary: String = "",
    val validatedComponentId: String = "",
    val validatedMeshId: String = "",
    val confidence: Double = 0.0,
    val uncertaintyNote: String = "",
    val agentResults: List<Map<String, Any>> = emptyList(),
    val simulationFlag: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MaintenanceWorkOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderCode: String = "",
    val machineId: String = "",
    val machineName: String = "",
    val incidentId: String = "",
    val componentId: String = "",
    val title: String = "",
    val priority: String = "MEDIUM",
    val approvalStatus: String = "PENDING_APPROVAL",
    val technician: String = "M. Chen",
    val scheduledWindow: String = "Next Maintenance Window",
    val checklistSummary: String = "",
    val completionNotes: String = "",
    val verificationNotes: String = "",
    val preHealthScore: Double = 70.0,
    val postHealthScore: Double = 70.0,
    val simulationFlag: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ImmersiveSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionType: String = "TRAINING",
    val scenarioId: String = "",
    val scenarioTitle: String = "",
    val machineId: String = "",
    val selectedComponents: List<String> = emptyList(),
    val notes: String = "",
    val score: Double = 0.0,
    val completionStatus: String = "IN_PROGRESS",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AnalyticsReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reportType: String = "INVESTIGATION",
    val title: String = "",
    val machineId: String = "",
    val summary: String = "",
    val csvPayload: String = "",
    val simulationFlag: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// Domain / UI models (not stored raw in Firestore)

enum class AgentRunStatus { IDLE, RUNNING, COMPLETED, SKIPPED, ERROR }

data class AgentNodeState(
    val agentId: String,
    val name: String,
    val roleLabel: String,
    val stage: Int,
    val status: AgentRunStatus = AgentRunStatus.IDLE,
    val inputSummary: String = "Awaiting pipeline trigger",
    val outputSummary: String = "—",
    val findings: String = "",
    val executionTimeMs: Long = 0L,
    val confidence: Double = 0.0,
    val evidenceRefs: List<String> = emptyList(),
    val candidateComponentId: String = "",
    val observedOrPredicted: String = "SIMULATED"
)

data class RootCauseHypothesis(
    val title: String,
    val componentId: String,
    val meshIdentifier: String,
    val confidence: Double,
    val supportingEvidence: String,
    val contradictoryEvidence: String,
    val missingEvidence: String,
    val recommendedVerification: String
)

enum class ComponentHealthOverlay {
    HEALTHY,
    WARNING,
    CRITICAL,
    PREDICTED_RISK,
    UNKNOWN
}

data class MachineComponentSpec(
    val componentId: String,
    val machineCode: String,
    val name: String,
    val componentType: String,
    val meshIdentifier: String,
    val parentComponentId: String?,
    val associatedSensors: List<String>,
    val description: String
)

data class TelemetryPoint(
    val tickLabel: String,
    val temperatureC: Float,
    val vibrationMmS: Float,
    val rpm: Float,
    val healthScore: Float,
    val isPredicted: Boolean = false,
    val simulationFlag: Boolean = true
)

data class FailureProgressionStage(
    val stageIndex: Int,
    val label: String,
    val timestampLabel: String,
    val affectedComponentIds: List<String>,
    val overlayState: ComponentHealthOverlay,
    val observedOrPredicted: String,
    val evidenceSummary: String,
    val uncertaintyNote: String,
    val vibrationMmS: Double,
    val temperatureC: Double
)

data class IndustrialDatasetSpec(
    val id: String,
    val name: String,
    val officialUrl: String,
    val modality: String,
    val sampleCountNote: String,
    val fileFormats: List<String>,
    val licence: String,
    val modelsSupported: List<String>,
    val isSynthetic: Boolean,
    val provenanceWarning: String,
    val preprocessingStatus: String = "Pipeline Ready",
    val trainingStatus: String = "Baseline Configured",
    val evaluationSummary: String = "Run in-app signal benchmark to inspect metrics"
)

data class TrainingScenarioSpec(
    val id: String,
    val title: String,
    val machineCode: String,
    val targetComponentId: String,
    val learningObjective: String,
    val suspectedProblem: String,
    val requiredSteps: List<String>,
    val safetyReminders: List<String>,
    val evidencePrompt: String,
    val decisionOptions: List<String>,
    val correctDecisionIndex: Int
)

data class CopilotMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampLabel: String
)
