package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppStrings
import com.example.core.model.Exam
import com.example.core.model.LeaderboardEntry
import com.example.core.model.NotificationItem
import com.example.core.model.UserPrivateInfo
import com.example.core.model.UserProfile
import com.example.core.notifications.Super27Notifier
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MetricBadge
import com.example.ui.components.PillTag
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.Super27Card
import com.example.ui.components.formatDuration
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.BronzeMedal
import com.example.ui.theme.DeepBlue
import com.example.ui.theme.GoldMedal
import com.example.ui.theme.SilverMedal
import com.example.ui.theme.SoftPinkDark
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.SuccessGreen

@Composable
fun LeaderboardScreen(
    members: List<UserProfile>,
    exams: List<Exam>,
    examEntries: List<LeaderboardEntry>,
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedExamId by remember(exams) { mutableStateOf(exams.firstOrNull { it.resultsReleased }?.id ?: exams.firstOrNull()?.id ?: "") }

    val overallRanked = remember(members) {
        members.filter { it.examsTaken > 0 }
            .sortedWith(
                compareByDescending<UserProfile> { it.totalScore }
                    .thenByDescending { it.totalCorrect }
                    .thenBy { if (it.bestTimeSeconds == 0L) Long.MAX_VALUE else it.bestTimeSeconds }
            )
    }

    val filteredExamEntries = remember(examEntries, selectedExamId) {
        examEntries.filter { it.examId == selectedExamId }
            .sortedWith(
                compareByDescending<LeaderboardEntry> { it.score }
                    .thenByDescending { it.correctCount }
                    .thenBy { it.timeTakenSeconds }
            )
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(
                    strings.leaderboardTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                )
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.overall) })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.examWise) })
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (selectedTab == 0) {
                if (overallRanked.isEmpty()) {
                    item { EmptyStateView(Icons.Rounded.EmojiEvents, strings.noLeaderboardYet) }
                } else {
                    itemsIndexed(overallRanked, key = { _, u -> u.userId }) { idx, user ->
                        val acc = if (user.totalAttempted > 0) ((user.totalCorrect * 100.0) / user.totalAttempted).toInt() else 0
                        RankRowCard(
                            rank = idx + 1,
                            name = user.displayName,
                            avatarUrl = user.avatarUrl,
                            subtitle = "${user.examsTaken} ${strings.examsDone} • ${acc}% ${strings.accuracy}",
                            scoreText = "${user.totalScore}",
                        )
                    }
                }
            } else {
                if (exams.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(exams, key = { it.id }) { exam ->
                                FilterChip(
                                    selected = selectedExamId == exam.id,
                                    onClick = { selectedExamId = exam.id },
                                    label = { Text(exam.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                }
                if (filteredExamEntries.isEmpty()) {
                    item { EmptyStateView(Icons.Rounded.EmojiEvents, strings.noLeaderboardYet) }
                } else {
                    itemsIndexed(filteredExamEntries, key = { _, e -> e.id }) { idx, entry ->
                        RankRowCard(
                            rank = idx + 1,
                            name = entry.userName,
                            avatarUrl = entry.userAvatarUrl,
                            subtitle = "${entry.correctCount}/${entry.totalQuestions} • ${entry.accuracyPercent}% • ${formatDuration(entry.timeTakenSeconds)}",
                            scoreText = "${entry.score}",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankRowCard(
    rank: Int,
    name: String,
    avatarUrl: String,
    subtitle: String,
    scoreText: String,
) {
    val badgeColor = when (rank) {
        1 -> GoldMedal
        2 -> SilverMedal
        3 -> BronzeMedal
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeText = if (rank <= 3) Color.White else MaterialTheme.colorScheme.onSurface
    Super27Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = badgeColor, modifier = Modifier.size(34.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text("#$rank", style = MaterialTheme.typography.labelLarge, color = badgeText, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(12.dp))
            MemberAvatar(name, avatarUrl, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(scoreText, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun NotificationsScreen(
    items: List<NotificationItem>,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar(title = strings.notifications, onBack = onBack)
        if (items.isEmpty()) {
            EmptyStateView(Icons.Rounded.Notifications, strings.noNotificationsYet)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items, key = { it.id }) { notif ->
                    Super27Card {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PillTag(notif.notifType)
                                Text(formatTimestamp(notif.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(notif.title, style = MaterialTheme.typography.titleMedium)
                            Text(notif.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    privateInfo: UserPrivateInfo?,
    language: AppLanguage,
    darkTheme: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onSaveProfile: (name: String, info: String, avatarUrl: String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var editing by remember { mutableStateOf(false) }
    var name by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var info by remember(profile.studentInfo) { mutableStateOf(profile.studentInfo) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(strings.profileTitle, style = MaterialTheme.typography.headlineSmall)
            IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("profile_settings_button")) {
                Icon(Icons.Rounded.Settings, contentDescription = strings.settingsTitle)
            }
        }

        Super27Card {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                MemberAvatar(profile.displayName, profile.avatarUrl, size = 78.dp)
                Spacer(Modifier.height(10.dp))
                Text(profile.displayName, style = MaterialTheme.typography.headlineSmall)
                if (!privateInfo?.email.isNullOrBlank()) {
                    Text(privateInfo?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (profile.studentInfo.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(profile.studentInfo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoleBadge(profile.parsedRole)
                    StatusPill(profile.parsedStatus)
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { editing = !editing }, modifier = Modifier.testTag("edit_profile_button")) {
                    Text(if (editing) strings.cancel else strings.editProfile)
                }
            }
        }

        if (editing) {
            Super27Card {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.fullName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = info, onValueChange = { info = it }, label = { Text(strings.studentInfoLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onSaveProfile(name, info, profile.avatarUrl); editing = false },
                        enabled = name.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) { Text(strings.save) }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricBadge(strings.lessonsDone, "${profile.completedLessonIds.size}", Icons.Rounded.School, DeepBlue, Modifier.weight(1f))
            MetricBadge(strings.examsDone, "${profile.examsTaken}", Icons.Rounded.Quiz, SoftPinkDark, Modifier.weight(1f))
        }
        MetricBadge(strings.totalPoints, "${profile.totalScore}", Icons.Rounded.EmojiEvents, SuccessGreen, Modifier.fillMaxWidth())

        Super27Card {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                        Icon(Icons.Rounded.Language, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(strings.language, style = MaterialTheme.typography.titleSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = { onLanguageChange(lang) },
                                label = { Text(lang.label) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (darkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(if (darkTheme) strings.darkMode else strings.lightMode, style = MaterialTheme.typography.titleSmall)
                    }
                    Switch(checked = darkTheme, onCheckedChange = onDarkThemeChange, modifier = Modifier.testTag("theme_switch"))
                }
            }
        }

        if (profile.adminAccess) {
            Button(
                onClick = onOpenAdmin,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_admin_button"),
            ) {
                Icon(Icons.Rounded.AdminPanelSettings, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.adminDashboard)
            }
        }

        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.signOut)
        }
    }
}

@Composable
fun SettingsScreen(
    privateInfo: UserPrivateInfo?,
    language: AppLanguage,
    darkTheme: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onSaveNotifPrefs: (a: Boolean, l: Boolean, e: Boolean, r: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var ann by remember(privateInfo) { mutableStateOf(privateInfo?.notifAnnouncements ?: true) }
    var les by remember(privateInfo) { mutableStateOf(privateInfo?.notifLessons ?: true) }
    var ex by remember(privateInfo) { mutableStateOf(privateInfo?.notifExams ?: true) }
    var res by remember(privateInfo) { mutableStateOf(privateInfo?.notifResults ?: true) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    var notifPermissionEnabled by remember {
        mutableStateOf(Super27Notifier.hasNotificationPermission(context))
    }
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                notifPermissionEnabled = Super27Notifier.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionEnabled = granted && Super27Notifier.hasNotificationPermission(context)
        if (!granted) {
            Super27Notifier.openNotificationSettings(context)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar(title = strings.settingsTitle, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Super27Card {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.language, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(selected = language == lang, onClick = { onLanguageChange(lang) }, label = { Text(lang.label) })
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(strings.theme + " (${if (darkTheme) strings.darkMode else strings.lightMode})", style = MaterialTheme.typography.titleMedium)
                        Switch(checked = darkTheme, onCheckedChange = onDarkThemeChange)
                    }
                }
            }

            Super27Card {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.systemNotifTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = strings.systemNotifBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PillTag(
                            text = if (notifPermissionEnabled) strings.systemNotifEnabled else strings.systemNotifEnable,
                            bg = if (notifPermissionEnabled) SuccessGreen.copy(alpha = 0.16f) else WarningAmber.copy(alpha = 0.18f),
                            fg = if (notifPermissionEnabled) SuccessGreen else WarningAmber,
                        )
                        OutlinedButton(
                            onClick = {
                                if (!notifPermissionEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    Super27Notifier.openNotificationSettings(context)
                                }
                            },
                            modifier = Modifier.testTag("enable_system_notif_button"),
                        ) {
                            Text(if (notifPermissionEnabled) strings.settingsTitle else strings.systemNotifEnable)
                        }
                    }
                }
            }

            Super27Card {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.notifPrefs, style = MaterialTheme.typography.titleMedium)
                    PrefRow(strings.notifAnnouncements, ann) { ann = it }
                    PrefRow(strings.notifLessons, les) { les = it }
                    PrefRow(strings.notifExams, ex) { ex = it }
                    PrefRow(strings.notifResults, res) { res = it }
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { onSaveNotifPrefs(ann, les, ex, res) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_notif_prefs_button"),
                    ) { Text(strings.save) }
                }
            }

            Super27Card {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(strings.appVersion, style = MaterialTheme.typography.titleSmall)
                    PillTag("v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                }
            }
        }
    }
}

@Composable
private fun PrefRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
