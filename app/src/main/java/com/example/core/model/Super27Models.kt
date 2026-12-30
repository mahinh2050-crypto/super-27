package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val SYSTEM_CLAIM_DOC = "superAdminClaim"
const val COMMUNITY_MAIN_ID = "main"
const val MAX_REGULAR_ADMINS = 3

enum class UserRole { SUPER_ADMIN, ADMIN, MEMBER }
enum class AccountStatus { PENDING, APPROVED, REJECTED, SUSPENDED }
enum class MessageType { TEXT, IMAGE, VIDEO, DOCUMENT, ANNOUNCEMENT }
enum class CallMode { NONE, AUDIO, VIDEO, STAGE }
enum class CallRole { HOST, SPEAKER, LISTENER }
enum class VideoPlatform { YOUTUBE, FACEBOOK, LINK }
enum class ExamAttemptStatus { SUBMITTED, EVALUATED }
enum class NotifType { ANNOUNCEMENT, LESSON, PDF, EXAM, RESULT, ACCOUNT }

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val studentInfo: String = "",
    val avatarUrl: String = "",
    val role: String = UserRole.MEMBER.name,
    val status: String = AccountStatus.PENDING.name,
    val completedLessonIds: List<String> = emptyList(),
    val totalScore: Double = 0.0,
    val totalCorrect: Long = 0L,
    val totalAttempted: Long = 0L,
    val examsTaken: Long = 0L,
    val bestTimeSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: UserRole get() = safeEnum(role, UserRole.MEMBER)
    val parsedStatus: AccountStatus get() = safeEnum(status, AccountStatus.PENDING)
    val adminAccess: Boolean get() = parsedRole == UserRole.SUPER_ADMIN || parsedRole == UserRole.ADMIN
    val superAdminAccess: Boolean get() = parsedRole == UserRole.SUPER_ADMIN
    val approvedAccess: Boolean get() = parsedStatus == AccountStatus.APPROVED || adminAccess
}

@Keep
@IgnoreExtraProperties
data class UserPrivateInfo(
    @DocumentId val id: String = "",
    val email: String = "",
    val notifAnnouncements: Boolean = true,
    val notifLessons: Boolean = true,
    val notifExams: Boolean = true,
    val notifResults: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val role: String = UserRole.ADMIN.name,
    val displayName: String = "",
    val assignedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CommunityConfig(
    @DocumentId val id: String = COMMUNITY_MAIN_ID,
    val name: String = "SUPER 27",
    val tagline: String = "ONE COMMUNITY. ONE GROUP. ONE SSC MISSION.",
    val logoUrl: String = "",
    val pinnedAnnouncement: String = "",
    val activeCallRoom: String = "",
    val activeCallMode: String = CallMode.NONE.name,
    val activeCallHostUid: String = "",
    val stageSpeakers: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedCallMode: CallMode get() = safeEnum(activeCallMode, CallMode.NONE)
}

@Keep
@IgnoreExtraProperties
data class CommunityMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderAvatarUrl: String = "",
    val text: String = "",
    val messageType: String = MessageType.TEXT.name,
    val mediaUrl: String = "",
    val mediaLabel: String = "",
    val replyToId: String = "",
    val replyToSnippet: String = "",
    val reactions: Map<String, Long> = emptyMap(),
    val pinned: Boolean = false,
    val reportedBy: List<String> = emptyList(),
    val deletedByAdmin: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedType: MessageType get() = safeEnum(messageType, MessageType.TEXT)
}

@Keep
@IgnoreExtraProperties
data class CallParticipant(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val avatarUrl: String = "",
    val callRole: String = CallRole.LISTENER.name,
    val muted: Boolean = true,
    val cameraOn: Boolean = false,
    val handRaised: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: CallRole get() = safeEnum(callRole, CallRole.LISTENER)
}

@Keep
@IgnoreExtraProperties
data class Lesson(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val chapter: String = "",
    val topic: String = "",
    val description: String = "",
    val videoUrl: String = "",
    val platform: String = VideoPlatform.YOUTUBE.name,
    val thumbnailUrl: String = "",
    val published: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedPlatform: VideoPlatform get() = safeEnum(platform, VideoPlatform.LINK)
}

@Keep
@IgnoreExtraProperties
data class QuestionBankItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val chapter: String = "",
    val examCategory: String = "",
    val description: String = "",
    val pdfUrl: String = "",
    val fileSizeKb: Long = 0L,
    val pageCount: Long = 0L,
    val published: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Exam(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val description: String = "",
    val questionCount: Long = 0L,
    val marksPerQuestion: Double = 1.0,
    val negativeMark: Double = 0.25,
    val durationMinutes: Long = 20L,
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val published: Boolean = false,
    val resultsReleased: Boolean = false,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ExamQuestion(
    @DocumentId val id: String = "",
    val orderIndex: Long = 0L,
    val questionText: String = "",
    val options: List<String> = emptyList(),
    val marks: Double = 1.0,
)

@Keep
@IgnoreExtraProperties
data class ExamAnswerKey(
    @DocumentId val id: String = "",
    val correctIndex: Long = 0L,
    val explanation: String = "",
)

@Keep
@IgnoreExtraProperties
data class ExamAttempt(
    @DocumentId val id: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val subject: String = "",
    val userId: String = "",
    val userName: String = "",
    val userAvatarUrl: String = "",
    val answers: Map<String, Long> = emptyMap(),
    val totalQuestions: Long = 0L,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unansweredCount: Long = 0L,
    val score: Double = 0.0,
    val maxScore: Double = 0.0,
    val accuracyPercent: Double = 0.0,
    val timeTakenSeconds: Long = 0L,
    val status: String = ExamAttemptStatus.SUBMITTED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedStatus: ExamAttemptStatus get() = safeEnum(status, ExamAttemptStatus.SUBMITTED)
}

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val examId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userAvatarUrl: String = "",
    val score: Double = 0.0,
    val maxScore: Double = 0.0,
    val correctCount: Long = 0L,
    val totalQuestions: Long = 0L,
    val accuracyPercent: Double = 0.0,
    val timeTakenSeconds: Long = 0L,
    val rank: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val notifType: String = NotifType.ANNOUNCEMENT.name,
    val targetUid: String = "ALL",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val parsedType: NotifType get() = safeEnum(notifType, NotifType.ANNOUNCEMENT)
}

@Keep
@IgnoreExtraProperties
data class AdminLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
