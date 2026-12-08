package com.example

import com.example.data.ActiveTournamentDraft
import com.example.data.ActiveTournamentDraftCodec
import com.example.data.DailyExamRules
import com.example.data.LeagueTimeUtils
import com.example.data.MonthlyRanking
import com.example.data.PracticeTournamentRules
import com.example.data.QuizQuestion
import com.example.data.TamilNaduTextbookData
import com.example.data.TextbookQuestion
import com.example.data.TournamentScheduleEngine
import com.example.data.TournamentScoringEngine
import com.example.data.TournamentSubmission
import com.example.data.TournamentWindowPhase
import com.google.firebase.Timestamp
import java.io.File
import java.util.Calendar
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentScoringEngineTest {

    private fun sampleQuestions(count: Int = DailyExamRules.TOTAL_QUESTIONS): List<QuizQuestion> {
        return List(count) { idx ->
            QuizQuestion(
                id = "q${idx + 1}",
                category = "அறிவியல்",
                difficulty = "வகுப்பு ${(idx % 7) + 6}",
                prompt = "வினா ${idx + 1}",
                options = listOf("A", "B", "C", "D"),
                correctIndex = 0,
                explanation = "விளக்கம்"
            )
        }
    }

    @Test
    fun calculateNetScore_appliesPositiveAndNegativeMarksAccurately() {
        assertEquals(20, DailyExamRules.TOTAL_QUESTIONS)
        assertEquals(10, DailyExamRules.TIME_LIMIT_MINUTES)
        assertEquals(600_000L, DailyExamRules.TIME_LIMIT_MILLIS)
        assertEquals(12.0, DailyExamRules.PASS_MARK, 0.001)

        // 15 correct (+15.0), 4 wrong (-1.0), 1 skipped (0.0) => 14.0
        val netScore = TournamentScoringEngine.calculateNetScore(correctCount = 15, wrongCount = 4)
        assertEquals(14.0, netScore, 0.001)

        // Boundary: 13 correct, 4 wrong => 12.0 (exact pass)
        val exactPass = TournamentScoringEngine.calculateNetScore(correctCount = 13, wrongCount = 4)
        assertEquals(12.0, exactPass, 0.001)
        assertTrue(DailyExamRules.isPassed(exactPass))

        // Boundary: 12 correct, 1 wrong => 11.75 (fail)
        val justBelowPass = TournamentScoringEngine.calculateNetScore(correctCount = 12, wrongCount = 1)
        assertEquals(11.75, justBelowPass, 0.001)
        assertFalse(DailyExamRules.isPassed(justBelowPass))
    }

    @Test
    fun rankSubmissions_prioritizesHigherScoreThenFasterCompletionTimeThenEarliestSubmission() {
        val slowHighScore = TournamentSubmission(
            uid = "u1",
            score = 18.0,
            durationMillis = 540_000L,
            submittedAt = Timestamp(1000L, 0)
        )
        val fastTiedScore = TournamentSubmission(
            uid = "u2",
            score = 15.0,
            durationMillis = 240_000L,
            submittedAt = Timestamp(2000L, 0)
        )
        val slowTiedScoreEarlierSubmit = TournamentSubmission(
            uid = "u3",
            score = 15.0,
            durationMillis = 420_000L,
            submittedAt = Timestamp(1100L, 0)
        )
        val exactTieLaterSubmit = TournamentSubmission(
            uid = "u4",
            score = 15.0,
            durationMillis = 240_000L,
            submittedAt = Timestamp(2500L, 0)
        )

        val ranked = TournamentScoringEngine.rankSubmissions(
            listOf(exactTieLaterSubmit, slowTiedScoreEarlierSubmit, fastTiedScore, slowHighScore)
        )

        assertEquals(listOf("u1", "u2", "u4", "u3"), ranked.map { it.uid })
    }

    @Test
    fun calculateRewardPoints_matchesAllRankTiersAndFailRule() {
        assertEquals(50L, TournamentScoringEngine.calculateRewardPoints(rank = 1, passed = true))
        assertEquals(50L, TournamentScoringEngine.calculateRewardPoints(rank = 10, passed = true))
        assertEquals(20L, TournamentScoringEngine.calculateRewardPoints(rank = 11, passed = true))
        assertEquals(20L, TournamentScoringEngine.calculateRewardPoints(rank = 20, passed = true))
        assertEquals(10L, TournamentScoringEngine.calculateRewardPoints(rank = 21, passed = true))
        assertEquals(10L, TournamentScoringEngine.calculateRewardPoints(rank = 30, passed = true))
        assertEquals(5L, TournamentScoringEngine.calculateRewardPoints(rank = 31, passed = true))
        assertEquals(5L, TournamentScoringEngine.calculateRewardPoints(rank = 100, passed = true))

        // Failing (< 12) always awards 0 points regardless of rank
        assertEquals(0L, TournamentScoringEngine.calculateRewardPoints(rank = 1, passed = false))
    }

    @Test
    fun evaluateExam_computesNegativeMarksCompletionTimeRankAndRewardsEndToEnd() {
        val questions = sampleQuestions(20)
        // 15 correct, 4 wrong (-1.0), 1 unanswered => net score 14.0 (pass >= 12)
        val answers = List(20) { idx ->
            when {
                idx < 15 -> 0 // correct
                idx < 19 -> 1 // wrong
                else -> -1    // skipped
            }
        }
        val existingSubmissions = listOf(
            TournamentSubmission(uid = "better_score", score = 17.0, durationMillis = 480_000L),
            TournamentSubmission(uid = "same_score_faster", score = 14.0, durationMillis = 200_000L),
            TournamentSubmission(uid = "same_score_slower", score = 14.0, durationMillis = 450_000L)
        )

        val result = TournamentScoringEngine.evaluateExam(
            questions = questions,
            selectedAnswers = answers,
            completionDurationMillis = 320_000L, // 5m 20s — faster than 450s, slower than 200s
            existingSubmissions = existingSubmissions,
            currentUid = "me"
        )

        assertEquals(14.0, result.netScore, 0.001)
        assertEquals(15, result.correctCount)
        assertEquals(4, result.wrongCount)
        assertEquals(1, result.unansweredCount)
        assertEquals(20, result.totalQuestions)
        assertTrue(result.passed)
        // Ranked behind better_score (17.0) and same_score_faster (14.0 in 200s), ahead of same_score_slower (14.0 in 450s)
        assertEquals(3, result.rank)
        assertEquals(50L, result.rewardPoints)
    }

    @Test
    fun textbookBank_containsValidQuestionsAcrossClasses6To12() {
        val assetsBaseDir = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        ).firstOrNull { it.isDirectory }
            ?: error("Could not locate assets directory from ${File(".").absolutePath}")

        val bank = TamilNaduTextbookData.ASSET_FILES.flatMap { relativePath ->
            val file = File(assetsBaseDir, relativePath)
            assertTrue("Missing asset file: ${file.absolutePath}", file.isFile)
            file.useLines(Charsets.UTF_8) { lines ->
                TamilNaduTextbookData.parseJsonlLines(lines, relativePath)
            }
        }

        assertTrue("Expected > 1,000 textbook questions, got ${bank.size}", bank.size >= 1050)
        assertEquals("All question IDs must be unique", bank.size, bank.map { it.id }.toSet().size)

        for (std in 6..12) {
            val stdCount = bank.count { it.standard == std }
            assertTrue("Expected at least 150 questions for Class $std, got $stdCount", stdCount >= 150)
        }

        val validSubjects = TamilNaduTextbookData.SUBJECTS.toSet()
        val indexCounts = IntArray(4)

        bank.forEach { q ->
            assertTrue("Invalid standard for ${q.id}", q.standard in 6..12)
            assertTrue("Unknown subject '${q.subject}' for ${q.id}", q.subject in validSubjects)
            assertTrue("Subject length out of bounds for ${q.id}", q.subject.length in 2..60)
            assertTrue("Category length out of bounds for ${q.id}", q.category.length in 2..80)
            assertTrue("Difficulty length out of bounds for ${q.id}", q.difficulty.length in 2..30)
            assertTrue("Prompt length out of bounds (${q.prompt.length}) for ${q.id}", q.prompt.length in 5..500)
            assertTrue("Explanation length out of bounds (${q.explanation.length}) for ${q.id}", q.explanation.length in 3..400)

            assertTrue("CorrectAnswer length out of bounds for ${q.id}", q.correctAnswer.length in 1..200)
            assertEquals("Expected 3 wrongAnswers for ${q.id}", 3, q.wrongAnswers.size)
            assertEquals("WrongAnswers must be distinct for ${q.id}", 3, q.wrongAnswers.toSet().size)
            assertFalse("WrongAnswers must not contain correctAnswer for ${q.id}", q.correctAnswer in q.wrongAnswers)
            q.wrongAnswers.forEach { wrong ->
                assertTrue("WrongAnswer length out of bounds for ${q.id}", wrong.length in 1..200)
            }

            assertEquals("Expected 4 shuffled options for ${q.id}", 4, q.options.size)
            assertEquals("Shuffled options must be distinct for ${q.id}", 4, q.options.toSet().size)
            assertTrue("correctIndex must be 0..3 for ${q.id}", q.correctIndex in 0..3)
            assertEquals("options[correctIndex] must match correctAnswer for ${q.id}", q.correctAnswer, q.options[q.correctIndex])
            q.options.forEach { opt ->
                assertTrue("Option length out of bounds for ${q.id}", opt.length in 1..200)
            }
            indexCounts[q.correctIndex]++
        }

        // Verify deterministic shuffling distributes correctIndex across A/B/C/D evenly
        indexCounts.forEachIndexed { idx, count ->
            assertTrue(
                "Expected balanced correctIndex distribution for slot $idx, got $count/${bank.size}",
                count >= 150
            )
        }
    }

    @Test
    fun rankMonthlyRankings_prioritizesMonthlyScoreThenFastestCumulativeTimeThenEarliestSubmission() {
        val topScorer = MonthlyRanking(
            uid = "m1",
            monthlyScore = 250L,
            totalDurationMillis = 3_600_000L,
            lastSubmittedAt = Timestamp(5000L, 0)
        )
        val tiedFast = MonthlyRanking(
            uid = "m2",
            monthlyScore = 200L,
            totalDurationMillis = 1_800_000L,
            lastSubmittedAt = Timestamp(4000L, 0)
        )
        val tiedSlowEarlier = MonthlyRanking(
            uid = "m3",
            monthlyScore = 200L,
            totalDurationMillis = 2_400_000L,
            lastSubmittedAt = Timestamp(1000L, 0)
        )
        val tiedExactEarlier = MonthlyRanking(
            uid = "m4",
            monthlyScore = 200L,
            totalDurationMillis = 1_800_000L,
            lastSubmittedAt = Timestamp(2000L, 0)
        )

        val ranked = TournamentScoringEngine.rankMonthlyRankings(
            listOf(tiedSlowEarlier, tiedFast, topScorer, tiedExactEarlier)
        )
        assertEquals(listOf("m1", "m4", "m2", "m3"), ranked.map { it.uid })
    }

    @Test
    fun rankTop100MonthlyRankings_returnsStrictTop100ByAccumulatedPoints() {
        assertEquals(100, TournamentScoringEngine.TOP_MONTHLY_STUDENTS_LIMIT)
        val students = (1..125).map { idx ->
            MonthlyRanking(
                uid = "student_$idx",
                monthKey = "2026-11",
                studentName = "மாணவர் $idx",
                monthlyScore = (idx * 5L),
                totalDurationMillis = (150 - idx) * 1000L,
                lastSubmittedAt = Timestamp(1000L + idx, 0)
            )
        }.shuffled(Random(42))

        val top100 = TournamentScoringEngine.rankTop100MonthlyRankings(students)
        assertEquals(100, top100.size)
        assertEquals("student_125", top100.first().uid)
        assertEquals(625L, top100.first().monthlyScore)
        assertEquals("student_26", top100.last().uid)
        assertEquals(130L, top100.last().monthlyScore)
    }

    @Test
    fun monthKeyWithOffset_stepsBackwardAcrossYearBoundaryCorrectly() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.FEBRUARY, 15, 10, 0, 0)
        }
        assertEquals("2026-02", LeagueTimeUtils.monthKeyWithOffset(0, cal.time))
        assertEquals("2026-01", LeagueTimeUtils.monthKeyWithOffset(1, cal.time))
        assertEquals("2025-12", LeagueTimeUtils.monthKeyWithOffset(2, cal.time))
        assertEquals("05:30", LeagueTimeUtils.formatCompactDuration(330_000L))
        assertEquals("1:05:00", LeagueTimeUtils.formatCompactDuration(3_900_000L))
    }

    @Test
    fun textbookQuestion_toShuffledQuizQuestion_shufflesCorrectAndWrongAnswersFreshly() {
        val tq = TextbookQuestion(
            docId = "tn_10_01",
            standard = 10,
            subject = "அறிவியல்",
            category = "வகுப்பு 10 • அறிவியல்",
            difficulty = "நடுத்தரம்",
            prompt = "விசையின் SI அலகு எது?",
            correctAnswer = "நியூட்டன்",
            wrongAnswers = listOf("ஜூல்", "வாட்", "பாஸ்கல்"),
            options = listOf("ஜூல்", "நியூட்டன்", "வாட்", "பாஸ்கல்"),
            correctIndex = 1,
            explanation = "விசையின் SI அலகு நியூட்டன்."
        )

        val expectedSet = setOf("நியூட்டன்", "ஜூல்", "வாட்", "பாஸ்கல்")
        val observedIndices = mutableSetOf<Int>()
        val observedOrders = mutableSetOf<List<String>>()

        for (seed in 1..40) {
            val shuffled = tq.toShuffledQuizQuestion(overrideId = "q1", random = Random(seed))
            assertEquals("q1", shuffled.id)
            assertEquals(4, shuffled.options.size)
            assertEquals(expectedSet, shuffled.options.toSet())
            assertTrue(shuffled.correctIndex in 0..3)
            assertEquals("நியூட்டன்", shuffled.options[shuffled.correctIndex])
            observedIndices.add(shuffled.correctIndex)
            observedOrders.add(shuffled.options)
        }

        assertTrue("Expected fresh shuffles to vary correctIndex across slots", observedIndices.size >= 3)
        assertTrue("Expected fresh shuffles to vary option orderings", observedOrders.size >= 6)

        // Legacy fallback when correctAnswer/wrongAnswers are missing
        val legacy = TextbookQuestion(
            docId = "legacy_1",
            standard = 8,
            subject = "வரலாறு",
            prompt = "பழைய வினா?",
            options = listOf("சரி", "தவறு 1", "தவறு 2", "தவறு 3"),
            correctIndex = 0,
            explanation = "விளக்கம்"
        )
        val shuffledLegacy = legacy.toShuffledQuizQuestion(random = Random(99))
        assertEquals(4, shuffledLegacy.options.size)
        assertEquals("சரி", shuffledLegacy.options[shuffledLegacy.correctIndex])
    }

    @Test
    fun activeTournamentDraftCodec_roundTripsTamilQuestionsAndPartialAnswersForForceCloseRecovery() {
        val questions = sampleQuestions(20)
        val partialAnswers = List(20) { idx ->
            when {
                idx < 8 -> 0  // answered correctly before force-close
                idx < 10 -> 2 // answered wrongly before force-close
                else -> -1    // unanswered
            }
        }
        val draft = ActiveTournamentDraft(
            uid = "student_abc",
            dateKey = "2026-11-26",
            title = "தமிழ்நாடு சமச்சீர் கல்வி GK தேர்வு • 2026-11-26",
            theme = TamilNaduTextbookData.DAILY_TOURNAMENT_THEME,
            startedAtMillis = 1_000_000L,
            lastUpdatedAtMillis = 1_180_000L, // 3 minutes elapsed before force-close
            questions = questions,
            selectedAnswers = partialAnswers
        )

        val encoded = ActiveTournamentDraftCodec.encode(draft)
        val decoded = ActiveTournamentDraftCodec.decode(encoded)
        assertEquals(draft, decoded)
        assertEquals(180_000L, decoded!!.computeAbandonedDurationMillis())

        // Evaluating the force-closed partial draft: 8 correct (+8), 2 wrong (-0.5), 10 skipped => 7.5 (fail < 12)
        val eval = TournamentScoringEngine.evaluateExam(
            questions = decoded.questions,
            selectedAnswers = decoded.selectedAnswers,
            completionDurationMillis = decoded.computeAbandonedDurationMillis(),
            existingSubmissions = emptyList(),
            currentUid = decoded.uid
        )
        assertEquals(7.5, eval.netScore, 0.001)
        assertEquals(8, eval.correctCount)
        assertEquals(2, eval.wrongCount)
        assertEquals(10, eval.unansweredCount)
        assertFalse(eval.passed)
        assertEquals(0L, eval.rewardPoints)
    }

    @Test
    fun tournamentScheduleEngine_enforces8PmTo815PmIstWindowAndPracticeAvailability() {
        assertEquals(10, PracticeTournamentRules.TOTAL_QUESTIONS)
        assertEquals(5, PracticeTournamentRules.TIME_LIMIT_MINUTES)
        assertEquals(300_000L, PracticeTournamentRules.TIME_LIMIT_MILLIS)
        assertEquals(1L, PracticeTournamentRules.PARTICIPATION_REWARD_POINTS)

        fun istMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int, second: Int): Long {
            return Calendar.getInstance(TournamentScheduleEngine.istTimeZone()).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthZeroBased)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, second)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        // 19:59:00 IST -> UPCOMING_TODAY, 60s until 8:00 PM IST, practice OPEN
        val beforeWindow = TournamentScheduleEngine.evaluate(istMillis(2026, Calendar.NOVEMBER, 26, 19, 59, 0))
        assertEquals(TournamentWindowPhase.UPCOMING_TODAY, beforeWindow.phase)
        assertFalse(beforeWindow.isOfficialEntryOpen)
        assertTrue(beforeWindow.isPracticeAvailable(hasCompletedTodayOfficial = false))
        assertEquals(60_000L, beforeWindow.millisUntilTransition)
        assertEquals("2026-11-26", beforeWindow.todayDateKey)

        // 20:00:00 IST -> LIVE_OPEN, 15m left, practice paused until official finished
        val exactOpen = TournamentScheduleEngine.evaluate(istMillis(2026, Calendar.NOVEMBER, 26, 20, 0, 0))
        assertEquals(TournamentWindowPhase.LIVE_OPEN, exactOpen.phase)
        assertTrue(exactOpen.isOfficialEntryOpen)
        assertFalse(exactOpen.isPracticeAvailable(hasCompletedTodayOfficial = false))
        assertTrue(exactOpen.isPracticeAvailable(hasCompletedTodayOfficial = true))
        assertEquals(900_000L, exactOpen.millisUntilTransition)
        assertEquals("15:00", TournamentScheduleEngine.formatCountdownHms(exactOpen.millisUntilTransition))

        // 20:14:59 IST -> still LIVE_OPEN, 1s left
        val lastSecondOpen = TournamentScheduleEngine.evaluate(istMillis(2026, Calendar.NOVEMBER, 26, 20, 14, 59))
        assertEquals(TournamentWindowPhase.LIVE_OPEN, lastSecondOpen.phase)
        assertTrue(lastSecondOpen.isOfficialEntryOpen)
        assertEquals(1_000L, lastSecondOpen.millisUntilTransition)

        // 20:15:00 IST -> CLOSED_FOR_TODAY, 23h 45m until next 8:00 PM IST, practice OPEN again
        val exactClose = TournamentScheduleEngine.evaluate(istMillis(2026, Calendar.NOVEMBER, 26, 20, 15, 0))
        assertEquals(TournamentWindowPhase.CLOSED_FOR_TODAY, exactClose.phase)
        assertFalse(exactClose.isOfficialEntryOpen)
        assertTrue(exactClose.isPracticeAvailable(hasCompletedTodayOfficial = false))
        assertEquals(23L * 3600_000L + 45L * 60_000L, exactClose.millisUntilTransition)
        assertEquals("23:45:00", TournamentScheduleEngine.formatCountdownHms(exactClose.millisUntilTransition))
    }
}
