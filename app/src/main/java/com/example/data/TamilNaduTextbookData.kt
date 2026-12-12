package com.example.data

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.random.Random

data class TextbookSeedItem(
    val id: String,
    val standard: Int,
    val subject: String,
    val difficulty: String,
    val prompt: String,
    val correctAnswer: String,
    val wrongAnswers: List<String>,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
) {
    val category: String
        get() = "வகுப்பு $standard • $subject"

    fun toTextbookQuestion(): TextbookQuestion = TextbookQuestion(
        docId = id,
        standard = standard,
        subject = subject,
        category = category,
        difficulty = difficulty,
        prompt = prompt,
        correctAnswer = correctAnswer,
        wrongAnswers = wrongAnswers,
        options = options,
        correctIndex = correctIndex,
        explanation = explanation,
        visibility = "public_question_bank"
    )
}

data class QuestionBankSummary(
    val totalCount: Int = 8050,
    val countsByStandard: Map<Int, Int> = emptyMap(),
    val countsBySubject: Map<String, Int> = emptyMap()
) {
    companion object {
        fun fromQuestions(questions: List<TextbookQuestion>): QuestionBankSummary {
            if (questions.isEmpty()) return QuestionBankSummary()
            return QuestionBankSummary(
                totalCount = questions.size,
                countsByStandard = questions.groupingBy { it.standard }.eachCount(),
                countsBySubject = questions.groupingBy { it.subject }.eachCount()
            )
        }
    }
}

/**
 * Loads the bundled Tamil Nadu State Board (Samacheer Kalvi) Class 6 to Class 12
 * textbook question bank (8,050+ verified questions across 14 JSONL files with explicit
 * correct answer, 3 wrong answers, and deterministically shuffled 4-option choices)
 * from `assets/question_bank/class_06..12.jsonl` and `class_06_ext..12_ext.jsonl`.
 * Loaded locally on Dispatchers.IO and merged with any custom Firestore `question_bank` overlay.
 */
object TamilNaduTextbookData {

    const val DAILY_TOURNAMENT_THEME = "தமிழ்நாடு சமச்சீர் கல்வி • வகுப்பு 6–12"

    val STANDARDS: List<Int> = listOf(6, 7, 8, 9, 10, 11, 12)

    val SUBJECTS: List<String> = listOf(
        "தமிழ்",
        "அறிவியல்",
        "இயற்பியல்",
        "வேதியியல்",
        "உயிரியல்",
        "கணிதம்",
        "வரலாறு",
        "புவியியல்",
        "குடிமையியல்",
        "பொருளாதாரம்"
    )

    val HIGHER_SECONDARY_SUBJECTS: Set<String> = setOf(
        "இயற்பியல்",
        "வேதியியல்",
        "உயிரியல்"
    )

    val ASSET_FILES: List<String> = listOf(
        "question_bank/class_06.jsonl",
        "question_bank/class_07.jsonl",
        "question_bank/class_08.jsonl",
        "question_bank/class_09.jsonl",
        "question_bank/class_10.jsonl",
        "question_bank/class_11.jsonl",
        "question_bank/class_12.jsonl",
        "question_bank/class_06_ext.jsonl",
        "question_bank/class_07_ext.jsonl",
        "question_bank/class_08_ext.jsonl",
        "question_bank/class_09_ext.jsonl",
        "question_bank/class_10_ext.jsonl",
        "question_bank/class_11_ext.jsonl",
        "question_bank/class_12_ext.jsonl"
    )

    @Volatile
    private var cachedQuestions: List<TextbookSeedItem>? = null

    fun loadAllQuestions(context: Context): List<TextbookSeedItem> {
        cachedQuestions?.let { return it }
        return synchronized(this) {
            cachedQuestions?.let { return it }
            val loaded = mutableListOf<TextbookSeedItem>()
            val assetManager = context.applicationContext.assets
            for (assetPath in ASSET_FILES) {
                assetManager.open(assetPath).use { stream ->
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).useLines { lines ->
                        loaded.addAll(parseJsonlLines(lines, assetPath))
                    }
                }
            }
            loaded.toList().also { cachedQuestions = it }
        }
    }

    fun parseJsonlLines(lines: Sequence<String>, sourceName: String = ""): List<TextbookSeedItem> {
        val result = mutableListOf<TextbookSeedItem>()
        lines.forEachIndexed { index, rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEachIndexed
            val obj = parseFlatJsonObject(trimmed, sourceName, index + 1)
            val id = (obj["id"] as? String)?.trim()
                ?: error("Missing 'id' at $sourceName:${index + 1}")
            val standard = (obj["st"] as? Int)
                ?: error("Missing integer 'st' at $sourceName:${index + 1}")
            val subject = (obj["sub"] as? String)?.trim()
                ?: error("Missing 'sub' at $sourceName:${index + 1}")
            val difficulty = (obj["d"] as? String)?.trim()
                ?: error("Missing 'd' at $sourceName:${index + 1}")
            val prompt = (obj["q"] as? String)?.trim()
                ?: error("Missing 'q' at $sourceName:${index + 1}")
            val correctAnswer = (obj["a"] as? String)?.trim()
                ?: error("Missing 'a' at $sourceName:${index + 1}")
            @Suppress("UNCHECKED_CAST")
            val wrongAnswers = (obj["w"] as? List<String>)?.map { it.trim() }
                ?: error("Missing string array 'w' at $sourceName:${index + 1}")
            val explanation = (obj["e"] as? String)?.trim()
                ?: error("Missing 'e' at $sourceName:${index + 1}")

            require(wrongAnswers.size == 3) {
                "Expected 3 wrongAnswers for '$id' at $sourceName:${index + 1}, got ${wrongAnswers.size}"
            }

            // Deterministically shuffle [correctAnswer] + wrongAnswers seeded by question ID
            // so options order is consistent across devices while balancing A/B/C/D positions.
            val seed = id.fold(1125899906842597L) { acc, ch -> acc * 31L + ch.code }
            val shuffledOptions = (listOf(correctAnswer) + wrongAnswers).shuffled(Random(seed))
            val correctIndex = shuffledOptions.indexOf(correctAnswer)
            require(correctIndex in 0..3) {
                "Failed to locate correctAnswer in shuffled options for '$id'"
            }

            result.add(
                TextbookSeedItem(
                    id = id,
                    standard = standard,
                    subject = subject,
                    difficulty = difficulty,
                    prompt = prompt,
                    correctAnswer = correctAnswer,
                    wrongAnswers = wrongAnswers,
                    options = shuffledOptions,
                    correctIndex = correctIndex,
                    explanation = explanation
                )
            )
        }
        return result
    }

    /**
     * Lightweight pure-Kotlin JSON object parser for single-line JSONL records containing
     * string values, integer values, and string arrays (works identically on Android & JVM tests).
     */
    private fun parseFlatJsonObject(
        input: String,
        sourceName: String,
        lineNumber: Int
    ): Map<String, Any> {
        var pos = 0
        val len = input.length

        fun skipWs() {
            while (pos < len && input[pos].isWhitespace()) pos++
        }

        fun fail(msg: String): Nothing =
            throw IllegalArgumentException("JSONL parse error at $sourceName:$lineNumber (col $pos): $msg")

        fun parseString(): String {
            if (pos >= len || input[pos] != '"') fail("Expected '\"'")
            pos++
            val sb = StringBuilder()
            while (pos < len) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= len) fail("Unterminated escape sequence")
                        when (val esc = input[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > len) fail("Invalid unicode escape")
                                val hex = input.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> fail("Unknown escape '\\$esc'")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            fail("Unterminated string literal")
        }

        fun parseInt(): Int {
            val start = pos
            if (pos < len && input[pos] == '-') pos++
            while (pos < len && input[pos].isDigit()) pos++
            if (pos == start) fail("Expected integer")
            return input.substring(start, pos).toInt()
        }

        fun parseStringArray(): List<String> {
            if (pos >= len || input[pos] != '[') fail("Expected '['")
            pos++
            val list = mutableListOf<String>()
            skipWs()
            if (pos < len && input[pos] == ']') {
                pos++
                return list
            }
            while (true) {
                skipWs()
                list.add(parseString())
                skipWs()
                if (pos >= len) fail("Unterminated array")
                when (input[pos++]) {
                    ',' -> continue
                    ']' -> return list
                    else -> fail("Expected ',' or ']' in array")
                }
            }
        }

        skipWs()
        if (pos >= len || input[pos] != '{') fail("Expected '{'")
        pos++
        val map = LinkedHashMap<String, Any>()
        skipWs()
        if (pos < len && input[pos] == '}') {
            pos++
            return map
        }
        while (true) {
            skipWs()
            val key = parseString()
            skipWs()
            if (pos >= len || input[pos] != ':') fail("Expected ':' after key '$key'")
            pos++
            skipWs()
            if (pos >= len) fail("Unexpected end of JSON after key '$key'")
            val value: Any = when (input[pos]) {
                '"' -> parseString()
                '[' -> parseStringArray()
                else -> parseInt()
            }
            map[key] = value
            skipWs()
            if (pos >= len) fail("Unterminated object")
            when (input[pos++]) {
                ',' -> continue
                '}' -> return map
                else -> fail("Expected ',' or '}' in object")
            }
        }
    }
}
