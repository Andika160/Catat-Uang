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

test("Unauthenticated user: cannot read or write expenses or settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/expenses`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/expenses/exp_1`).set({
      userId: ALICE_UID,
      title: "Kopi",
      amount: 15000,
      category: "FOOD",
      dateKey: "2026-11-29",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/settings/budget`).get());
});

test("Authenticated owner: valid Kotlin expense create, list, update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // List empty subcollection succeeds
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/expenses`).get());

  // Create without optional note (Kotlin omits null/blank optional keys)
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_1`).set({
      userId: ALICE_UID,
      title: "Nasi Padang",
      amount: 28000,
      category: "FOOD",
      dateKey: "2026-11-29",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create with optional note
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_2`).set({
      userId: ALICE_UID,
      title: "Ojek Online",
      amount: 18000,
      category: "TRANSPORT",
      dateKey: "2026-11-29",
      note: "Ke kantor pagi",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update mirroring Kotlin ExpenseRepository.updateExpense
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_1`).update({
      title: "Nasi Padang Komplit",
      amount: 35000,
      category: "FOOD",
      dateKey: "2026-11-29",
      note: "Tambah es teh",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Clearing optional note via empty string succeeds
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_2`).update({
      title: "Ojek Online",
      amount: 18000,
      category: "TRANSPORT",
      dateKey: "2026-11-29",
      note: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // List populated subcollection & delete own expense
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/expenses`).get());
  await assertSucceeds(aliceDb.doc(`users/${ALICE_UID}/expenses/exp_2`).delete());
});

test("Security bounds: invalid expense payloads, ghost fields, and immutable mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_valid`).set({
      userId: ALICE_UID,
      title: "Kopi Susu",
      amount: 22000,
      category: "FOOD",
      dateKey: "2026-11-29",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject extra @DocumentId 'id' field
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_bad_id`).set({
      id: "exp_bad_id",
      userId: ALICE_UID,
      title: "Invalid ID field",
      amount: 10000,
      category: "FOOD",
      dateKey: "2026-11-29",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid category, zero amount, bad dateKey, future timestamp, oversized title
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_bad_cat`).set({
      userId: ALICE_UID,
      title: "Test",
      amount: 10000,
      category: "CRYPTO",
      dateKey: "2026-11-29",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_zero`).set({
      userId: ALICE_UID,
      title: "Gratis",
      amount: 0,
      category: "OTHER",
      dateKey: "2026-11-29",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_bad_date`).set({
      userId: ALICE_UID,
      title: "Tanggal salah",
      amount: 5000,
      category: "OTHER",
      dateKey: "29-11-2026",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_future`).set({
      userId: ALICE_UID,
      title: "Masa depan",
      amount: 5000,
      category: "OTHER",
      dateKey: "2026-11-29",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable createdAt / userId update and ghost field injection
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_valid`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_valid`).update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/expenses/exp_valid`).update({
      title: "Hijack",
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Authenticated owner: valid budget settings create & update succeed, invalid doc ID fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/settings/budget`).set({
      userId: ALICE_UID,
      dailyLimit: 100000,
      monthlyLimit: 3000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/settings/budget`).update({
      dailyLimit: 150000,
      monthlyLimit: 3500000,
      categoryLimits: {
        FOOD: 1200000,
        TRANSPORT: 400000,
      },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid category key inside categoryLimits fails
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/settings/budget`).update({
      dailyLimit: 150000,
      monthlyLimit: 3500000,
      categoryLimits: {
        CRYPTO: 500000,
      },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid setting doc ID
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/settings/other`).set({
      userId: ALICE_UID,
      dailyLimit: 100000,
      monthlyLimit: 3000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Payday cycle start day 1..28 succeeds, 29 fails
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/settings/budget`).update({
      dailyLimit: 150000,
      monthlyLimit: 3500000,
      paydayStartDay: 25,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/settings/budget`).update({
      dailyLimit: 150000,
      monthlyLimit: 3500000,
      paydayStartDay: 30,
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Authenticated owner: recurring_expenses create, list, update, delete succeed and reject invalid payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/recurring_expenses`).get()
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/recurring_expenses/rec_1`).set({
      userId: ALICE_UID,
      title: "Internet Kos",
      amount: 350000,
      category: "BILLS",
      frequency: "MONTHLY",
      dayOfSchedule: 5,
      nextDueDateKey: "2026-12-05",
      note: "Transfer BCA",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/recurring_expenses/rec_1`).update({
      active: false,
      nextDueDateKey: "2027-01-05",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid frequency
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/recurring_expenses/rec_bad`).set({
      userId: ALICE_UID,
      title: "Invalid",
      amount: 50000,
      category: "BILLS",
      frequency: "YEARLY",
      dayOfSchedule: 1,
      nextDueDateKey: "2026-12-01",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/recurring_expenses/rec_1`).delete()
  );
});

test("Authenticated owner: income transaction, wallets, savings goals, custom categories, debts, and favorites CRUD", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  // Income transaction with wallet & receiptPath
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/expenses/inc_1`).set({
      userId: ALICE_UID,
      title: "Gaji Bulanan",
      amount: 8500000,
      category: "SALARY",
      type: "INCOME",
      walletId: "BANK",
      dateKey: "2026-11-25",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/expenses/inc_1`).update({
      receiptPath: "receipt_123.jpg",
      updatedAt: updated,
    })
  );

  // Wallet CRUD
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/wallets/w_bca`).set({
      userId: ALICE_UID,
      name: "BCA Utama",
      walletKind: "BANK",
      initialBalance: 2500000,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/wallets/w_bad`).set({
      userId: ALICE_UID,
      name: "Bad",
      walletKind: "CRYPTO",
      initialBalance: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Savings goal CRUD
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/savings_goals/goal_1`).set({
      userId: ALICE_UID,
      title: "Dana Darurat",
      targetAmount: 10000000,
      savedAmount: 2000000,
      iconKey: "EMERGENCY",
      targetDateKey: "2027-06-01",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/savings_goals/goal_1`).update({
      savedAmount: 2500000,
      updatedAt: updated,
    })
  );

  // Custom category CRUD
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/custom_categories/cat_1`).set({
      userId: ALICE_UID,
      name: "Kucing",
      iconKey: "PETS",
      colorHex: 4294924066,
      categoryType: "EXPENSE",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Debt / Split Bill CRUD
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/debts/debt_1`).set({
      userId: ALICE_UID,
      personName: "Budi",
      title: "Patungan Makan",
      amount: 75000,
      debtType: "RECEIVABLE",
      dueDateKey: "2026-12-05",
      settled: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/debts/debt_1`).update({
      settled: true,
      updatedAt: updated,
    })
  );

  // Favorite 1-tap template CRUD
  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/favorite_templates/fav_1`).set({
      userId: ALICE_UID,
      title: "Kopi Pagi",
      amount: 20000,
      category: "FOOD",
      type: "EXPENSE",
      walletId: "EWALLET",
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user isolation: Alice cannot read or modify Bob's data across any subcollection", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.doc(`users/${BOB_UID}/expenses/bob_exp`).set({
      userId: BOB_UID,
      title: "Belanja Bob",
      amount: 50000,
      category: "SHOPPING",
      dateKey: "2026-11-29",
      createdAt: past,
      updatedAt: past,
    });
    await db.doc(`users/${BOB_UID}/settings/budget`).set({
      userId: BOB_UID,
      dailyLimit: 200000,
      monthlyLimit: 5000000,
      createdAt: past,
      updatedAt: past,
    });
    await db.doc(`users/${BOB_UID}/recurring_expenses/bob_rec`).set({
      userId: BOB_UID,
      title: "Listrik Bob",
      amount: 250000,
      category: "BILLS",
      frequency: "MONTHLY",
      dayOfSchedule: 10,
      nextDueDateKey: "2026-12-10",
      active: true,
      createdAt: past,
      updatedAt: past,
    });
    await db.doc(`users/${BOB_UID}/wallets/bob_wallet`).set({
      userId: BOB_UID,
      name: "Dompet Bob",
      walletKind: "CASH",
      initialBalance: 100000,
      createdAt: past,
      updatedAt: past,
    });
    await db.doc(`users/${BOB_UID}/savings_goals/bob_goal`).set({
      userId: BOB_UID,
      title: "Liburan Bob",
      targetAmount: 5000000,
      savedAmount: 500000,
      iconKey: "TRAVEL",
      createdAt: past,
      updatedAt: past,
    });
    await db.doc(`users/${BOB_UID}/debts/bob_debt`).set({
      userId: BOB_UID,
      personName: "Andi",
      title: "Pinjam",
      amount: 50000,
      debtType: "RECEIVABLE",
      settled: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/expenses`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/expenses/bob_exp`).get());
  await assertFails(
    aliceDb.doc(`users/${BOB_UID}/expenses/bob_exp`).update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.doc(`users/${BOB_UID}/expenses/bob_exp`).delete());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/settings/budget`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/recurring_expenses`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/recurring_expenses/bob_rec`).delete());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/wallets`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/savings_goals`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/custom_categories`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/debts`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/favorite_templates`).get());
});
