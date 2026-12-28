const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_1";
const BOB_UID = "bob_owner_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

const past = () => new Date(Date.now() - 5000);
const future = () => new Date(Date.now() + 60000);

test("Unauthenticated user cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).collection("batches").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("students").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("payments").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("attendance").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("inquiries").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("batches").doc("b1").set({
      ownerId: ALICE_UID,
      name: "Hack",
      monthlyFee: 1000,
      feePlanType: "MONTHLY",
      active: true,
      createdAt: past(),
      updatedAt: past(),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's institute data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = past();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("batches").doc("b1").set({
      ownerId: ALICE_UID,
      name: "Class 12 Physics",
      subject: "Physics",
      scheduleDays: "Mon-Sat",
      timing: "7:00 AM - 8:30 AM",
      monthlyFee: 1500,
      feePlanType: "MONTHLY",
      active: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("batches").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("batches").doc("b1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("batches").doc("b1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("batches").doc("b1").delete());
});

test("Owner settings CRUD and validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = past();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("institute").set({
      ownerId: ALICE_UID,
      instituteName: "Apex Academy",
      ownerName: "Rajesh Sharma",
      phone: "9876543210",
      address: "Station Road",
      currencySymbol: "₹",
      defaultDueDay: 10,
      receiptPrefix: "CD",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("institute").update({
      instituteName: "Apex Coaching Academy",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid due day
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("institute").update({
      defaultDueDay: 31,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("institute").update({
      instituteName: "Future Test",
      updatedAt: future(),
    })
  );
});

test("Student admission create, partial update, @DocumentId guard, and discount bound", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = past();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("s1").set({
      ownerId: ALICE_UID,
      rollNumber: "101",
      name: "Aarav Verma",
      phone: "9876543210",
      parentName: "Suresh Verma",
      parentPhone: "9876543211",
      batchId: "b1",
      batchName: "Class 12 Physics",
      monthlyFee: 1500,
      discount: 200,
      feePlanType: "MONTHLY",
      dueDay: 5,
      admissionDate: "2026-12-01",
      status: "ACTIVE",
      notes: "Merit discount",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update allowed, createdAt preserved
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("s1").update({
      discount: 300,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("s1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject discount > monthlyFee
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("s1").update({
      discount: 2000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject extra @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("students").doc("s2").set({
      id: "s2",
      ownerId: ALICE_UID,
      name: "Ghost ID",
      batchId: "b1",
      batchName: "Class 12",
      monthlyFee: 1000,
      discount: 0,
      feePlanType: "MONTHLY",
      dueDay: 5,
      admissionDate: "2026-12-01",
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Payments, Attendance, Expenses, and Inquiries CRUD", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = past();

  // Payment
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("p1").set({
      ownerId: ALICE_UID,
      studentId: "s1",
      studentName: "Aarav Verma",
      batchId: "b1",
      batchName: "Class 12 Physics",
      billingMonth: "2026-12",
      amountDue: 1500,
      discount: 200,
      amountPaid: 1300,
      paymentMode: "UPI",
      status: "PAID",
      receiptNumber: "CD-202612-001",
      paidDate: "2026-12-05",
      dueDate: "2026-12-10",
      note: "Paid via GPay",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject bad billingMonth format
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("p2").set({
      ownerId: ALICE_UID,
      studentId: "s1",
      studentName: "Aarav",
      batchId: "b1",
      batchName: "Physics",
      billingMonth: "Dec-26",
      amountDue: 1000,
      discount: 0,
      amountPaid: 1000,
      paymentMode: "CASH",
      status: "PAID",
      receiptNumber: "CD-002",
      paidDate: "2026-12-05",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Attendance
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("attendance").doc("b1_2026-12-28").set({
      ownerId: ALICE_UID,
      batchId: "b1",
      batchName: "Class 12 Physics",
      date: "2026-12-28",
      presentIds: ["s1"],
      absentIds: [],
      lateIds: [],
      presentCount: 1,
      absentCount: 0,
      lateCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Expense
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("e1").set({
      ownerId: ALICE_UID,
      title: "Classroom Rent",
      category: "RENT",
      amount: 8000,
      date: "2026-12-01",
      paymentMode: "BANK",
      note: "December rent",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject zero or negative expense
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("e2").set({
      ownerId: ALICE_UID,
      title: "Invalid",
      category: "OTHER",
      amount: 0,
      date: "2026-12-01",
      paymentMode: "CASH",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Inquiry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("inquiries").doc("q1").set({
      ownerId: ALICE_UID,
      studentName: "Priya Singh",
      phone: "9988776655",
      interestedBatch: "NEET Biology",
      source: "WALK_IN",
      status: "NEW",
      followUpDate: "2026-12-30",
      notes: "Requested demo class",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("inquiries").doc("q1").update({
      status: "CONVERTED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List queries succeed for owner even when empty
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("payments").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("attendance").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("inquiries").get());
});
