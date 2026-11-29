package com.example.medora.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.medora.R
import com.example.medora.ui.components.MedoraButton
import com.example.medora.ui.components.MedoraGlassButton
import com.example.medora.ui.components.MedoraImmersive
import com.example.medora.ui.theme.MedoraColors
import com.example.medora.ui.theme.Spacing
import com.kyant.backdrop.backdrops.LayerBackdrop
import java.util.Locale

private fun formatTime(totalSeconds: Int): String =
    String.format(Locale.US, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)

// Exam on the same dark glass scene as the cards and the quiz. Logic is unchanged.
@Composable
fun ExamScreen(
    onOpenLecture: (Long) -> Unit,
    onBack: () -> Unit = {},
    vm: ExamViewModel = viewModel(),
) {
    MedoraImmersive { glass ->
        when {
            !vm.loaded -> Unit
            vm.phase == ExamPhase.Setup -> ExamSetup(vm, glass, onBack)
            vm.phase == ExamPhase.Running -> ExamRunning(vm, glass, onBack)
            else -> ExamResult(vm, glass, onOpenLecture, onBack)
        }
    }
}

@Composable
private fun ExamSetup(vm: ExamViewModel, glass: LayerBackdrop, onBack: () -> Unit) {
    val options = vm.countOptions
    if (options.isEmpty()) {
        StudyMessage(glass, onBack) {
            Text(
                text = stringResource(R.string.quiz_need_cards),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(Spacing.l),
    ) {
        GlassBackButton(glass, onBack)
        Spacer(Modifier.height(Spacing.l))
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            GlassCard(glass) {
                Text(
                    text = stringResource(R.string.exam_setup_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.exam_setup_hint),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                text = stringResource(R.string.exam_questions_count),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                options.forEach { n ->
                    GlassChip(text = n.toString(), selected = n == vm.chosenCount, onClick = { vm.chooseCount(n) })
                }
            }
            Text(
                text = stringResource(R.string.exam_time_info, vm.chosenCount),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(Spacing.l))
        MedoraButton(
            text = stringResource(R.string.exam_start),
            onClick = { vm.start() },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ExamRunning(vm: ExamViewModel, glass: LayerBackdrop, onBack: () -> Unit) {
    val questions = vm.questions
    val answers = vm.answers
    val index = vm.index
    if (index !in questions.indices || index !in answers.indices) return
    val q = questions[index]
    val selected = answers[index]
    var confirmFinish by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(Spacing.l),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassBackButton(glass, onBack)
            Spacer(Modifier.weight(1f))
            Text(
                text = formatTime(vm.remaining),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (vm.remaining <= 60) MedoraColors.Coral else Color.White,
            )
        }
        Spacer(Modifier.height(Spacing.l))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.progress_of, index + 1, questions.size),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.exam_answered, questions.size - vm.unanswered, questions.size),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
            )
        }
        Spacer(Modifier.height(Spacing.s))
        SceneProgress((questions.size - vm.unanswered).toFloat() / questions.size.coerceAtLeast(1), MedoraColors.Sky)
        Spacer(Modifier.height(Spacing.l))

        GlassCard(glass, modifier = Modifier.weight(1f, fill = false)) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                Text(
                    text = q.prompt,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                q.options.forEachIndexed { i, option ->
                    GlassOption(
                        text = option,
                        state = if (selected == i) GlassOptionState.Selected else GlassOptionState.Idle,
                        enabled = true,
                        onClick = { vm.select(i) },
                    )
                }
            }
        }

        Spacer(Modifier.height(Spacing.l))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            MedoraGlassButton(
                onClick = { vm.goTo(index - 1) },
                backdrop = glass,
                enabled = index > 0,
                modifier = Modifier.weight(1f),
                tint = Color.White.copy(alpha = 0.10f),
                fallback = com.example.medora.ui.components.ImmersiveGlass.frostSolid,
            ) {
                Text(stringResource(R.string.exam_prev), style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
            MedoraGlassButton(
                onClick = { vm.goTo(index + 1) },
                backdrop = glass,
                enabled = index < questions.size - 1,
                modifier = Modifier.weight(1f),
                tint = Color.White.copy(alpha = 0.10f),
                fallback = com.example.medora.ui.components.ImmersiveGlass.frostSolid,
            ) {
                Text(stringResource(R.string.next), style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
        Spacer(Modifier.height(Spacing.m))
        MedoraButton(
            text = stringResource(R.string.exam_finish),
            onClick = { confirmFinish = true },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text(stringResource(R.string.exam_finish_title)) },
            text = { Text(stringResource(R.string.exam_finish_text, vm.unanswered)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    vm.finish()
                }) {
                    Text(stringResource(R.string.exam_finish))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmFinish = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun ExamResult(
    vm: ExamViewModel,
    glass: LayerBackdrop,
    onOpenLecture: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val questions = vm.questions
    val answers = vm.answers
    val total = questions.size
    val noAnswer = stringResource(R.string.exam_no_answer)
    val wrong = questions.indices.filter { answers.getOrNull(it) != questions[it].correctIndex }

    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(Spacing.l),
    ) {
        GlassBackButton(glass, onBack)
        Spacer(Modifier.height(Spacing.l))
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            GlassCard(glass) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.score_of, vm.score, total),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (total > 0) {
                        Text(
                            text = (vm.score * 100 / total).toString() + "%",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    Spacer(Modifier.height(Spacing.s))
                    Text(
                        text = stringResource(R.string.exam_time_used, formatTime(vm.usedSeconds)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (vm.timedOut) {
                        Text(
                            text = stringResource(R.string.exam_time_up),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MedoraColors.Coral,
                        )
                    }
                }
            }
            if (wrong.isEmpty()) {
                Text(
                    text = stringResource(R.string.exam_all_correct),
                    style = MaterialTheme.typography.titleMedium,
                )
            } else {
                Text(
                    text = stringResource(R.string.exam_mistakes, wrong.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                wrong.forEach { i ->
                    val q = questions[i]
                    val mine = answers.getOrNull(i)?.let { q.options.getOrNull(it) } ?: noAnswer
                    GlassCard(glass) {
                        Text(
                            text = q.prompt,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.exam_your_answer, mine),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MedoraColors.Coral,
                        )
                        Text(
                            text = stringResource(R.string.exam_correct_answer, q.options[q.correctIndex]),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MedoraColors.Green,
                        )
                        if (q.source.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.source_label) + ": " + q.source,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                            )
                        }
                        q.page?.let { page ->
                            Text(
                                text = stringResource(R.string.page_label, page),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.7f),
                            )
                        }
                        TextButton(onClick = { onOpenLecture(q.lectureId) }) {
                            Text(stringResource(R.string.open_lecture))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.l))
        MedoraButton(
            text = stringResource(R.string.exam_retry),
            onClick = { vm.retry() },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
