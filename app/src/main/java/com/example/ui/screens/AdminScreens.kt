package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.model.AccountStatus
import com.example.core.model.AdminLog
import com.example.core.model.CommunityConfig
import com.example.core.model.Exam
import com.example.core.model.Lesson
import com.example.core.model.NotifType
import com.example.core.model.QuestionBankItem
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.VideoPlatform
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MetricBadge
import com.example.ui.components.PillTag
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.Super27Card
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftPinkDark
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

enum class AdminSection {
    OVERVIEW, MEMBERS, LESSONS, PDFS, EXAMS, NOTIFICATIONS, BRANDING, LOGS
}

@Composable
fun AdminDashboardScreen(
    actor: UserProfile,
    community: CommunityConfig?,
    allUsers: List<UserProfile>,
    lessons: List<Lesson>,
    pdfs: List<QuestionBankItem>,
    exams: List<Exam>,
    logs: List<AdminLog>,
    isBusy: Boolean,
    onUpdateStatus: (UserProfile, AccountStatus) -> Unit,
    onToggleAdminRole: (UserProfile, Boolean) -> Unit,
    onAddLesson: (String, String, String, String, String, String, VideoPlatform, Boolean, () -> Unit) -> Unit,
    onToggleLessonPublish: (Lesson) -> Unit,
    onDeleteLesson: (String) -> Unit,
    onAddPdf: (String, String, String, String, String, String, Long, Boolean, () -> Unit) -> Unit,
    onDeletePdf: (String) -> Unit,
    onCreateExam: (String, String, String, Double, Double, Long, Boolean, (String) -> Unit) -> Unit,
    onAddQuestion: (Exam, String, List<String>, Int, String, () -> Unit) -> Unit,
    onToggleExamPublish: (Exam) -> Unit,
    onEvaluateExam: (Exam) -> Unit,
    onSendNotification: (String, String, NotifType, () -> Unit) -> Unit,
    onSaveBranding: (String, String, String, String) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var section by remember { mutableStateOf(AdminSection.OVERVIEW) }

    val approvedCount = allUsers.count { it.parsedStatus == AccountStatus.APPROVED }
    val pendingCount = allUsers.count { it.parsedStatus == AccountStatus.PENDING }

    val topTitle = when (section) {
        AdminSection.OVERVIEW -> strings.adminDashboard
        AdminSection.MEMBERS -> strings.members
        AdminSection.LESSONS -> strings.lessonsTab
        AdminSection.PDFS -> strings.pdfsTab
        AdminSection.EXAMS -> strings.examsTab
        AdminSection.NOTIFICATIONS -> strings.notifications
        AdminSection.BRANDING -> strings.brandingSettings
        AdminSection.LOGS -> strings.activityLogs
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar(
            title = topTitle,
            subtitle = actor.parsedRole.name.replace("_", " "),
            onBack = { if (section == AdminSection.OVERVIEW) onBack() else section = AdminSection.OVERVIEW },
        )

        when (section) {
            AdminSection.OVERVIEW -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricBadge(strings.approvedMembers, "$approvedCount", Icons.Rounded.Group, DeepBlue, Modifier.weight(1f))
                            MetricBadge(strings.pendingRequests, "$pendingCount", Icons.Rounded.HourglassTop, WarningAmber, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MetricBadge(strings.publishedLessons, "${lessons.size}", Icons.Rounded.PlayCircle, SkyBlue, Modifier.weight(1f))
                            MetricBadge(strings.totalPdfs, "${pdfs.size}", Icons.Rounded.Description, SoftPinkDark, Modifier.weight(1f))
                        }
                    }
                    item {
                        AdminMenuCard(strings.members + " & Approvals ($pendingCount)", Icons.Rounded.Group, DeepBlue) { section = AdminSection.MEMBERS }
                        Spacer(Modifier.height(8.dp))
                        AdminMenuCard(strings.lessonsTab + " (${lessons.size})", Icons.Rounded.PlayCircle, SkyBlue) { section = AdminSection.LESSONS }
                        Spacer(Modifier.height(8.dp))
                        AdminMenuCard(strings.questionBank + " (${pdfs.size})", Icons.Rounded.Description, SoftPinkDark) { section = AdminSection.PDFS }
                        Spacer(Modifier.height(8.dp))
                        AdminMenuCard(strings.examsTab + " (${exams.size})", Icons.Rounded.Quiz, SuccessGreen) { section = AdminSection.EXAMS }
                        Spacer(Modifier.height(8.dp))
                        AdminMenuCard(strings.sendNotification, Icons.Rounded.Campaign, WarningAmber) { section = AdminSection.NOTIFICATIONS }
                        Spacer(Modifier.height(8.dp))
                        AdminMenuCard(strings.brandingSettings, Icons.Rounded.Palette, DeepBlue) { section = AdminSection.BRANDING }
                        Spacer(Modifier.height(8.dp))
                        AdminMenuCard(strings.activityLogs, Icons.Rounded.History, MaterialTheme.colorScheme.onSurfaceVariant) { section = AdminSection.LOGS }
                    }
                }
            }
            AdminSection.MEMBERS -> AdminMembersSection(actor, allUsers, onUpdateStatus, onToggleAdminRole)
            AdminSection.LESSONS -> AdminLessonsSection(lessons, isBusy, onAddLesson, onToggleLessonPublish, onDeleteLesson)
            AdminSection.PDFS -> AdminPdfsSection(pdfs, isBusy, onAddPdf, onDeletePdf)
            AdminSection.EXAMS -> AdminExamBuilderSection(exams, isBusy, onCreateExam, onAddQuestion, onToggleExamPublish, onEvaluateExam)
            AdminSection.NOTIFICATIONS -> AdminNotificationsSection(onSendNotification)
            AdminSection.BRANDING -> AdminBrandingSection(community, onSaveBranding)
            AdminSection.LOGS -> AdminLogsSection(logs)
        }
    }
}

@Composable
private fun AdminMenuCard(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Super27Card(onClick = onClick, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = tint.copy(alpha = 0.14f), modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp)) }
            }
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun AdminMembersSection(
    actor: UserProfile,
    users: List<UserProfile>,
    onUpdateStatus: (UserProfile, AccountStatus) -> Unit,
    onToggleAdminRole: (UserProfile, Boolean) -> Unit,
) {
    val strings = LocalAppStrings.current
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text(strings.adminLimitNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(users, key = { it.userId }) { user ->
            Super27Card {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MemberAvatar(user.displayName, user.avatarUrl, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (user.studentInfo.isNotBlank()) {
                                Text(user.studentInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            RoleBadge(user.parsedRole)
                            StatusPill(user.parsedStatus)
                        }
                    }
                    if (user.parsedRole != UserRole.SUPER_ADMIN) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (user.parsedStatus != AccountStatus.APPROVED) {
                                Button(
                                    onClick = { onUpdateStatus(user, AccountStatus.APPROVED) },
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                    modifier = Modifier.weight(1f),
                                ) { Text(strings.approve) }
                            }
                            if (user.parsedStatus == AccountStatus.PENDING) {
                                OutlinedButton(
                                    onClick = { onUpdateStatus(user, AccountStatus.REJECTED) },
                                    modifier = Modifier.weight(1f),
                                ) { Text(strings.reject, color = DangerRed) }
                            } else if (user.parsedStatus == AccountStatus.APPROVED) {
                                OutlinedButton(
                                    onClick = { onUpdateStatus(user, AccountStatus.SUSPENDED) },
                                    modifier = Modifier.weight(1f),
                                ) { Text(strings.suspend, color = DangerRed) }
                            } else {
                                Button(
                                    onClick = { onUpdateStatus(user, AccountStatus.APPROVED) },
                                    modifier = Modifier.weight(1f),
                                ) { Text(strings.restore) }
                            }
                        }
                        if (actor.superAdminAccess && user.parsedStatus == AccountStatus.APPROVED) {
                            OutlinedButton(
                                onClick = { onToggleAdminRole(user, user.parsedRole != UserRole.ADMIN) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (user.parsedRole == UserRole.ADMIN) strings.removeAdmin else strings.makeAdmin)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminLessonsSection(
    lessons: List<Lesson>,
    isBusy: Boolean,
    onAddLesson: (String, String, String, String, String, String, VideoPlatform, Boolean, () -> Unit) -> Unit,
    onTogglePublish: (Lesson) -> Unit,
    onDeleteLesson: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("Physics") }
    var chapter by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf(VideoPlatform.YOUTUBE) }
    var published by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Super27Card {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.addLesson, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("admin_lesson_title"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(subject, { subject = it }, label = { Text(strings.subject) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(chapter, { chapter = it }, label = { Text(strings.chapter) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(topic, { topic = it }, label = { Text(strings.topic) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(videoUrl, { videoUrl = it }, label = { Text("YouTube / Facebook URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VideoPlatform.entries.forEach { p ->
                            FilterChip(selected = platform == p, onClick = { platform = p }, label = { Text(p.name) })
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.publish)
                        Switch(published, { published = it })
                    }
                    Button(
                        onClick = {
                            onAddLesson(title, subject, chapter, topic, description, videoUrl, platform, published) {
                                title = ""; chapter = ""; topic = ""; description = ""; videoUrl = ""
                            }
                        },
                        enabled = !isBusy && title.isNotBlank() && chapter.isNotBlank() && videoUrl.startsWith("http"),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.save)
                    }
                }
            }
        }
        items(lessons, key = { it.id }) { lesson ->
            Super27Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(lesson.title, style = MaterialTheme.typography.titleSmall)
                        Text("${lesson.subject} • ${lesson.chapter}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButtonOrChip(if (lesson.published) strings.unpublish else strings.publish) { onTogglePublish(lesson) }
                    IconButton(onClick = { onDeleteLesson(lesson.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = DangerRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPdfsSection(
    pdfs: List<QuestionBankItem>,
    isBusy: Boolean,
    onAddPdf: (String, String, String, String, String, String, Long, Boolean, () -> Unit) -> Unit,
    onDeletePdf: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("Math") }
    var chapter by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("SSC Board") }
    var description by remember { mutableStateOf("") }
    var pdfUrl by remember { mutableStateOf("") }
    var pages by remember { mutableStateOf("10") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Super27Card {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.addPdf, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(title, { title = it }, label = { Text("PDF Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(subject, { subject = it }, label = { Text(strings.subject) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(chapter, { chapter = it }, label = { Text(strings.chapter) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(pages, { pages = it.filter(Char::isDigit) }, label = { Text("Pages") }, singleLine = true, modifier = Modifier.weight(0.6f))
                    }
                    OutlinedTextField(pdfUrl, { pdfUrl = it }, label = { Text("Hosted HTTPS PDF URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onAddPdf(title, subject, chapter, category, description, pdfUrl, pages.toLongOrNull() ?: 0L, true) {
                                title = ""; chapter = ""; description = ""; pdfUrl = ""
                            }
                        },
                        enabled = !isBusy && title.isNotBlank() && chapter.isNotBlank() && pdfUrl.startsWith("http"),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) { Text(strings.save) }
                }
            }
        }
        items(pdfs, key = { it.id }) { pdf ->
            Super27Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pdf.title, style = MaterialTheme.typography.titleSmall)
                        Text("${pdf.subject} • ${pdf.chapter} • ${pdf.examCategory}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDeletePdf(pdf.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.delete, tint = DangerRed)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminNotificationsSection(
    onSendNotification: (String, String, NotifType, () -> Unit) -> Unit,
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(NotifType.ANNOUNCEMENT) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Super27Card {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.sendNotification, style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = {
                        title = strings.updateAlertTitleDefault
                        body = strings.updateAlertBodyDefault
                        type = NotifType.ANNOUNCEMENT
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_prepare_update_alert"),
                ) {
                    Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.sendUpdateAlert)
                }
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(body, { body = it }, label = { Text("Message") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(NotifType.ANNOUNCEMENT, NotifType.EXAM, NotifType.LESSON).forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.name) })
                    }
                }
                Button(
                    onClick = {
                        onSendNotification(title, body, type) { title = ""; body = "" }
                    },
                    enabled = title.isNotBlank() && body.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_send_notification_button"),
                ) { Text(strings.send) }
            }
        }
    }
}

@Composable
private fun AdminBrandingSection(
    community: CommunityConfig?,
    onSaveBranding: (String, String, String, String) -> Unit,
) {
    val strings = LocalAppStrings.current
    var name by remember(community) { mutableStateOf(community?.name ?: "SUPER 27") }
    var tagline by remember(community) { mutableStateOf(community?.tagline ?: strings.tagline) }
    var pinned by remember(community) { mutableStateOf(community?.pinnedAnnouncement ?: "") }
    var logoUrl by remember(community) { mutableStateOf(community?.logoUrl ?: "") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Super27Card {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.brandingSettings, style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(name, { name = it }, label = { Text(strings.communityName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(tagline, { tagline = it }, label = { Text("Tagline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(pinned, { pinned = it }, label = { Text(strings.announcementText) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(logoUrl, { logoUrl = it }, label = { Text("Logo URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = { onSaveBranding(name, tagline, pinned, logoUrl) },
                    enabled = name.trim().length >= 2,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text(strings.save) }
            }
        }
    }
}

@Composable
private fun AdminLogsSection(logs: List<AdminLog>) {
    val strings = LocalAppStrings.current
    if (logs.isEmpty()) {
        EmptyStateView(Icons.Rounded.History, strings.noLogsYet)
    } else {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(logs, key = { it.id }) { log ->
                Super27Card(contentPadding = 12.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            PillTag(log.action)
                            Text(formatTimestamp(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${log.actorName} • ${log.targetType}", style = MaterialTheme.typography.titleSmall)
                        if (log.details.isNotBlank()) {
                            Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextButtonOrChip(text: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        )
    }
}
