package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.localization.LocalAppStrings
import com.example.core.model.Exam
import com.example.core.model.ExamAttempt
import com.example.core.model.Lesson
import com.example.core.model.QuestionBankItem
import com.example.core.model.UserProfile
import com.example.ui.components.DrawableBannerImage
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PillTag
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.Super27Card
import com.example.ui.theme.DeepBlue
import com.example.ui.theme.SoftPink
import com.example.ui.theme.SoftPinkDark
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenSoft

@Composable
fun LearnHubScreen(
    initialTab: Int = 0,
    profile: UserProfile,
    lessons: List<Lesson>,
    pdfs: List<QuestionBankItem>,
    exams: List<Exam>,
    attempts: List<ExamAttempt>,
    onSelectLesson: (Lesson) -> Unit,
    onSelectPdf: (QuestionBankItem) -> Unit,
    onSelectExam: (Exam) -> Unit,
    onOpenLocalPdf: (Uri) -> Unit,
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("ALL") }

    val subjects = remember(lessons, pdfs, exams) {
        (listOf("ALL") + lessons.map { it.subject } + pdfs.map { it.subject } + exams.map { it.subject })
            .filter { it.isNotBlank() }
            .distinct()
    }

    val filteredLessons = remember(lessons, searchQuery, selectedSubject) {
        lessons.filter {
            (selectedSubject == "ALL" || it.subject == selectedSubject) &&
                (searchQuery.isBlank() || it.title.contains(searchQuery, true) || it.chapter.contains(searchQuery, true) || it.subject.contains(searchQuery, true))
        }
    }
    val filteredPdfs = remember(pdfs, searchQuery, selectedSubject) {
        pdfs.filter {
            (selectedSubject == "ALL" || it.subject == selectedSubject) &&
                (searchQuery.isBlank() || it.title.contains(searchQuery, true) || it.chapter.contains(searchQuery, true) || it.subject.contains(searchQuery, true))
        }
    }
    val filteredExams = remember(exams, searchQuery, selectedSubject) {
        exams.filter {
            (selectedSubject == "ALL" || it.subject == selectedSubject) &&
                (searchQuery.isBlank() || it.title.contains(searchQuery, true) || it.subject.contains(searchQuery, true))
        }
    }

    val localPdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onOpenLocalPdf(uri)
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(
                    text = strings.learnTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                )
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(strings.lessonsTab) },
                        modifier = Modifier.testTag("tab_lessons"),
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(strings.pdfsTab) },
                        modifier = Modifier.testTag("tab_pdfs"),
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text(strings.examsTab) },
                        modifier = Modifier.testTag("tab_exams"),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.search) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("learn_search_input"),
                )
            }
            if (subjects.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(subjects) { subject ->
                            FilterChip(
                                selected = selectedSubject == subject,
                                onClick = { selectedSubject = subject },
                                label = { Text(if (subject == "ALL") strings.all else subject) },
                            )
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    if (filteredLessons.isEmpty()) {
                        item { EmptyStateView(Icons.Rounded.PlayCircle, strings.noLessonsYet) }
                    } else {
                        items(filteredLessons, key = { it.id }) { lesson ->
                            val completed = lesson.id in profile.completedLessonIds
                            Super27Card(onClick = { onSelectLesson(lesson) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (completed) SuccessGreenSoft else MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(50.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.PlayCircle,
                                                null,
                                                tint = if (completed) SuccessGreen else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(26.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            PillTag(lesson.subject)
                                            PillTag(lesson.platform, SoftPink.copy(alpha = 0.45f), SoftPinkDark)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(lesson.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${lesson.chapter}${if (lesson.topic.isNotBlank()) " • ${lesson.topic}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    item {
                        Super27Card(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                DrawableBannerImage(
                                    resId = R.drawable.img_exam_banner,
                                    contentDescription = strings.questionBank,
                                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.questionBank, style = MaterialTheme.typography.titleSmall)
                                    Spacer(Modifier.height(4.dp))
                                    OutlinedButton(
                                        onClick = { localPdfPicker.launch(arrayOf("application/pdf")) },
                                        modifier = Modifier.testTag("open_local_pdf_button"),
                                    ) {
                                        Icon(Icons.Rounded.FolderOpen, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Device PDF")
                                    }
                                }
                            }
                        }
                    }
                    if (filteredPdfs.isEmpty()) {
                        item { EmptyStateView(Icons.Rounded.Description, strings.noPdfsYet) }
                    } else {
                        items(filteredPdfs, key = { it.id }) { pdf ->
                            Super27Card(onClick = { onSelectPdf(pdf) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = SoftPink.copy(alpha = 0.4f),
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Description, null, tint = SoftPinkDark)
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            PillTag(pdf.subject)
                                            PillTag(pdf.examCategory, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(pdf.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${pdf.chapter}${if (pdf.pageCount > 0) " • ${pdf.pageCount} pages" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    item {
                        DrawableBannerImage(
                            resId = R.drawable.img_exam_banner,
                            contentDescription = strings.examsTab,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 7.5f).clip(RoundedCornerShape(22.dp)),
                        )
                    }
                    if (filteredExams.isEmpty()) {
                        item { EmptyStateView(Icons.Rounded.Quiz, strings.noExamsYet) }
                    } else {
                        items(filteredExams, key = { it.id }) { exam ->
                            val attempt = attempts.firstOrNull { it.examId == exam.id && it.userId == profile.userId }
                            Super27Card(onClick = { onSelectExam(exam) }) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            PillTag(exam.subject)
                                            if (attempt != null) {
                                                PillTag(
                                                    if (exam.resultsReleased) strings.viewResult else strings.pendingEvaluation,
                                                    SuccessGreenSoft,
                                                    SuccessGreen,
                                                )
                                            }
                                        }
                                        if (!exam.published) {
                                            PillTag("DRAFT", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(exam.title, style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "${exam.questionCount} ${strings.totalQuestions} • ${exam.durationMinutes} min • -${exam.negativeMark} neg",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LessonDetailScreen(
    lesson: Lesson,
    completed: Boolean,
    onToggleComplete: () -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar(title = lesson.subject, subtitle = lesson.chapter, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = DeepBlue,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.PlayCircle, null, tint = Color.White, modifier = Modifier.size(64.dp))
                        Spacer(Modifier.height(8.dp))
                        PillTag(lesson.platform, Color.White.copy(alpha = 0.2f), Color.White)
                    }
                }
            }
            Text(lesson.title, style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillTag(lesson.subject)
                PillTag(lesson.chapter, SoftPink.copy(alpha = 0.45f), SoftPinkDark)
            }
            if (lesson.description.isNotBlank()) {
                Super27Card {
                    Text(lesson.description, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Button(
                onClick = {
                    val url = lesson.videoUrl.trim()
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("open_video_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.openVideo)
            }
            OutlinedButton(
                onClick = onToggleComplete,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("toggle_lesson_complete_button"),
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    null,
                    tint = if (completed) SuccessGreen else MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(if (completed) strings.completedLabel else strings.markCompleted)
            }
        }
    }
}

@Composable
fun PdfViewerScreen(
    title: String,
    remoteUrl: String?,
    localUri: Uri?,
    description: String = "",
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var scale by remember { mutableFloatStateOf(1f) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }

    val rendererHolder = remember(localUri) {
        if (localUri != null) {
            runCatching {
                val pfd: ParcelFileDescriptor? = context.contentResolver.openFileDescriptor(localUri, "r")
                pfd?.let { PdfRenderer(it) to it }
            }.getOrNull()
        } else null
    }

    DisposableEffect(rendererHolder, pageIndex) {
        if (rendererHolder != null) {
            val renderer = rendererHolder.first
            pageCount = renderer.pageCount
            if (pageCount > 0) {
                val page = renderer.openPage(pageIndex.coerceIn(0, pageCount - 1))
                val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                bitmap = bmp
            }
        }
        onDispose { }
    }

    DisposableEffect(rendererHolder) {
        onDispose {
            runCatching { rendererHolder?.first?.close() }
            runCatching { rendererHolder?.second?.close() }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar(
            title = title,
            subtitle = if (pageCount > 0) "Page ${pageIndex + 1} / $pageCount" else strings.questionBank,
            onBack = onBack,
        )
        if (bitmap != null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 3.5f)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .graphicsLayer(scaleX = scale, scaleY = scale),
                )
            }
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = strings.previous)
                    }
                    Text("${pageIndex + 1} / $pageCount", style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }, enabled = pageIndex < pageCount - 1) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = strings.next)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.Description, null, tint = SoftPinkDark, modifier = Modifier.size(64.dp))
                Spacer(Modifier.height(14.dp))
                Text(title, style = MaterialTheme.typography.headlineSmall)
                if (description.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(20.dp))
                if (!remoteUrl.isNullOrBlank() && (remoteUrl.startsWith("https://") || remoteUrl.startsWith("http://"))) {
                    Button(
                        onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(remoteUrl))) }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("open_external_pdf_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.openPdf)
                    }
                }
            }
        }
    }
}
