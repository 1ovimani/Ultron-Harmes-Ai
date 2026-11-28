const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_ultron_123";
const BOB_UID = "bob_ultron_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Shivon",
    channelName: "Beyond The Unknown",
    niche: "Space & mysteries",
    uploadSchedule: "Tue & Fri - 7 PM",
    stylePreference: "Short hooks, dark visuals",
    voicePersona: "JATIN",
    voicePitch: 1.0,
    voiceRate: 1.05,
    memoryEnabled: true,
    voiceReplyEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTaskPayload(ts) {
  return {
    title: "Manage YouTube channel comments and upload schedule",
    category: "YOUTUBE",
    completed: false,
    autoTrigger: "Every Tue & Fri 7 PM",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validMemoryPayload(ts) {
  return {
    label: "Channel",
    factValue: "Beyond The Unknown — Space & mysteries",
    category: "CHANNEL",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAutomationPayload(domain, ts) {
  return {
    domain,
    title: "The Signal Nobody Can Explain",
    subtitle: "Thumbnail A/B test live",
    body: "Hook: In 1977 a 72-second radio burst hit Ohio...",
    status: "SCHEDULED",
    scheduleLabel: "Today 7:00 PM",
    platform: "YouTube",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validCommandLogPayload(ts) {
  return {
    prompt: "Hey Ultron, schedule my YouTube upload for 7 PM",
    reply: "Scheduled your YouTube upload for 7:00 PM.",
    source: "VOICE",
    processor: "GEMINI",
    actionTaken: "Scheduled YouTube upload",
    targetApp: "YOUTUBE_STUDIO",
    createdAt: ts,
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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("memories").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("automations").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("commandLogs").get()
  );
});

test("UserProfile: owner create/get/partial updates succeed; cross-user & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial updates matching Kotlin UserRepository actions
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      memoryEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      voicePersona: "ULTRON",
      voicePitch: 0.9,
      voiceRate: 1.1,
      voiceReplyEnabled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Harmes",
      channelName: "Beyond The Unknown",
      niche: "AI & Space",
      uploadSchedule: "Daily 8 PM",
      stylePreference: "Fast cuts, crisp voice",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      memoryEnabled: true,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject cross-user read/write and root list
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      memoryEnabled: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(aliceDb.collection("users").get());
});

test("Tasks subcollection: owner CRUD & list succeed; cross-user & extra @DocumentId field fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_1")
      .set(validTaskPayload(created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );

  // Partial toggle completion
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_1")
      .update({
        completed: true,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_2")
      .set({
        id: "task_2",
        ...validTaskPayload(created),
      })
  );

  // Reject invalid category
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_3")
      .set({
        ...validTaskPayload(created),
        category: "INVALID_DOMAIN",
      })
  );

  // Cross-user denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_1")
      .delete()
  );

  // Owner delete succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tasks")
      .doc("task_1")
      .delete()
  );
});

test("Memories subcollection: owner CRUD succeeds; cross-user & oversized values fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .doc("mem_1")
      .set(validMemoryPayload(created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .doc("mem_1")
      .update({
        factValue: "Updated channel focus: Deep Space & AI",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Oversized factValue rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memories")
      .doc("mem_big")
      .set({
        ...validMemoryPayload(created),
        factValue: "x".repeat(350),
      })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").get()
  );
});

test("Automations subcollection: owner CRUD & status toggle succeed; domain mutation rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("automations")
      .doc("auto_1")
      .set(validAutomationPayload("YOUTUBE", created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("automations").get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("automations")
      .doc("auto_1")
      .update({
        status: "PUBLISHED",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Domain cannot be mutated
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("automations")
      .doc("auto_1")
      .update({
        domain: "HOME",
        updatedAt: new Date(Date.now() - 400),
      })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("automations").get()
  );
});

test("CommandLogs subcollection: append-only create & owner list/delete succeed; update denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("commandLogs")
      .doc("log_1")
      .set(validCommandLogPayload(created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("commandLogs").get()
  );

  // Updates strictly forbidden on append-only logs
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("commandLogs")
      .doc("log_1")
      .update({
        reply: "Tampered reply",
      })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("commandLogs").get()
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("commandLogs")
      .doc("log_1")
      .delete()
  );
});
