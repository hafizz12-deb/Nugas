package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ai.QuizQuestion
import com.example.ai.TaskQuiz
import com.example.data.local.TaskWithMembers
import com.example.ui.theme.JejakThemeTokens
import com.example.ui.theme.MonoMetricLarge

data class QuizAttemptState(
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val isSubmitted: Boolean = false,
) {
    fun scoreFor(quiz: TaskQuiz): Int =
        quiz.questions.indices.count { idx ->
            selectedAnswers[idx] == quiz.questions[idx].correctIndex
        }
}

private val optionLetters = listOf("A", "B", "C", "D")

@Composable
fun TaskQuizDialog(
    quiz: TaskQuiz,
    attempt: QuizAttemptState,
    onSelectOption: (questionIndex: Int, optionIndex: Int) -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val totalQuestions = quiz.questions.size
    val answeredCount = attempt.selectedAnswers.size
    val allAnswered = answeredCount >= totalQuestions && totalQuestions > 0
    val progressRatio by animateFloatAsState(
        targetValue = if (totalQuestions == 0) 0f else answeredCount.toFloat() / totalQuestions.toFloat(),
        label = "quizProgress",
    )
    val correctCount = attempt.scoreFor(quiz)
    val percent = if (totalQuestions == 0) 0 else (correctCount * 100) / totalQuestions

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("quiz_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup kuis",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        MonoEyebrow(
                            text = "${quiz.subjectLabel} · ${if (attempt.isSubmitted) "Evaluasi" else "Kuis latihan"}",
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = quiz.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = "$answeredCount/$totalQuestions",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (attempt.isSubmitted) ext.sage else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                }

                // Thin editorial progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(ext.hairline),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (attempt.isSubmitted) 1f else progressRatio)
                            .height(3.dp)
                            .background(if (attempt.isSubmitted) ext.sage else MaterialTheme.colorScheme.primary),
                    )
                }

                // Google-Form-style vertical list of question cards
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .align(Alignment.CenterHorizontally),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (attempt.isSubmitted) {
                        item(key = "score_summary") {
                            ScoreSummaryCard(
                                correctCount = correctCount,
                                totalCount = totalQuestions,
                                percent = percent,
                                onRetry = onRetry,
                            )
                        }
                    } else if (quiz.topicSummary.isNotBlank()) {
                        item(key = "quiz_intro") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .border(1.dp, ext.hairline, RoundedCornerShape(14.dp))
                                    .padding(16.dp),
                            ) {
                                Text(
                                    text = quiz.topicSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Pilih satu jawaban untuk setiap soal, lalu tekan Kumpulkan untuk melihat evaluasi singkat.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    itemsIndexed(
                        items = quiz.questions,
                        key = { idx, _ -> "q_$idx" },
                    ) { qIndex, question ->
                        QuizQuestionCard(
                            question = question,
                            selectedOptionIndex = attempt.selectedAnswers[qIndex],
                            isSubmitted = attempt.isSubmitted,
                            onSelectOption = { optIndex ->
                                if (!attempt.isSubmitted) onSelectOption(qIndex, optIndex)
                            },
                        )
                    }
                }

                // Bottom sticky action bar
                HairlineRule()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (attempt.isSubmitted) {
                        OutlinedButton(
                            onClick = onRetry,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("quiz_retry_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Replay,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ulangi kuis", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("quiz_done_button"),
                        ) {
                            Text("Selesai", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Button(
                            onClick = onSubmit,
                            enabled = allAnswered,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("quiz_submit_button"),
                        ) {
                            Text(
                                text = if (allAnswered) {
                                    "Kumpulkan & lihat evaluasi"
                                } else {
                                    "Jawab ${totalQuestions - answeredCount} soal lagi"
                                },
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreSummaryCard(
    correctCount: Int,
    totalCount: Int,
    percent: Int,
    onRetry: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val accent = when {
        percent >= 80 -> ext.sage
        percent >= 60 -> ext.brass
        else -> ext.danger
    }
    val verdict = when {
        percent == 100 -> "Sempurna! Semua jawaban tepat."
        percent >= 80 -> "Mantap! Pemahamanmu sudah sangat baik."
        percent >= 60 -> "Bagus! Tinggal perdalam beberapa bagian."
        else -> "Tetap semangat! Simak evaluasi tiap soal di bawah."
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$correctCount/$totalCount",
                style = MonoMetricLarge,
                color = accent,
            )
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            MonoEyebrow(text = "Hasil evaluasi", color = accent)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = verdict,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        IconButton(onClick = onRetry) {
            Icon(
                imageVector = Icons.Outlined.Replay,
                contentDescription = "Ulangi kuis",
                tint = accent,
            )
        }
    }
}

@Composable
private fun QuizQuestionCard(
    question: QuizQuestion,
    selectedOptionIndex: Int?,
    isSubmitted: Boolean,
    onSelectOption: (Int) -> Unit,
) {
    val ext = JejakThemeTokens.colors
    val isCorrect = isSubmitted && selectedOptionIndex == question.correctIndex
    val cardBorder = when {
        !isSubmitted -> ext.hairline
        isCorrect -> ext.sage.copy(alpha = 0.55f)
        else -> ext.danger.copy(alpha = 0.55f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .padding(16.dp),
    ) {
        // Question number + graded status badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoEyebrow(
                text = "Soal ${question.number.toString().padStart(2, '0')}",
                color = MaterialTheme.colorScheme.primary,
            )
            if (isSubmitted) {
                val badgeColor = if (isCorrect) ext.sage else ext.danger
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Icon(
                        imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (isCorrect) "BENAR" else "BELUM TEPAT",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = question.prompt,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        Spacer(modifier = Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            question.options.forEachIndexed { optIdx, optionText ->
                val selected = selectedOptionIndex == optIdx
                val isAnswer = optIdx == question.correctIndex
                val rowBg by animateColorAsState(
                    targetValue = when {
                        isSubmitted && isAnswer -> ext.sage.copy(alpha = 0.18f)
                        isSubmitted && selected && !isAnswer -> ext.danger.copy(alpha = 0.16f)
                        !isSubmitted && selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        else -> MaterialTheme.colorScheme.surface
                    },
                    label = "quizOptBg",
                )
                val rowBorder by animateColorAsState(
                    targetValue = when {
                        isSubmitted && isAnswer -> ext.sage
                        isSubmitted && selected && !isAnswer -> ext.danger
                        !isSubmitted && selected -> MaterialTheme.colorScheme.primary
                        else -> ext.hairline
                    },
                    label = "quizOptBorder",
                )
                val letter = optionLetters.getOrElse(optIdx) { "${optIdx + 1}" }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowBg)
                        .border(1.dp, rowBorder, RoundedCornerShape(10.dp))
                        .clickable(enabled = !isSubmitted) { onSelectOption(optIdx) }
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("quiz_q${question.number}_opt$optIdx"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isSubmitted && isAnswer -> ext.sage
                                    isSubmitted && selected && !isAnswer -> ext.danger
                                    !isSubmitted && selected -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSubmitted && isAnswer) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Jawaban benar",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        } else if (isSubmitted && selected && !isAnswer) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Jawaban salah",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                        } else {
                            Text(
                                text = letter,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (!isSubmitted && selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Text(
                        text = optionText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )

                    if (!isSubmitted) {
                        Icon(
                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else ext.inkSubtle,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Brief evaluation revealed after submission
        if (isSubmitted) {
            Spacer(modifier = Modifier.height(12.dp))
            HairlineRule()
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp),
            ) {
                MonoEyebrow(
                    text = "Evaluasi singkat",
                    color = if (isCorrect) ext.sage else ext.brass,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = question.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun QuizBuilderDialog(
    attachedTask: TaskWithMembers?,
    attachedSubjectName: String?,
    onConfirm: (topicPrompt: String, questionCount: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = JejakThemeTokens.colors
    var topic by remember(attachedTask) {
        mutableStateOf(
            if (attachedTask != null) "" else "",
        )
    }
    var count by remember { mutableIntStateOf(5) }
    var topicError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Quiz,
                    contentDescription = null,
                    tint = ext.brass,
                )
                Column {
                    MonoEyebrow(text = "Kuis interaktif", color = ext.brass)
                    Text(
                        text = "Buat kuis latihan",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (attachedTask != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ext.brassContainer.copy(alpha = 0.25f))
                            .border(1.dp, ext.brass.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                    ) {
                        MonoEyebrow(
                            text = attachedSubjectName ?: "Dari tugas terhubung",
                            color = ext.brass,
                        )
                        Text(
                            text = attachedTask.task.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }

                OutlinedTextField(
                    value = topic,
                    onValueChange = {
                        topic = it
                        if (topicError) topicError = false
                    },
                    label = {
                        Text(
                            if (attachedTask != null) "Fokus materi (opsional)" else "Materi / topik kuis",
                        )
                    },
                    placeholder = {
                        Text("Mis. Matematika materi SPLDV")
                    },
                    isError = topicError,
                    supportingText = if (topicError) {
                        { Text("Tulis topik materi atau hubungkan tugas terlebih dahulu.") }
                    } else null,
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.hairline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quiz_topic_input"),
                )

                Column {
                    MonoEyebrow(text = "Jumlah soal")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 5, 7).forEach { n ->
                            val selected = count == n
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.surface,
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else ext.hairline,
                                        RoundedCornerShape(10.dp),
                                    )
                                    .clickable { count = n }
                                    .testTag("quiz_count_$n"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "$n Soal",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (attachedTask == null && topic.isBlank()) {
                        topicError = true
                    } else {
                        onConfirm(topic.trim(), count)
                    }
                },
                modifier = Modifier.testTag("confirm_generate_quiz_button"),
            ) {
                Text(
                    text = "Buat sekarang",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Batal",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}
