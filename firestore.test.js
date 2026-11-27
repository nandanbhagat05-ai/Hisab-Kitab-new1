const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/calc_history`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/khata_parties`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/ledger_transactions`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/payment_schedules`).get());

  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/calc_history`).doc("c1").set({
      userId: ALICE_UID,
      expression: "2+2",
      result: "4",
      angleMode: "DEG",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Cross-user isolation blocks Bob from reading or writing Alice's data", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection(`users/${ALICE_UID}/khata_parties`).doc("party_1").set({
      userId: ALICE_UID,
      name: "Sharma Traders",
      category: "SUPPLIER",
      netBalanceCents: -50000,
      totalGivenCents: 0,
      totalGotCents: 50000,
      createdAt: past,
      updatedAt: past,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/khata_parties`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/khata_parties`).doc("party_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/khata_parties`).doc("party_1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/khata_parties`).doc("party_1").delete());
});

test("CalcHistoryEntry: valid Kotlin create & list succeed; ghost fields & bad angleMode fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/calc_history`).doc("calc_1").set({
      userId: ALICE_UID,
      expression: "sin(30)+sqrt(16)",
      result: "4.5",
      angleMode: "DEG",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/calc_history`).orderBy("createdAt", "desc").get()
  );

  // Reject ghost `id` field
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/calc_history`).doc("calc_2").set({
      id: "calc_2",
      userId: ALICE_UID,
      expression: "2+2",
      result: "4",
      angleMode: "DEG",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject invalid angleMode
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/calc_history`).doc("calc_3").set({
      userId: ALICE_UID,
      expression: "2+2",
      result: "4",
      angleMode: "GRAD",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("KhataParty & LedgerTransaction: valid create, partial update, and immutable field protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create KhataParty without optional phone/notes
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/khata_parties`).doc("p_1").set({
      userId: ALICE_UID,
      name: "Ramesh Kirana",
      category: "CUSTOMER",
      netBalanceCents: 150000,
      totalGivenCents: 150000,
      totalGotCents: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update on KhataParty preserving createdAt & userId
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/khata_parties`).doc("p_1").update({
      netBalanceCents: 100000,
      totalGotCents: 50000,
      phone: "+919876543210",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/khata_parties`).doc("p_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Create standalone HisabKitab transaction (no partyId/partyName/note)
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/ledger_transactions`).doc("tx_1").set({
      userId: ALICE_UID,
      txType: "GAVE",
      amountCents: 25000,
      category: "Supplies",
      txDateEpochMs: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject zero or negative amountCents
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/ledger_transactions`).doc("tx_bad").set({
      userId: ALICE_UID,
      txType: "GOT",
      amountCents: 0,
      category: "Cash",
      txDateEpochMs: Date.now() - 5000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp spoofing
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/ledger_transactions`).doc("tx_future").set({
      userId: ALICE_UID,
      txType: "GOT",
      amountCents: 1000,
      category: "Cash",
      txDateEpochMs: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("PaymentSchedule: valid create, mark-paid update, and regex date validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/payment_schedules`).doc("sched_1").set({
      userId: ALICE_UID,
      title: "Shop Rent",
      partyName: "Landlord",
      amountCents: 1200000,
      direction: "PAYABLE",
      frequency: "MONTHLY",
      customIntervalDays: 30,
      startDateIso: "2026-11-01",
      nextDueDateIso: "2026-12-01",
      totalInstallments: 12,
      paidInstallments: 1,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/payment_schedules`).doc("sched_1").update({
      nextDueDateIso: "2027-01-01",
      paidInstallments: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid ISO date string
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/payment_schedules`).doc("sched_bad").set({
      userId: ALICE_UID,
      title: "Bad Date",
      amountCents: 1000,
      direction: "PAYABLE",
      frequency: "MONTHLY",
      customIntervalDays: 30,
      startDateIso: "11/01/2026",
      nextDueDateIso: "2026-12-01",
      totalInstallments: 0,
      paidInstallments: 0,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});
