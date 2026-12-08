const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_driver_123";
const BOB_UID = "bob_driver_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureDate(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
}

function validProfilePayload(uid, ts = pastDate()) {
  return {
    userId: uid,
    driverName: "Alex Mercer",
    weeklyGoalAmount: 1200,
    mileageRate: 0.7,
    distanceUnit: "MI",
    currencySymbol: "$",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validActiveShiftPayload(uid, ts = pastDate()) {
  const startMs = Date.now() - 3600000;
  return {
    userId: uid,
    platform: "RIDESHARE",
    vehicleName: "Toyota Camry Hybrid",
    status: "ACTIVE",
    startTimeEpochMs: startMs,
    endTimeEpochMs: 0,
    startOdometer: 45210.5,
    endOdometer: 45210.5,
    distance: 0,
    grossEarnings: 0,
    tips: 0,
    tripCount: 0,
    notes: "Evening airport run",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTripPayload(uid, shiftId = "shift_1", ts = pastDate()) {
  return {
    userId: uid,
    shiftId,
    platform: "RIDESHARE",
    pickupLabel: "Downtown Transit Center",
    dropoffLabel: "International Airport T2",
    distance: 18.4,
    durationMinutes: 29,
    basePay: 28.5,
    tipAmount: 6.0,
    tripDateEpochMs: Date.now() - 1800000,
    notes: "Smooth highway route",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validExpensePayload(uid, ts = pastDate()) {
  return {
    userId: uid,
    category: "FUEL",
    title: "Shell Regular Fill-up",
    amount: 46.8,
    odometer: 45280.2,
    fuelUnits: 12.4,
    taxDeductible: true,
    expenseDateEpochMs: Date.now() - 1200000,
    notes: "Full tank before evening shift",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validVehiclePayload(uid, ts = pastDate()) {
  return {
    userId: uid,
    name: "2023 Toyota Camry Hybrid",
    plateNumber: "DRV-8421",
    currentOdometer: 45280.2,
    nextServiceOdometer: 50000.0,
    nextServiceLabel: "Oil & Tire Rotation",
    fuelType: "HYBRID",
    primaryVehicle: true,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("shifts").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("trips").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );
  await assertFails(unauthDb.collection("users").get());
});

test("Driver profile: owner create/update/read succeed; shadow fields, cross-user, and listing users fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update mirroring DriverRepository.updateProfile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      driverName: "Alex M.",
      weeklyGoalAmount: 1500,
      mileageRate: 0.7,
      distanceUnit: "KM",
      currencySymbol: "$",
      updatedAt: pastDate(1000),
    })
  );

  // Reject listing /users root collection
  await assertFails(aliceDb.collection("users").get());

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      weeklyGoalAmount: 1,
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field (shadow update)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      driverName: "Future Driver",
      updatedAt: futureDate(),
    })
  );
});

test("Work shifts: create, live update, complete transition, terminal state lock, and security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(15000);
  const shiftPayload = validActiveShiftPayload(ALICE_UID, created);
  const shiftRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("shifts")
    .doc("shift_1");

  // Create active shift
  await assertSucceeds(shiftRef.set(shiftPayload));

  // Query list mirrors Kotlin repository observeShifts
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("shifts")
      .orderBy("startTimeEpochMs", "desc")
      .get()
  );

  // Update active shift metrics
  await assertSucceeds(
    shiftRef.update({
      grossEarnings: 85.5,
      tips: 14.0,
      distance: 42.3,
      tripCount: 4,
      updatedAt: pastDate(5000),
    })
  );

  // Complete shift (ACTIVE -> COMPLETED)
  await assertSucceeds(
    shiftRef.update({
      status: "COMPLETED",
      endTimeEpochMs: shiftPayload.startTimeEpochMs + 7200000,
      endOdometer: 45295.0,
      distance: 84.5,
      grossEarnings: 142.0,
      tips: 26.5,
      tripCount: 7,
      notes: "Great airport surge",
      updatedAt: pastDate(2000),
    })
  );

  // Terminal state lock: COMPLETED shift cannot be updated or reverted to ACTIVE
  await assertFails(
    shiftRef.update({
      grossEarnings: 999.0,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    shiftRef.update({
      status: "ACTIVE",
      updatedAt: pastDate(500),
    })
  );

  // Reject @DocumentId "id" inside write payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("shifts")
      .doc("shift_bad_id")
      .set({
        ...validActiveShiftPayload(ALICE_UID, created),
        id: "shift_bad_id",
      })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("shifts").doc("shift_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("shifts").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("shifts").doc("shift_1").delete()
  );

  // Owner can delete shift
  await assertSucceeds(shiftRef.delete());
});

test("Trips: owner CRUD, query alignment, bounds validation, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  const tripRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("trips")
    .doc("trip_1");

  await assertSucceeds(tripRef.set(validTripPayload(ALICE_UID, "shift_1", created)));

  // Mirror Kotlin observeTrips query
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .orderBy("tripDateEpochMs", "desc")
      .get()
  );

  // Partial update
  await assertSucceeds(
    tripRef.update({
      tipAmount: 10.0,
      notes: "Passenger added post-trip tip",
      updatedAt: pastDate(1000),
    })
  );

  // Reject negative pay or invalid enum
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .doc("trip_invalid")
      .set({
        ...validTripPayload(ALICE_UID, "", created),
        basePay: -10,
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("trips")
      .doc("trip_bad_platform")
      .set({
        ...validTripPayload(ALICE_UID, "", created),
        platform: "UNKNOWN_APP",
      })
  );

  // Cross-user denial
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("trips").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("trips").doc("trip_1").get()
  );

  await assertSucceeds(tripRef.delete());
});

test("Expenses: owner CRUD, positive amount bound, taxDeductible bool, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  const expRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("expenses")
    .doc("exp_1");

  await assertSucceeds(expRef.set(validExpensePayload(ALICE_UID, created)));

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .orderBy("expenseDateEpochMs", "desc")
      .get()
  );

  await assertSucceeds(
    expRef.update({
      amount: 51.25,
      taxDeductible: false,
      updatedAt: pastDate(1000),
    })
  );

  // Reject zero or negative amount
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_zero")
      .set({
        ...validExpensePayload(ALICE_UID, created),
        amount: 0,
      })
  );

  // Reject invalid category
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_cat")
      .set({
        ...validExpensePayload(ALICE_UID, created),
        category: "VACATION",
      })
  );

  // Cross-user denial
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );

  await assertSucceeds(expRef.delete());
});

test("Vehicles: owner CRUD, odometer update, fuelType enum, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  const vehRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("vehicles")
    .doc("veh_1");

  await assertSucceeds(vehRef.set(validVehiclePayload(ALICE_UID, created)));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vehicles").get()
  );

  await assertSucceeds(
    vehRef.update({
      currentOdometer: 45410.5,
      nextServiceOdometer: 50000.0,
      updatedAt: pastDate(1000),
    })
  );

  // Reject spoofed userId
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("vehicles")
      .doc("veh_spoof")
      .set({
        ...validVehiclePayload(BOB_UID, created),
      })
  );

  // Cross-user denial
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("vehicles").doc("veh_1").get()
  );

  await assertSucceeds(vehRef.delete());
});
