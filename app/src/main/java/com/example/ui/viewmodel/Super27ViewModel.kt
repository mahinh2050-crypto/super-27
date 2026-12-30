package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.LearningAndExamRepository
import com.example.core.data.Super27Repository
import com.example.core.firebase.unwrapFirestoreError
import com.example.core.model.AccountStatus
import com.example.core.model.AdminLog
import com.example.core.model.AdminRecord
import com.example.core.model.CallMode
import com.example.core.model.CallParticipant
import com.example.core.model.CommunityConfig
import com.example.core.model.CommunityMessage
import com.example.core.model.Exam
import com.example.core.model.ExamAnswerKey
import com.example.core.model.ExamAttempt
import com.example.core.model.ExamQuestion
import com.example.core.model.LeaderboardEntry
import com.example.core.model.Lesson
import com.example.core.model.MessageType
import com.example.core.model.NotifType
import com.example.core.model.NotificationItem
import com.example.core.model.QuestionBankItem
import com.example.core.model.UiState
import com.example.core.model.UserPrivateInfo
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.VideoPlatform
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class Super27ViewModel(
    private val coreRepo: Super27Repository,
    private val learnRepo: LearningAndExamRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isSendingMessage = MutableStateFlow(false)
    val isSendingMessage: StateFlow<Boolean> = _isSendingMessage.asStateFlow()

    private val _chatSendError = MutableStateFlow<String?>(null)
    val chatSendError: StateFlow<String?> = _chatSendError.asStateFlow()

    private val _messagesRetryTick = MutableStateFlow(0)

    private val _examQuestions = MutableStateFlow<UiState<List<ExamQuestion>>>(UiState.Success(emptyList()))
    val examQuestions: StateFlow<UiState<List<ExamQuestion>>> = _examQuestions.asStateFlow()

    private val _examAnswerKeys = MutableStateFlow<Map<String, ExamAnswerKey>>(emptyMap())
    val examAnswerKeys: StateFlow<Map<String, ExamAnswerKey>> = _examAnswerKeys.asStateFlow()

    private fun <T> Flow<T>.toSafeUiState(tag: String, initial: UiState<T> = UiState.Loading): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreErr == null && error is CancellationException) throw error
                val root = error.unwrapFirestoreError()
                Log.w("Super27VM", "Stream [$tag] error", root)
                emit(UiState.Error(root.message ?: "Failed to load $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = initial,
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        coreRepo.observeCurrentUser(currentUserId).toSafeUiState("profile")

    val privateInfoState: StateFlow<UiState<UserPrivateInfo?>> =
        coreRepo.observePrivateInfo(currentUserId).toSafeUiState("privateInfo")

    val communityState: StateFlow<UiState<CommunityConfig?>> =
        coreRepo.observeCommunityConfig().toSafeUiState("community")

    val superAdminClaimedState: StateFlow<UiState<Boolean>> =
        coreRepo.observeSuperAdminClaimed().toSafeUiState("superAdminClaimed")

    val isServerAdminState: StateFlow<UiState<Boolean>> =
        coreRepo.observeIsServerAdmin(currentUserId).toSafeUiState("isServerAdmin", UiState.Success(false))

    private val roleKeyFlow: Flow<Pair<Boolean, Boolean>> =
        profileState.map { state ->
            val profile = (state as? UiState.Success)?.data
            Pair(profile?.approvedAccess == true, profile?.adminAccess == true)
        }.distinctUntilChanged()

    val messagesState: StateFlow<UiState<List<CommunityMessage>>> =
        combine(roleKeyFlow, _messagesRetryTick) { (approved, _), _ -> approved }
            .flatMapLatest { approved ->
                if (!approved) flowOf(emptyList()) else learnRepo.observeMessages()
            }.toSafeUiState("messages")

    val callParticipantsState: StateFlow<UiState<List<CallParticipant>>> =
        roleKeyFlow.flatMapLatest { (approved, _) ->
            if (!approved) flowOf(emptyList()) else learnRepo.observeCallParticipants()
        }.toSafeUiState("callParticipants")

    val approvedMembersState: StateFlow<UiState<List<UserProfile>>> =
        roleKeyFlow.flatMapLatest { (approved, _) ->
            if (!approved) flowOf(emptyList()) else coreRepo.observeApprovedMembers()
        }.toSafeUiState("approvedMembers")

    val allUsersAdminState: StateFlow<UiState<List<UserProfile>>> =
        roleKeyFlow.flatMapLatest { (_, isAdmin) ->
            if (!isAdmin) flowOf(emptyList()) else coreRepo.observeAllUsersForAdmin()
        }.toSafeUiState("adminUsers")

    val adminsState: StateFlow<UiState<List<AdminRecord>>> =
        roleKeyFlow.flatMapLatest { (_, isAdmin) ->
            if (!isAdmin) flowOf(emptyList()) else coreRepo.observeAdmins()
        }.toSafeUiState("admins")

    val lessonsState: StateFlow<UiState<List<Lesson>>> =
        roleKeyFlow.flatMapLatest { (approved, isAdmin) ->
            if (!approved && !isAdmin) flowOf(emptyList()) else learnRepo.observeLessons(isAdmin)
        }.toSafeUiState("lessons")

    val pdfsState: StateFlow<UiState<List<QuestionBankItem>>> =
        roleKeyFlow.flatMapLatest { (approved, isAdmin) ->
            if (!approved && !isAdmin) flowOf(emptyList()) else learnRepo.observeQuestionBank(isAdmin)
        }.toSafeUiState("pdfs")

    val examsState: StateFlow<UiState<List<Exam>>> =
        roleKeyFlow.flatMapLatest { (approved, isAdmin) ->
            if (!approved && !isAdmin) flowOf(emptyList()) else learnRepo.observeExams(isAdmin)
        }.toSafeUiState("exams")

    val attemptsState: StateFlow<UiState<List<ExamAttempt>>> =
        roleKeyFlow.flatMapLatest { (approved, isAdmin) ->
            if (!approved && !isAdmin) flowOf(emptyList()) else learnRepo.observeMyAttempts(currentUserId, isAdmin)
        }.toSafeUiState("attempts")

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        roleKeyFlow.flatMapLatest { (approved, _) ->
            if (!approved) flowOf(emptyList()) else learnRepo.observeLeaderboard()
        }.toSafeUiState("leaderboard")

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> =
        roleKeyFlow.flatMapLatest { (approved, isAdmin) ->
            if (!approved && !isAdmin) flowOf(emptyList()) else coreRepo.observeNotifications(currentUserId, isAdmin)
        }.toSafeUiState("notifications")

    val adminLogsState: StateFlow<UiState<List<AdminLog>>> =
        roleKeyFlow.flatMapLatest { (_, isAdmin) ->
            if (!isAdmin) flowOf(emptyList()) else coreRepo.observeAdminLogs()
        }.toSafeUiState("adminLogs")

    init {
        refreshProfileBootstrap()
    }

    fun clearToast() { _toastMessage.value = null }
    fun showToast(msg: String) { _toastMessage.value = msg }

    fun refreshProfileBootstrap() {
        viewModelScope.launch {
            coreRepo.ensureUserProfileExists()
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Profile sync failed" }
        }
    }

    fun claimSuperAdmin(displayName: String, successMsg: String) {
        viewModelScope.launch {
            _isBusy.value = true
            coreRepo.claimSuperAdmin(displayName)
                .onSuccess { _toastMessage.value = successMsg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Claim failed" }
            _isBusy.value = false
        }
    }

    fun updateProfile(name: String, info: String, avatarUrl: String, successMsg: String) {
        viewModelScope.launch {
            _isBusy.value = true
            coreRepo.updateOwnProfile(name, info, avatarUrl)
                .onSuccess { _toastMessage.value = successMsg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Update failed" }
            _isBusy.value = false
        }
    }

    fun toggleLessonComplete(lessonId: String, currentlyCompleted: Boolean) {
        viewModelScope.launch {
            coreRepo.toggleLessonCompleted(lessonId, currentlyCompleted)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update progress" }
        }
    }

    fun saveNotifPrefs(email: String, a: Boolean, l: Boolean, e: Boolean, r: Boolean, successMsg: String) {
        viewModelScope.launch {
            coreRepo.updateNotificationPreferences(email, a, l, e, r)
                .onSuccess { _toastMessage.value = successMsg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Save failed" }
        }
    }

    fun clearChatSendError() { _chatSendError.value = null }

    fun retryObserveMessages() {
        _messagesRetryTick.value += 1
    }

    // Community chat actions
    fun sendMessage(
        sender: UserProfile,
        text: String,
        type: MessageType = MessageType.TEXT,
        mediaUrl: String = "",
        mediaLabel: String = "",
        replyTo: CommunityMessage? = null,
        pin: Boolean = false,
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        if (_isSendingMessage.value) return
        val serverAdmin = (isServerAdminState.value as? UiState.Success)?.data == true
        val safePin = pin && serverAdmin
        val safeType = if (type == MessageType.ANNOUNCEMENT && !serverAdmin) MessageType.TEXT else type
        viewModelScope.launch {
            _isSendingMessage.value = true
            _chatSendError.value = null
            val result = learnRepo.sendMessage(sender, text, safeType, mediaUrl, mediaLabel, replyTo, safePin)
            result.onFailure { error ->
                val root = error.unwrapFirestoreError()
                val friendlyMsg = if (root is FirebaseFirestoreException && root.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    "Message blocked: account approval or admin permission is required to post in SUPER 27."
                } else {
                    root.message ?: error.localizedMessage ?: "Failed to send message"
                }
                _chatSendError.value = friendlyMsg
                _toastMessage.value = friendlyMsg
            }
            _isSendingMessage.value = false
            onResult(result)
        }
    }

    fun reactToMessage(msg: CommunityMessage, emoji: String) {
        viewModelScope.launch {
            learnRepo.toggleReaction(msg, emoji)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Reaction failed" }
        }
    }

    fun reportMessage(msg: CommunityMessage, confirmedText: String) {
        viewModelScope.launch {
            learnRepo.reportMessage(msg)
                .onSuccess { _toastMessage.value = confirmedText }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Report failed" }
        }
    }

    fun setMessagePinned(msgId: String, pinned: Boolean) {
        viewModelScope.launch {
            learnRepo.setMessagePinned(msgId, pinned)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Action failed" }
        }
    }

    fun moderateDeleteMessage(msgId: String) {
        viewModelScope.launch {
            learnRepo.moderateDeleteMessage(msgId)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    // LiveKit call actions
    fun startOrStopCall(mode: CallMode, actor: UserProfile) {
        viewModelScope.launch {
            coreRepo.updateCallState(mode, actor)
                .onSuccess {
                    if (mode == CallMode.NONE) {
                        val parts = (callParticipantsState.value as? UiState.Success)?.data.orEmpty()
                        parts.forEach { learnRepo.leaveCall(it.uid) }
                    }
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Call state update failed" }
        }
    }

    fun joinCall(user: UserProfile, cameraOn: Boolean, callMode: CallMode, startMuted: Boolean) {
        viewModelScope.launch {
            learnRepo.joinCall(user, cameraOn, callMode, startMuted)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Unable to join call" }
        }
    }

    fun allowAllSpeakers() {
        val parts = (callParticipantsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            learnRepo.adminAllowAllSpeakers(parts)
                .onSuccess { _toastMessage.value = "All members can now speak" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Permission update failed" }
        }
    }

    fun updateMyCallControls(muted: Boolean, cameraOn: Boolean, handRaised: Boolean) {
        viewModelScope.launch {
            learnRepo.updateMyCallState(muted, cameraOn, handRaised)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Call control failed" }
        }
    }

    fun promoteSpeaker(targetUid: String, promote: Boolean) {
        viewModelScope.launch {
            learnRepo.adminPromoteSpeaker(targetUid, promote)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Permission update failed" }
        }
    }

    fun leaveCall() {
        viewModelScope.launch {
            learnRepo.leaveCall()
        }
    }

    // Exam loading & submission
    fun loadExamQuestions(examId: String, loadKeys: Boolean) {
        viewModelScope.launch {
            _examQuestions.value = UiState.Loading
            _examAnswerKeys.value = emptyMap()
            learnRepo.fetchExamQuestions(examId)
                .onSuccess { _examQuestions.value = UiState.Success(it) }
                .onFailure { _examQuestions.value = UiState.Error(it.localizedMessage ?: "Could not load questions") }
            if (loadKeys) {
                learnRepo.fetchAnswerKeys(examId)
                    .onSuccess { _examAnswerKeys.value = it }
            }
        }
    }

    fun submitExam(
        exam: Exam,
        student: UserProfile,
        answers: Map<String, Int>,
        elapsedSeconds: Long,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            learnRepo.submitExamAttempt(exam, student, answers, elapsedSeconds)
                .onSuccess { onDone() }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Submission failed" }
            _isBusy.value = false
        }
    }

    // Admin actions
    fun updateMemberStatus(target: UserProfile, status: AccountStatus, actor: UserProfile) {
        viewModelScope.launch {
            coreRepo.updateMemberStatus(target, status, actor)
                .onSuccess { _toastMessage.value = "${target.displayName} → ${status.name}" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Status update failed" }
        }
    }

    fun toggleAdminRole(target: UserProfile, makeAdmin: Boolean, actor: UserProfile) {
        val currentAdmins = (adminsState.value as? UiState.Success)?.data.orEmpty()
        val regularCount = currentAdmins.count { it.role == UserRole.ADMIN.name }
        viewModelScope.launch {
            coreRepo.setRegularAdminRole(target, makeAdmin, actor, regularCount)
                .onSuccess { _toastMessage.value = "Updated role for ${target.displayName}" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Role update failed" }
        }
    }

    fun addLesson(
        title: String, subject: String, chapter: String, topic: String,
        description: String, videoUrl: String, platform: VideoPlatform, published: Boolean, actor: UserProfile,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            learnRepo.saveLesson(title, subject, chapter, topic, description, videoUrl, platform, published)
                .onSuccess {
                    if (published) {
                        coreRepo.sendNotification("New Lesson: $title", "$subject • $chapter", NotifType.LESSON)
                    }
                    coreRepo.writeAdminLog(actor, "ADD_LESSON", "LESSON", subject, title)
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Could not save lesson" }
            _isBusy.value = false
        }
    }

    fun toggleLessonPublish(lesson: Lesson) {
        viewModelScope.launch {
            learnRepo.toggleLessonPublished(lesson.id, !lesson.published)
        }
    }

    fun deleteLesson(lessonId: String) {
        viewModelScope.launch { learnRepo.deleteLesson(lessonId) }
    }

    fun addPdf(
        title: String, subject: String, chapter: String, category: String,
        description: String, pdfUrl: String, pages: Long, published: Boolean, actor: UserProfile,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            learnRepo.savePdfItem(title, subject, chapter, category, description, pdfUrl, pages, published)
                .onSuccess {
                    if (published) {
                        coreRepo.sendNotification("New PDF: $title", "$subject • $chapter", NotifType.PDF)
                    }
                    coreRepo.writeAdminLog(actor, "ADD_PDF", "PDF", subject, title)
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Could not save PDF" }
            _isBusy.value = false
        }
    }

    fun deletePdf(docId: String) {
        viewModelScope.launch { learnRepo.deletePdfItem(docId) }
    }

    fun createExam(
        title: String, subject: String, description: String,
        marks: Double, negMark: Double, duration: Long, published: Boolean, actor: UserProfile,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            learnRepo.createExam(title, subject, description, marks, negMark, duration, published)
                .onSuccess { id ->
                    if (published) {
                        coreRepo.sendNotification("New Exam: $title", "$subject • $duration min", NotifType.EXAM)
                    }
                    coreRepo.writeAdminLog(actor, "CREATE_EXAM", "EXAM", id, title)
                    onCreated(id)
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Exam creation failed" }
            _isBusy.value = false
        }
    }

    fun addQuestion(
        exam: Exam, text: String, options: List<String>, correctIdx: Int, explanation: String,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            learnRepo.addExamQuestion(exam, text, options, correctIdx, explanation)
                .onSuccess {
                    _toastMessage.value = "Question added"
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to add question" }
        }
    }

    fun toggleExamPublish(exam: Exam) {
        viewModelScope.launch {
            learnRepo.toggleExamPublished(exam.id, !exam.published)
        }
    }

    fun evaluateAndRelease(exam: Exam, actor: UserProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            learnRepo.evaluateAndReleaseExam(exam)
                .onSuccess { count ->
                    coreRepo.sendNotification(
                        "Results Released: ${exam.title}",
                        "$count submission(s) ranked on the leaderboard.",
                        NotifType.RESULT,
                    )
                    coreRepo.writeAdminLog(actor, "RELEASE_RESULTS", "EXAM", exam.id, "Evaluated $count attempts")
                    _toastMessage.value = "Evaluated $count submission(s) & released results"
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Evaluation failed" }
            _isBusy.value = false
        }
    }

    fun sendAnnouncement(title: String, body: String, type: NotifType, actor: UserProfile, onDone: () -> Unit) {
        viewModelScope.launch {
            coreRepo.sendNotification(title, body, type)
                .onSuccess {
                    coreRepo.writeAdminLog(actor, "SEND_NOTIFICATION", "NOTIFICATION", type.name, title)
                    _toastMessage.value = "Notification posted"
                    onDone()
                }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to send alert" }
        }
    }

    fun saveBranding(name: String, tagline: String, pinned: String, logoUrl: String, actor: UserProfile, msg: String) {
        viewModelScope.launch {
            coreRepo.updateCommunityBranding(name, tagline, pinned, logoUrl, actor)
                .onSuccess { _toastMessage.value = msg }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to update branding" }
        }
    }
}
