const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_1";
const ADMIN_EMAIL = "safamarwa.logistics@gmail.com";
const PROMPT_ADMIN_EMAIL = "safamorwa.logistics@gmail.com";
const DRIVER_UID = "driver_uid_1";
const OTHER_DRIVER_UID = "driver_uid_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validCourierPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    idNumber: "SM101",
    name: "Ahmed Ali",
    passwordSalt: "0123456789abcdef0123456789abcdef",
    passwordHash: "a".repeat(64),
    status: "active",
    createdByUid: uid,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validRecordPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    courierId: "SM101",
    courierUid: "",
    courierName: "Ahmed Ali",
    date: "2026-12-11",
    orders: 24,
    salary: 48.5,
    salaryAdvance: 10.0,
    status: "active",
    createdByUid: uid,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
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

test("Unauthenticated user: cannot read or write couriers or daily_records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("couriers").get());
  await assertFails(unauthDb.collection("couriers").doc("SM101").get());
  await assertFails(unauthDb.collection("couriers").doc("SM101").set(validCourierPayload("x")));
  await assertFails(unauthDb.collection("daily_records").get());
  await assertFails(unauthDb.collection("daily_records").doc("rec_1").set(validRecordPayload("x")));
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  const spoofedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: PROMPT_ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofedAdminDb.collection("couriers").doc("SM101").set(validCourierPayload(ADMIN_UID))
  );
  await assertFails(spoofedAdminDb.collection("couriers").get());
});

test("Verified admin: can register courier, update/cancel courier, and manage daily_records", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  // Create courier
  await assertSucceeds(
    adminDb.collection("couriers").doc("SM101").set(validCourierPayload(ADMIN_UID))
  );

  // List couriers
  await assertSucceeds(adminDb.collection("couriers").get());

  // Create daily record referencing existing courier
  await assertSucceeds(
    adminDb.collection("daily_records").doc("rec_1").set(validRecordPayload(ADMIN_UID))
  );

  // Reject orphaned daily record for nonexistent courier
  await assertFails(
    adminDb
      .collection("daily_records")
      .doc("rec_orphan")
      .set(validRecordPayload(ADMIN_UID, { courierId: "NONEXISTENT" }))
  );

  // Update salaryAdvance (partial update)
  await assertSucceeds(
    adminDb.collection("daily_records").doc("rec_1").update({
      salaryAdvance: 15.25,
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Cancel daily record (partial update)
  await assertSucceeds(
    adminDb.collection("daily_records").doc("rec_1").update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cancel courier registration
  await assertSucceeds(
    adminDb.collection("couriers").doc("SM101").update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Shadow update, ghost field, and value poisoning tests fail", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: PROMPT_ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  // Ghost 'id' field rejected
  await assertFails(
    adminDb
      .collection("couriers")
      .doc("SM102")
      .set(validCourierPayload(ADMIN_UID, { idNumber: "SM102", id: "SM102" }))
  );

  // Valid courier first
  await assertSucceeds(
    adminDb.collection("couriers").doc("SM102").set(validCourierPayload(ADMIN_UID, { idNumber: "SM102" }))
  );

  // Future timestamp rejected
  await assertFails(
    adminDb
      .collection("daily_records")
      .doc("rec_future")
      .set(
        validRecordPayload(ADMIN_UID, {
          courierId: "SM102",
          createdAt: new Date(Date.now() + 120000),
        })
      )
  );

  // Invalid date format rejected
  await assertFails(
    adminDb
      .collection("daily_records")
      .doc("rec_baddate")
      .set(validRecordPayload(ADMIN_UID, { courierId: "SM102", date: "11-12-2026" }))
  );

  // Negative orders rejected
  await assertFails(
    adminDb
      .collection("daily_records")
      .doc("rec_neg")
      .set(validRecordPayload(ADMIN_UID, { courierId: "SM102", orders: -3 }))
  );

  // Negative salaryAdvance rejected
  await assertFails(
    adminDb
      .collection("daily_records")
      .doc("rec_neg_adv")
      .set(validRecordPayload(ADMIN_UID, { courierId: "SM102", salaryAdvance: -5.0 }))
  );

  // Oversized salaryAdvance rejected
  await assertFails(
    adminDb
      .collection("daily_records")
      .doc("rec_huge_adv")
      .set(validRecordPayload(ADMIN_UID, { courierId: "SM102", salaryAdvance: 10000001 }))
  );

  // Wrong-type salaryAdvance rejected
  await assertFails(
    adminDb
      .collection("daily_records")
      .doc("rec_str_adv")
      .set(validRecordPayload(ADMIN_UID, { courierId: "SM102", salaryAdvance: "10" }))
  );

  // Immutable createdAt mutation rejected
  await assertSucceeds(
    adminDb
      .collection("daily_records")
      .doc("rec_ok")
      .set(validRecordPayload(ADMIN_UID, { courierId: "SM102" }))
  );
  await assertFails(
    adminDb.collection("daily_records").doc("rec_ok").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Courier isolation: driver can claim unlinked active courier and query only own records", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("couriers").doc("SM101").set(validCourierPayload(ADMIN_UID));
    await db
      .collection("daily_records")
      .doc("rec_1")
      .set(validRecordPayload(ADMIN_UID, { courierUid: DRIVER_UID }));
    await db
      .collection("daily_records")
      .doc("rec_other")
      .set(validRecordPayload(ADMIN_UID, { courierUid: OTHER_DRIVER_UID }));
  });

  const driverDb = testEnv
    .authenticatedContext(DRIVER_UID, {
      email: "driver1@gmail.com",
      email_verified: true,
    })
    .firestore();
  const otherDriverDb = testEnv
    .authenticatedContext(OTHER_DRIVER_UID, {
      email: "driver2@gmail.com",
      email_verified: true,
    })
    .firestore();

  // Driver can get unlinked courier & claim linkedUid
  await assertSucceeds(driverDb.collection("couriers").doc("SM101").get());
  await assertSucceeds(
    driverDb.collection("couriers").doc("SM101").update({
      linkedUid: DRIVER_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Other driver cannot read or re-claim already linked courier
  await assertFails(otherDriverDb.collection("couriers").doc("SM101").get());
  await assertFails(
    otherDriverDb.collection("couriers").doc("SM101").update({
      linkedUid: OTHER_DRIVER_UID,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Driver cannot alter courier name, status, or create/cancel records
  await assertFails(
    driverDb.collection("couriers").doc("SM101").update({
      name: "Hacked Name",
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertFails(
    driverDb
      .collection("daily_records")
      .doc("rec_driver_create")
      .set(validRecordPayload(DRIVER_UID, { courierUid: DRIVER_UID }))
  );
  await assertFails(
    driverDb.collection("daily_records").doc("rec_1").update({
      orders: 999,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Filtered query by courierId + courierUid succeeds; unfiltered list fails
  await assertSucceeds(
    driverDb
      .collection("daily_records")
      .where("courierId", "==", "SM101")
      .where("courierUid", "==", DRIVER_UID)
      .get()
  );
  await assertFails(driverDb.collection("daily_records").get());
  await assertFails(driverDb.collection("daily_records").where("courierId", "==", "SM101").get());
});
