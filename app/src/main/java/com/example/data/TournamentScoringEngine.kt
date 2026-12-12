package com.example.data

data class ExamScoringResult(
    val netScore: Double,
    val correctCount: Int,
    val wrongCount: Int,
    val unansweredCount: Int,
    val totalQuestions: Int,
    val passed: Boolean,
    val completionDurationMillis: Long,
    val rank: Int,
    val rewardPoints: Long,
    val categoryPerformance: Map<String, Pair<Int, Int>>
)

/**
 * Single source of truth for GK League daily exam scoring, negative marking,
 * completion-time ranking priority, and rank-tier reward points calculation.
 *
 * Rules:
 * - Total questions: 20 (from Tamil Nadu Samacheer Kalvi Class 6–12 textbook bank)
 * - Time limit: 10 minutes (600,000 ms)
 * - Correct answer: +1.0 mark
 * - Wrong answer: -0.25 negative mark
 * - Skipped / unanswered: 0.0 mark
 * - Pass mark: 12.0 (60%)
 * - Ranking priority: Highest net score first, then fastest completion time, then earliest submission.
 * - Reward points (when passed):
 *   - Rank 1..10: 50 points
 *   - Rank 11..20: 20 points
 *   - Rank 21..30: 10 points
 *   - Rank 31+: 5 points
 *   - Fail (< 12): 0 points
 */
object TournamentScoringEngine {

    val LEADERBOARD_COMPARATOR: Comparator<TournamentSubmission> =
        compareByDescending<TournamentSubmission> { it.score }
            .thenBy { it.durationMillis }
            .thenBy { it.submittedAt?.toDate()?.time ?: Long.MAX_VALUE }

    val MONTHLY_LEADERBOARD_COMPARATOR: Comparator<MonthlyRanking> =
        compareByDescending<MonthlyRanking> { it.monthlyScore }
            .thenBy { it.totalDurationMillis }
            .thenBy { it.lastSubmittedAt?.toDate()?.time ?: Long.MAX_VALUE }

    const val TOP_MONTHLY_STUDENTS_LIMIT: Int = 100

    fun rankSubmissions(submissions: List<TournamentSubmission>): List<TournamentSubmission> {
        val (overridden, standard) = submissions.partition { it.adminRankOverride && it.rank >= 1L }
        val sortedStandard = standard.sortedWith(LEADERBOARD_COMPARATOR).toMutableList()
        if (overridden.isEmpty()) return sortedStandard

        val sortedOverrides = overridden.sortedWith(
            compareBy<TournamentSubmission> { it.rank }
                .then(LEADERBOARD_COMPARATOR)
        )
        sortedOverrides.forEach { entry ->
            val targetIndex = (entry.rank.toInt() - 1).coerceIn(0, sortedStandard.size)
            sortedStandard.add(targetIndex, entry)
        }
        return sortedStandard
    }

    fun rankMonthlyRankings(rankings: List<MonthlyRanking>): List<MonthlyRanking> {
        return rankings.sortedWith(MONTHLY_LEADERBOARD_COMPARATOR)
    }

    fun rankTop100MonthlyRankings(rankings: List<MonthlyRanking>): List<MonthlyRanking> {
        return rankMonthlyRankings(rankings).take(TOP_MONTHLY_STUDENTS_LIMIT)
    }

    fun calculateNetScore(correctCount: Int, wrongCount: Int): Double {
        return DailyExamRules.calculateNetScore(correctCount, wrongCount)
    }

    fun calculateRank(
        netScore: Double,
        completionDurationMillis: Long,
        existingSubmissions: List<TournamentSubmission>,
        currentUid: String
    ): Int {
        val clampedDuration = completionDurationMillis.coerceIn(1_000L, DailyExamRules.TIME_LIMIT_MILLIS)
        val betterCount = existingSubmissions
            .filter { it.uid != currentUid }
            .count { other ->
                when {
                    other.score > netScore -> true
                    other.score < netScore -> false
                    other.durationMillis < clampedDuration -> true
                    other.durationMillis > clampedDuration -> false
                    else -> true // Existing submission arrived earlier (first-to-submit tie-breaker)
                }
            }
        return betterCount + 1
    }

    fun calculateRewardPoints(rank: Int, passed: Boolean): Long {
        return DailyExamRules.rewardPointsForRank(rank = rank, passed = passed)
    }

    fun evaluateExam(
        questions: List<QuizQuestion>,
        selectedAnswers: List<Int>,
        completionDurationMillis: Long,
        existingSubmissions: List<TournamentSubmission>,
        currentUid: String
    ): ExamScoringResult {
        var correctCount = 0
        var wrongCount = 0
        var unansweredCount = 0
        val categoryAccumulator = mutableMapOf<String, Pair<Int, Int>>()

        questions.forEachIndexed { idx, question ->
            val chosen = selectedAnswers.getOrElse(idx) { -1 }
            val isCorrect = chosen == question.correctIndex
            when {
                chosen < 0 -> unansweredCount++
                isCorrect -> correctCount++
                else -> wrongCount++
            }
            val currentCat = categoryAccumulator[question.category] ?: (0 to 0)
            categoryAccumulator[question.category] =
                (currentCat.first + if (isCorrect) 1 else 0) to (currentCat.second + 1)
        }

        val clampedDuration = completionDurationMillis.coerceIn(1_000L, DailyExamRules.TIME_LIMIT_MILLIS)
        val netScore = calculateNetScore(correctCount = correctCount, wrongCount = wrongCount)
        val passed = DailyExamRules.isPassed(netScore)
        val rank = calculateRank(
            netScore = netScore,
            completionDurationMillis = clampedDuration,
            existingSubmissions = existingSubmissions,
            currentUid = currentUid
        )
        val rewardPoints = calculateRewardPoints(rank = rank, passed = passed)

        return ExamScoringResult(
            netScore = netScore,
            correctCount = correctCount,
            wrongCount = wrongCount,
            unansweredCount = unansweredCount,
            totalQuestions = questions.size,
            passed = passed,
            completionDurationMillis = clampedDuration,
            rank = rank,
            rewardPoints = rewardPoints,
            categoryPerformance = categoryAccumulator
        )
    }
}
