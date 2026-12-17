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

test("Unauthenticated user cannot read or write user profiles, projects, files, or versions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      preferredTheme: "dark",
      editorFontSize: 14,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
});

test("Owner can create, read, and partially update their profile, rejecting ghost fields and invalid sizes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Dev",
      email: "alice@example.com",
      preferredTheme: "dark",
      editorFontSize: 14,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredTheme: "light",
      editorFontSize: 16,
      sandboxEndpointUrl: "https://sandbox.example.com/run",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user access to profiles, projects, files, and versions is denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      preferredTheme: "dark",
      editorFontSize: 14,
      createdAt: created,
      updatedAt: created,
    });
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("projects")
      .doc("proj_1")
      .set({
        userId: BOB_UID,
        name: "Bob Web",
        primaryLanguage: "HTML",
        createdAt: created,
        updatedAt: created,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("projects").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("projects")
      .doc("proj_1")
      .update({ name: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Owner can create, update, list, and delete projects, files, and immutable versions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_web_1");

  // Create project (no @DocumentId `id` field)
  await assertSucceeds(
    projRef.set({
      userId: ALICE_UID,
      name: "Starter Portfolio",
      description: "Responsive HTML CSS JS app",
      primaryLanguage: "HTML",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject @DocumentId `id` field in create payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_bad")
      .set({
        id: "proj_bad",
        userId: ALICE_UID,
        name: "Bad",
        primaryLanguage: "PYTHON",
        createdAt: created,
        updatedAt: created,
      })
  );

  // List projects
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Create file node (uses `folder` boolean, not `isFolder`)
  const fileRef = projRef.collection("files").doc("file_index_html");
  await assertSucceeds(
    fileRef.set({
      userId: ALICE_UID,
      projectId: "proj_web_1",
      parentId: "",
      name: "index.html",
      folder: false,
      language: "HTML",
      content: "<h1>Hello CodeStudio</h1>",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial file content update
  await assertSucceeds(
    fileRef.update({
      content: "<h1>Updated CodeStudio</h1>",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List files
  await assertSucceeds(projRef.collection("files").get());

  // Create immutable version snapshot
  const verRef = projRef.collection("versions").doc("ver_1");
  await assertSucceeds(
    verRef.set({
      userId: ALICE_UID,
      projectId: "proj_web_1",
      label: "v1 Initial",
      summary: "Created starter layout",
      snapshotPayload: "[]",
      fileCount: 1,
      createdAt: created,
    })
  );

  // Updating an immutable version must fail
  await assertFails(verRef.update({ label: "Tampered" }));

  // Deleting owned file, version, and project succeeds
  await assertSucceeds(fileRef.delete());
  await assertSucceeds(verRef.delete());
  await assertSucceeds(projRef.delete());
});

test("Owner can create projects and files for all 18 compilers and editors while invalid languages fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const newLangs = ["R", "CSHARP", "TYPESCRIPT", "GO", "RUST", "SCALA", "DART", "RUBY", "PHP", "SWIFT", "REACT"];

  for (const lang of newLangs) {
    const pRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc(`proj_${lang}`);
    await assertSucceeds(
      pRef.set({
        userId: ALICE_UID,
        name: `${lang} Workspace`,
        primaryLanguage: lang,
        createdAt: created,
        updatedAt: created,
      })
    );
    await assertSucceeds(
      pRef.collection("files").doc(`file_${lang}`).set({
        userId: ALICE_UID,
        projectId: `proj_${lang}`,
        parentId: "",
        name: `main.${lang.toLowerCase()}`,
        folder: false,
        language: lang,
        content: "// test",
        createdAt: created,
        updatedAt: created,
      })
    );
  }

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_invalid").set({
      userId: ALICE_UID,
      name: "Invalid",
      primaryLanguage: "BRAINFUCK",
      createdAt: created,
      updatedAt: created,
    })
  );
});
