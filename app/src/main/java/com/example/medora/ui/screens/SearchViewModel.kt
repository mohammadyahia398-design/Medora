package com.example.medora.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.medora.data.Card
import com.example.medora.data.Lecture
import com.example.medora.data.MedoraDatabase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

data class NoteHit(val lectureId: Long, val title: String, val snippet: String)
data class CardHit(val card: Card, val lectureTitle: String)
data class SearchState(
    val query: String = "",
    val lectures: List<Lecture> = emptyList(),
    val notes: List<NoteHit> = emptyList(),
    val cards: List<CardHit> = emptyList(),
) {
    val isEmpty: Boolean get() = lectures.isEmpty() && notes.isEmpty() && cards.isEmpty()
}

// Global search: lecture names / subjects / tags, the text inside notes, and cards.
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(app: Application) : AndroidViewModel(app) {
    private val db = MedoraDatabase.get(app)
    private val query = MutableStateFlow("")

    val state: StateFlow<SearchState> = query
        .debounce(250)
        .distinctUntilChanged()
        .mapLatest { search(it.trim()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchState())

    fun setQuery(q: String) {
        query.value = q
    }

    private suspend fun search(q: String): SearchState {
        if (q.length < 2) return SearchState(query = q)
        val like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        val found = db.lectureDao().search(like)
        val cards = db.cardDao().search(like)
        val titles = db.lectureDao().titles().associate { it.id to it.title }
        val named = found.filter { l ->
            l.title.contains(q, true) || l.subject.contains(q, true) || l.folder.contains(q, true) ||
                l.tagList().any { it.contains(q, true) }
        }
        val notes = found
            .filter { it.content.contains(q, true) || it.summary.contains(q, true) }
            .map { NoteHit(it.id, it.title, snippet(if (it.content.contains(q, true)) it.content else it.summary, q)) }
        return SearchState(
            query = q,
            lectures = named,
            notes = notes,
            cards = cards.map { CardHit(it, titles[it.lectureId].orEmpty()) },
        )
    }

    private fun snippet(text: String, q: String): String {
        val clean = text.replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), " ")
        val at = clean.indexOf(q, ignoreCase = true).coerceAtLeast(0)
        val start = (at - 40).coerceAtLeast(0)
        val end = (at + q.length + 70).coerceAtMost(clean.length)
        val body = clean.substring(start, end).replace(Regex("\\s+"), " ").trim()
        return (if (start > 0) "\u2026" else "") + body + (if (end < clean.length) "\u2026" else "")
    }
}
