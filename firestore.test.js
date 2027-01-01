const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_01";
const BOB_UID = "bob_creator_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(userId, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId,
    title: "Viagem a Marte",
    storyPrompt: "Um explorador cruza o cosmos e acende um farol vermelho em Marte.",
    aspectRatio: "16:9",
    visualStyle: "SPACE_EPIC",
    fps: 60,
    scenes: [
      {
        title: "Decolagem",
        narratorText: "Tudo comecou sob um ceu silencioso.",
        caption: "A jornada comeca agora",
        durationSec: 5.0,
        transition: "ZOOM_BURST",
        mood: "EPIC",
        cameraStartZoom: 1.0,
        cameraEndZoom: 1.18,
        cameraStartPanX: 0.0,
        cameraEndPanX: 0.05,
        cameraStartPanY: 0.0,
        cameraEndPanY: -0.04,
        cameraShake: 0.15,
        skyTopHex: "#070B19",
        skyMidHex: "#151F42",
        skyBottomHex: "#FF5D3A",
        horizonY: 0.72,
        celestialType: "PLANET",
        celestialX: 0.76,
        celestialY: 0.28,
        celestialScale: 1.1,
        terrainType: "MOUNTAINS",
        terrainColorHex: "#111626",
        weatherType: "STARS",
        actors: [
          {
            kind: "ROCKET",
            startX: 0.5,
            startY: 0.75,
            endX: 0.5,
            endY: 0.22,
            startScale: 0.9,
            endScale: 0.7,
            startRotation: 0.0,
            endRotation: -6.0,
            delayFrac: 0.05,
            primaryColorHex: "#F5F7FA",
            accentColorHex: "#FF5D3A",
            easing: "EASE_OUT_EXPO",
            idleMotion: "PULSE",
            label: "Aurora I",
          },
        ],
      },
    ],
    createdAt: past,
    updatedAt: past,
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

test("Unauthenticated user cannot read or write projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );
});

test("Owner can create, read, list, partially update, and delete valid projects", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_mars_01");

  await assertSucceeds(ref.set(validProjectPayload(ALICE_UID)));
  await assertSucceeds(ref.get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Partial update preserving immutable userId & createdAt
  await assertSucceeds(
    ref.update({
      title: "Viagem a Marte - Final",
      aspectRatio: "9:16",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(ref.delete());
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("projects")
      .doc("bob_proj_01")
      .set(validProjectPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobRef = aliceDb
    .collection("users")
    .doc(BOB_UID)
    .collection("projects")
    .doc("bob_proj_01");

  await assertFails(bobRef.get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("projects").get()
  );
  await assertFails(
    bobRef.update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(bobRef.delete());
});

test("Rejects extra keys, @DocumentId id field, bad enums, future timestamps, and empty scenes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("projects");

  // Extra id field forbidden (conflicts with @DocumentId)
  await assertFails(
    col.doc("p_id").set(validProjectPayload(ALICE_UID, { id: "p_id" }))
  );

  // Shadow field forbidden
  await assertFails(
    col.doc("p_ghost").set(validProjectPayload(ALICE_UID, { isAdmin: true }))
  );

  // Spoofed userId
  await assertFails(
    col.doc("p_spoof").set(validProjectPayload(BOB_UID))
  );

  // Invalid aspectRatio enum
  await assertFails(
    col.doc("p_ratio").set(validProjectPayload(ALICE_UID, { aspectRatio: "4:3" }))
  );

  // Invalid visualStyle enum
  await assertFails(
    col.doc("p_style").set(validProjectPayload(ALICE_UID, { visualStyle: "UNKNOWN" }))
  );

  // Empty scenes list
  await assertFails(
    col.doc("p_empty").set(validProjectPayload(ALICE_UID, { scenes: [] }))
  );

  // Future timestamp rejected
  await assertFails(
    col.doc("p_future").set(
      validProjectPayload(ALICE_UID, {
        updatedAt: new Date(Date.now() + 60000),
      })
    )
  );
});

test("Rejects immutable createdAt or userId mutation on update and invalid doc IDs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_imm");

  await assertSucceeds(ref.set(validProjectPayload(ALICE_UID)));

  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    ref.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("bad id with spaces")
      .set(validProjectPayload(ALICE_UID))
  );
});
