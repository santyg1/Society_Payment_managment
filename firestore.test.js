const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";

const ADMIN_UID = "admin_santosh_uid";
const ADMIN_EMAIL = "santosh.shrivastava@gmail.com";

const ALICE_UID = "member_alice_uid";
const ALICE_EMAIL = "alice.smith@example.com";
const ALICE_KEY = "alice_smith_example_com";

const BOB_UID = "member_bob_uid";
const BOB_EMAIL = "bob.jones@example.com";
const BOB_KEY = "bob_jones_example_com";

const OUTSIDER_UID = "outsider_uid";
const OUTSIDER_EMAIL = "outsider@example.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

function memberContext(uid, email, verified = true) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: verified,
  });
}

async function seedConfigAndMembers() {
  const created = pastDate(20000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("app_config").doc("main").set({
      organizationName: "Emerald Heights Society",
      accountHolderName: "Santosh Shrivastava",
      bankName: "First National Bank",
      accountNumber: "1029384756",
      routingCode: "FNB000123",
      upiId: "duesledger@okbank",
      paymentInstructions: "Include your flat number in the transfer memo.",
      currencyCode: "USD",
      defaultMonthlyAmountCents: 15000,
      dueDayOfMonth: 5,
      updatedByUid: ADMIN_UID,
      createdAt: created,
      updatedAt: created,
    });

    await db.collection("members").doc(ALICE_KEY).set({
      fullName: "Alice Smith",
      email: ALICE_EMAIL,
      phone: "+1 555-0101",
      planLabel: "Suite 4B",
      monthlyAmountCents: 15000,
      status: "ACTIVE",
      notes: "Founding member",
      createdByUid: ADMIN_UID,
      createdAt: created,
      updatedAt: created,
    });

    await db.collection("members").doc(BOB_KEY).set({
      fullName: "Bob Jones",
      email: BOB_EMAIL,
      monthlyAmountCents: 15000,
      status: "PAUSED",
      createdByUid: ADMIN_UID,
      createdAt: created,
      updatedAt: created,
    });
  });
}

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

// --- 1. UNAUTHENTICATED DENIAL ---

test("Unauthenticated users are denied all reads and writes", async () => {
  await seedConfigAndMembers();
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("app_config").doc("main").get());
  await assertFails(db.collection("members").doc(ALICE_KEY).get());
  await assertFails(db.collection("members").get());
  await assertFails(db.collection("payments").get());
});

// --- 2. EMAIL SPOOFING PROTECTION ---

test("Spoofed admin email with email_verified=false is denied", async () => {
  await seedConfigAndMembers();
  const spoofDb = memberContext("spoof_uid", ADMIN_EMAIL, false).firestore();
  await assertFails(spoofDb.collection("app_config").doc("main").get());
  await assertFails(spoofDb.collection("members").get());
  await assertFails(
    spoofDb.collection("app_config").doc("main").update({
      organizationName: "Hijacked",
      updatedByUid: "spoof_uid",
      updatedAt: pastDate(1000),
    })
  );
});

// --- 3. ADMIN CONFIG & MEMBER MANAGEMENT ---

test("Bootstrapped Admin can create & update payment config and CRUD members", async () => {
  const db = adminContext().firestore();
  const created = pastDate(10000);

  // Create config (mirrors Kotlin savePaymentConfig create payload, no 'id')
  await assertSucceeds(
    db.collection("app_config").doc("main").set({
      organizationName: "Emerald Heights",
      accountHolderName: "Santosh Shrivastava",
      bankName: "City Trust Bank",
      accountNumber: "9988776655",
      routingCode: "CTB0099",
      upiId: "emerald@upi",
      paymentInstructions: "Pay before the 5th.",
      currencyCode: "USD",
      defaultMonthlyAmountCents: 12000,
      dueDayOfMonth: 5,
      updatedByUid: ADMIN_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update config (preserving createdAt)
  await assertSucceeds(
    db.collection("app_config").doc("main").update({
      defaultMonthlyAmountCents: 13500,
      updatedByUid: ADMIN_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Create member
  await assertSucceeds(
    db.collection("members").doc(ALICE_KEY).set({
      fullName: "Alice Smith",
      email: ALICE_EMAIL,
      phone: "+1-555-0101",
      planLabel: "Apt 4B",
      monthlyAmountCents: 13500,
      status: "ACTIVE",
      createdByUid: ADMIN_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Update member
  await assertSucceeds(
    db.collection("members").doc(ALICE_KEY).update({
      fullName: "Alice M. Smith",
      monthlyAmountCents: 14000,
      status: "ACTIVE",
      updatedAt: pastDate(1000),
    })
  );

  // List all members as admin
  await assertSucceeds(db.collection("members").get());

  // Delete member
  await assertSucceeds(db.collection("members").doc(ALICE_KEY).delete());
});

// --- 4. REGISTERED-ONLY ACCESS GATE & PII ISOLATION ---

test("Unregistered outsider cannot read payment config or any members/payments", async () => {
  await seedConfigAndMembers();
  const outsiderDb = memberContext(OUTSIDER_UID, OUTSIDER_EMAIL, true).firestore();

  await assertFails(outsiderDb.collection("app_config").doc("main").get());
  await assertFails(outsiderDb.collection("members").doc(ALICE_KEY).get());
  await assertFails(outsiderDb.collection("members").get());
  await assertFails(outsiderDb.collection("payments").get());
});

test("Paused member cannot read payment config or submit payments", async () => {
  await seedConfigAndMembers();
  const bobDb = memberContext(BOB_UID, BOB_EMAIL, true).firestore();

  // Can read own member record so UI knows they are PAUSED
  await assertSucceeds(bobDb.collection("members").doc(BOB_KEY).get());
  // Cannot read private bank account config while paused
  await assertFails(bobDb.collection("app_config").doc("main").get());
  // Cannot submit payment while paused
  await assertFails(
    bobDb.collection("payments").doc(`${BOB_KEY}_2026_12`).set({
      memberId: BOB_KEY,
      memberName: "Bob Jones",
      memberEmail: BOB_EMAIL,
      billingMonth: "2026-12",
      amountCents: 15000,
      currencyCode: "USD",
      status: "PENDING_VERIFICATION",
      paymentMethod: "UPI",
      submittedByUid: BOB_UID,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
});

test("Active member can read payment config and own member record, but cannot read Bob or edit config", async () => {
  await seedConfigAndMembers();
  const aliceDb = memberContext(ALICE_UID, ALICE_EMAIL, true).firestore();

  // Allowed: read payment config & own member doc & link own UID
  await assertSucceeds(aliceDb.collection("app_config").doc("main").get());
  await assertSucceeds(aliceDb.collection("members").doc(ALICE_KEY).get());
  await assertSucceeds(
    aliceDb.collection("members").where("email", "==", ALICE_EMAIL).get()
  );
  await assertSucceeds(
    aliceDb.collection("members").doc(ALICE_KEY).update({
      linkedUid: ALICE_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Denied: modify config, edit own monthly fee, read Bob's PII, or unfiltered list
  await assertFails(
    aliceDb.collection("app_config").doc("main").update({
      accountNumber: "00000000",
      updatedByUid: ALICE_UID,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("members").doc(ALICE_KEY).update({
      monthlyAmountCents: 100,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(aliceDb.collection("members").doc(BOB_KEY).get());
  await assertFails(aliceDb.collection("members").get());
});

// --- 5. REAL-TIME PAYMENT LIFECYCLE & TERMINAL STATE LOCKING ---

test("Member can submit PENDING_VERIFICATION payment, cannot self-approve PAID, and is locked once Admin marks PAID", async () => {
  await seedConfigAndMembers();
  const aliceDb = memberContext(ALICE_UID, ALICE_EMAIL, true).firestore();
  const adminDb = adminContext().firestore();
  const payId = `${ALICE_KEY}_2026_12`;
  const created = pastDate(5000);

  // Member CANNOT self-approve as PAID
  await assertFails(
    aliceDb.collection("payments").doc(payId).set({
      memberId: ALICE_KEY,
      memberName: "Alice Smith",
      memberEmail: ALICE_EMAIL,
      billingMonth: "2026-12",
      amountCents: 15000,
      currencyCode: "USD",
      status: "PAID",
      paymentMethod: "BANK_TRANSFER",
      transactionRef: "FAKE-001",
      submittedByUid: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Member CAN submit PENDING_VERIFICATION
  await assertSucceeds(
    aliceDb.collection("payments").doc(payId).set({
      memberId: ALICE_KEY,
      memberName: "Alice Smith",
      memberEmail: ALICE_EMAIL,
      billingMonth: "2026-12",
      amountCents: 15000,
      currencyCode: "USD",
      status: "PENDING_VERIFICATION",
      paymentMethod: "BANK_TRANSFER",
      transactionRef: "TXN-88421",
      note: "Transferred via NEFT",
      submittedByUid: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Member CAN list their own payments with matching email filter; unfiltered query fails
  await assertSucceeds(
    aliceDb.collection("payments").where("memberEmail", "==", ALICE_EMAIL).get()
  );
  await assertFails(aliceDb.collection("payments").get());

  // Member CAN update transactionRef while still PENDING_VERIFICATION
  await assertSucceeds(
    aliceDb.collection("payments").doc(payId).update({
      status: "PENDING_VERIFICATION",
      paymentMethod: "BANK_TRANSFER",
      transactionRef: "TXN-88421-REV",
      note: "Corrected ref number",
      submittedByUid: ALICE_UID,
      updatedAt: pastDate(2000),
    })
  );

  // Admin approves -> PAID (terminal state for member)
  await assertSucceeds(
    adminDb.collection("payments").doc(payId).update({
      status: "PAID",
      verifiedByUid: ADMIN_UID,
      paidAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Member CANNOT modify payment after it reaches terminal PAID state
  await assertFails(
    aliceDb.collection("payments").doc(payId).update({
      status: "PENDING_VERIFICATION",
      paymentMethod: "CASH",
      transactionRef: "TAMPERED",
      note: "Trying to alter paid receipt",
      submittedByUid: ALICE_UID,
      updatedAt: pastDate(500),
    })
  );

  // Admin CAN still override terminal state if needed
  await assertSucceeds(
    adminDb.collection("payments").doc(payId).update({
      note: "Verified in bank statement #44",
      updatedAt: pastDate(200),
    })
  );

  // Admin CAN list all payments for real-time tracking & financial reports
  await assertSucceeds(adminDb.collection("payments").get());
});

// --- 6. SHADOW UPDATE, EXTRA @DocumentId 'id', AND FUTURE TIMESTAMP REJECTIONS ---

test("Shadow fields, extra 'id' field, and future timestamps are rejected", async () => {
  await seedConfigAndMembers();
  const adminDb = adminContext().firestore();
  const created = pastDate(5000);

  // Extra @DocumentId 'id' key rejected
  await assertFails(
    adminDb.collection("members").doc("carol_example_com").set({
      id: "carol_example_com",
      fullName: "Carol White",
      email: "carol@example.com",
      monthlyAmountCents: 15000,
      status: "ACTIVE",
      createdByUid: ADMIN_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Shadow ghost field rejected
  await assertFails(
    adminDb.collection("members").doc(ALICE_KEY).update({
      fullName: "Alice Shadow",
      isVerified: true,
      updatedAt: pastDate(1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    adminDb.collection("members").doc("dave_example_com").set({
      fullName: "Dave Future",
      email: "dave@example.com",
      monthlyAmountCents: 15000,
      status: "ACTIVE",
      createdByUid: ADMIN_UID,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
