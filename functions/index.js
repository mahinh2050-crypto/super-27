/**
 * SUPER 27 — Trusted Backend Cloud Functions
 *
 * Deploy with:
 *   firebase functions:secrets:set LIVEKIT_API_KEY
 *   firebase functions:secrets:set LIVEKIT_API_SECRET
 *   firebase functions:secrets:set LIVEKIT_URL
 *   firebase deploy --only functions
 */
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { defineSecret } = require("firebase-functions/params");
const admin = require("firebase-admin");
const { AccessToken } = require("livekit-server-sdk");

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-super27-9a9958ed-e7a6-4b9b-9f51-320c0d0c5b16";
const db = admin.firestore();
db.settings({ databaseId: DATABASE_ID });

const LIVEKIT_API_KEY = defineSecret("LIVEKIT_API_KEY");
const LIVEKIT_API_SECRET = defineSecret("LIVEKIT_API_SECRET");
const LIVEKIT_URL = defineSecret("LIVEKIT_URL");

async function assertApprovedMember(uid) {
  if (!uid) throw new HttpsError("unauthenticated", "Sign in required.");
  const snap = await db.collection("users").doc(uid).get();
  if (!snap.exists) throw new HttpsError("permission-denied", "Profile not found.");
  const data = snap.data();
  if (data.status !== "APPROVED" && data.role !== "ADMIN" && data.role !== "SUPER_ADMIN") {
    throw new HttpsError("permission-denied", "Account is not approved.");
  }
  return data;
}

/**
 * 1. Short-lived LiveKit WebRTC access token issuer (never exposes secrets to client).
 */
exports.mintLiveKitToken = onCall(
  { secrets: [LIVEKIT_API_KEY, LIVEKIT_API_SECRET, LIVEKIT_URL] },
  async (request) => {
    const uid = request.auth?.uid;
    const profile = await assertApprovedMember(uid);
    const roomName = "super27-main";
    const isAdmin = profile.role === "ADMIN" || profile.role === "SUPER_ADMIN";

    const token = new AccessToken(
      LIVEKIT_API_KEY.value(),
      LIVEKIT_API_SECRET.value(),
      {
        identity: uid,
        name: profile.displayName || "Member",
        ttl: "1h",
      }
    );
    token.addGrant({
      room: roomName,
      roomJoin: true,
      canPublish: isAdmin || request.data?.speaker === true,
      canSubscribe: true,
      canPublishData: true,
    });
    return {
      url: LIVEKIT_URL.value(),
      room: roomName,
      token: await token.toJwt(),
    };
  }
);

/**
 * 2. Server-side MCQ exam scoring & leaderboard ranking with tie-breaking:
 *    1) Higher score  2) More correct answers  3) Faster valid completion time
 */
exports.evaluateExamResults = onCall(async (request) => {
  const uid = request.auth?.uid;
  const actor = await assertApprovedMember(uid);
  if (actor.role !== "ADMIN" && actor.role !== "SUPER_ADMIN") {
    throw new HttpsError("permission-denied", "Admin access required.");
  }
  const examId = String(request.data?.examId || "").trim();
  if (!examId) throw new HttpsError("invalid-argument", "examId is required.");

  const examRef = db.collection("exams").doc(examId);
  const examSnap = await examRef.get();
  if (!examSnap.exists) throw new HttpsError("not-found", "Exam not found.");
  const exam = examSnap.data();

  const keysSnap = await examRef.collection("answerKeys").get();
  const keys = {};
  keysSnap.forEach((doc) => {
    keys[doc.id] = doc.data();
  });

  const attemptsSnap = await db.collection("examAttempts").where("examId", "==", examId).get();
  const totalQ = Math.max(keysSnap.size, Number(exam.questionCount || 0));
  const maxScore = totalQ * Number(exam.marksPerQuestion || 1);
  const negMark = Number(exam.negativeMark || 0);
  const marksPerQ = Number(exam.marksPerQuestion || 1);

  const scored = attemptsSnap.docs.map((doc) => {
    const attempt = doc.data();
    let correct = 0;
    let wrong = 0;
    const answers = attempt.answers || {};
    for (const [qId, selected] of Object.entries(answers)) {
      if (!(qId in keys)) continue;
      if (Number(selected) === Number(keys[qId].correctIndex)) correct++;
      else wrong++;
    }
    const unanswered = Math.max(0, totalQ - (correct + wrong));
    const score = Math.round((correct * marksPerQ - wrong * negMark) * 100) / 100;
    const accuracyPercent = totalQ > 0 ? Math.round((correct / totalQ) * 1000) / 10 : 0;
    return { ref: doc.ref, attempt, correct, wrong, unanswered, score, accuracyPercent };
  });

  scored.sort((a, b) => {
    if (b.score !== a.score) return b.score - a.score;
    if (b.correct !== a.correct) return b.correct - a.correct;
    return (a.attempt.timeTakenSeconds || 0) - (b.attempt.timeTakenSeconds || 0);
  });

  const batch = db.batch();
  scored.forEach((s, index) => {
    batch.update(s.ref, {
      correctCount: s.correct,
      wrongCount: s.wrong,
      unansweredCount: s.unanswered,
      score: s.score,
      maxScore,
      accuracyPercent: s.accuracyPercent,
      status: "EVALUATED",
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    const lbRef = db.collection("leaderboard").doc(`${examId}_${s.attempt.userId}`);
    batch.set(lbRef, {
      examId,
      userId: s.attempt.userId,
      userName: s.attempt.userName,
      userAvatarUrl: s.attempt.userAvatarUrl || "",
      score: s.score,
      maxScore,
      correctCount: s.correct,
      totalQuestions: totalQ,
      accuracyPercent: s.accuracyPercent,
      timeTakenSeconds: s.attempt.timeTakenSeconds || 0,
      rank: index + 1,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  });

  batch.update(examRef, {
    resultsReleased: true,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  await batch.commit();
  return { evaluatedCount: scored.length };
});

/**
 * 3. Push notifications on new announcement / lesson / PDF / exam / result.
 */
exports.sendFcmOnNotification = onDocumentCreated(
  { document: "notifications/{notifId}", database: DATABASE_ID },
  async (event) => {
    const data = event.data?.data();
    if (!data) return;
    const topic = data.targetUid === "ALL" ? "super27_all" : `user_${data.targetUid}`;
    await admin.messaging().send({
      topic,
      notification: {
        title: String(data.title || "SUPER 27"),
        body: String(data.body || ""),
      },
      data: {
        notifType: String(data.notifType || "ANNOUNCEMENT"),
      },
    });
  }
);

/**
 * 4. Notify user when admin changes account status (Approved / Rejected / Suspended).
 */
exports.onAccountStatusChange = onDocumentUpdated(
  { document: "users/{userId}", database: DATABASE_ID },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after || before.status === after.status) return;
    await admin.messaging().send({
      topic: `user_${event.params.userId}`,
      notification: {
        title: `Account ${after.status}`,
        body:
          after.status === "APPROVED"
            ? "Welcome to SUPER 27! You now have full community access."
            : `Your SUPER 27 status is now ${after.status}.`,
      },
    });
  }
);

/**
 * 5. Scheduled reminder for exams starting in the next 30 minutes.
 */
exports.scheduledExamReminder = onSchedule("every 15 minutes", async () => {
  const now = Date.now();
  const soon = now + 30 * 60 * 1000;
  const snap = await db
    .collection("exams")
    .where("published", "==", true)
    .where("startTimeMs", ">=", now)
    .where("startTimeMs", "<=", soon)
    .get();

  for (const doc of snap.docs) {
    const exam = doc.data();
    await admin.messaging().send({
      topic: "super27_all",
      notification: {
        title: `Exam Starting Soon: ${exam.title}`,
        body: `${exam.subject} • ${exam.durationMinutes} min`,
      },
    });
  }
});
