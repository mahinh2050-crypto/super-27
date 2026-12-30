const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_super";
const ADMIN_EMAIL = "founder@example.com";
const SECOND_EMAIL = "second@example.com";
const MEMBER_UID = "member_approved";
const PENDING_UID = "member_pending";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedUsers() {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(MEMBER_UID).set({
      userId: MEMBER_UID,
      displayName: "Rahim Ahmed",
      studentInfo: "SSC 2027 • Science",
      role: "MEMBER",
      status: "APPROVED",
      completedLessonIds: [],
      totalScore: 0,
      totalCorrect: 0,
      totalAttempted: 0,
      examsTaken: 0,
      bestTimeSeconds: 0,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(PENDING_UID).set({
      userId: PENDING_UID,
      displayName: "Karim Mia",
      role: "MEMBER",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(PENDING_UID).collection("private").doc("info").set({
      email: "karim@example.com",
      notifAnnouncements: true,
      notifLessons: true,
      notifExams: true,
      notifResults: true,
      updatedAt: now,
    });
  });
}

test("Unauthenticated users cannot read or write community data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("community").doc("main").get());
  await assertFails(unauth.collection("lessons").get());
  await assertFails(unauth.collection("users").doc(MEMBER_UID).get());
});

test("Self-registration forbids self-admin or self-approval", async () => {
  const now = new Date(Date.now() - 2000);
  const userDb = testEnv.authenticatedContext("new_user_1", {
    email: "student@example.com",
    email_verified: true,
  }).firestore();

  await assertFails(
    userDb.collection("users").doc("new_user_1").set({
      userId: "new_user_1",
      displayName: "Sneaky Student",
      role: "ADMIN",
      status: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    userDb.collection("users").doc("new_user_1").set({
      userId: "new_user_1",
      displayName: "Honest Student",
      role: "MEMBER",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Pending member cannot read or send messages in community/main", async () => {
  await seedUsers();
  const now = new Date(Date.now() - 2000);
  const pendingDb = testEnv.authenticatedContext(PENDING_UID).firestore();

  await assertFails(
    pendingDb.collection("community").doc("main").collection("messages").get()
  );
  await assertFails(
    pendingDb.collection("community").doc("main").collection("messages").doc("m1").set({
      senderUid: PENDING_UID,
      senderName: "Karim Mia",
      text: "Hello",
      messageType: "TEXT",
      pinned: false,
      deletedByAdmin: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Approved member can chat in community/main and cannot create another group", async () => {
  await seedUsers();
  const now = new Date(Date.now() - 2000);
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();

  await assertSucceeds(
    memberDb.collection("community").doc("main").collection("messages").doc("m1").set({
      senderUid: MEMBER_UID,
      senderName: "Rahim Ahmed",
      text: "Assalamu Alaikum! Ready for Physics quiz?",
      messageType: "TEXT",
      pinned: false,
      deletedByAdmin: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("community").doc("other_group").collection("messages").doc("m1").set({
      senderUid: MEMBER_UID,
      senderName: "Rahim Ahmed",
      text: "Secret group",
      messageType: "TEXT",
      pinned: false,
      deletedByAdmin: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("PII private/info is blocked from other approved members", async () => {
  await seedUsers();
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  await assertFails(
    memberDb.collection("users").doc(PENDING_UID).collection("private").doc("info").get()
  );
});

test("Answer keys remain hidden until resultsReleased is true", async () => {
  await seedUsers();
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("exams").doc("exam1").set({
      title: "Physics Ch 1",
      subject: "Physics",
      questionCount: 1,
      marksPerQuestion: 1,
      negativeMark: 0.25,
      durationMinutes: 15,
      startTimeMs: Date.now() - 60000,
      endTimeMs: Date.now() + 600000,
      published: true,
      resultsReleased: false,
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("exams").doc("exam1").collection("answerKeys").doc("q1").set({
      correctIndex: 2,
      explanation: "Because F = ma",
    });
  });

  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  await assertFails(
    memberDb.collection("exams").doc("exam1").collection("answerKeys").doc("q1").get()
  );

  // Seed claimed Super Admin record so admin can release results
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("system").doc("superAdminClaim").set({
      uid: ADMIN_UID,
      email: ADMIN_EMAIL,
      claimedAt: now,
    });
    await db.collection("admins").doc(ADMIN_UID).set({
      role: "SUPER_ADMIN",
      displayName: "Founder Admin",
      assignedBy: ADMIN_UID,
      createdAt: now,
    });
  });

  // Release results -> read now succeeds
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    adminDb.collection("exams").doc("exam1").update({
      resultsReleased: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    memberDb.collection("exams").doc("exam1").collection("answerKeys").doc("q1").get()
  );
});

test("One-time atomic Super Admin claim succeeds once and blocks subsequent or unverified claims", async () => {
  const now = new Date(Date.now() - 2000);

  // Unverified user cannot claim
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const spoofBatch = spoofDb.batch();
  spoofBatch.set(spoofDb.collection("system").doc("superAdminClaim"), {
    uid: "spoof_uid",
    email: ADMIN_EMAIL,
    claimedAt: now,
  });
  spoofBatch.set(spoofDb.collection("admins").doc("spoof_uid"), {
    role: "SUPER_ADMIN",
    displayName: "Spoof",
    assignedBy: "spoof_uid",
    createdAt: now,
  });
  await assertFails(spoofBatch.commit());

  // First verified user claims Super Admin atomically
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const claimBatch = adminDb.batch();
  claimBatch.set(adminDb.collection("system").doc("superAdminClaim"), {
    uid: ADMIN_UID,
    email: ADMIN_EMAIL,
    claimedAt: now,
  });
  claimBatch.set(adminDb.collection("admins").doc(ADMIN_UID), {
    role: "SUPER_ADMIN",
    displayName: "Founder Admin",
    assignedBy: ADMIN_UID,
    createdAt: now,
  });
  claimBatch.set(adminDb.collection("users").doc(ADMIN_UID), {
    userId: ADMIN_UID,
    displayName: "Founder Admin",
    role: "SUPER_ADMIN",
    status: "APPROVED",
    createdAt: now,
    updatedAt: now,
  });
  claimBatch.set(adminDb.collection("community").doc("main"), {
    name: "SUPER 27",
    tagline: "ONE COMMUNITY. ONE GROUP. ONE SSC MISSION.",
    activeCallMode: "NONE",
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(claimBatch.commit());

  // Second verified user cannot claim or overwrite/delete the lock
  const secondDb = testEnv.authenticatedContext("second_uid", {
    email: SECOND_EMAIL,
    email_verified: true,
  }).firestore();
  const secondBatch = secondDb.batch();
  secondBatch.set(secondDb.collection("system").doc("superAdminClaim"), {
    uid: "second_uid",
    email: SECOND_EMAIL,
    claimedAt: now,
  });
  secondBatch.set(secondDb.collection("admins").doc("second_uid"), {
    role: "SUPER_ADMIN",
    displayName: "Hijacker",
    assignedBy: "second_uid",
    createdAt: now,
  });
  await assertFails(secondBatch.commit());
  await assertFails(secondDb.collection("system").doc("superAdminClaim").delete());
  await assertFails(
    adminDb.collection("system").doc("superAdminClaim").update({ email: SECOND_EMAIL })
  );
});

test("Email spoofing without email_verified does not grant admin access", async () => {
  const now = new Date(Date.now() - 2000);
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("adminLogs").doc("log1").set({
      actorUid: "spoof_uid",
      actorName: "Fake",
      action: "TEST",
      targetType: "USER",
      targetId: "x",
      details: "Spoof",
      createdAt: now,
    })
  );
});

test("Approved member can join callParticipants as SPEAKER but cannot claim HOST", async () => {
  await seedUsers();
  const now = new Date(Date.now() - 2000);
  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const callRef = memberDb.collection("community").doc("main").collection("callParticipants").doc(MEMBER_UID);

  await assertFails(
    callRef.set({
      uid: MEMBER_UID,
      displayName: "Rahim Ahmed",
      callRole: "HOST",
      muted: false,
      cameraOn: false,
      handRaised: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    callRef.set({
      uid: MEMBER_UID,
      displayName: "Rahim Ahmed",
      callRole: "SPEAKER",
      muted: false,
      cameraOn: false,
      handRaised: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

