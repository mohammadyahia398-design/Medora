package com.example.medora.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import android.text.Html
import android.text.TextUtils
import com.example.medora.domain.Cloze
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipInputStream

// Anki import / export.
//  Import: .apkg (Anki package) and text files (.txt .csv .tsv) exported from Anki.
//          Each Anki deck becomes one lecture with its cards. Images and sounds are not imported.
//  Export: one text file Anki opens with File > Import. Basic and cloze cards, one deck for each lecture.
//          Image-occlusion cards are not exported.
object AnkiPorter {
    enum class Fail { NONE, UNSUPPORTED, EMPTY, ERROR }

    data class ImportResult(val cards: Int = 0, val decks: Int = 0, val fail: Fail = Fail.NONE)

    private class Parsed(val deck: String, val front: String, val back: String, val cloze: Boolean)

    // ---------- Import ----------

    fun import(context: Context, source: Uri): ImportResult = try {
        val head = ByteArray(2)
        val n = context.contentResolver.openInputStream(source)?.use { it.read(head) } ?: return ImportResult(fail = Fail.ERROR)
        val isZip = n == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
        val parsed = if (isZip) readPackage(context, source) else readText(context, source)
        when {
            parsed == null -> ImportResult(fail = Fail.UNSUPPORTED)
            parsed.isEmpty() -> ImportResult(fail = Fail.EMPTY)
            else -> save(context, parsed)
        }
    } catch (e: Exception) {
        ImportResult(fail = Fail.ERROR)
    }

    private fun save(context: Context, items: List<Parsed>): ImportResult {
        val db = MedoraDatabase.get(context)
        var total = 0
        val groups = items.groupBy { it.deck }
        kotlinx.coroutines.runBlocking {
            for ((deck, list) in groups) {
                val lectureId = db.lectureDao().insert(Lecture(title = "Anki: $deck", subject = "Anki"))
                val cards = list.flatMap { p ->
                    if (p.cloze) Cloze.toCards(lectureId, p.front)
                    else listOf(Card(lectureId = lectureId, front = p.front, back = p.back))
                }
                db.cardDao().insertAll(cards)
                total += cards.size
            }
        }
        return ImportResult(cards = total, decks = groups.size)
    }

    // null = this package type cannot be read (new Anki format only).
    private fun readPackage(context: Context, source: Uri): List<Parsed>? {
        val f21 = File(context.cacheDir, "anki21.tmp")
        val f2 = File(context.cacheDir, "anki2.tmp")
        var has21 = false
        var has2 = false
        var onlyNew = false
        try {
            val input = context.contentResolver.openInputStream(source) ?: return emptyList()
            ZipInputStream(input).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    when (e.name) {
                        "collection.anki21" -> { f21.outputStream().use { zip.copyTo(it) }; has21 = true }
                        "collection.anki2" -> { f2.outputStream().use { zip.copyTo(it) }; has2 = true }
                        "collection.anki21b" -> onlyNew = true
                    }
                }
            }
            val file = when {
                has21 -> f21
                has2 -> f2
                else -> return if (onlyNew) null else emptyList()
            }
            return readCollection(file)
        } finally {
            f21.delete()
            f2.delete()
        }
    }

    private fun readCollection(file: File): List<Parsed> {
        val out = mutableListOf<Parsed>()
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            var modelsJson = ""
            var decksJson = ""
            db.rawQuery("SELECT models, decks FROM col", null).use { c ->
                if (c.moveToFirst()) {
                    modelsJson = c.getString(0).orEmpty()
                    decksJson = c.getString(1).orEmpty()
                }
            }
            val models = JSONObject(modelsJson)
            val decks = JSONObject(decksJson)
            val deckName = mutableMapOf<Long, String>()
            decks.keys().forEach { k -> deckName[k.toLong()] = decks.getJSONObject(k).optString("name", "Anki") }
            val noteDeck = mutableMapOf<Long, Long>()
            db.rawQuery("SELECT nid, did FROM cards", null).use { c ->
                while (c.moveToNext()) {
                    val nid = c.getLong(0)
                    if (nid !in noteDeck) noteDeck[nid] = c.getLong(1)
                }
            }
            db.rawQuery("SELECT id, mid, flds FROM notes", null).use { c ->
                while (c.moveToNext()) {
                    val nid = c.getLong(0)
                    val model = models.optJSONObject(c.getLong(1).toString())
                    val isCloze = model?.optInt("type", 0) == 1
                    val fields = c.getString(2).orEmpty().split('\u001f')
                    val deck = deckName[noteDeck[nid]] ?: "Anki"
                    val first = clean(fields.getOrNull(0).orEmpty())
                    if (first.isBlank()) continue
                    if (isCloze) {
                        if (Cloze.hasCloze(first)) out += Parsed(deck, first, "", true)
                    } else {
                        val back = clean(fields.getOrNull(1).orEmpty())
                        if (back.isNotBlank()) out += Parsed(deck, first, back, false)
                    }
                }
            }
        }
        return out
    }

    private fun readText(context: Context, source: Uri): List<Parsed> {
        val lines = context.contentResolver.openInputStream(source)?.bufferedReader(Charsets.UTF_8)?.use { it.readLines() }
            ?: return emptyList()
        var sep: Char? = null
        var typeCol = -1
        var deckCol = -1
        val rows = mutableListOf<String>()
        for (raw in lines) {
            val line = raw.trimStart('\uFEFF')
            if (line.startsWith("#")) {
                val body = line.removePrefix("#")
                when {
                    body.startsWith("separator:") -> sep = when (body.substringAfter(':').trim().lowercase()) {
                        "tab" -> '\t'
                        "comma" -> ','
                        "semicolon" -> ';'
                        "pipe" -> '|'
                        "space" -> ' '
                        else -> sep
                    }
                    body.startsWith("notetype column:") -> typeCol = body.substringAfter(':').trim().toIntOrNull() ?: -1
                    body.startsWith("deck column:") -> deckCol = body.substringAfter(':').trim().toIntOrNull() ?: -1
                }
            } else if (line.isNotBlank()) {
                rows += line
            }
        }
        val separator = sep ?: when {
            rows.any { '\t' in it } -> '\t'
            rows.any { ';' in it } -> ';'
            else -> ','
        }
        val out = mutableListOf<Parsed>()
        for (row in rows) {
            val cols = split(row, separator)
            val fields = cols.filterIndexed { i, _ -> i + 1 != typeCol && i + 1 != deckCol }
            val first = clean(fields.getOrNull(0).orEmpty())
            if (first.isBlank()) continue
            val deck = if (deckCol > 0) cols.getOrNull(deckCol - 1).orEmpty().ifBlank { "Import" } else "Import"
            val clozeType = typeCol > 0 && cols.getOrNull(typeCol - 1).orEmpty().contains("cloze", ignoreCase = true)
            if (clozeType || (typeCol < 0 && Cloze.hasCloze(first))) {
                if (Cloze.hasCloze(first)) out += Parsed(deck, first, "", true)
            } else {
                val back = clean(fields.getOrNull(1).orEmpty())
                if (back.isNotBlank()) out += Parsed(deck, first, back, false)
            }
        }
        return out
    }

    // Splits one line. Quotes are respected for comma / semicolon files.
    private fun split(line: String, sep: Char): List<String> {
        if (sep == '\t') return line.split('\t')
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && quoted && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                ch == sep && !quoted -> { out += cur.toString(); cur.clear() }
                else -> cur.append(ch)
            }
            i++
        }
        out += cur.toString()
        return out
    }

    // Anki fields hold HTML. Keep the text and the line breaks only.
    private fun clean(html: String): String {
        val text = html
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(div|p|li)>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("\n", "\u0001")
        val plain = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Html.fromHtml(text, Html.FROM_HTML_MODE_LEGACY).toString()
        } else {
            @Suppress("DEPRECATION")
            Html.fromHtml(text).toString()
        }
        return plain.replace('\u0001', '\n').trim()
    }

    // ---------- Export ----------

    // Returns how many cards were written, or -1 on failure.
    fun export(context: Context, target: Uri): Int = try {
        val db = MedoraDatabase.get(context)
        var written = 0
        kotlinx.coroutines.runBlocking {
            val titles = db.lectureDao().getAll().associate { it.id to it.title }
            val cards = db.cardDao().getAll().filter { it.type != 2 }
            val out = context.contentResolver.openOutputStream(target, "w") ?: throw IllegalStateException("No output")
            out.bufferedWriter(Charsets.UTF_8).use { w ->
                w.write("#separator:tab\n#html:true\n#notetype column:1\n#deck column:2\n")
                for (card in cards) {
                    val deck = field(titles[card.lectureId].orEmpty().ifBlank { "Medora" }.replace("::", ":"))
                    if (card.type == 1) {
                        w.write("Cloze\t$deck\t${field(card.extra)}\t\n")
                    } else {
                        w.write("Basic\t$deck\t${field(card.front)}\t${field(card.back)}\n")
                    }
                    written++
                }
            }
        }
        written
    } catch (e: Exception) {
        -1
    }

    private fun field(text: String): String =
        TextUtils.htmlEncode(text).replace("\t", " ").replace("\r", "").replace("\n", "<br>")
}
