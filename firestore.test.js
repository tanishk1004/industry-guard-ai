const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_engineer_01";
const BOB_UID = "bob_operator_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any Industrial-Guard X collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("machines").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("incidents").doc("inc_1").set({
      userId: ALICE_UID,
    })
  );
});

test("Authenticated owner can create and partially update profile, machines, incidents, work orders, and reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Vance",
      email: "alice@factory.io",
      role: "Lead Reliability Engineer",
      selectedFactory: "Plant A — Smart Assembly",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("machines").doc("M001").set({
      userId: ALICE_UID,
      code: "M001",
      name: "Drive Motor Alpha",
      machineType: "Electric Motor",
      manufacturer: "Siemens",
      modelNumber: "1LE1001-1DB2",
      factoryName: "Plant A — Smart Assembly",
      operationalState: "RUNNING",
      riskLevel: "LOW",
      healthScore: 94.0,
      temperatureC: 52.4,
      vibrationMmS: 1.4,
      rpm: 1480.0,
      currentA: 18.2,
      pressureBar: 0.0,
      operatingHours: 4120.0,
      installedDate: "2024-03-14",
      activeScenario: "Baseline Normal",
      simulationFlag: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("machines").doc("M001").update({
      operationalState: "WARNING",
      riskLevel: "HIGH",
      healthScore: 61.5,
      vibrationMmS: 7.9,
      activeScenario: "Drive-End Bearing Fault",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("incidents").doc("INC-001").set({
      userId: ALICE_UID,
      incidentCode: "INC-001",
      machineId: "M001",
      machineName: "Drive Motor Alpha",
      title: "Elevated Drive-End Bearing Vibration",
      severity: "HIGH",
      status: "OPEN",
      riskScore: 76.0,
      modalities: ["VIBRATION", "AUDIO", "SENSOR"],
      primaryComponentId: "bearing_de",
      primaryMeshId: "mesh_motor_bearing_de",
      primaryFaultType: "Inner Race Bearing Degradation",
      summary: "Vibration RMS rose to 7.9 mm/s with BPFI harmonic peaks.",
      assignedEngineer: "Alice Vance",
      operatorNotes: "",
      observedOrPredicted: "SIMULATED",
      simulationFlag: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("work_orders").doc("WO-001").set({
      userId: ALICE_UID,
      orderCode: "WO-001",
      machineId: "M001",
      machineName: "Drive Motor Alpha",
      incidentId: "INC-001",
      componentId: "bearing_de",
      title: "Inspect and replace DE bearing 6308-2Z",
      priority: "HIGH",
      approvalStatus: "PENDING_APPROVAL",
      technician: "M. Chen",
      scheduledWindow: "Today 16:00 UTC",
      checklistSummary: "LOTO isolation, bearing pull, grease check",
      completionNotes: "",
      verificationNotes: "",
      preHealthScore: 61.5,
      postHealthScore: 61.5,
      simulationFlag: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Approve and verify work order
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("work_orders").doc("WO-001").update({
      approvalStatus: "VERIFIED",
      completionNotes: "Replaced DE bearing and re-aligned coupling.",
      verificationNotes: "Post-maintenance RMS dropped to 1.3 mm/s.",
      postHealthScore: 95.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock: once VERIFIED, cannot be modified
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("work_orders").doc("WO-001").update({
      approvalStatus: "OPEN",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("investigations").doc("INV-001").set({
      userId: ALICE_UID,
      machineId: "M001",
      incidentId: "INC-001",
      scenarioLabel: "Drive-End Bearing Fault",
      status: "COMPLETED",
      fusionSummary: "Vibration BPFI + Audio high-freq whine corroborate DE bearing wear.",
      contradictions: "None",
      missingModalities: [],
      recommendedAction: "Schedule LOTO bearing replacement.",
      primaryHypothesis: "Inner Race Bearing Degradation",
      hypothesesSummary: "Inner Race Bearing Degradation [89%]",
      validatedComponentId: "bearing_de",
      validatedMeshId: "mesh_motor_bearing_de",
      confidence: 0.89,
      uncertaintyNote: "Simulated CWRU-aligned waveform.",
      agentResults: [{ agentId: "AGT-01", name: "Vision", status: "COMPLETED", output: "Heat tint", confidence: 0.85, ms: 420 }],
      simulationFlag: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("training_sessions").doc("SES-001").set({
      userId: ALICE_UID,
      sessionType: "TRAINING",
      scenarioId: "trn_bearing_m001",
      scenarioTitle: "Bearing Inspection (M001)",
      machineId: "M001",
      selectedComponents: ["bearing_de"],
      notes: "Completed LOTO verification",
      score: 100.0,
      completionStatus: "COMPLETED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reports").doc("RPT-001").set({
      userId: ALICE_UID,
      reportType: "INVESTIGATION",
      title: "M001 Diagnostic Report",
      machineId: "M001",
      summary: "Verified resolution after DE bearing replacement.",
      csvPayload: "code,health\nM001,95.0",
      simulationFlag: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reports are immutable once archived
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("reports").doc("RPT-001").update({
      title: "Tampered",
    })
  );

  // List subcollections matches Kotlin queries
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("machines").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("incidents").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("investigations").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("work_orders").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("training_sessions").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("reports").get());
});

test("Cross-user isolation and Red Team payload rejections work strictly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("machines").doc("M001").set({
      userId: ALICE_UID,
      code: "M001",
      name: "Drive Motor Alpha",
      machineType: "Electric Motor",
      manufacturer: "Siemens",
      modelNumber: "1LE1001",
      factoryName: "Plant A",
      operationalState: "RUNNING",
      riskLevel: "LOW",
      healthScore: 94.0,
      temperatureC: 50.0,
      vibrationMmS: 1.2,
      rpm: 1480.0,
      currentA: 18.0,
      pressureBar: 0.0,
      operatingHours: 100.0,
      installedDate: "2024-01-01",
      activeScenario: "Baseline",
      simulationFlag: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read/list/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("machines").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("machines").doc("M001").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("machines").doc("M001").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field & @DocumentId 'id' rejection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("machines").doc("M002").set({
      id: "M002",
      userId: ALICE_UID,
      code: "M002",
      name: "Pump",
      machineType: "Industrial Pump",
      manufacturer: "Grundfos",
      modelNumber: "CR45",
      factoryName: "Plant A",
      operationalState: "RUNNING",
      riskLevel: "LOW",
      healthScore: 92.0,
      temperatureC: 48.0,
      vibrationMmS: 1.5,
      rpm: 2900.0,
      currentA: 22.0,
      pressureBar: 6.4,
      operatingHours: 200.0,
      installedDate: "2024-02-01",
      activeScenario: "Baseline",
      simulationFlag: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("machines").doc("M001").update({
      healthScore: 80.0,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
