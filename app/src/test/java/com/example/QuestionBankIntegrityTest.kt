package com.example

import com.example.data.QuestionBankSampler
import com.example.data.QuestionBankSummary
import com.example.data.TamilNaduTextbookData
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionBankIntegrityTest {

    private fun resolveAssetsRoot(): File {
        val candidates = listOf(
            File("src/main/assets"),
            File("app/src/main/assets")
        )
        return candidates.firstOrNull { it.exists() && it.isDirectory }
            ?: error("Could not locate Android assets directory from ${File(".").absolutePath}")
    }

    @Test
    fun allFourteenSamacheerKalviJsonlFilesParseCleanlyAndMeetTargets() {
        val assetsRoot = resolveAssetsRoot()
        assertEquals(14, TamilNaduTextbookData.ASSET_FILES.size)

        val allItems = mutableListOf<com.example.data.TextbookSeedItem>()
        val seenIds = HashSet<String>(9000)

        for (assetRelPath in TamilNaduTextbookData.ASSET_FILES) {
            val file = File(assetsRoot, assetRelPath)
            assertTrue("Missing asset file: ${file.path}", file.exists())
            val parsed = file.bufferedReader(Charsets.UTF_8).useLines { lines ->
                TamilNaduTextbookData.parseJsonlLines(lines, assetRelPath)
            }
            val expectedCount = if (assetRelPath.endsWith("_ext.jsonl")) 1000 else 150
            assertEquals("Unexpected count in $assetRelPath", expectedCount, parsed.size)

            for (item in parsed) {
                assertTrue("Duplicate ID ${item.id} in $assetRelPath", seenIds.add(item.id))
                assertTrue("Invalid standard ${item.standard} for ${item.id}", item.standard in 6..12)
                assertTrue("Invalid subject '${item.subject}' for ${item.id}", item.subject in TamilNaduTextbookData.SUBJECTS)
                assertEquals(4, item.options.size)
                assertEquals(3, item.wrongAnswers.size)
                assertEquals(item.correctAnswer, item.options[item.correctIndex])
                assertFalse("Correct answer duplicated in wrongAnswers for ${item.id}", item.correctAnswer in item.wrongAnswers)
                assertEquals("Wrong answers not distinct for ${item.id}", 3, item.wrongAnswers.toSet().size)
            }
            allItems.addAll(parsed)
        }

        // Verify 8,050 total (1,150 per class) across Classes 6..12
        assertEquals(8050, allItems.size)
        val questions = allItems.map { it.toTextbookQuestion() }
        val summary = QuestionBankSummary.fromQuestions(questions)
        assertEquals(8050, summary.totalCount)

        for (std in 6..12) {
            assertEquals("Expected 1,150 questions for Class $std", 1150, summary.countsByStandard[std])
        }
        for (subject in TamilNaduTextbookData.SUBJECTS) {
            val count = summary.countsBySubject[subject] ?: 0
            assertTrue("Subject '$subject' should have >= 150 questions, got $count", count >= 150)
        }
        // Higher Secondary Class 11–12 subject splits check
        for (hsSub in TamilNaduTextbookData.HIGHER_SECONDARY_SUBJECTS) {
            val hsQuestions = questions.filter { it.subject == hsSub }
            assertTrue("$hsSub must be populated", hsQuestions.size >= 200)
            assertTrue("$hsSub should belong to Class 11–12", hsQuestions.all { it.standard in 11..12 })
        }
    }

    @Test
    fun stratifiedSamplerAvoidsRecentlySeenAndCoversAllStandards() {
        val assetsRoot = resolveAssetsRoot()
        val questions = TamilNaduTextbookData.ASSET_FILES.flatMap { rel ->
            File(assetsRoot, rel).bufferedReader(Charsets.UTF_8).useLines { lines ->
                TamilNaduTextbookData.parseJsonlLines(lines, rel)
            }
        }.map { it.toTextbookQuestion() }

        val rng = Random(12345)
        val round1 = QuestionBankSampler.selectMixedTournamentQuestions(
            bank = questions,
            count = 20,
            recentlySeenIds = emptySet(),
            random = rng
        )
        assertEquals(20, round1.size)
        assertEquals(20, round1.map { it.docId }.toSet().size)
        // Must cover all 7 standards (6..12) in a 20-question tournament paper
        assertEquals((6..12).toSet(), round1.map { it.standard }.toSet())

        val recent = round1.map { it.docId }.toSet()
        val round2 = QuestionBankSampler.selectMixedTournamentQuestions(
            bank = questions,
            count = 20,
            recentlySeenIds = recent,
            random = rng
        )
        assertEquals(20, round2.size)
        assertTrue("Round 2 should not repeat Round 1 questions", round2.none { it.docId in recent })

        // Subject-filtered Higher Secondary Physics practice test
        val physicsPractice = QuestionBankSampler.selectFilteredPracticeQuestions(
            bank = questions,
            subject = "இயற்பியல்",
            count = 10,
            recentlySeenIds = emptySet(),
            random = rng
        )
        assertEquals(10, physicsPractice.size)
        assertTrue(physicsPractice.all { it.subject == "இயற்பியல்" && it.standard in 11..12 })
    }
}
