package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.localization.LocalAppStrings
import com.example.core.model.Exam
import com.example.ui.components.PillTag
import com.example.ui.components.Super27Card
import com.example.ui.theme.SuccessGreen

@Composable
fun AdminExamBuilderSection(
    exams: List<Exam>,
    isBusy: Boolean,
    onCreateExam: (String, String, String, Double, Double, Long, Boolean, (String) -> Unit) -> Unit,
    onAddQuestion: (Exam, String, List<String>, Int, String, () -> Unit) -> Unit,
    onToggleExamPublish: (Exam) -> Unit,
    onEvaluateExam: (Exam) -> Unit,
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("Physics") }
    var description by remember { mutableStateOf("") }
    var marks by remember { mutableStateOf("1.0") }
    var negMark by remember { mutableStateOf("0.25") }
    var duration by remember { mutableStateOf("15") }
    var published by remember { mutableStateOf(false) }

    var activeExamForQ by remember { mutableStateOf<Exam?>(null) }
    var qText by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var correctIdx by remember { mutableIntStateOf(0) }
    var explanation by remember { mutableStateOf("") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Super27Card {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.createExam, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(title, { title = it }, label = { Text("Exam Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(subject, { subject = it }, label = { Text(strings.subject) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(marks, { marks = it }, label = { Text("Marks/Q") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(negMark, { negMark = it }, label = { Text("Neg Mark") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(duration, { duration = it.filter(Char::isDigit) }, label = { Text("Min") }, singleLine = true, modifier = Modifier.weight(0.8f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.publish)
                        Switch(published, { published = it })
                    }
                    Button(
                        onClick = {
                            onCreateExam(
                                title, subject, description,
                                marks.toDoubleOrNull() ?: 1.0,
                                negMark.toDoubleOrNull() ?: 0.25,
                                duration.toLongOrNull() ?: 15L,
                                published,
                            ) { title = ""; description = "" }
                        },
                        enabled = !isBusy && title.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) { Text(strings.createExam) }
                }
            }
        }

        if (activeExamForQ != null) {
            val target = activeExamForQ!!
            item {
                Super27Card(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${strings.addQuestion}: ${target.title}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = { activeExamForQ = null }) { Text(strings.close) }
                        }
                        OutlinedTextField(qText, { qText = it }, label = { Text("Question Text") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(optA, { optA = it }, label = { Text("Option A") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(optB, { optB = it }, label = { Text("Option B") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(optC, { optC = it }, label = { Text("Option C") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(optD, { optD = it }, label = { Text("Option D") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Text("Correct Answer Key (hidden from students until release)", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("A", "B", "C", "D").forEachIndexed { idx, label ->
                                FilterChip(selected = correctIdx == idx, onClick = { correctIdx = idx }, label = { Text(label) })
                            }
                        }
                        OutlinedTextField(explanation, { explanation = it }, label = { Text("Explanation (optional)") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                val opts = listOf(optA, optB, optC, optD).filter { it.isNotBlank() }
                                onAddQuestion(target, qText, opts, correctIdx, explanation) {
                                    qText = ""; optA = ""; optB = ""; optC = ""; optD = ""; explanation = ""; correctIdx = 0
                                }
                            },
                            enabled = qText.isNotBlank() && optA.isNotBlank() && optB.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) { Text(strings.addQuestion) }
                    }
                }
            }
        }

        items(exams, key = { it.id }) { exam ->
            Super27Card {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(exam.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${exam.subject} • ${exam.questionCount} Q • ${exam.durationMinutes} min",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (exam.resultsReleased) PillTag(strings.resultsReleasedLabel)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { activeExamForQ = exam }, modifier = Modifier.weight(1f)) {
                            Text(strings.addQuestion)
                        }
                        OutlinedButton(onClick = { onToggleExamPublish(exam) }, modifier = Modifier.weight(1f)) {
                            Text(if (exam.published) strings.unpublish else strings.publish)
                        }
                    }
                    Button(
                        onClick = { onEvaluateExam(exam) },
                        enabled = !isBusy && exam.questionCount > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(strings.evaluateAndRelease)
                    }
                }
            }
        }
    }
}
