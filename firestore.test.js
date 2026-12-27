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

function buildStoryPayload(authorId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    authorId,
    authorName: "Deniz Yazar",
    title: "Sisli İskelede Son Vapur",
    summary: "Kış akşamı Boğaz'da başlayan kısa bir karşılaşma.",
    content: "Vapurun ışıkları sisin içinden yavaşça belirirken iskelede yalnızca iki kişi kalmıştı.",
    category: "KURGU",
    coverTheme: "MYSTERY",
    tags: ["istanbul", "vapur"],
    visibility: "PUBLISHED",
    readMinutes: 2,
    likeCount: 0,
    commentCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write stories or profiles", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("stories").where("visibility", "==", "PUBLISHED").get());
  await assertFails(unauthDb.collection("stories").doc("s1").set(buildStoryPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
});

test("User profiles are strictly owner-only and reject ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Deniz",
      bio: "Kısa öykü yazarı",
      favoriteCategory: "KURGU",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));

  // Owner partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Deniz Akın",
      bio: "Yeni biyografi",
      favoriteCategory: "GEZI",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Stories: create, edit, draft privacy, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid published story
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_pub").set(buildStoryPayload(ALICE_UID))
  );

  // Valid draft story
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_draft").set(
      buildStoryPayload(ALICE_UID, { visibility: "DRAFT", title: "Gizli Taslak" })
    )
  );

  // Reject extra @DocumentId 'id' field
  await assertFails(
    aliceDb.collection("stories").doc("story_bad_id").set(
      buildStoryPayload(ALICE_UID, { id: "story_bad_id" })
    )
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("stories").doc("story_future").set(
      buildStoryPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Draft private to author
  await assertSucceeds(aliceDb.collection("stories").doc("story_draft").get());
  await assertFails(bobDb.collection("stories").doc("story_draft").get());

  // Aligned queries succeed; unfiltered list fails
  await assertSucceeds(bobDb.collection("stories").where("visibility", "==", "PUBLISHED").get());
  await assertSucceeds(aliceDb.collection("stories").where("authorId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("stories").get());

  // Bob cannot edit or delete Alice's story
  await assertFails(bobDb.collection("stories").doc("story_pub").update({ title: "Çalındı" }));
  await assertFails(bobDb.collection("stories").doc("story_pub").delete());

  // Alice can edit her story without touching counters/createdAt
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_pub").update({
      title: "Sisli İskelede Son Vapur (Düzenlendi)",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Atomic like toggle batch enforces exists/existsAfter on likeCount", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_like").set(buildStoryPayload(ALICE_UID))
  );

  // Standalone counter spoof fails without like doc
  await assertFails(
    bobDb.collection("stories").doc("story_like").update({ likeCount: 1 })
  );

  // Valid atomic like batch succeeds
  const likeBatch = bobDb.batch();
  likeBatch.set(
    bobDb.collection("stories").doc("story_like").collection("likes").doc(BOB_UID),
    { userId: BOB_UID, createdAt: now }
  );
  likeBatch.update(bobDb.collection("stories").doc("story_like"), { likeCount: 1 });
  await assertSucceeds(likeBatch.commit());

  // Valid atomic unlike batch succeeds
  const unlikeBatch = bobDb.batch();
  unlikeBatch.delete(
    bobDb.collection("stories").doc("story_like").collection("likes").doc(BOB_UID)
  );
  unlikeBatch.update(bobDb.collection("stories").doc("story_like"), { likeCount: 0 });
  await assertSucceeds(unlikeBatch.commit());
});

test("Comments and bookmarks enforce ownership and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_c").set(buildStoryPayload(ALICE_UID))
  );

  // Valid comment add batch by Bob
  const cBatch = bobDb.batch();
  const cRef = bobDb.collection("stories").doc("story_c").collection("comments").doc("c1");
  cBatch.set(cRef, {
    storyId: "story_c",
    authorId: BOB_UID,
    authorName: "Ece Okur",
    text: "Harika bir atmosfer olmuş!",
    storyVisibility: "PUBLISHED",
    createdAt: now,
  });
  cBatch.update(bobDb.collection("stories").doc("story_c"), { commentCount: 1 });
  await assertSucceeds(cBatch.commit());

  // Aligned comment list succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_c").collection("comments").where("storyVisibility", "==", "PUBLISHED").get()
  );
  await assertFails(
    aliceDb.collection("stories").doc("story_c").collection("comments").get()
  );

  // Alice cannot delete Bob's comment
  await assertFails(
    aliceDb.collection("stories").doc("story_c").collection("comments").doc("c1").delete()
  );

  // Bookmarks strictly owner-isolated
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("bookmarks").doc("story_c").set({
      userId: BOB_UID,
      storyId: "story_c",
      title: "Sisli İskelede Son Vapur",
      summary: "Özet",
      authorName: "Deniz Yazar",
      category: "KURGU",
      coverTheme: "MYSTERY",
      readMinutes: 2,
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("bookmarks").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("bookmarks").get());
});
