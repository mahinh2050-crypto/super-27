package com.example.core.data

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.COMMUNITY_MAIN_ID
import com.example.core.model.CallMode
import com.example.core.model.CallParticipant
import com.example.core.model.CallRole
import com.example.core.model.CommunityMessage
import com.example.core.model.Exam
import com.example.core.model.ExamAnswerKey
import com.example.core.model.ExamAttempt
import com.example.core.model.ExamAttemptStatus
import com.example.core.model.ExamQuestion
import com.example.core.model.LeaderboardEntry
import com.example.core.model.Lesson
import com.example.core.model.MessageType
import com.example.core.model.QuestionBankItem
import com.example.core.model.UserProfile
import com.example.core.model.VideoPlatform
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class LearningAndExamRepository(private val db: FirebaseFirestore) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- Single-Group Community Chat: /community/main/messages ---
    fun observeMessages(): Flow<List<CommunityMessage>> =
        db.collection("community").document(COMMUNITY_MAIN_ID).collection("messages")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(CommunityMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } catch (_: Exception) {
                        null
                    }
                }.sortedWith(
                    compareBy<CommunityMessage> { msg ->
                        msg.createdAt?.seconds ?: Long.MAX_VALUE
                    }.thenBy { msg ->
                        msg.createdAt?.nanoseconds ?: Int.MAX_VALUE
                    }.thenBy { it.id }
                )
            }

    suspend fun sendMessage(
        sender: UserProfile,
        text: String,
        type: MessageType = MessageType.TEXT,
        mediaUrl: String = "",
        mediaLabel: String = "",
        replyTo: CommunityMessage? = null,
        pinAnnouncement: Boolean = false,
    ): Result<Unit> {
        val path = "community/$COMMUNITY_MAIN_ID/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(2000)
            if (cleanText.isBlank() && mediaLabel.isBlank()) {
                return Result.failure(IllegalArgumentException("Message cannot be empty"))
            }
            val allowAdminFormatting = pinAnnouncement && sender.adminAccess
            val finalType = when {
                type == MessageType.ANNOUNCEMENT && !allowAdminFormatting -> MessageType.TEXT
                else -> type
            }
            val safeSenderName = sender.displayName.trim().ifBlank {
                auth.currentUser?.displayName?.trim().takeUnless { it.isNullOrBlank() }
                    ?: auth.currentUser?.email?.substringBefore("@")
                    ?: "Member"
            }.take(80)
            val payload = mapOf(
                "senderUid" to uid,
                "senderName" to safeSenderName,
                "senderAvatarUrl" to sender.avatarUrl.trim().take(500),
                "text" to cleanText.ifBlank { mediaLabel.trim().take(160) },
                "messageType" to finalType.name,
                "mediaUrl" to mediaUrl.trim().take(500),
                "mediaLabel" to mediaLabel.trim().take(160),
                "replyToId" to (replyTo?.id ?: "").take(128),
                "replyToSnippet" to (replyTo?.text?.take(80) ?: "").take(160),
                "reactions" to emptyMap<String, Long>(),
                "pinned" to allowAdminFormatting,
                "reportedBy" to emptyList<String>(),
                "deletedByAdmin" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("community").document(COMMUNITY_MAIN_ID)
                .collection("messages").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(message: CommunityMessage, emoji: String): Result<Unit> {
        val path = "community/$COMMUNITY_MAIN_ID/messages/${message.id}"
        return try {
            requireUserId()
            val next = message.reactions.toMutableMap()
            val currentCount = next[emoji] ?: 0L
            next[emoji] = (currentCount + 1L).coerceAtMost(9999L)
            if (next.size > 12) return Result.failure(IllegalArgumentException("Reaction limit reached"))
            db.document(path).update(
                mapOf("reactions" to next, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reportMessage(message: CommunityMessage): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "community/$COMMUNITY_MAIN_ID/messages/${message.id}"
        return try {
            val next = (message.reportedBy + uid).distinct().take(100)
            db.document(path).update(
                mapOf("reportedBy" to next, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setMessagePinned(messageId: String, pinned: Boolean): Result<Unit> {
        val path = "community/$COMMUNITY_MAIN_ID/messages/$messageId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun moderateDeleteMessage(messageId: String): Result<Unit> {
        val path = "community/$COMMUNITY_MAIN_ID/messages/$messageId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "deletedByAdmin" to true,
                    "text" to "",
                    "pinned" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- LiveKit Group Call Roster: /community/main/callParticipants ---
    fun observeCallParticipants(): Flow<List<CallParticipant>> =
        db.collection("community").document(COMMUNITY_MAIN_ID).collection("callParticipants")
            .snapshots()
            .map { snap ->
                snap.toObjects(CallParticipant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<CallParticipant> {
                        when (it.parsedRole) {
                            CallRole.HOST -> 0
                            CallRole.SPEAKER -> 1
                            CallRole.LISTENER -> 2
                        }
                    }.thenByDescending { it.handRaised })
            }

    suspend fun joinCall(
        user: UserProfile,
        cameraOn: Boolean,
        callMode: CallMode = CallMode.AUDIO,
        startMuted: Boolean = false,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "community/$COMMUNITY_MAIN_ID/callParticipants/$uid"
        return try {
            val role = when {
                user.adminAccess -> CallRole.HOST
                callMode == CallMode.STAGE -> CallRole.LISTENER
                else -> CallRole.SPEAKER
            }
            val initialMuted = if (role == CallRole.LISTENER) true else startMuted
            db.document(path).set(
                mapOf(
                    "uid" to uid,
                    "displayName" to user.displayName.ifBlank { "Member" }.take(80),
                    "avatarUrl" to user.avatarUrl.take(500),
                    "callRole" to role.name,
                    "muted" to initialMuted,
                    "cameraOn" to cameraOn,
                    "handRaised" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMyCallState(muted: Boolean, cameraOn: Boolean, handRaised: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "community/$COMMUNITY_MAIN_ID/callParticipants/$uid"
        return try {
            db.document(path).update(
                mapOf(
                    "muted" to muted,
                    "cameraOn" to cameraOn,
                    "handRaised" to handRaised,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminPromoteSpeaker(targetUid: String, promote: Boolean): Result<Unit> {
        val path = "community/$COMMUNITY_MAIN_ID/callParticipants/$targetUid"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "callRole" to if (promote) CallRole.SPEAKER.name else CallRole.LISTENER.name,
                    "muted" to !promote,
                    "handRaised" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminAllowAllSpeakers(participants: List<CallParticipant>): Result<Unit> {
        val path = "community/$COMMUNITY_MAIN_ID/callParticipants"
        return try {
            requireUserId()
            val listeners = participants.filter { it.parsedRole == CallRole.LISTENER }
            if (listeners.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            listeners.forEach { member ->
                val ref = db.collection("community").document(COMMUNITY_MAIN_ID)
                    .collection("callParticipants").document(member.uid)
                batch.update(
                    ref,
                    mapOf(
                        "callRole" to CallRole.SPEAKER.name,
                        "muted" to false,
                        "handRaised" to false,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveCall(targetUid: String? = null): Result<Unit> {
        val uid = targetUid ?: try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "community/$COMMUNITY_MAIN_ID/callParticipants/$uid"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Learning Lessons ---
    fun observeLessons(isAdmin: Boolean): Flow<List<Lesson>> {
        val query = if (isAdmin) db.collection("lessons")
        else db.collection("lessons").whereEqualTo("published", true)
        return query.snapshots().map { snap ->
            snap.toObjects(Lesson::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

    suspend fun saveLesson(
        title: String,
        subject: String,
        chapter: String,
        topic: String,
        description: String,
        videoUrl: String,
        platform: VideoPlatform,
        published: Boolean,
    ): Result<Unit> {
        val path = "lessons"
        return try {
            val uid = requireUserId()
            db.collection("lessons").document().set(
                mapOf(
                    "title" to title.trim().take(140),
                    "subject" to subject.trim().take(60),
                    "chapter" to chapter.trim().take(80),
                    "topic" to topic.trim().take(100),
                    "description" to description.trim().take(1500),
                    "videoUrl" to videoUrl.trim().take(500),
                    "platform" to platform.name,
                    "thumbnailUrl" to "",
                    "published" to published,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLessonPublished(lessonId: String, published: Boolean): Result<Unit> {
        val path = "lessons/$lessonId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf("published" to published, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLesson(lessonId: String): Result<Unit> =
        deleteByPath("lessons/$lessonId")

    // --- PDF Question Bank ---
    fun observeQuestionBank(isAdmin: Boolean): Flow<List<QuestionBankItem>> {
        val query = if (isAdmin) db.collection("questionBank")
        else db.collection("questionBank").whereEqualTo("published", true)
        return query.snapshots().map { snap ->
            snap.toObjects(QuestionBankItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

    suspend fun savePdfItem(
        title: String,
        subject: String,
        chapter: String,
        examCategory: String,
        description: String,
        pdfUrl: String,
        pageCount: Long,
        published: Boolean,
    ): Result<Unit> {
        val path = "questionBank"
        return try {
            val uid = requireUserId()
            db.collection("questionBank").document().set(
                mapOf(
                    "title" to title.trim().take(140),
                    "subject" to subject.trim().take(60),
                    "chapter" to chapter.trim().take(80),
                    "examCategory" to examCategory.trim().ifBlank { "SSC Board" }.take(60),
                    "description" to description.trim().take(1000),
                    "pdfUrl" to pdfUrl.trim().take(500),
                    "fileSizeKb" to 0L,
                    "pageCount" to pageCount.coerceIn(0L, 2000L),
                    "published" to published,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePdfItem(docId: String): Result<Unit> =
        deleteByPath("questionBank/$docId")

    // --- MCQ Exams ---
    fun observeExams(isAdmin: Boolean): Flow<List<Exam>> {
        val query = if (isAdmin) db.collection("exams")
        else db.collection("exams").whereEqualTo("published", true)
        return query.snapshots().map { snap ->
            snap.toObjects(Exam::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.startTimeMs }
        }
    }

    fun observeMyAttempts(uid: String, isAdmin: Boolean): Flow<List<ExamAttempt>> {
        val query = if (isAdmin) db.collection("examAttempts")
        else db.collection("examAttempts").whereEqualTo("userId", uid)
        return query.snapshots().map { snap ->
            snap.toObjects(ExamAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> =
        db.collection("leaderboard")
            .snapshots()
            .map { snap ->
                snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<LeaderboardEntry> { it.score }
                            .thenByDescending { it.correctCount }
                            .thenBy { it.timeTakenSeconds }
                    )
            }

    suspend fun fetchExamQuestions(examId: String): Result<List<ExamQuestion>> {
        val path = "exams/$examId/questions"
        return try {
            val snap = db.collection("exams").document(examId).collection("questions").get().await()
            val list = snap.toObjects(ExamQuestion::class.java)
                .sortedBy { it.orderIndex }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAnswerKeys(examId: String): Result<Map<String, ExamAnswerKey>> {
        val path = "exams/$examId/answerKeys"
        return try {
            val snap = db.collection("exams").document(examId).collection("answerKeys").get().await()
            val map = snap.toObjects(ExamAnswerKey::class.java).associateBy { it.id }
            Result.success(map)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun createExam(
        title: String,
        subject: String,
        description: String,
        marksPerQuestion: Double,
        negativeMark: Double,
        durationMinutes: Long,
        published: Boolean,
    ): Result<String> {
        val path = "exams"
        return try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val docRef = db.collection("exams").document()
            docRef.set(
                mapOf(
                    "title" to title.trim().take(140),
                    "subject" to subject.trim().take(60),
                    "description" to description.trim().take(1000),
                    "questionCount" to 0L,
                    "marksPerQuestion" to marksPerQuestion.coerceIn(0.5, 20.0),
                    "negativeMark" to negativeMark.coerceIn(0.0, 10.0),
                    "durationMinutes" to durationMinutes.coerceIn(1L, 300L),
                    "startTimeMs" to now,
                    "endTimeMs" to now + 7L * 24L * 60L * 60L * 1000L,
                    "published" to published,
                    "resultsReleased" to false,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addExamQuestion(
        exam: Exam,
        questionText: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String,
    ): Result<Unit> {
        val path = "exams/${exam.id}/questions"
        return try {
            requireUserId()
            val cleanOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
            if (cleanOptions.size < 2) return Result.failure(IllegalArgumentException("Provide at least 2 options"))
            val safeCorrect = correctIndex.coerceIn(0, cleanOptions.lastIndex)
            val qRef = db.collection("exams").document(exam.id).collection("questions").document()
            val keyRef = db.collection("exams").document(exam.id).collection("answerKeys").document(qRef.id)

            val batch = db.batch()
            batch.set(
                qRef,
                mapOf(
                    "orderIndex" to exam.questionCount,
                    "questionText" to questionText.trim().take(1000),
                    "options" to cleanOptions,
                    "marks" to exam.marksPerQuestion,
                )
            )
            batch.set(
                keyRef,
                mapOf(
                    "correctIndex" to safeCorrect.toLong(),
                    "explanation" to explanation.trim().take(1000),
                )
            )
            batch.update(
                db.collection("exams").document(exam.id),
                mapOf(
                    "questionCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleExamPublished(examId: String, published: Boolean): Result<Unit> {
        val path = "exams/$examId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf("published" to published, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // Tamper-proof single submission (server/admin computes score!)
    suspend fun submitExamAttempt(
        exam: Exam,
        student: UserProfile,
        answers: Map<String, Int>,
        timeTakenSeconds: Long,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val attemptId = "${exam.id}_$uid"
        val path = "examAttempts/$attemptId"
        return try {
            val cleanAnswers = answers.mapValues { it.value.toLong() }
            val unanswered = (exam.questionCount - cleanAnswers.size).coerceAtLeast(0L)
            val maxScore = exam.questionCount * exam.marksPerQuestion
            db.collection("examAttempts").document(attemptId).set(
                mapOf(
                    "examId" to exam.id,
                    "examTitle" to exam.title.take(140),
                    "subject" to exam.subject.take(60),
                    "userId" to uid,
                    "userName" to student.displayName.ifBlank { "Student" }.take(80),
                    "userAvatarUrl" to student.avatarUrl.take(500),
                    "answers" to cleanAnswers,
                    "totalQuestions" to exam.questionCount,
                    "correctCount" to 0L,
                    "wrongCount" to 0L,
                    "unansweredCount" to unanswered,
                    "score" to 0.0,
                    "maxScore" to maxScore,
                    "accuracyPercent" to 0.0,
                    "timeTakenSeconds" to timeTakenSeconds.coerceIn(0L, 36000L),
                    "status" to ExamAttemptStatus.SUBMITTED.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // Admin/Trusted evaluation mirroring Cloud Functions evaluateExam logic
    suspend fun evaluateAndReleaseExam(exam: Exam): Result<Int> {
        val path = "exams/${exam.id}"
        return try {
            requireUserId()
            val keysSnap = db.collection("exams").document(exam.id).collection("answerKeys").get().await()
            val keys = keysSnap.toObjects(ExamAnswerKey::class.java).associateBy { it.id }
            val attemptsSnap = db.collection("examAttempts")
                .whereEqualTo("examId", exam.id).get().await()
            val attempts = attemptsSnap.toObjects(ExamAttempt::class.java)

            data class Scored(
                val attempt: ExamAttempt,
                val correct: Long,
                val wrong: Long,
                val unanswered: Long,
                val score: Double,
                val accuracy: Double,
            )

            val totalQ = keys.size.toLong().coerceAtLeast(exam.questionCount)
            val maxScore = totalQ * exam.marksPerQuestion

            val scoredList = attempts.map { attempt ->
                var correct = 0L
                var wrong = 0L
                attempt.answers.forEach { (qId, selected) ->
                    val key = keys[qId] ?: return@forEach
                    if (selected == key.correctIndex) correct++ else wrong++
                }
                val unanswered = (totalQ - (correct + wrong)).coerceAtLeast(0L)
                val rawScore = correct * exam.marksPerQuestion - wrong * exam.negativeMark
                val roundedScore = (rawScore * 100.0).roundToInt() / 100.0
                val accuracy = if (totalQ > 0L) ((correct.toDouble() / totalQ) * 1000.0).roundToInt() / 10.0 else 0.0
                Scored(attempt, correct, wrong, unanswered, roundedScore, accuracy)
            }.sortedWith(
                compareByDescending<Scored> { it.score }
                    .thenByDescending { it.correct }
                    .thenBy { it.attempt.timeTakenSeconds }
            )

            val batch = db.batch()
            scoredList.forEachIndexed { idx, s ->
                val attemptRef = db.collection("examAttempts").document(s.attempt.id)
                batch.update(
                    attemptRef,
                    mapOf(
                        "correctCount" to s.correct,
                        "wrongCount" to s.wrong,
                        "unansweredCount" to s.unanswered,
                        "score" to s.score,
                        "maxScore" to maxScore,
                        "accuracyPercent" to s.accuracy,
                        "status" to ExamAttemptStatus.EVALUATED.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                val lbRef = db.collection("leaderboard").document("${exam.id}_${s.attempt.userId}")
                batch.set(
                    lbRef,
                    mapOf(
                        "examId" to exam.id,
                        "userId" to s.attempt.userId,
                        "userName" to s.attempt.userName.take(80),
                        "userAvatarUrl" to s.attempt.userAvatarUrl.take(500),
                        "score" to s.score,
                        "maxScore" to maxScore,
                        "correctCount" to s.correct,
                        "totalQuestions" to totalQ,
                        "accuracyPercent" to s.accuracy,
                        "timeTakenSeconds" to s.attempt.timeTakenSeconds,
                        "rank" to (idx + 1).toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.update(
                db.collection("exams").document(exam.id),
                mapOf("resultsReleased" to true, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()

            // Recompute cumulative stats on affected user docs
            scoredList.forEach { s ->
                val userLbSnap = db.collection("leaderboard")
                    .whereEqualTo("userId", s.attempt.userId).get().await()
                val entries = userLbSnap.toObjects(LeaderboardEntry::class.java)
                val totalScore = entries.sumOf { it.score }
                val totalCorrect = entries.sumOf { it.correctCount }
                val totalAttempted = entries.sumOf { it.totalQuestions }
                val bestTime = entries.minOfOrNull { it.timeTakenSeconds } ?: 0L
                db.collection("users").document(s.attempt.userId).update(
                    mapOf(
                        "totalScore" to totalScore,
                        "totalCorrect" to totalCorrect,
                        "totalAttempted" to totalAttempted,
                        "examsTaken" to entries.size.toLong(),
                        "bestTimeSeconds" to bestTime,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            Result.success(scoredList.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteByPath(path: String): Result<Unit> = try {
        requireUserId()
        db.document(path).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, path)
        Result.failure(e)
    }
}
