package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.localization.LocalAppStrings
import com.example.core.model.CallMode
import com.example.core.model.CommunityConfig
import com.example.core.model.Exam
import com.example.core.model.Lesson
import com.example.core.model.QuestionBankItem
import com.example.core.model.UserProfile
import com.example.ui.components.DrawableBannerImage
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAvatar
import com.example.ui.components.MetricBadge
import com.example.ui.components.PillTag
import com.example.ui.components.RoleBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.Super27Card
import com.example.ui.components.Super27LogoMark
import com.example.ui.theme.DeepBlue
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SoftPink
import com.example.ui.theme.SoftPinkDark
import com.example.ui.theme.SuccessGreen

@Composable
fun HomeScreen(
    profile: UserProfile,
    community: CommunityConfig?,
    memberCount: Int,
    lessons: List<Lesson>,
    pdfs: List<QuestionBankItem>,
    exams: List<Exam>,
    unreadAlerts: Int,
    onOpenCommunity: () -> Unit,
    onOpenCall: () -> Unit,
    onOpenMembers: () -> Unit,
    onOpenLearn: () -> Unit,
    onOpenPdfBank: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSelectLesson: (Lesson) -> Unit,
    onSelectExam: (Exam) -> Unit,
) {
    val strings = LocalAppStrings.current
    val communityName = community?.name?.ifBlank { strings.appName } ?: strings.appName
    val activeCall = community?.parsedCallMode != null && community.parsedCallMode != CallMode.NONE

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Super27LogoMark(size = 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = communityName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${strings.welcomeBack}, ${profile.displayName.substringBefore(" ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (profile.adminAccess) {
                        IconButton(
                            onClick = onOpenAdmin,
                            modifier = Modifier.testTag("home_admin_button"),
                        ) {
                            Icon(Icons.Rounded.AdminPanelSettings, strings.adminDashboard, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("home_notifications_button"),
                    ) {
                        Box {
                            Icon(Icons.Rounded.Notifications, strings.notifications, tint = MaterialTheme.colorScheme.onBackground)
                            if (unreadAlerts > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(SoftPinkDark)
                                        .align(Alignment.TopEnd),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hero Banner Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp)) {
                    DrawableBannerImage(
                        resId = R.drawable.img_hero_study,
                        contentDescription = strings.missionLine,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                        Color.Transparent,
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                            .align(Alignment.CenterStart),
                    ) {
                        RoleBadge(profile.parsedRole)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = strings.tagline,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = strings.missionLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Pinned Announcement
        if (!community?.pinnedAnnouncement.isNullOrBlank()) {
            item {
                Super27Card(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    onClick = onOpenCommunity,
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Campaign, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.pinnedAnnouncement,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = community?.pinnedAnnouncement.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Active Call Banner
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (activeCall) SuccessGreen else MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().testTag("home_call_card"),
                tonalElevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (activeCall) Brush.horizontalGradient(listOf(SuccessGreen, Color(0xFF28B57C)))
                            else Brush.horizontalGradient(listOf(DeepBlue, SkyBlue))
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.PhoneInTalk, null, tint = Color.White, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = if (activeCall) "${strings.activeCallBanner} • ${community?.parsedCallMode?.name}" else strings.activeCallBanner,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (activeCall) strings.joinCall else strings.groupAudioCall + " / " + strings.groupVideoCall,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = onOpenCall,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = if (activeCall) SuccessGreen else DeepBlue),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("home_join_call_button"),
                    ) {
                        Text(
                            text = if (activeCall) strings.joinCall else strings.startCall,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Stats Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBadge(strings.members, memberCount.toString(), Icons.Rounded.Group, DeepBlue, Modifier.weight(1f))
                MetricBadge(strings.publishedLessons, lessons.size.toString(), Icons.Rounded.PlayCircle, SkyBlue, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBadge(strings.totalPdfs, pdfs.size.toString(), Icons.Rounded.Description, SoftPinkDark, Modifier.weight(1f))
                MetricBadge(strings.completedExams, exams.size.toString(), Icons.Rounded.Quiz, SuccessGreen, Modifier.weight(1f))
            }
        }

        // Quick Actions Grid
        item {
            SectionHeader(strings.quickActions)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickTile(strings.navCommunity, Icons.Rounded.ChatBubble, DeepBlue, onOpenCommunity, Modifier.weight(1f), "tile_community")
                QuickTile(strings.questionBank, Icons.Rounded.Description, SoftPinkDark, onOpenPdfBank, Modifier.weight(1f), "tile_pdf_bank")
                QuickTile(strings.upcomingExams, Icons.Rounded.Quiz, SuccessGreen, onOpenExams, Modifier.weight(1f), "tile_exams")
                QuickTile(strings.members, Icons.Rounded.Group, SkyBlue, onOpenMembers, Modifier.weight(1f), "tile_members")
            }
        }

        // Upcoming Exams preview
        item {
            SectionHeader(strings.upcomingExams, strings.all, onOpenExams)
        }
        if (exams.isEmpty()) {
            item {
                EmptyStateView(Icons.Rounded.Quiz, strings.noExamsYet)
            }
        } else {
            items(exams.take(2), key = { it.id }) { exam ->
                Super27Card(onClick = { onSelectExam(exam) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PillTag(exam.subject)
                                if (exam.resultsReleased) PillTag(strings.resultsReleasedLabel, SoftPink.copy(alpha = 0.5f), SoftPinkDark)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(exam.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${exam.questionCount} ${strings.totalQuestions} • ${exam.durationMinutes} min",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Rounded.Quiz, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Recent Lessons preview
        item {
            SectionHeader(strings.recentLessons, strings.all, onOpenLearn)
        }
        if (lessons.isEmpty()) {
            item {
                EmptyStateView(Icons.Rounded.PlayCircle, strings.noLessonsYet)
            }
        } else {
            items(lessons.take(3), key = { it.id }) { lesson ->
                val done = lesson.id in profile.completedLessonIds
                Super27Card(onClick = { onSelectLesson(lesson) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PlayCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lesson.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${lesson.subject} • ${lesson.chapter}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (done) {
                            PillTag(strings.completedLabel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.height(82.dp).testTag(tag),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(shape = CircleShape, color = tint.copy(alpha = 0.14f), modifier = Modifier.size(34.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun MemberListScreen(
    members: List<UserProfile>,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        com.example.ui.components.SubScreenTopBar(
            title = strings.members,
            subtitle = "${members.size} ${strings.approvedMembers}",
            onBack = onBack,
        )
        if (members.isEmpty()) {
            EmptyStateView(Icons.Rounded.Group, strings.noMembersYet)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(members, key = { it.userId }) { member ->
                    Super27Card {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MemberAvatar(member.displayName, member.avatarUrl, size = 46.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(member.displayName, style = MaterialTheme.typography.titleMedium)
                                if (member.studentInfo.isNotBlank()) {
                                    Text(
                                        member.studentInfo,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            RoleBadge(member.parsedRole)
                        }
                    }
                }
            }
        }
    }
}
