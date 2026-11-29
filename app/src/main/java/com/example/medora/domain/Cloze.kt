package com.example.medora.domain

import com.example.medora.data.Card

// Cloze cards, same markup as Anki:  The {{c1::mitochondria}} makes ATP  (optional hint: {{c1::answer::hint}}).
// One card is made for each cloze number. The card front hides only that number.
object Cloze {
    private val PATTERN = Regex("""\{\{c(\d+)::(.*?)(?:::(.*?))?\}\}""", RegexOption.DOT_MATCHES_ALL)
    const val BLANK = "[\u2026]"

    fun hasCloze(raw: String): Boolean = PATTERN.containsMatchIn(raw)

    fun ords(raw: String): List<Int> =
        PATTERN.findAll(raw).map { it.groupValues[1].toInt() }.distinct().sorted().toList()

    fun nextOrd(raw: String): Int = (ords(raw).maxOrNull() ?: 0) + 1

    // The text with only cloze number [ord] hidden.
    fun front(raw: String, ord: Int): String = PATTERN.replace(raw) { m ->
        if (m.groupValues[1].toInt() == ord) {
            val hint = m.groupValues[3]
            if (hint.isNotBlank()) "[$hint]" else BLANK
        } else {
            m.groupValues[2]
        }
    }

    fun answer(raw: String, ord: Int): String =
        PATTERN.findAll(raw).filter { it.groupValues[1].toInt() == ord }.joinToString(" / ") { it.groupValues[2] }

    // The full text in pieces. The flag is true for the answer of cloze number [ord].
    fun pieces(raw: String, ord: Int): List<Pair<String, Boolean>> {
        val out = mutableListOf<Pair<String, Boolean>>()
        var last = 0
        for (m in PATTERN.findAll(raw)) {
            if (m.range.first > last) out += raw.substring(last, m.range.first) to false
            out += m.groupValues[2] to (m.groupValues[1].toInt() == ord)
            last = m.range.last + 1
        }
        if (last < raw.length) out += raw.substring(last) to false
        return out
    }

    // Wraps the selected part of the text as cloze number [ord].
    fun wrap(raw: String, start: Int, end: Int, ord: Int): String =
        raw.substring(0, start) + "{{c$ord::" + raw.substring(start, end) + "}}" + raw.substring(end)

    // front = text with a blank, back = the answer, so quizzes and exams can use these cards too.
    fun toCards(lectureId: Long, raw: String): List<Card> = ords(raw).map { o ->
        Card(lectureId = lectureId, front = front(raw, o), back = answer(raw, o), type = 1, extra = raw, ord = o)
    }
}
