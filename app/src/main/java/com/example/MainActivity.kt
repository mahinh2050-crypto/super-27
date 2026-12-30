package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.auth.performSignOut
import com.example.core.data.LearningAndExamRepository
import com.example.core.data.Super27Repository
import com.example.core.localization.AppLanguage
import com.example.core.localization.BanglaStrings
import com.example.core.localization.EnglishStrings
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.PreferencesManager
import com.example.core.model.CallMode
import com.example.core.model.Exam
import com.example.core.model.Lesson
import com.example.core.model.NotifType
import com.example.core.model.QuestionBankItem
import com.example.core.model.UiState
import com.example.core.model.UserProfile
import com.example.core.notifications.Super27Notifier
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingCenter
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.ApprovalGateScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommunityChatScreen
import com.example.ui.screens.ExamInstructionsScreen
import com.example.ui.screens.ExamResultScreen
import com.example.ui.screens.GroupCallScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LearnHubScreen
import com.example.ui.screens.LessonDetailScreen
import com.example.ui.screens.McqExamScreen
import com.example.ui.screens.MemberListScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PdfViewerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.Super27Theme
import com.example.ui.viewmodel.Super27ViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MainTab(val tag: String, val icon: ImageVector) {
    HOME("nav_home", Icons.Rounded.Home),
    COMMUNITY("nav_community", Icons.Rounded.ChatBubble),
    LEARN("nav_learn", Icons.Rounded.School),
    LEADERBOARD("nav_leaderboard", Icons.Rounded.EmojiEvents),
    PROFILE("nav_profile", Icons.Rounded.Person),
}

private sealed interface SubScreen {
    data object None : SubScreen
    data object Members : SubScreen
    data object GroupCall : SubScreen
    data object Notifications : SubScreen
    data object Settings : SubScreen
    data object Admin : SubScreen
    data class LessonDetail(val lesson: Lesson) : SubScreen
    data class PdfViewer(val title: String, val remoteUrl: String?, val localUri: Uri?, val description: String = "") : SubScreen
    data class ExamInstructions(val exam: Exam) : SubScreen
    data class McqExam(val exam: Exam) : SubScreen
    data class ExamResult(val exam: Exam) : SubScreen
}

class MainActivity : ComponentActivity() {
    private val pendingOpenTarget = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Super27Notifier.ensureChannels(this)
        pendingOpenTarget.value = intent?.getStringExtra(Super27Notifier.EXTRA_OPEN_TARGET)
        setContent {
            val context = LocalContext.current
            val prefs = remember { PreferencesManager(context.applicationContext) }
            val scope = rememberCoroutineScope()

            val language by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
            val savedDarkTheme by prefs.darkThemeFlow.collectAsStateWithLifecycle(initialValue = null)
            val darkTheme = savedDarkTheme ?: isSystemInDarkTheme()
            val strings = if (language == AppLanguage.BANGLA) BanglaStrings else EnglishStrings
            val openTarget by pendingOpenTarget

            CompositionLocalProvider(LocalAppStrings provides strings) {
                Super27Theme(darkTheme = darkTheme, isBangla = strings.isBangla) {
                    Super27Root(
                        language = language,
                        darkTheme = darkTheme,
                        openTarget = openTarget,
                        onOpenTargetConsumed = { pendingOpenTarget.value = null },
                        onLanguageChange = { lang -> scope.launch { prefs.setLanguage(lang) } },
                        onDarkThemeChange = { enabled -> scope.launch { prefs.setDarkTheme(enabled) } },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(Super27Notifier.EXTRA_OPEN_TARGET)?.let {
            pendingOpenTarget.value = it
        }
    }
}

@Composable
private fun Super27Root(
    language: AppLanguage,
    darkTheme: Boolean,
    openTarget: String?,
    onOpenTargetConsumed: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
) {
    var splashDone by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    when {
        !splashDone -> SplashScreen(onFinished = { splashDone = true })
        currentUser == null -> AuthScreen(
            language = language,
            onLanguageChange = onLanguageChange,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
        else -> {
            val uid = currentUser!!.uid
            key(uid) {
                val vm: Super27ViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            Super27ViewModel(
                                coreRepo = Super27Repository(db),
                                learnRepo = LearningAndExamRepository(db),
                                currentUserId = uid,
                            )
                        }
                    },
                )
                AuthenticatedShell(
                    vm = vm,
                    language = language,
                    darkTheme = darkTheme,
                    openTarget = openTarget,
                    onOpenTargetConsumed = onOpenTargetConsumed,
                    onLanguageChange = onLanguageChange,
                    onDarkThemeChange = onDarkThemeChange,
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedShell(
    vm: Super27ViewModel,
    language: AppLanguage,
    darkTheme: Boolean,
    openTarget: String?,
    onOpenTargetConsumed: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val privateInfoState by vm.privateInfoState.collectAsStateWithLifecycle()
    val communityState by vm.communityState.collectAsStateWithLifecycle()
    val superAdminClaimedState by vm.superAdminClaimedState.collectAsStateWithLifecycle()
    val isServerAdminState by vm.isServerAdminState.collectAsStateWithLifecycle()
    val messagesState by vm.messagesState.collectAsStateWithLifecycle()
    val isSendingMessage by vm.isSendingMessage.collectAsStateWithLifecycle()
    val chatSendError by vm.chatSendError.collectAsStateWithLifecycle()
    val callParticipantsState by vm.callParticipantsState.collectAsStateWithLifecycle()
    val membersState by vm.approvedMembersState.collectAsStateWithLifecycle()
    val allUsersAdminState by vm.allUsersAdminState.collectAsStateWithLifecycle()
    val lessonsState by vm.lessonsState.collectAsStateWithLifecycle()
    val pdfsState by vm.pdfsState.collectAsStateWithLifecycle()
    val examsState by vm.examsState.collectAsStateWithLifecycle()
    val attemptsState by vm.attemptsState.collectAsStateWithLifecycle()
    val leaderboardState by vm.leaderboardState.collectAsStateWithLifecycle()
    val notificationsState by vm.notificationsState.collectAsStateWithLifecycle()
    val adminLogsState by vm.adminLogsState.collectAsStateWithLifecycle()
    val examQuestionsState by vm.examQuestions.collectAsStateWithLifecycle()
    val answerKeys by vm.examAnswerKeys.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val toast by vm.toastMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var learnInitialTab by remember { mutableIntStateOf(0) }
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }
    var askedNotifPerm by remember { mutableStateOf(false) }
    var seenNotifIds by remember { mutableStateOf<Set<String>?>(null) }
    var seenMessageIds by remember { mutableStateOf<Set<String>?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            vm.showToast(strings.systemNotifDenied)
        }
    }

    LaunchedEffect(openTarget) {
        when (openTarget) {
            Super27Notifier.TARGET_COMMUNITY -> {
                subScreen = SubScreen.None
                currentTab = MainTab.COMMUNITY
                onOpenTargetConsumed()
            }
            Super27Notifier.TARGET_NOTIFICATIONS -> {
                subScreen = SubScreen.Notifications
                onOpenTargetConsumed()
            }
        }
    }

    LaunchedEffect(toast) {
        toast?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearToast()
        }
    }

    val doSignOut = {
        performSignOut(credentialManager, scope)
    }

    when (val pState = profileState) {
        UiState.Loading -> LoadingCenter(Modifier.fillMaxSize())
        is UiState.Error -> ErrorStateView(pState.message, onRetry = { vm.refreshProfileBootstrap() }, modifier = Modifier.fillMaxSize())
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                LoadingCenter(Modifier.fillMaxSize())
            } else if (!profile.approvedAccess) {
                val canClaimSuperAdmin = (superAdminClaimedState as? UiState.Success)?.data == false
                ApprovalGateScreen(
                    profile = profile,
                    isBusy = isBusy,
                    canClaimSuperAdmin = canClaimSuperAdmin,
                    snackbarHostState = snackbarHostState,
                    onClaimSuperAdmin = { displayName ->
                        vm.claimSuperAdmin(displayName, strings.claimSuperAdminSuccess)
                    },
                    onUpdateDetails = { name, info -> vm.updateProfile(name, info, profile.avatarUrl, strings.savedSuccess) },
                    onRefresh = { vm.refreshProfileBootstrap() },
                    onSignOut = doSignOut,
                )
            } else {
                val community = (communityState as? UiState.Success)?.data
                val privateInfo = (privateInfoState as? UiState.Success)?.data
                val isServerAdmin = (isServerAdminState as? UiState.Success)?.data == true
                val callParticipants = (callParticipantsState as? UiState.Success)?.data.orEmpty()
                val members = (membersState as? UiState.Success)?.data.orEmpty()
                val allUsersAdmin = (allUsersAdminState as? UiState.Success)?.data.orEmpty()
                val lessons = (lessonsState as? UiState.Success)?.data.orEmpty()
                val pdfs = (pdfsState as? UiState.Success)?.data.orEmpty()
                val exams = (examsState as? UiState.Success)?.data.orEmpty()
                val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
                val leaderboard = (leaderboardState as? UiState.Success)?.data.orEmpty()
                val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
                val adminLogs = (adminLogsState as? UiState.Success)?.data.orEmpty()

                LaunchedEffect(Unit) {
                    if (!askedNotifPerm &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !Super27Notifier.hasNotificationPermission(context)
                    ) {
                        askedNotifPerm = true
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                LaunchedEffect(notificationsState, privateInfo) {
                    val state = notificationsState
                    if (state is UiState.Success) {
                        val currentIds = state.data.map { it.id }.toSet()
                        val prev = seenNotifIds
                        if (prev != null) {
                            state.data
                                .filter { it.id !in prev && it.createdBy != profile.userId }
                                .forEach { item ->
                                    val allowed = when (item.parsedType) {
                                        NotifType.ANNOUNCEMENT, NotifType.ACCOUNT -> privateInfo?.notifAnnouncements ?: true
                                        NotifType.LESSON, NotifType.PDF -> privateInfo?.notifLessons ?: true
                                        NotifType.EXAM -> privateInfo?.notifExams ?: true
                                        NotifType.RESULT -> privateInfo?.notifResults ?: true
                                    }
                                    if (allowed && subScreen != SubScreen.Notifications) {
                                        Super27Notifier.postNotification(
                                            context = context,
                                            notificationKey = "notif_${item.id}",
                                            title = item.title,
                                            body = item.body,
                                            isChatMessage = false,
                                        )
                                    }
                                }
                        }
                        seenNotifIds = currentIds
                    }
                }

                LaunchedEffect(messagesState, currentTab, subScreen) {
                    val state = messagesState
                    if (state is UiState.Success) {
                        val currentIds = state.data.map { it.id }.toSet()
                        val prev = seenMessageIds
                        val viewingChat = currentTab == MainTab.COMMUNITY && subScreen == SubScreen.None
                        if (prev != null && !viewingChat) {
                            state.data
                                .filter { it.id !in prev && it.senderUid != profile.userId && !it.deletedByAdmin }
                                .takeLast(3)
                                .forEach { msg ->
                                    Super27Notifier.postNotification(
                                        context = context,
                                        notificationKey = "msg_${msg.id}",
                                        title = "${strings.newMessageNotifPrefix} ${msg.senderName}",
                                        body = msg.text.ifBlank { msg.mediaLabel },
                                        isChatMessage = true,
                                    )
                                }
                        }
                        seenMessageIds = currentIds
                    }
                }

                if (subScreen != SubScreen.None) {
                    BackHandler { subScreen = SubScreen.None }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                    val hideBottomBarForKeyboard = isImeVisible && currentTab == MainTab.COMMUNITY && subScreen == SubScreen.None
                    val useRail = maxWidth >= 600.dp && subScreen == SubScreen.None
                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail && subScreen == SubScreen.None && !hideBottomBarForKeyboard) {
                                NavigationBar {
                                    MainTab.entries.forEach { tab ->
                                        NavigationBarItem(
                                            selected = currentTab == tab,
                                            onClick = { currentTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tabLabel(tab, strings)) },
                                            label = {
                                                Text(
                                                    text = tabLabel(tab, strings),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            modifier = Modifier.testTag(tab.tag),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail {
                                    MainTab.entries.forEach { tab ->
                                        NavigationRailItem(
                                            selected = currentTab == tab,
                                            onClick = { currentTab = tab },
                                            icon = { Icon(tab.icon, contentDescription = tabLabel(tab, strings)) },
                                            label = {
                                                Text(
                                                    text = tabLabel(tab, strings),
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            modifier = Modifier.testTag("${tab.tag}_rail"),
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                when (val sub = subScreen) {
                                    SubScreen.None -> when (currentTab) {
                                        MainTab.HOME -> HomeScreen(
                                            profile = profile,
                                            community = community,
                                            memberCount = members.size,
                                            lessons = lessons,
                                            pdfs = pdfs,
                                            exams = exams,
                                            unreadAlerts = notifications.size,
                                            onOpenCommunity = { currentTab = MainTab.COMMUNITY },
                                            onOpenCall = { subScreen = SubScreen.GroupCall },
                                            onOpenMembers = { subScreen = SubScreen.Members },
                                            onOpenLearn = { learnInitialTab = 0; currentTab = MainTab.LEARN },
                                            onOpenPdfBank = { learnInitialTab = 1; currentTab = MainTab.LEARN },
                                            onOpenExams = { learnInitialTab = 2; currentTab = MainTab.LEARN },
                                            onOpenNotifications = { subScreen = SubScreen.Notifications },
                                            onOpenAdmin = { subScreen = SubScreen.Admin },
                                            onSelectLesson = { subScreen = SubScreen.LessonDetail(it) },
                                            onSelectExam = { subScreen = SubScreen.ExamInstructions(it) },
                                        )
                                        MainTab.COMMUNITY -> CommunityChatScreen(
                                            profile = profile,
                                            community = community,
                                            messagesState = messagesState,
                                            isSending = isSendingMessage,
                                            sendError = chatSendError,
                                            canPinMessages = isServerAdmin,
                                            onDismissSendError = { vm.clearChatSendError() },
                                            onRetryMessages = { vm.retryObserveMessages() },
                                            onSendMessage = { text, type, label, reply, pin, onResult ->
                                                vm.sendMessage(profile, text, type, "", label, reply, pin, onResult)
                                            },
                                            onReact = { msg, emoji -> vm.reactToMessage(msg, emoji) },
                                            onReport = { msg -> vm.reportMessage(msg, strings.messageReported) },
                                            onTogglePin = { msg -> vm.setMessagePinned(msg.id, !msg.pinned) },
                                            onAdminDelete = { msg -> vm.moderateDeleteMessage(msg.id) },
                                            onOpenCall = { subScreen = SubScreen.GroupCall },
                                            onOpenMembers = { subScreen = SubScreen.Members },
                                            onShowNotice = { vm.showToast(it) },
                                        )
                                        MainTab.LEARN -> LearnHubScreen(
                                            initialTab = learnInitialTab,
                                            profile = profile,
                                            lessons = lessons,
                                            pdfs = pdfs,
                                            exams = exams,
                                            attempts = attempts,
                                            onSelectLesson = { subScreen = SubScreen.LessonDetail(it) },
                                            onSelectPdf = { pdf: QuestionBankItem ->
                                                subScreen = SubScreen.PdfViewer(pdf.title, pdf.pdfUrl, null, pdf.description)
                                            },
                                            onSelectExam = { subScreen = SubScreen.ExamInstructions(it) },
                                            onOpenLocalPdf = { uri ->
                                                subScreen = SubScreen.PdfViewer("Local PDF", null, uri)
                                            },
                                        )
                                        MainTab.LEADERBOARD -> LeaderboardScreen(
                                            members = members,
                                            exams = exams,
                                            examEntries = leaderboard,
                                        )
                                        MainTab.PROFILE -> ProfileScreen(
                                            profile = profile,
                                            privateInfo = privateInfo,
                                            language = language,
                                            darkTheme = darkTheme,
                                            onLanguageChange = onLanguageChange,
                                            onDarkThemeChange = onDarkThemeChange,
                                            onSaveProfile = { n, i, a -> vm.updateProfile(n, i, a, strings.savedSuccess) },
                                            onOpenSettings = { subScreen = SubScreen.Settings },
                                            onOpenAdmin = { subScreen = SubScreen.Admin },
                                            onSignOut = doSignOut,
                                        )
                                    }
                                    SubScreen.Members -> MemberListScreen(members = members, onBack = { subScreen = SubScreen.None })
                                    SubScreen.GroupCall -> GroupCallScreen(
                                        profile = profile,
                                        community = community,
                                        participants = callParticipants,
                                        onStartCallMode = { vm.startOrStopCall(it, profile) },
                                        onJoinCall = { cam, startMuted ->
                                            vm.joinCall(
                                                user = profile,
                                                cameraOn = cam,
                                                callMode = community?.parsedCallMode ?: CallMode.AUDIO,
                                                startMuted = startMuted,
                                            )
                                        },
                                        onUpdateControls = { m, c, h -> vm.updateMyCallControls(m, c, h) },
                                        onPromoteSpeaker = { uid, p -> vm.promoteSpeaker(uid, p) },
                                        onAllowAllSpeakers = { vm.allowAllSpeakers() },
                                        onLeaveCall = { vm.leaveCall() },
                                        onShowNotice = { vm.showToast(it) },
                                        onBack = { subScreen = SubScreen.None },
                                    )
                                    SubScreen.Notifications -> NotificationsScreen(items = notifications, onBack = { subScreen = SubScreen.None })
                                    SubScreen.Settings -> SettingsScreen(
                                        privateInfo = privateInfo,
                                        language = language,
                                        darkTheme = darkTheme,
                                        onLanguageChange = onLanguageChange,
                                        onDarkThemeChange = onDarkThemeChange,
                                        onSaveNotifPrefs = { a, l, e, r ->
                                            vm.saveNotifPrefs(privateInfo?.email.orEmpty(), a, l, e, r, strings.savedSuccess)
                                        },
                                        onBack = { subScreen = SubScreen.None },
                                    )
                                    SubScreen.Admin -> AdminDashboardScreen(
                                        actor = profile,
                                        community = community,
                                        allUsers = allUsersAdmin,
                                        lessons = lessons,
                                        pdfs = pdfs,
                                        exams = exams,
                                        logs = adminLogs,
                                        isBusy = isBusy,
                                        onUpdateStatus = { u, st -> vm.updateMemberStatus(u, st, profile) },
                                        onToggleAdminRole = { u, mk -> vm.toggleAdminRole(u, mk, profile) },
                                        onAddLesson = { t, s, ch, tp, d, u, p, pub, done ->
                                            vm.addLesson(t, s, ch, tp, d, u, p, pub, profile, done)
                                        },
                                        onToggleLessonPublish = { vm.toggleLessonPublish(it) },
                                        onDeleteLesson = { vm.deleteLesson(it) },
                                        onAddPdf = { t, s, ch, cat, d, u, pg, pub, done ->
                                            vm.addPdf(t, s, ch, cat, d, u, pg, pub, profile, done)
                                        },
                                        onDeletePdf = { vm.deletePdf(it) },
                                        onCreateExam = { t, s, d, mk, neg, dur, pub, done ->
                                            vm.createExam(t, s, d, mk, neg, dur, pub, profile, done)
                                        },
                                        onAddQuestion = { ex, q, opts, c, exp, done ->
                                            vm.addQuestion(ex, q, opts, c, exp, done)
                                        },
                                        onToggleExamPublish = { vm.toggleExamPublish(it) },
                                        onEvaluateExam = { vm.evaluateAndRelease(it, profile) },
                                        onSendNotification = { t, b, tp, done -> vm.sendAnnouncement(t, b, tp, profile, done) },
                                        onSaveBranding = { n, tg, pin, logo -> vm.saveBranding(n, tg, pin, logo, profile, strings.savedSuccess) },
                                        onBack = { subScreen = SubScreen.None },
                                    )
                                    is SubScreen.LessonDetail -> LessonDetailScreen(
                                        lesson = sub.lesson,
                                        completed = sub.lesson.id in profile.completedLessonIds,
                                        onToggleComplete = {
                                            vm.toggleLessonComplete(sub.lesson.id, sub.lesson.id in profile.completedLessonIds)
                                        },
                                        onBack = { subScreen = SubScreen.None },
                                    )
                                    is SubScreen.PdfViewer -> PdfViewerScreen(
                                        title = sub.title,
                                        remoteUrl = sub.remoteUrl,
                                        localUri = sub.localUri,
                                        description = sub.description,
                                        onBack = { subScreen = SubScreen.None },
                                    )
                                    is SubScreen.ExamInstructions -> {
                                        val existing = attempts.firstOrNull { it.examId == sub.exam.id && it.userId == profile.userId }
                                        ExamInstructionsScreen(
                                            exam = sub.exam,
                                            existingAttempt = existing,
                                            onStartExam = {
                                                vm.loadExamQuestions(sub.exam.id, loadKeys = false)
                                                subScreen = SubScreen.McqExam(sub.exam)
                                            },
                                            onViewResult = {
                                                vm.loadExamQuestions(sub.exam.id, loadKeys = sub.exam.resultsReleased || profile.adminAccess)
                                                subScreen = SubScreen.ExamResult(sub.exam)
                                            },
                                            onBack = { subScreen = SubScreen.None },
                                        )
                                    }
                                    is SubScreen.McqExam -> McqExamScreen(
                                        exam = sub.exam,
                                        questionsState = examQuestionsState,
                                        isBusy = isBusy,
                                        onRetry = { vm.loadExamQuestions(sub.exam.id, loadKeys = false) },
                                        onSubmitExam = { answers, elapsed ->
                                            vm.submitExam(sub.exam, profile, answers, elapsed) {
                                                subScreen = SubScreen.ExamResult(sub.exam)
                                            }
                                        },
                                        onBack = { subScreen = SubScreen.None },
                                    )
                                    is SubScreen.ExamResult -> {
                                        val attempt = attempts.firstOrNull { it.examId == sub.exam.id && it.userId == profile.userId }
                                        if (attempt != null) {
                                            val qs = (examQuestionsState as? UiState.Success)?.data.orEmpty()
                                            ExamResultScreen(
                                                exam = sub.exam,
                                                attempt = attempt,
                                                questions = qs,
                                                answerKeys = answerKeys,
                                                isAdmin = profile.adminAccess,
                                                onBack = { subScreen = SubScreen.None },
                                            )
                                        } else {
                                            LoadingCenter()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tabLabel(tab: MainTab, strings: com.example.core.localization.Super27Strings): String = when (tab) {
    MainTab.HOME -> strings.navHome
    MainTab.COMMUNITY -> strings.navCommunity
    MainTab.LEARN -> strings.navLearn
    MainTab.LEADERBOARD -> strings.navLeaderboard
    MainTab.PROFILE -> strings.navProfile
}
