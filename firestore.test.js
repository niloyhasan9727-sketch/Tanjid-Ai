const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

test("Unauthenticated requests are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("messages").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("soul").get());
});

test("Cross-user access is strictly denied", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("memories").doc("m1").set({
      userId: BOB_UID,
      fact: "Bob likes espresso",
      category: "PREFERENCE",
      source: "MANUAL",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("memories").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("memories").doc("m1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("memories").doc("m2").set({
      userId: BOB_UID,
      fact: "Hijack",
      category: "PERSONAL",
      source: "MANUAL",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create/update SoulConfig and rejects invalid voice or future timestamp", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const soulRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("soul");

  await assertSucceeds(
    soulRef.set({
      userId: ALICE_UID,
      assistantName: "Tanjid AI",
      voiceName: "Fenrir",
      languageMode: "AUTO",
      personaDirective: "Bilingual Bengali & English assistant",
      customInstructions: "",
      videoFps: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    soulRef.update({
      voiceName: "Aoede",
      languageMode: "BN",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    soulRef.update({
      voiceName: "InvalidVoice",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    soulRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Owner can create/update Tasks & Memories with Kotlin-mirrored payloads and rejects Ghost/@DocumentId keys", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1");
  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      title: "Call supplier at 7 PM",
      completed: false,
      priority: "HIGH",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    taskRef.update({
      completed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost @DocumentId `id` key on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set({
      id: "task_2",
      userId: ALICE_UID,
      title: "Bad payload",
      completed: false,
      priority: "NORMAL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Memories & Messages & Headlines
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      fact: "User speaks Bengali and English",
      category: "PERSONAL",
      source: "VOICE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "USER",
      content: "আমার জন্য সকাল ৭টায় অ্যালার্ম সেট করো",
      inputMode: "VOICE",
      createdAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("headlines").doc("hl_1").set({
      userId: ALICE_UID,
      title: "On-device AI expands",
      summary: "New multimodal workflows arrive.",
      category: "AI",
      dateKey: "2026-12-17",
      createdAt: now,
    })
  );
});
