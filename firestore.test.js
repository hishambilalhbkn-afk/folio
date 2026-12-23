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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function validFilePayload(userId, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId,
    displayName: "Quarterly Report.pdf",
    originalFileName: "Quarterly Report.pdf",
    extension: "pdf",
    mimeType: "application/pdf",
    sizeBytes: 245120,
    category: "PDF",
    starred: false,
    tags: ["finance", "q4"],
    notes: "Key revenue numbers inside",
    pageCount: 12,
    sha256Short: "abcdef123456",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validFolderPayload(userId, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId,
    name: "Taxes 2026",
    colorIndex: 1,
    iconKey: "work",
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users cannot read or write any user collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("files").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("folders").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("files").doc("file_1").set(validFilePayload(ALICE_UID))
  );
});

test("User profile: owner create/update works; cross-user and list denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Smith",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & write denied (PII protection)
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ displayName: "Hijacked", updatedAt: pastDate(1000) }));

  // Listing all users denied
  await assertFails(alice.collection("users").get());
});

test("Folders: owner CRUD succeeds with Kotlin payload; invalid icon/shadow field fails", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("folders").doc("folder_1").set(validFolderPayload(ALICE_UID))
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("folders").doc("folder_1").update({
      name: "Work Docs",
      colorIndex: 2,
      iconKey: "article",
      updatedAt: pastDate(1000),
    })
  );

  // List own folders succeeds (even when filtering or empty)
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("folders").get()
  );

  // Invalid iconKey rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("folders").doc("folder_bad").set(
      validFolderPayload(ALICE_UID, { iconKey: "invalid_icon" })
    )
  );

  // Extra ghost field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("folders").doc("folder_ghost").set(
      validFolderPayload(ALICE_UID, { isAdmin: true })
    )
  );

  // Cross-user access denied
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("folders").doc("folder_1").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("folders").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("folders").doc("folder_1").delete());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("folders").doc("folder_1").delete()
  );
});

test("Files: owner CRUD, partial updates, and strict validation succeed/fail as expected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Empty collection list succeeds for owner
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("files").get()
  );

  // Create without @DocumentId `id` succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("files").doc("file_1").set(validFilePayload(ALICE_UID))
  );

  // Partial update: star toggle
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("files").doc("file_1").update({
      starred: true,
      updatedAt: pastDate(1000),
    })
  );

  // Partial update: rename
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("files").doc("file_1").update({
      displayName: "Renamed Report.pdf",
      updatedAt: pastDate(500),
    })
  );

  // Partial update: notes & tags
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("files").doc("file_1").update({
      notes: "Reviewed on Monday",
      tags: ["reviewed", "finance"],
      updatedAt: pastDate(200),
    })
  );

  // Partial update: move folder
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("files").doc("file_1").update({
      folderId: "folder_1",
      updatedAt: pastDate(100),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("files").doc("file_1").update({
      createdAt: pastDate(50),
      updatedAt: pastDate(50),
    })
  );

  // Reject @DocumentId `id` field in create payload
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("files").doc("file_2").set(
      validFilePayload(ALICE_UID, { id: "file_2" })
    )
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("files").doc("file_3").set(
      validFilePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000), updatedAt: new Date(Date.now() + 60000) })
    )
  );

  // Reject invalid category enum
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("files").doc("file_4").set(
      validFilePayload(ALICE_UID, { category: "EXECUTABLE" })
    )
  );

  // Cross-user isolation
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("files").doc("file_1").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("files").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("files").doc("file_1").update({
      starred: false,
      updatedAt: pastDate(50),
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("files").doc("file_1").delete());

  // Delete succeeds for owner
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("files").doc("file_1").delete()
  );
});
