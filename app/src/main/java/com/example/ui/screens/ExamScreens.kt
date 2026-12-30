package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.model.Exam
import com.example.core.model.ExamAnswerKey
import com.example.core.model.ExamAttempt
import com.example.core.model.ExamAttemptStatus
import com.example.core.model.ExamQuestion
import com.example.core.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingCenter
import com.example.ui.components.MetricBadge
import com.example.ui.components.PillTag
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.Super27Card
import com.example.ui.components.formatDuration
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedSoft
import com.example.ui.theme.DeepBlue
import com.example.ui.theme.SoftPink
import com.example.ui.theme.SoftPinkDark
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenSoft
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay

@Composable
fun ExamInstructionsScreen(
    exam: Exam,
    existingAttempt: ExamAttempt?,
    onStartExam: () -> Unit,
    onViewResult: () -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar(title = strings.examInstructions, subtitle = exam.subject, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(exam.title, style = MaterialTheme.typography.headlineMedium)
            if (exam.description.isNotBlank()) {
                Text(exam.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBadge(strings.totalQuestions, "${exam.questionCount}", Icons.Rounded.GridView, DeepBlue, Modifier.weight(1f))
                MetricBadge(strings.duration, "${exam.durationMinutes}m", Icons.Rounded.Timer, SoftPinkDark, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBadge(strings.marksPerQ, "+${exam.marksPerQuestion}", Icons.Rounded.CheckCircle, SuccessGreen, Modifier.weight(1f))
                MetricBadge(strings.negativeMarking, "-${exam.negativeMark}", Icons.Rounded.HourglassTop, DangerRed, Modifier.weight(1f))
            }

            Super27Card(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.examInstructions, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text("• Single submission only — once submitted, answers cannot be edited.", style = MaterialTheme.typography.bodySmall)
                    Text("• Exam auto-submits when the countdown timer reaches 00:00.", style = MaterialTheme.typography.bodySmall)
                    Text("• Correct answer keys remain hidden until results are released.", style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(Modifier.height(8.dp))
            if (existingAttempt != null) {
                Button(
                    onClick = onViewResult,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("view_result_button"),
                ) {
                    Text(strings.viewResult)
                }
            } else {
                Button(
                    onClick = onStartExam,
                    enabled = exam.questionCount > 0,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_exam_button"),
                ) {
                    Text(strings.startExam)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun McqExamScreen(
    exam: Exam,
    questionsState: UiState<List<ExamQuestion>>,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onSubmitExam: (answers: Map<String, Int>, elapsedSeconds: Long) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val totalSeconds = (exam.durationMinutes * 60L).coerceAtLeast(60L)
    var remainingSeconds by remember(exam.id) { mutableLongStateOf(totalSeconds) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var showGridSheet by remember { mutableStateOf(false) }
    var showSubmitDialog by remember { mutableStateOf(false) }
    var submittedAuto by remember { mutableStateOf(false) }

    val selectedAnswers = remember(exam.id) { mutableStateMapOf<String, Int>() }
    val reviewMarked = remember(exam.id) { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(exam.id, questionsState) {
        if (questionsState is UiState.Success && questionsState.data.isNotEmpty()) {
            while (remainingSeconds > 0 && !submittedAuto) {
                delay(1000L)
                remainingSeconds -= 1L
            }
            if (remainingSeconds <= 0 && !submittedAuto) {
                submittedAuto = true
                onSubmitExam(selectedAnswers.toMap(), totalSeconds)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = exam.title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (remainingSeconds < 60) DangerRedSoft else MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Timer,
                                null,
                                tint = if (remainingSeconds < 60) DangerRed else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                formatDuration(remainingSeconds),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (remainingSeconds < 60) DangerRed else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    IconButton(onClick = { showGridSheet = true }, modifier = Modifier.testTag("exam_grid_button")) {
                        Icon(Icons.Rounded.GridView, contentDescription = "Question grid")
                    }
                }
                Spacer(Modifier.height(6.dp))
                val progress = 1f - (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
        }

        when (questionsState) {
            UiState.Loading -> LoadingCenter()
            is UiState.Error -> ErrorStateView(questionsState.message, onRetry)
            is UiState.Success -> {
                val questions = questionsState.data
                if (questions.isEmpty()) {
                    EmptyStateView(Icons.Rounded.GridView, "No questions added yet")
                    OutlinedButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(strings.back)
                    }
                } else {
                    val safeIdx = currentIndex.coerceIn(0, questions.lastIndex)
                    val q = questions[safeIdx]
                    val marked = reviewMarked[q.id] == true
                    val selectedOpt = selectedAnswers[q.id]

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PillTag("Q ${safeIdx + 1} / ${questions.size}")
                            IconButton(
                                onClick = { reviewMarked[q.id] = !marked },
                                modifier = Modifier.testTag("mark_review_button"),
                            ) {
                                Icon(
                                    if (marked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = strings.markForReview,
                                    tint = if (marked) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Super27Card {
                            Text(q.questionText, style = MaterialTheme.typography.titleMedium)
                        }

                        q.options.forEachIndexed { optIdx, optText ->
                            val isSelected = selectedOpt == optIdx
                            val labelChar = ('A' + optIdx).toString()
                            Surface(
                                onClick = { selectedAnswers[q.id] = optIdx },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("option_$optIdx"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                labelChar,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(optText, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // Bottom nav bar
                    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { if (currentIndex > 0) currentIndex-- },
                                enabled = safeIdx > 0,
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) { Text(strings.previous) }

                            if (safeIdx < questions.lastIndex) {
                                Button(
                                    onClick = { currentIndex++ },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("exam_next_button"),
                                ) { Text(strings.next) }
                            } else {
                                Button(
                                    onClick = { showSubmitDialog = true },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("exam_submit_button"),
                                ) { Text(strings.submit) }
                            }
                        }
                    }

                    if (showGridSheet) {
                        ModalBottomSheet(onDismissRequest = { showGridSheet = false }) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("${strings.totalQuestions} (${selectedAnswers.size}/${questions.size})", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(12.dp))
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(52.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.height(260.dp),
                                ) {
                                    itemsIndexed(questions) { idx, item ->
                                        val ans = selectedAnswers.containsKey(item.id)
                                        val rev = reviewMarked[item.id] == true
                                        val bg = when {
                                            rev -> WarningAmber
                                            ans -> SuccessGreen
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                        val fg = if (rev || ans) Color.White else MaterialTheme.colorScheme.onSurface
                                        Surface(
                                            onClick = { currentIndex = idx; showGridSheet = false },
                                            shape = RoundedCornerShape(12.dp),
                                            color = bg,
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("${idx + 1}", color = fg, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = { showGridSheet = false; showSubmitDialog = true },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) { Text(strings.submit) }
                                Spacer(Modifier.height(16.dp))
                            }
                        }
                    }

                    if (showSubmitDialog) {
                        AlertDialog(
                            onDismissRequest = { showSubmitDialog = false },
                            title = { Text(strings.submitExamTitle) },
                            text = {
                                Text("${strings.submitExamBody}\n\nAnswered: ${selectedAnswers.size} / ${questions.size}")
                            },
                            confirmButton = {
                                Button(onClick = {
                                    showSubmitDialog = false
                                    submittedAuto = true
                                    onSubmitExam(selectedAnswers.toMap(), (totalSeconds - remainingSeconds).coerceAtLeast(1L))
                                }) { Text(strings.confirm) }
                            },
                            dismissButton = {
                                TextButton(onClick = { showSubmitDialog = false }) { Text(strings.cancel) }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExamResultScreen(
    exam: Exam,
    attempt: ExamAttempt,
    questions: List<ExamQuestion>,
    answerKeys: Map<String, ExamAnswerKey>,
    isAdmin: Boolean,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val evaluated = attempt.parsedStatus == ExamAttemptStatus.EVALUATED || exam.resultsReleased

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenTopBar(title = exam.title, subtitle = exam.subject, onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!evaluated) {
                item {
                    Super27Card(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.HourglassTop, null, tint = DeepBlue, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(strings.pendingEvaluation, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(6.dp))
                            Text(strings.pendingEvaluationBody, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricBadge(strings.score, "${attempt.score}/${attempt.maxScore}", Icons.Rounded.CheckCircle, DeepBlue, Modifier.weight(1f))
                        MetricBadge(strings.accuracy, "${attempt.accuracyPercent}%", Icons.Rounded.Timer, SuccessGreen, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricBadge(strings.correct, "${attempt.correctCount}", Icons.Rounded.CheckCircle, SuccessGreen, Modifier.weight(1f))
                        MetricBadge(strings.wrong, "${attempt.wrongCount}", Icons.Rounded.Lock, DangerRed, Modifier.weight(1f))
                    }
                }
            }

            if (!exam.resultsReleased && !isAdmin) {
                item {
                    Super27Card(containerColor = SoftPink.copy(alpha = 0.25f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, null, tint = SoftPinkDark)
                            Spacer(Modifier.width(10.dp))
                            Text(strings.answerKeysHidden, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else if (questions.isNotEmpty() && answerKeys.isNotEmpty()) {
                item { Text(strings.resultsReleasedLabel, style = MaterialTheme.typography.titleMedium) }
                itemsIndexed(questions) { idx, q ->
                    val key = answerKeys[q.id]
                    val chosen = attempt.answers[q.id]?.toInt()
                    val isCorrect = key != null && chosen != null && chosen.toLong() == key.correctIndex
                    Super27Card {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Q${idx + 1}. ${q.questionText}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                PillTag(
                                    text = if (chosen == null) strings.unanswered else if (isCorrect) strings.correct else strings.wrong,
                                    bg = if (chosen == null) MaterialTheme.colorScheme.surfaceVariant else if (isCorrect) SuccessGreenSoft else DangerRedSoft,
                                    fg = if (chosen == null) MaterialTheme.colorScheme.onSurfaceVariant else if (isCorrect) SuccessGreen else DangerRed,
                                )
                            }
                            if (key != null && key.correctIndex.toInt() in q.options.indices) {
                                Text(
                                    "✓ ${q.options[key.correctIndex.toInt()]}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuccessGreen,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            if (!key?.explanation.isNullOrBlank()) {
                                Text(key?.explanation.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
