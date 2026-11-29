package com.example.medora.ui.screens

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.medora.data.AiQuestion
import com.example.medora.data.Card
import com.example.medora.data.CardRepository
import com.example.medora.data.MedoraDatabase
import com.example.medora.data.Mistake
import com.example.medora.data.QuizResult
import com.example.medora.domain.PageFinder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class QuizQuestion(
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val source: String,
    val lectureId: Long,
    val page: Int? = null,
    val fromAi: Boolean = false,
)

private const val MAX_QUESTIONS = 10
private const val QUESTION_SECONDS = 30

// "selected" value when the time ran out: no option is marked, the answer counts as wrong.
internal const val QUIZ_TIMEOUT = -1

// Multiple-choice quiz from the user's own cards (wrong options = other cards' answers)
// plus any AI questions. The final score is saved.
class QuizViewModel(app: Application) : AndroidViewModel(app) {
    private val db = MedoraDatabase.get(app)
    private val repo = CardRepository(db.cardDao())
    private val aiDao = db.aiQuestionDao()
    private val stats = db.statsDao()

    var loaded by mutableStateOf(false)
        private set
    var questions by mutableStateOf<List<QuizQuestion>>(emptyList())
        private set
    var index by mutableIntStateOf(0)
        private set
    var selected by mutableStateOf<Int?>(null)
        private set
    var score by mutableIntStateOf(0)
        private set
    var remaining by mutableIntStateOf(QUESTION_SECONDS)
        private set
    private var timer: Job? = null

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val contents = db.lectureDao().getAll().associate { it.id to it.content }
            val fromCards = fromCards(repo.getAll().filter { it.type != 2 }, contents)
            val fromAi = aiDao.getAll().mapNotNull { fromAi(it, contents) }
            questions = (fromCards + fromAi).shuffled().take(MAX_QUESTIONS)
            index = 0
            score = 0
            selected = null
            loaded = true
            if (questions.isNotEmpty()) startTimer()
        }
    }

    // 30 seconds for each question. When it reaches zero the question counts as wrong.
    private fun startTimer() {
        timer?.cancel()
        remaining = QUESTION_SECONDS
        timer = viewModelScope.launch {
            while (remaining > 0) {
                delay(1000)
                remaining -= 1
            }
            select(QUIZ_TIMEOUT)
        }
    }

    private fun fromCards(cards: List<Card>, contents: Map<Long, String>): List<QuizQuestion> {
        return cards.shuffled().take(MAX_QUESTIONS).mapNotNull { card ->
            val wrong = cards
                .filter { it.id != card.id && it.back != card.back }
                .map { it.back }
                .distinct()
                .shuffled()
                .take(3)
            if (wrong.size < 2) {
                null
            } else {
                val options = (wrong + card.back).shuffled()
                val source = if (card.source != card.back) card.source else ""
                val page = PageFinder.pageOf(contents[card.lectureId], card.source, card.back, card.front)
                QuizQuestion(card.front, options, options.indexOf(card.back), source, card.lectureId, page)
            }
        }
    }

    private fun fromAi(q: AiQuestion, contents: Map<Long, String>): QuizQuestion? {
        val options = q.options.split("\n").filter { it.isNotBlank() }
        if (options.size < 2 || q.correctIndex !in options.indices) return null
        val correct = options[q.correctIndex]
        val shuffled = options.shuffled()
        val page = PageFinder.pageOf(contents[q.lectureId], q.source)
        return QuizQuestion(q.question, shuffled, shuffled.indexOf(correct), q.source, q.lectureId, page, fromAi = true)
    }

    fun select(option: Int) {
        if (selected != null) return
        timer?.cancel()
        selected = option
        val q = questions[index]
        if (option == q.correctIndex) {
            score += 1
        } else {
            val m = Mistake(
                lectureId = q.lectureId,
                kind = "quiz",
                question = q.prompt,
                chosen = q.options.getOrElse(option) { "" },
                correct = q.options.getOrElse(q.correctIndex) { "" },
                source = q.source,
            )
            viewModelScope.launch { db.mistakeDao().insertAll(listOf(m)) }
        }
    }

    fun next() {
        selected = null
        index += 1
        if (index == questions.size) {
            timer?.cancel()
            val result = QuizResult(score = score, total = questions.size)
            viewModelScope.launch { stats.insertQuiz(result) }
        } else {
            startTimer()
        }
    }

    fun restart() {
        loaded = false
        load()
    }
}
