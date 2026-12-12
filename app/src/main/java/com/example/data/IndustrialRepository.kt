package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AgentInvestigation
import com.example.model.AnalyticsReport
import com.example.model.ImmersiveSession
import com.example.model.IndustrialIncident
import com.example.model.IndustrialMachine
import com.example.model.MaintenanceWorkOrder
import com.example.model.OperatorProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class IndustrialRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeProfile(userId: String): Flow<OperatorProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snap -> snap.toObject(OperatorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.GET, path, userId) }
        )
    }

    fun observeMachines(userId: String): Flow<List<IndustrialMachine>> = flow {
        val path = "users/$userId/machines"
        emitAll(
            userDoc(userId).collection("machines").snapshots()
                .map { snap ->
                    snap.toObjects(IndustrialMachine::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.code }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeIncidents(userId: String): Flow<List<IndustrialIncident>> = flow {
        val path = "users/$userId/incidents"
        emitAll(
            userDoc(userId).collection("incidents").snapshots()
                .map { snap ->
                    snap.toObjects(IndustrialIncident::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeInvestigations(userId: String): Flow<List<AgentInvestigation>> = flow {
        val path = "users/$userId/investigations"
        emitAll(
            userDoc(userId).collection("investigations").snapshots()
                .map { snap ->
                    snap.toObjects(AgentInvestigation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeWorkOrders(userId: String): Flow<List<MaintenanceWorkOrder>> = flow {
        val path = "users/$userId/work_orders"
        emitAll(
            userDoc(userId).collection("work_orders").snapshots()
                .map { snap ->
                    snap.toObjects(MaintenanceWorkOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeTrainingSessions(userId: String): Flow<List<ImmersiveSession>> = flow {
        val path = "users/$userId/training_sessions"
        emitAll(
            userDoc(userId).collection("training_sessions").snapshots()
                .map { snap ->
                    snap.toObjects(ImmersiveSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeReports(userId: String): Flow<List<AnalyticsReport>> = flow {
        val path = "users/$userId/reports"
        emitAll(
            userDoc(userId).collection("reports").snapshots()
                .map { snap ->
                    snap.toObjects(AnalyticsReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, op, path)
        }
        throw error
    }

    suspend fun ensureOperatorAndInitialFactory(
        displayName: String,
        email: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val profileRef = userDoc(uid)
        val profileSnap = profileRef.get().await()
        if (!profileSnap.exists()) {
            val safeName = displayName.ifBlank { "Plant Reliability Engineer" }.take(100)
            profileRef.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email.take(150),
                    "role" to "Lead Reliability Engineer",
                    "selectedFactory" to "Plant A — Smart Assembly",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val machinesSnap = userDoc(uid).collection("machines").get().await()
        if (machinesSnap.isEmpty) {
            seedDefaultFactory(uid)
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}")
        Result.failure(e)
    }

    private suspend fun seedDefaultFactory(uid: String) {
        val defaultMachines = listOf(
            mapOf(
                "userId" to uid,
                "code" to "M001",
                "name" to "Drive Motor Alpha",
                "machineType" to "Electric Motor",
                "manufacturer" to "Siemens",
                "modelNumber" to "1LE1001-1DB2",
                "factoryName" to "Plant A — Smart Assembly",
                "operationalState" to "RUNNING",
                "riskLevel" to "LOW",
                "healthScore" to 95.0,
                "temperatureC" to 51.0,
                "vibrationMmS" to 1.3,
                "rpm" to 1480.0,
                "currentA" to 18.2,
                "pressureBar" to 0.0,
                "operatingHours" to 4120.0,
                "installedDate" to "2024-03-14",
                "activeScenario" to "Baseline Normal",
                "simulationFlag" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "userId" to uid,
                "code" to "M002",
                "name" to "Coolant Pump Bravo",
                "machineType" to "Industrial Pump",
                "manufacturer" to "Grundfos",
                "modelNumber" to "CRN-45-3",
                "factoryName" to "Plant A — Smart Assembly",
                "operationalState" to "RUNNING",
                "riskLevel" to "LOW",
                "healthScore" to 91.5,
                "temperatureC" to 47.2,
                "vibrationMmS" to 1.6,
                "rpm" to 2900.0,
                "currentA" to 22.5,
                "pressureBar" to 6.5,
                "operatingHours" to 5380.0,
                "installedDate" to "2023-11-08",
                "activeScenario" to "Baseline Normal",
                "simulationFlag" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            mapOf(
                "userId" to uid,
                "code" to "M003",
                "name" to "Main Line Conveyor",
                "machineType" to "Conveyor System",
                "manufacturer" to "Bosch Rexroth",
                "modelNumber" to "TS5-H400",
                "factoryName" to "Plant A — Smart Assembly",
                "operationalState" to "RUNNING",
                "riskLevel" to "LOW",
                "healthScore" to 96.0,
                "temperatureC" to 42.1,
                "vibrationMmS" to 1.1,
                "rpm" to 320.0,
                "currentA" to 9.4,
                "pressureBar" to 0.0,
                "operatingHours" to 6840.0,
                "installedDate" to "2023-06-21",
                "activeScenario" to "Baseline Normal",
                "simulationFlag" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        for (m in defaultMachines) {
            val code = m["code"] as String
            userDoc(uid).collection("machines").document(code).set(m).await()
        }
    }

    suspend fun updateProfilePreferences(role: String, factoryName: String): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            userDoc(uid).update(
                mapOf(
                    "role" to role,
                    "selectedFactory" to factoryName.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMachine(machine: IndustrialMachine, isCreate: Boolean): Result<Unit> {
        val docId = machine.id.ifBlank { machine.code.replace(Regex("[^a-zA-Z0-9_\\-]"), "_") }
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/machines/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("machines").document(docId)
            if (isCreate) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "code" to machine.code.take(20),
                        "name" to machine.name.take(100),
                        "machineType" to machine.machineType.take(60),
                        "manufacturer" to machine.manufacturer.take(80),
                        "modelNumber" to machine.modelNumber.take(60),
                        "factoryName" to machine.factoryName.take(80),
                        "operationalState" to machine.operationalState,
                        "riskLevel" to machine.riskLevel,
                        "healthScore" to machine.healthScore.coerceIn(0.0, 100.0),
                        "temperatureC" to machine.temperatureC.coerceIn(-50.0, 500.0),
                        "vibrationMmS" to machine.vibrationMmS.coerceIn(0.0, 200.0),
                        "rpm" to machine.rpm.coerceIn(0.0, 30000.0),
                        "currentA" to machine.currentA.coerceIn(0.0, 2000.0),
                        "pressureBar" to machine.pressureBar.coerceIn(0.0, 500.0),
                        "operatingHours" to machine.operatingHours.coerceIn(0.0, 1000000.0),
                        "installedDate" to machine.installedDate.take(30),
                        "activeScenario" to machine.activeScenario.take(80),
                        "simulationFlag" to machine.simulationFlag,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "code" to machine.code.take(20),
                        "name" to machine.name.take(100),
                        "machineType" to machine.machineType.take(60),
                        "manufacturer" to machine.manufacturer.take(80),
                        "modelNumber" to machine.modelNumber.take(60),
                        "factoryName" to machine.factoryName.take(80),
                        "operationalState" to machine.operationalState,
                        "riskLevel" to machine.riskLevel,
                        "healthScore" to machine.healthScore.coerceIn(0.0, 100.0),
                        "temperatureC" to machine.temperatureC.coerceIn(-50.0, 500.0),
                        "vibrationMmS" to machine.vibrationMmS.coerceIn(0.0, 200.0),
                        "rpm" to machine.rpm.coerceIn(0.0, 30000.0),
                        "currentA" to machine.currentA.coerceIn(0.0, 2000.0),
                        "pressureBar" to machine.pressureBar.coerceIn(0.0, 500.0),
                        "operatingHours" to machine.operatingHours.coerceIn(0.0, 1000000.0),
                        "installedDate" to machine.installedDate.take(30),
                        "activeScenario" to machine.activeScenario.take(80),
                        "simulationFlag" to machine.simulationFlag,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMachine(machineId: String): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/machines/$machineId"
        return try {
            val uid = requireUserId()
            userDoc(uid).collection("machines").document(machineId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createIncident(incident: IndustrialIncident): Result<String> {
        val docId = incident.id.ifBlank { "INC_${System.currentTimeMillis()}" }
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/incidents/$docId"
        return try {
            val uid = requireUserId()
            userDoc(uid).collection("incidents").document(docId).set(
                mapOf(
                    "userId" to uid,
                    "incidentCode" to incident.incidentCode.take(30),
                    "machineId" to incident.machineId.take(64),
                    "machineName" to incident.machineName.take(100),
                    "title" to incident.title.take(160),
                    "severity" to incident.severity,
                    "status" to incident.status,
                    "riskScore" to incident.riskScore.coerceIn(0.0, 100.0),
                    "modalities" to incident.modalities.take(6),
                    "primaryComponentId" to incident.primaryComponentId.take(64),
                    "primaryMeshId" to incident.primaryMeshId.take(64),
                    "primaryFaultType" to incident.primaryFaultType.take(100),
                    "summary" to incident.summary.take(2000),
                    "assignedEngineer" to incident.assignedEngineer.take(100),
                    "operatorNotes" to incident.operatorNotes.take(2000),
                    "observedOrPredicted" to incident.observedOrPredicted,
                    "simulationFlag" to incident.simulationFlag,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateIncident(
        incidentId: String,
        status: String,
        severity: String,
        assignedEngineer: String,
        operatorNotes: String
    ): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/incidents/$incidentId"
        return try {
            val uid = requireUserId()
            userDoc(uid).collection("incidents").document(incidentId).update(
                mapOf(
                    "status" to status,
                    "severity" to severity,
                    "assignedEngineer" to assignedEngineer.take(100),
                    "operatorNotes" to operatorNotes.take(2000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveInvestigation(investigation: AgentInvestigation): Result<String> {
        val docId = investigation.id.ifBlank { "INV_${System.currentTimeMillis()}" }
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/investigations/$docId"
        return try {
            val uid = requireUserId()
            userDoc(uid).collection("investigations").document(docId).set(
                mapOf(
                    "userId" to uid,
                    "machineId" to investigation.machineId.take(64),
                    "incidentId" to investigation.incidentId.take(64),
                    "scenarioLabel" to investigation.scenarioLabel.take(120),
                    "status" to investigation.status,
                    "fusionSummary" to investigation.fusionSummary.take(3000),
                    "contradictions" to investigation.contradictions.take(1500),
                    "missingModalities" to investigation.missingModalities.take(6),
                    "recommendedAction" to investigation.recommendedAction.take(1500),
                    "primaryHypothesis" to investigation.primaryHypothesis.take(300),
                    "hypothesesSummary" to investigation.hypothesesSummary.take(3000),
                    "validatedComponentId" to investigation.validatedComponentId.take(64),
                    "validatedMeshId" to investigation.validatedMeshId.take(64),
                    "confidence" to investigation.confidence.coerceIn(0.0, 1.0),
                    "uncertaintyNote" to investigation.uncertaintyNote.take(1000),
                    "agentResults" to investigation.agentResults.take(10),
                    "simulationFlag" to investigation.simulationFlag,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createWorkOrder(order: MaintenanceWorkOrder): Result<String> {
        val docId = order.id.ifBlank { "WO_${System.currentTimeMillis()}" }
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/work_orders/$docId"
        return try {
            val uid = requireUserId()
            userDoc(uid).collection("work_orders").document(docId).set(
                mapOf(
                    "userId" to uid,
                    "orderCode" to order.orderCode.take(30),
                    "machineId" to order.machineId.take(64),
                    "machineName" to order.machineName.take(100),
                    "incidentId" to order.incidentId.take(64),
                    "componentId" to order.componentId.take(64),
                    "title" to order.title.take(160),
                    "priority" to order.priority,
                    "approvalStatus" to order.approvalStatus,
                    "technician" to order.technician.take(100),
                    "scheduledWindow" to order.scheduledWindow.take(80),
                    "checklistSummary" to order.checklistSummary.take(1500),
                    "completionNotes" to order.completionNotes.take(2000),
                    "verificationNotes" to order.verificationNotes.take(2000),
                    "preHealthScore" to order.preHealthScore.coerceIn(0.0, 100.0),
                    "postHealthScore" to order.postHealthScore.coerceIn(0.0, 100.0),
                    "simulationFlag" to order.simulationFlag,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkOrder(
        orderId: String,
        approvalStatus: String,
        technician: String,
        completionNotes: String,
        verificationNotes: String,
        postHealthScore: Double
    ): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/work_orders/$orderId"
        return try {
            val uid = requireUserId()
            userDoc(uid).collection("work_orders").document(orderId).update(
                mapOf(
                    "approvalStatus" to approvalStatus,
                    "technician" to technician.take(100),
                    "completionNotes" to completionNotes.take(2000),
                    "verificationNotes" to verificationNotes.take(2000),
                    "postHealthScore" to postHealthScore.coerceIn(0.0, 100.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveTrainingSession(session: ImmersiveSession): Result<String> {
        val docId = session.id.ifBlank { "SES_${System.currentTimeMillis()}" }
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/training_sessions/$docId"
        return try {
            val uid = requireUserId()
            userDoc(uid).collection("training_sessions").document(docId).set(
                mapOf(
                    "userId" to uid,
                    "sessionType" to session.sessionType,
                    "scenarioId" to session.scenarioId.take(64),
                    "scenarioTitle" to session.scenarioTitle.take(140),
                    "machineId" to session.machineId.take(64),
                    "selectedComponents" to session.selectedComponents.take(20),
                    "notes" to session.notes.take(2000),
                    "score" to session.score.coerceIn(0.0, 100.0),
                    "completionStatus" to session.completionStatus,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveReport(report: AnalyticsReport): Result<String> {
        val docId = report.id.ifBlank { "RPT_${System.currentTimeMillis()}" }
        val path = "users/${auth.currentUser?.uid ?: "unauth"}/reports/$docId"
        return try {
            val uid = requireUserId()
            userDoc(uid).collection("reports").document(docId).set(
                mapOf(
                    "userId" to uid,
                    "reportType" to report.reportType,
                    "title" to report.title.take(160),
                    "machineId" to report.machineId.take(64),
                    "summary" to report.summary.take(4000),
                    "csvPayload" to report.csvPayload.take(12000),
                    "simulationFlag" to report.simulationFlag,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun resetDemoWorkspace(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        return try {
            val collections = listOf("incidents", "investigations", "work_orders", "reports")
            for (col in collections) {
                val snap = userDoc(uid).collection(col).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            seedDefaultFactory(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }
}
