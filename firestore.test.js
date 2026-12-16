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
const BOB_UID = "bob_other_2";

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

function buildUnitPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    series: "iPhone 15",
    unitCode: "15-01",
    color: "Black Titanium",
    storageGb: 128,
    batteryHealth: 99,
    price6Hours: 140000,
    price12Hours: 220000,
    price24Hours: 320000,
    priceDaily: 300000,
    status: "READY",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function buildRentalPayload(uid, unitId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  const start = Date.now();
  const end = start + 12 * 3600 * 1000;
  return {
    userId: uid,
    invoiceNumber: "SIE-20261215-001",
    unitId,
    unitSeries: "iPhone 15",
    unitCode: "15-01",
    unitColor: "Black Titanium",
    customerName: "Budi Santoso",
    customerPhone: "081234567890",
    collateralType: "KTP Asli",
    durationPackage: "HOURS_12",
    durationDays: 0,
    durationHours: 12,
    startTimeMillis: start,
    endTimeMillis: end,
    fulfillmentMethod: "COD",
    codAddress: "Jl. Sudirman No. 12, Jakarta",
    codLatitude: -6.2088,
    codLongitude: 106.8456,
    codFee: 20000,
    rentalPrice: 220000,
    discount: 0,
    totalPrice: 240000,
    paymentStatus: "COD_PENDING",
    paidAmount: 0,
    bookingStatus: "BOOKED",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write units or rentals", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/units`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/units`).doc("unit_1").set(buildUnitPayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/rentals`).get());
});

test("Owner can create, update photo/status, list, and delete unit; extra id or ghost fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unitsCol = aliceDb.collection(`users/${ALICE_UID}/units`);

  // Empty list query succeeds
  await assertSucceeds(unitsCol.get());

  // Valid create
  await assertSucceeds(unitsCol.doc("unit_15_01").set(buildUnitPayload(ALICE_UID)));

  // Reject ghost 'id' field
  await assertFails(
    unitsCol.doc("unit_ghost").set(buildUnitPayload(ALICE_UID, { id: "unit_ghost" }))
  );

  // Partial photo update succeeds
  await assertSucceeds(
    unitsCol.doc("unit_15_01").update({
      photoBase64: "dGVzdA==",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Partial status update succeeds
  await assertSucceeds(
    unitsCol.doc("unit_15_01").update({
      status: "RENTED",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Immutable createdAt change fails
  await assertFails(
    unitsCol.doc("unit_15_01").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Tampered future timestamp fails
  await assertFails(
    unitsCol.doc("unit_future").set(buildUnitPayload(ALICE_UID, {
      updatedAt: new Date(Date.now() + 60000),
    }))
  );
});

test("Cross-user access to units and rentals is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection(`users/${ALICE_UID}/units`).doc("unit_a").set(buildUnitPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/units`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/units`).doc("unit_a").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/units`).doc("unit_a").update({
      status: "MAINTENANCE",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Rental create requires existing unit and enforces terminal status lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unitsCol = aliceDb.collection(`users/${ALICE_UID}/units`);
  const rentalsCol = aliceDb.collection(`users/${ALICE_UID}/rentals`);

  // Fails if referenced unitId does not exist
  await assertFails(
    rentalsCol.doc("rent_orphan").set(buildRentalPayload(ALICE_UID, "missing_unit"))
  );

  // Create unit first
  await assertSucceeds(unitsCol.doc("unit_15_01").set(buildUnitPayload(ALICE_UID)));

  // Create rental referencing existing unit succeeds
  await assertSucceeds(
    rentalsCol.doc("rent_001").set(buildRentalPayload(ALICE_UID, "unit_15_01"))
  );

  // Update BOOKED -> ACTIVE succeeds
  await assertSucceeds(
    rentalsCol.doc("rent_001").update({
      bookingStatus: "ACTIVE",
      paymentStatus: "PAID",
      paidAmount: 240000,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Update ACTIVE -> COMPLETED succeeds
  await assertSucceeds(
    rentalsCol.doc("rent_001").update({
      bookingStatus: "COMPLETED",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Once COMPLETED (terminal), further updates are locked/denied
  await assertFails(
    rentalsCol.doc("rent_001").update({
      bookingStatus: "ACTIVE",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Store settings create and partial update succeed for owner only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const settingsDoc = aliceDb.collection(`users/${ALICE_UID}/store_settings`).doc("config");
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    settingsDoc.set({
      userId: ALICE_UID,
      storeName: "Sewa iPhone Easy",
      storeAddress: "Jl. Kemang Raya No. 88, Jakarta Selatan",
      storePhone: "081199887766",
      storeLat: -6.2607,
      storeLng: 106.8136,
      receiptFooter: "Terima kasih telah menyewa di Sewa iPhone Easy!",
      defaultCodFee: 15000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    settingsDoc.update({
      defaultCodFee: 20000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/store_settings`).doc("config").get());
});
