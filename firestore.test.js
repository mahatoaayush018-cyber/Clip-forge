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

function validProjectPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "Podcast Episode 12",
    sourceUri: "content://media/picker/0/com.android.providers.media.photopicker/media/101",
    sourceType: "LOCAL_VIDEO",
    channelOrSource: "Device Gallery",
    durationMs: 185000,
    widthPx: 1920,
    heightPx: 1080,
    fileSizeBytes: 52428800,
    targetClipDurationSec: 30,
    preferredHookStyle: "CURIOSITY",
    preferredHookMode: "BOTH",
    transcriptInput: "Sample transcript notes.",
    status: "READY",
    clipCount: 0,
    topScore: 0,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validClipPayload(uid, projectId, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    projectId,
    rank: 1,
    title: "Unexpected Twist",
    startSec: 12,
    endSec: 42,
    category: "SURPRISING",
    hookStyle: "CURIOSITY",
    hookTextOverlay: "Nobody expected this twist!",
    originalOpeningQuote: "Wait until you hear what actually happened.",
    hookMode: "BOTH",
    hookStrengthScore: 23,
    interestingnessScore: 18,
    entertainmentScore: 13,
    emotionalImpactScore: 12,
    contextCompletenessScore: 9,
    audioVisualQualityScore: 8,
    endingStrengthScore: 5,
    totalScore: 88,
    scoreReason: "Strong opening hook with clear payoff.",
    transcriptExcerpt: "Wait until you hear what actually happened in that meeting.",
    aspectRatio: "VERTICAL_9_16",
    captionStyle: "STUDIO_POP",
    wordByWordCaptions: true,
    speakerTracking: true,
    dynamicZoom: true,
    silenceRemoval: true,
    smoothTransitions: true,
    backgroundMusic: "NONE",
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

test("Unauthenticated users cannot read or write projects or clips", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("clips").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );
});

test("Owner can create, list, partially update, and delete a valid project", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1");

  await assertSucceeds(projectRef.set(validProjectPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("projects").get());

  // Partial update preserving userId & createdAt
  await assertSucceeds(
    projectRef.update({
      title: "Updated Episode Title",
      status: "COMPLETED",
      clipCount: 2,
      topScore: 91,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    projectRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost / unexpected field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_2")
      .set(validProjectPayload(ALICE_UID, { id: "proj_2" }))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_3")
      .set(validProjectPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  await assertSucceeds(projectRef.delete());
});

test("Clip creation requires existing parent project and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Fails without parent project
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("clips").doc("clip_orphan")
      .set(validClipPayload(ALICE_UID, "missing_proj"))
  );

  // Create parent project first
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );

  const clipRef = aliceDb.collection("users").doc(ALICE_UID).collection("clips").doc("clip_1");
  await assertSucceeds(clipRef.set(validClipPayload(ALICE_UID, "proj_1")));

  // Query alignment matching Kotlin repo
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("clips").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("clips")
      .where("projectId", "==", "proj_1").get()
  );

  // Partial update on mutable clip fields succeeds
  await assertSucceeds(
    clipRef.update({
      title: "Renamed Twist Clip",
      hookMode: "AI_TEXT",
      aspectRatio: "SQUARE_1_1",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject cross-user access
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("clips").doc("clip_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("clips").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("clips").doc("clip_1")
      .update({ title: "Hijacked" })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("clips").doc("clip_evil")
      .set(validClipPayload(BOB_UID, "proj_1"))
  );
});

test("Rejects invalid score bounds and invalid clip time ranges", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );

  // Score over max (hookStrengthScore > 25)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("clips").doc("clip_bad_score")
      .set(validClipPayload(ALICE_UID, "proj_1", { hookStrengthScore: 30 }))
  );

  // endSec <= startSec
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("clips").doc("clip_bad_time")
      .set(validClipPayload(ALICE_UID, "proj_1", { startSec: 50, endSec: 40 }))
  );

  // Ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("clips").doc("clip_ghost")
      .set(validClipPayload(ALICE_UID, "proj_1", { isAdmin: true }))
  );
});
