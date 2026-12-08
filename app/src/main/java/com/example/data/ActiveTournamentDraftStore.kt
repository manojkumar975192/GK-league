package com.example.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Crash-safe snapshot of an in-progress official daily tournament.
 * Persisted locally on start and on every answer change so that if a student
 * force-closes or swipes away the app without submitting, the marked answers so far
 * are automatically submitted on next launch and today's single attempt is permanently closed.
 */
data class ActiveTournamentDraft(
    val uid: String,
    val dateKey: String,
    val title: String,
    val theme: String,
    val startedAtMillis: Long,
    val lastUpdatedAtMillis: Long,
    val questions: List<QuizQuestion>,
    val selectedAnswers: List<Int>
) {
    fun toDailyTournament(): DailyTournament = DailyTournament(
        docId = "${dateKey}_$uid",
        dateKey = dateKey,
        title = title,
        theme = theme,
        questions = questions,
        createdByUid = uid
    )

    fun computeAbandonedDurationMillis(): Long {
        return (lastUpdatedAtMillis - startedAtMillis).coerceIn(1_000L, DailyExamRules.TIME_LIMIT_MILLIS)
    }
}

/**
 * Pure Kotlin serialization codec for [ActiveTournamentDraft] with zero Android runtime
 * dependencies so it works identically on Android devices and JVM unit tests.
 */
object ActiveTournamentDraftCodec {
    private const val FORMAT_VERSION = "v1"
    private const val FIELD_SEP = "\u001F"

    private fun escape(raw: String): String = buildString(raw.length) {
        for (ch in raw) {
            when (ch) {
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\u001F' -> append("\\u001F")
                else -> append(ch)
            }
        }
    }

    private fun unescape(raw: String): String = buildString(raw.length) {
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                when (raw[i + 1]) {
                    '\\' -> {
                        append('\\')
                        i += 2
                    }
                    'n' -> {
                        append('\n')
                        i += 2
                    }
                    'r' -> {
                        append('\r')
                        i += 2
                    }
                    'u' -> {
                        if (i + 5 < raw.length && raw.substring(i + 2, i + 6).equals("001F", ignoreCase = true)) {
                            append('\u001F')
                            i += 6
                        } else {
                            append(ch)
                            i++
                        }
                    }
                    else -> {
                        append(raw[i + 1])
                        i += 2
                    }
                }
            } else {
                append(ch)
                i++
            }
        }
    }

    fun encode(draft: ActiveTournamentDraft): String = buildString {
        appendLine(
            listOf(
                FORMAT_VERSION,
                escape(draft.uid),
                escape(draft.dateKey),
                escape(draft.title),
                escape(draft.theme),
                draft.startedAtMillis.toString(),
                draft.lastUpdatedAtMillis.toString(),
                draft.selectedAnswers.joinToString(",")
            ).joinToString(FIELD_SEP)
        )
        draft.questions.forEach { q ->
            appendLine(
                listOf(
                    escape(q.id),
                    escape(q.category),
                    escape(q.difficulty),
                    escape(q.prompt),
                    q.correctIndex.toString(),
                    escape(q.explanation),
                    q.options.size.toString(),
                    *q.options.map { escape(it) }.toTypedArray()
                ).joinToString(FIELD_SEP)
            )
        }
    }

    fun decode(raw: String?): ActiveTournamentDraft? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val lines = raw.lineSequence().filter { it.isNotEmpty() }.toList()
            if (lines.size < 2) return null

            val header = lines[0].split(FIELD_SEP)
            if (header.size < 8 || header[0] != FORMAT_VERSION) return null

            val uid = unescape(header[1])
            val dateKey = unescape(header[2])
            val title = unescape(header[3])
            val theme = unescape(header[4])
            val startedAt = header[5].toLong()
            val lastUpdatedAt = header[6].toLong()
            val selectedAnswers = if (header[7].isBlank()) {
                emptyList()
            } else {
                header[7].split(",").map { it.toInt() }
            }

            val questions = lines.drop(1).mapNotNull { line ->
                val parts = line.split(FIELD_SEP)
                if (parts.size < 7) return@mapNotNull null
                val optCount = parts[6].toIntOrNull() ?: return@mapNotNull null
                if (parts.size < 7 + optCount) return@mapNotNull null
                val options = (0 until optCount).map { idx -> unescape(parts[7 + idx]) }
                QuizQuestion(
                    id = unescape(parts[0]),
                    category = unescape(parts[1]),
                    difficulty = unescape(parts[2]),
                    prompt = unescape(parts[3]),
                    options = options,
                    correctIndex = parts[4].toInt(),
                    explanation = unescape(parts[5])
                )
            }

            if (uid.isBlank() || dateKey.isBlank() || questions.isEmpty()) return null
            val normalizedAnswers = List(questions.size) { idx ->
                selectedAnswers.getOrElse(idx) { -1 }
            }

            ActiveTournamentDraft(
                uid = uid,
                dateKey = dateKey,
                title = title,
                theme = theme,
                startedAtMillis = startedAt,
                lastUpdatedAtMillis = lastUpdatedAt,
                questions = questions,
                selectedAnswers = normalizedAnswers
            )
        }.getOrNull()
    }
}

class ActiveTournamentDraftStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun keyForUid(uid: String): String = "active_draft_$uid"

    fun saveDraft(draft: ActiveTournamentDraft) {
        prefs.edit()
            .putString(keyForUid(draft.uid), ActiveTournamentDraftCodec.encode(draft))
            .commit()
    }

    fun loadDraft(uid: String): ActiveTournamentDraft? {
        if (uid.isBlank()) return null
        return ActiveTournamentDraftCodec.decode(prefs.getString(keyForUid(uid), null))
    }

    fun clearDraft(uid: String) {
        if (uid.isBlank()) return
        prefs.edit()
            .remove(keyForUid(uid))
            .commit()
    }

    companion object {
        private const val PREFS_NAME = "gk_league_active_tournament_draft"
    }
}
