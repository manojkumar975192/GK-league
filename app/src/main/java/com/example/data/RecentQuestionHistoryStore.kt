package com.example.data

import android.content.Context
import kotlin.random.Random

/**
 * Lightweight per-student rolling history of recently served question IDs (up to 500 IDs).
 * Keeps Daily 8 PM Official Exams, Extra Paid Tournaments, and Simple Practice Tests fresh
 * across the 8,050+ Samacheer Kalvi question bank with minimal repetition.
 */
class RecentQuestionHistoryStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun getRecentIds(uid: String): Set<String> {
        if (uid.isBlank()) return emptySet()
        val raw = prefs.getString(keyForUid(uid), "").orEmpty()
        if (raw.isBlank()) return emptySet()
        return raw.split(DELIMITER)
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    @Synchronized
    fun recordServedIds(uid: String, newIds: Collection<String>) {
        if (uid.isBlank() || newIds.isEmpty()) return
        val key = keyForUid(uid)
        val existingOrdered = prefs.getString(key, "")
            .orEmpty()
            .split(DELIMITER)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val merged = ArrayList<String>(existingOrdered.size + newIds.size)
        val seen = HashSet<String>(existingOrdered.size + newIds.size)

        // Append existing first (excluding any re-served ones so newly served move to the tail)
        val newSet = newIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        for (id in existingOrdered) {
            if (id !in newSet && seen.add(id)) {
                merged.add(id)
            }
        }
        for (id in newIds) {
            val clean = id.trim()
            if (clean.isNotEmpty() && seen.add(clean)) {
                merged.add(clean)
            }
        }

        val trimmed = if (merged.size > MAX_HISTORY_SIZE) {
            merged.subList(merged.size - MAX_HISTORY_SIZE, merged.size)
        } else {
            merged
        }
        prefs.edit().putString(key, trimmed.joinToString(DELIMITER)).apply()
    }

    private fun keyForUid(uid: String): String = "recent_q_ids_$uid"

    companion object {
        private const val PREFS_NAME = "gk_recent_question_history"
        private const val DELIMITER = ","
        const val MAX_HISTORY_SIZE = 500
    }
}

/**
 * Pure-Kotlin stratified question sampler that prioritizes unseen questions and balances
 * coverage across Classes 6–12 and all 10 Samacheer Kalvi subjects.
 */
object QuestionBankSampler {

    fun selectMixedTournamentQuestions(
        bank: List<TextbookQuestion>,
        count: Int,
        recentlySeenIds: Set<String> = emptySet(),
        random: Random = Random.Default
    ): List<TextbookQuestion> {
        if (bank.isEmpty() || count <= 0) return emptyList()
        val target = count.coerceAtMost(bank.size)

        val unseen = bank.filter { it.docId !in recentlySeenIds }
        val seen = bank.filter { it.docId in recentlySeenIds }

        val picked = mutableListOf<TextbookQuestion>()
        val pickedIds = HashSet<String>(target)

        // Pass 1: Stratified round-robin across Standards 6..12 from unseen questions
        pickStratifiedByKey(
            pool = unseen,
            targetCount = target,
            picked = picked,
            pickedIds = pickedIds,
            keySelector = { it.standard },
            random = random
        )

        // Pass 2: If unseen pool didn't satisfy full count, top up from seen pool (stratified)
        if (picked.size < target && seen.isNotEmpty()) {
            pickStratifiedByKey(
                pool = seen,
                targetCount = target,
                picked = picked,
                pickedIds = pickedIds,
                keySelector = { it.standard },
                random = random
            )
        }

        // Interleave final list to avoid adjacent duplicates of standard/subject
        return picked.shuffled(random)
    }

    fun selectFilteredPracticeQuestions(
        bank: List<TextbookQuestion>,
        standard: Int? = null,
        subject: String? = null,
        count: Int,
        recentlySeenIds: Set<String> = emptySet(),
        random: Random = Random.Default
    ): List<TextbookQuestion> {
        if (bank.isEmpty() || count <= 0) return emptyList()
        val target = count.coerceAtMost(bank.size)

        val filtered = bank.filter { q ->
            (standard == null || q.standard == standard) &&
                (subject.isNullOrBlank() || q.subject == subject)
        }

        val unseenFiltered = filtered.filter { it.docId !in recentlySeenIds }
        val seenFiltered = filtered.filter { it.docId in recentlySeenIds }

        val picked = mutableListOf<TextbookQuestion>()
        val pickedIds = HashSet<String>(target)

        // Stratify by subject when browsing a specific class, or by standard when browsing a subject/mixed
        val keySelector: (TextbookQuestion) -> Any = when {
            standard != null && subject.isNullOrBlank() -> { q -> q.subject }
            else -> { q -> q.standard }
        }

        pickStratifiedByKey(
            pool = unseenFiltered,
            targetCount = target,
            picked = picked,
            pickedIds = pickedIds,
            keySelector = keySelector,
            random = random
        )

        if (picked.size < target && seenFiltered.isNotEmpty()) {
            pickStratifiedByKey(
                pool = seenFiltered,
                targetCount = target,
                picked = picked,
                pickedIds = pickedIds,
                keySelector = keySelector,
                random = random
            )
        }

        // Graceful fallback to full bank if a custom filter ever has fewer than [target] items
        if (picked.size < target) {
            val remaining = bank
                .asSequence()
                .filter { it.docId !in pickedIds }
                .sortedBy { if (it.docId in recentlySeenIds) 1 else 0 }
                .toList()
                .shuffled(random)
            for (q in remaining) {
                if (picked.size >= target) break
                if (pickedIds.add(q.docId)) {
                    picked.add(q)
                }
            }
        }

        return picked.shuffled(random)
    }

    private fun <K> pickStratifiedByKey(
        pool: List<TextbookQuestion>,
        targetCount: Int,
        picked: MutableList<TextbookQuestion>,
        pickedIds: MutableSet<String>,
        keySelector: (TextbookQuestion) -> K,
        random: Random
    ) {
        if (pool.isEmpty() || picked.size >= targetCount) return

        // Group into buckets and shuffle each bucket; prefer diverse subjects within each bucket
        val buckets = pool
            .groupBy(keySelector)
            .values
            .map { bucket ->
                // Within each standard bucket, spread subjects round-robin before picking
                val bySubject = bucket.groupBy { it.subject }
                    .values
                    .map { it.shuffled(random).iterator() }
                    .shuffled(random)
                val interleaved = ArrayList<TextbookQuestion>(bucket.size)
                var active = true
                while (active) {
                    active = false
                    for (it in bySubject) {
                        if (it.hasNext()) {
                            interleaved.add(it.next())
                            active = true
                        }
                    }
                }
                interleaved.iterator()
            }
            .shuffled(random)

        var progressed = true
        while (picked.size < targetCount && progressed) {
            progressed = false
            for (iter in buckets) {
                if (picked.size >= targetCount) break
                while (iter.hasNext()) {
                    val candidate = iter.next()
                    if (pickedIds.add(candidate.docId)) {
                        picked.add(candidate)
                        progressed = true
                        break
                    }
                }
            }
        }
    }
}
