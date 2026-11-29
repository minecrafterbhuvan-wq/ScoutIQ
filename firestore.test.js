const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_scout_123";
const BOB_UID = "bob_scout_456";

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

test("Unauthenticated user: denied read/write across all user subcollections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tracked_events").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("starred_teams").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("scouting_notes").get());

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("scouting_notes").doc("note_1").set({
      userId: ALICE_UID,
      teamNumber: 19460,
      teamName: "Iron Reign",
      scoutingType: "PIT",
      drivetrain: "Mecanum",
      rating: 5,
      notes: "Fast intake",
      tags: ["Auto-4"],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's tracked events, starred teams, or scouting notes", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("tracked_events").doc("2025_USMOFL1").set({
      userId: BOB_UID,
      season: 2025,
      eventCode: "USMOFL1",
      eventName: "Florida Qualifier",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(BOB_UID).collection("starred_teams").doc("19460").set({
      userId: BOB_UID,
      teamNumber: 19460,
      teamName: "Team 19460",
      season: 2025,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(BOB_UID).collection("scouting_notes").doc("note_bob").set({
      userId: BOB_UID,
      teamNumber: 19460,
      teamName: "Team 19460",
      scoutingType: "MATCH",
      drivetrain: "Swerve",
      rating: 4,
      notes: "Strong endgame",
      tags: [],
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tracked_events").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("starred_teams").doc("19460").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("scouting_notes").doc("note_bob").update({ rating: 1 }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("scouting_notes").doc("note_bob").delete());
});

test("TrackedEvent: valid create/list/delete and invalid payload rejections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracked_events").doc("2025_USMOFL1").set({
      userId: ALICE_UID,
      season: 2025,
      eventCode: "USMOFL1",
      eventName: "Florida League Championship",
      location: "Orlando, FL, USA",
      startDate: "2025-02-15",
      endDate: "2025-02-16",
      eventType: "LeagueChampionship",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("tracked_events").get());

  // Reject @DocumentId 'id' leakage
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracked_events").doc("2025_USTX1").set({
      id: "2025_USTX1",
      userId: ALICE_UID,
      season: 2025,
      eventCode: "USTX1",
      eventName: "Texas Qual",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tracked_events").doc("2025_USTX2").set({
      userId: ALICE_UID,
      season: 2025,
      eventCode: "USTX2",
      eventName: "Texas Qual 2",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("tracked_events").doc("2025_USMOFL1").delete());
});

test("StarredTeam: valid create, stats update, and ghost field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("starred_teams").doc("11115").set({
      userId: ALICE_UID,
      teamNumber: 11115,
      teamName: "Gluten Free",
      location: "Hollis, NH, USA",
      season: 2025,
      totOpr: 185.4,
      autoOpr: 52.1,
      dcOpr: 110.3,
      egOpr: 23.0,
      totRank: 12,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("starred_teams").doc("11115").update({
      totOpr: 192.8,
      totRank: 8,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field shadow update fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("starred_teams").doc("11115").update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("ScoutingNote: valid create, partial update, immutable createdAt check, and bounds validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scouting_notes").doc("note_1").set({
      userId: ALICE_UID,
      teamNumber: 19460,
      teamName: "CyberBots",
      eventCode: "USMOFL1",
      scoutingType: "PIT",
      drivetrain: "Mecanum",
      autoCapability: "4-sample autonomous",
      rating: 5,
      notes: "Dual-stage linear slide, consistent cycle speed under 2.5s.",
      tags: ["Fast Cycle", "High Ascent"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scouting_notes").doc("note_1").update({
      rating: 4,
      notes: "Updated after match 12: slight intake jam once.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scouting_notes").doc("note_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-bounds rating (6) and invalid scoutingType
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scouting_notes").doc("note_2").set({
      userId: ALICE_UID,
      teamNumber: 19460,
      teamName: "CyberBots",
      scoutingType: "INVALID",
      drivetrain: "Mecanum",
      rating: 6,
      notes: "Bad payload",
      tags: [],
      createdAt: created,
      updatedAt: created,
    })
  );
});
