package com.example.medora.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.medora.R
import com.example.medora.ui.icons.MedoraIcons
import com.example.medora.ui.icons.themed
import com.example.medora.ui.theme.Spacing

@Composable
fun SearchScreen(
    onOpenLecture: (Long) -> Unit,
    vm: SearchViewModel = viewModel(),
) {
    val state by vm.state.collectAsState()
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val typed = text.trim()

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.l)) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                vm.setQuery(it)
            },
            singleLine = true,
            shape = CircleShape,
            placeholder = { Text(stringResource(R.string.b12_search_hint)) },
            leadingIcon = {
                Image(imageVector = MedoraIcons.Search.themed(), contentDescription = null, modifier = Modifier.size(22.dp))
            },
            trailingIcon = {
                if (text.isNotEmpty()) {
                    TextButton(onClick = {
                        text = ""
                        vm.setQuery("")
                    }) { Text(stringResource(R.string.b12_search_clear)) }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = Color.Transparent,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
        Spacer(Modifier.height(Spacing.m))
        when {
            typed.length < 2 -> Text(stringResource(R.string.b12_search_start), style = MaterialTheme.typography.bodyMedium)
            state.query != typed -> {}
            state.isEmpty -> Text(stringResource(R.string.b12_search_none), style = MaterialTheme.typography.bodyMedium)
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                if (state.lectures.isNotEmpty()) {
                    item(key = "h_lectures") { SectionTitle(stringResource(R.string.b12_search_lectures)) }
                    items(state.lectures, key = { "l${it.id}" }) { lecture ->
                        ResultRow(
                            title = highlighted(lecture.title, typed),
                            body = listOf(lecture.subject, lecture.folder).filter { it.isNotBlank() }.joinToString(" \u00B7 "),
                            onClick = { onOpenLecture(lecture.id) },
                        )
                    }
                }
                if (state.notes.isNotEmpty()) {
                    item(key = "h_notes") { SectionTitle(stringResource(R.string.b12_search_notes)) }
                    items(state.notes, key = { "n${it.lectureId}" }) { hit ->
                        ResultRow(
                            title = AnnotatedString(hit.title),
                            body = highlighted(hit.snippet, typed),
                            onClick = { onOpenLecture(hit.lectureId) },
                        )
                    }
                }
                if (state.cards.isNotEmpty()) {
                    item(key = "h_cards") { SectionTitle(stringResource(R.string.b12_search_cards)) }
                    items(state.cards, key = { "c${it.card.id}" }) { hit ->
                        ResultRow(
                            title = highlighted(hit.card.front, typed),
                            body = highlighted(hit.card.back, typed),
                            footer = hit.lectureTitle,
                            onClick = { onOpenLecture(hit.card.lectureId) },
                        )
                    }
                }
                item(key = "end") { Spacer(Modifier.height(Spacing.xl)) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = Spacing.s, start = Spacing.xs),
    )
}

@Composable
private fun ResultRow(title: AnnotatedString, body: String, onClick: () -> Unit) {
    ResultRow(title = title, body = AnnotatedString(body), onClick = onClick)
}

@Composable
private fun ResultRow(
    title: AnnotatedString,
    body: AnnotatedString,
    footer: String = "",
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (body.text.isNotBlank()) {
            Text(body, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (footer.isNotBlank()) {
            Text(footer, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// The searched words are marked with a soft yellow background.
private fun highlighted(text: String, q: String): AnnotatedString = buildAnnotatedString {
    var from = 0
    while (from < text.length) {
        val at = text.indexOf(q, from, ignoreCase = true)
        if (at < 0) break
        append(text.substring(from, at))
        withStyle(SpanStyle(background = Color(0xFFFFF0C2), color = Color(0xFF14201F), fontWeight = FontWeight.Bold)) {
            append(text.substring(at, at + q.length))
        }
        from = at + q.length
    }
    append(text.substring(from))
}
