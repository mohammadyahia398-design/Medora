package com.example.medora.ui.screens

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.medora.ui.components.MedoraImmersive
import com.example.medora.ui.theme.MedoraColors
import com.example.medora.ui.theme.Spacing
import com.kyant.backdrop.backdrops.LayerBackdrop

// True/False, short answer, and weak-points retest, on the dark glass scene like the quiz.
// Each answer is explained with the correct answer, the source line and its page.
@Composable
fun PracticeScreen(
    mode: String,
    onOpenLecture: (Long) -> Unit,
    onBack: () -> Unit = {},
    vm: PracticeViewModel = viewModel(),
) {
    LaunchedEffect(mode) { vm.start(mode) }
    val items = vm.items
    MedoraImmersive { glass ->
        when {
            !vm.loaded -> Unit
            items.isEmpty() -> StudyMessage(glass, onBack) {
                Text(
                    text = stringResource(if (mode == PRACTICE_WEAK) R.string.practice_weak_empty else R.string.practice_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
            vm.index >= items.size -> StudyMessage(glass, onBack) {
                Text(
                    text = stringResource(R.string.score_of, vm.score, items.size),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(Spacing.xl))
                MedoraButton(text = stringResource(R.string.restart), onClick = { vm.restart() })
            }
            else -> PracticeQuestion(vm, mode, glass, onBack, onOpenLecture)
        }
    }
}

private fun answerState(answered: Boolean, isCorrect: Boolean, isChosen: Boolean): GlassOptionState = when {
    !answered -> GlassOptionState.Idle
    isCorrect -> GlassOptionState.Right
    isChosen -> GlassOptionState.Wrong
    else -> GlassOptionState.Dim
}

@Composable
private fun PracticeQuestion(
    vm: PracticeViewModel,
    mode: String,
    glass: LayerBackdrop,
    onBack: () -> Unit,
    onOpenLecture: (Long) -> Unit,
) {
    val item = vm.items[vm.index]
    var typed by remember(vm.index) { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(Spacing.l),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassBackButton(glass, onBack)
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.progress_of, vm.index + 1, vm.items.size),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(Spacing.l))
        val done = vm.index + (if (vm.answered) 1 else 0)
        SceneProgress(done.toFloat() / vm.items.size, MedoraColors.Green)
        Spacer(Modifier.height(Spacing.l))

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            GlassCard(glass) {
                Text(
                    text = item.card.front,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (mode == PRACTICE_TF) {
                    Text(
                        text = stringResource(R.string.practice_tf_statement, item.statement),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            when (mode) {
                PRACTICE_TF -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    listOf(true, false).forEachIndexed { i, value ->
                        GlassOption(
                            text = stringResource(if (value) R.string.practice_true else R.string.practice_false),
                            state = answerState(vm.answered, value == item.isTrue, vm.chosen == i),
                            enabled = !vm.answered,
                            onClick = { vm.answerTrueFalse(value) },
                            modifier = Modifier.weight(1f),
                            centered = true,
                        )
                    }
                }
                PRACTICE_SHORT -> {
                    GlassTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        label = stringResource(R.string.practice_type_answer),
                        enabled = !vm.answered,
                    )
                    if (!vm.answered) {
                        MedoraButton(
                            text = stringResource(R.string.practice_check),
                            onClick = { vm.answerShort(typed) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                else -> item.options.forEachIndexed { i, option ->
                    GlassOption(
                        text = option,
                        state = answerState(vm.answered, i == item.correctIndex, vm.chosen == i),
                        enabled = !vm.answered,
                        onClick = { vm.answerChoice(i) },
                    )
                }
            }
            if (vm.answered) {
                Text(
                    text = stringResource(if (vm.lastCorrect) R.string.correct else R.string.wrong),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (vm.lastCorrect) MedoraColors.Green else MedoraColors.Coral,
                )
                if (mode == PRACTICE_SHORT && !vm.lastCorrect) {
                    TextButton(onClick = { vm.countAsCorrect() }) {
                        Text(stringResource(R.string.practice_count_correct))
                    }
                }
                GlassCard(glass) {
                    Text(
                        text = stringResource(R.string.practice_explanation),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.exam_correct_answer, item.card.back),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    val source = item.card.source
                    if (source.isNotBlank() && source != item.card.back) {
                        Text(
                            text = stringResource(R.string.source_label) + ": " + source,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                    item.page?.let { page ->
                        Text(
                            text = stringResource(R.string.page_label, page),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f),
                        )
                    }
                    TextButton(onClick = { onOpenLecture(item.card.lectureId) }) {
                        Text(stringResource(R.string.open_lecture))
                    }
                }
            }
        }

        if (vm.answered) {
            Spacer(Modifier.height(Spacing.l))
            MedoraButton(
                text = stringResource(R.string.next),
                onClick = { vm.next() },
                modifier = Modifier.fillMaxWidth(),
                containerColor = MedoraColors.Green,
                contentColor = MedoraColors.Ink,
            )
        }
    }
}
