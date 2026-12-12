package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.random.Random

object DailyExamRules {
    const val TOTAL_QUESTIONS = 20
    const val TIME_LIMIT_MINUTES = 10
    const val TIME_LIMIT_MILLIS = 10L * 60L * 1000L
    const val PASS_MARK = 12.0
    const val CORRECT_MARK = 1.0
    const val WRONG_PENALTY = 0.25

    fun calculateNetScore(correctCount: Int, wrongCount: Int): Double {
        return (correctCount * CORRECT_MARK) - (wrongCount * WRONG_PENALTY)
    }

    fun isPassed(netScore: Double): Boolean = netScore >= PASS_MARK

    /**
     * Rank-based daily reward points:
     * - Fail (< 12 marks): 0 points
     * - Rank 1..10 (Passed): 50 points
     * - Rank 11..20 (Passed): 20 points
     * - Rank 21..30 (Passed): 10 points
     * - Rank 31+ (Passed): 5 points
     */
    fun rewardPointsForRank(rank: Int, passed: Boolean): Long {
        if (!passed) return 0L
        return when {
            rank in 1..10 -> 50L
            rank in 11..20 -> 20L
            rank in 21..30 -> 10L
            rank > 30 -> 5L
            else -> 0L
        }
    }

    fun formatScore(score: Double): String {
        val roundedInt = score.toInt()
        return if (abs(score - roundedInt.toDouble()) < 0.001) {
            roundedInt.toString()
        } else if (abs(score * 10.0 - (score * 10.0).toInt().toDouble()) < 0.001) {
            String.format(Locale.US, "%.1f", score)
        } else {
            String.format(Locale.US, "%.2f", score)
        }
    }

    fun formatCountdown(remainingMillis: Long): String {
        val safe = remainingMillis.coerceAtLeast(0L)
        val totalSeconds = (safe + 999L) / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

object PracticeTournamentRules {
    const val TOTAL_QUESTIONS = 10
    const val TIME_LIMIT_MINUTES = 5
    const val TIME_LIMIT_MILLIS = 5L * 60L * 1000L
    const val PASS_MARK = 6.0
    const val WRONG_ANSWER_PENALTY = 0.25
    const val PASS_REWARD_POINTS = 2L
    const val PARTICIPATION_REWARD_POINTS = PASS_REWARD_POINTS

    fun calculateNetScore(correctCount: Int, wrongCount: Int): Double {
        return DailyExamRules.calculateNetScore(correctCount = correctCount, wrongCount = wrongCount)
    }

    fun isPassed(netScore: Double): Boolean = netScore >= PASS_MARK

    fun rewardPointsForScore(netScore: Double): Long {
        return if (isPassed(netScore)) PASS_REWARD_POINTS else 0L
    }
}

enum class TournamentWindowPhase {
    UPCOMING_TODAY,
    LIVE_OPEN,
    CLOSED_FOR_TODAY
}

object AnnouncementPriority {
    const val INFO = "info"
    const val IMPORTANT = "important"
    const val URGENT = "urgent"

    fun normalize(raw: String?): String = when (raw?.trim()?.lowercase()) {
        IMPORTANT -> IMPORTANT
        URGENT -> URGENT
        else -> INFO
    }

    fun label(priority: String?): String = when (normalize(priority)) {
        URGENT -> "Urgent • அவசர அறிவிப்பு"
        IMPORTANT -> "Important • முக்கிய அறிவிப்பு"
        else -> "Info • அறிவிப்பு"
    }
}

@Keep
@IgnoreExtraProperties
data class TournamentSettings(
    val startHourIst: Int = TournamentScheduleEngine.START_HOUR_IST,
    val startMinuteIst: Int = TournamentScheduleEngine.START_MINUTE_IST,
    val entryWindowMinutes: Int = TournamentScheduleEngine.ENTRY_WINDOW_MINUTES,
    val resultHourIst: Int = TournamentScheduleEngine.RESULT_HOUR_IST,
    val resultMinuteIst: Int = TournamentScheduleEngine.RESULT_MINUTE_IST,
    val totalQuestions: Int = DailyExamRules.TOTAL_QUESTIONS,
    val timeLimitMinutes: Int = DailyExamRules.TIME_LIMIT_MINUTES,
    val passMark: Double = DailyExamRules.PASS_MARK,
    val paused: Boolean = false,
    val announcement: String? = null,
    val announcementTitle: String? = null,
    val announcementPriority: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val timeLimitMillis: Long
        get() = timeLimitMinutes.coerceIn(5, 30) * 60L * 1000L

    fun formattedStartTimeIst(): String {
        val hour12 = when {
            startHourIst == 0 -> 12
            startHourIst > 12 -> startHourIst - 12
            else -> startHourIst
        }
        val amPm = if (startHourIst >= 12) "PM" else "AM"
        return String.format(Locale.US, "%d:%02d %s IST", hour12, startMinuteIst.coerceIn(0, 59), amPm)
    }

    fun formattedResultTimeIst(): String {
        val safeHour = resultHourIst.coerceIn(0, 23)
        val safeMinute = resultMinuteIst.coerceIn(0, 59)
        val hour12 = when {
            safeHour == 0 -> 12
            safeHour > 12 -> safeHour - 12
            else -> safeHour
        }
        val amPm = if (safeHour >= 12) "PM" else "AM"
        return String.format(Locale.US, "%d:%02d %s IST", hour12, safeMinute, amPm)
    }

    fun formattedWindowRangeIst(): String {
        val startCal = Calendar.getInstance(TournamentScheduleEngine.istTimeZone()).apply {
            set(Calendar.HOUR_OF_DAY, startHourIst.coerceIn(0, 23))
            set(Calendar.MINUTE, startMinuteIst.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.MINUTE, entryWindowMinutes.coerceIn(5, 60))
        }
        val fmt = SimpleDateFormat("h:mm a", Locale.US).apply {
            timeZone = TournamentScheduleEngine.istTimeZone()
        }
        return "${fmt.format(startCal.time)} – ${fmt.format(endCal.time)} IST"
    }
}

data class TournamentScheduleState(
    val phase: TournamentWindowPhase,
    val nowMillis: Long,
    val millisUntilTransition: Long,
    val todayDateKey: String,
    val currentMonthKey: String,
    val settings: TournamentSettings = TournamentSettings(),
    val resultTimeMillis: Long = 0L,
    val isResultDeclaredToday: Boolean = false,
    val millisUntilResult: Long = 0L
) {
    val isOfficialEntryOpen: Boolean
        get() = phase == TournamentWindowPhase.LIVE_OPEN && !settings.paused

    val isLiveLeaderboardActiveToday: Boolean
        get() = phase != TournamentWindowPhase.UPCOMING_TODAY && !isResultDeclaredToday

    val upcomingTournamentDateKey: String
        get() = when (phase) {
            TournamentWindowPhase.UPCOMING_TODAY,
            TournamentWindowPhase.LIVE_OPEN -> todayDateKey
            TournamentWindowPhase.CLOSED_FOR_TODAY -> LeagueTimeUtils.tomorrowDateKey(Date(nowMillis))
        }

    fun isPracticeAvailable(hasCompletedTodayOfficial: Boolean): Boolean {
        return !isOfficialEntryOpen || hasCompletedTodayOfficial
    }
}

object TournamentScheduleEngine {
    const val IST_ZONE_ID = "Asia/Kolkata"
    const val START_HOUR_IST = 20
    const val START_MINUTE_IST = 0
    const val ENTRY_WINDOW_MINUTES = 15
    const val RESULT_HOUR_IST = 21
    const val RESULT_MINUTE_IST = 30

    fun istTimeZone(): TimeZone = TimeZone.getTimeZone(IST_ZONE_ID)

    fun evaluate(
        nowMillis: Long = System.currentTimeMillis(),
        settings: TournamentSettings = TournamentSettings()
    ): TournamentScheduleState {
        val tz = istTimeZone()
        val nowDate = Date(nowMillis)
        val todayKey = LeagueTimeUtils.todayDateKey(nowDate)
        val monthKey = LeagueTimeUtils.currentMonthKey(nowDate)

        val safeHour = settings.startHourIst.coerceIn(0, 23)
        val safeMinute = settings.startMinuteIst.coerceIn(0, 59)
        val safeWindow = settings.entryWindowMinutes.coerceIn(5, 60)
        val safeResultHour = settings.resultHourIst.coerceIn(0, 23)
        val safeResultMinute = settings.resultMinuteIst.coerceIn(0, 59)

        val windowStartCal = Calendar.getInstance(tz).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val windowStartMillis = windowStartCal.timeInMillis
        val windowEndMillis = windowStartMillis + (safeWindow * 60L * 1000L)

        val resultCal = Calendar.getInstance(tz).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeResultHour)
            set(Calendar.MINUTE, safeResultMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Ensure result time is never earlier than the end of the exam entry window + exam duration
        val minResultMillis = windowEndMillis + (settings.timeLimitMinutes.coerceIn(5, 30) * 60L * 1000L)
        val resultMillis = if (resultCal.timeInMillis >= windowStartMillis) {
            resultCal.timeInMillis
        } else {
            maxOf(resultCal.timeInMillis, minResultMillis)
        }
        val isResultDeclared = nowMillis >= resultMillis
        val millisUntilResult = (resultMillis - nowMillis).coerceAtLeast(0L)

        return when {
            nowMillis < windowStartMillis -> TournamentScheduleState(
                phase = TournamentWindowPhase.UPCOMING_TODAY,
                nowMillis = nowMillis,
                millisUntilTransition = (windowStartMillis - nowMillis).coerceAtLeast(0L),
                todayDateKey = todayKey,
                currentMonthKey = monthKey,
                settings = settings,
                resultTimeMillis = resultMillis,
                isResultDeclaredToday = false,
                millisUntilResult = millisUntilResult
            )

            nowMillis < windowEndMillis -> TournamentScheduleState(
                phase = TournamentWindowPhase.LIVE_OPEN,
                nowMillis = nowMillis,
                millisUntilTransition = (windowEndMillis - nowMillis).coerceAtLeast(0L),
                todayDateKey = todayKey,
                currentMonthKey = monthKey,
                settings = settings,
                resultTimeMillis = resultMillis,
                isResultDeclaredToday = isResultDeclared,
                millisUntilResult = millisUntilResult
            )

            else -> {
                val nextStartCal = (windowStartCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
                TournamentScheduleState(
                    phase = TournamentWindowPhase.CLOSED_FOR_TODAY,
                    nowMillis = nowMillis,
                    millisUntilTransition = (nextStartCal.timeInMillis - nowMillis).coerceAtLeast(0L),
                    todayDateKey = todayKey,
                    currentMonthKey = monthKey,
                    settings = settings,
                    resultTimeMillis = resultMillis,
                    isResultDeclaredToday = isResultDeclared,
                    millisUntilResult = millisUntilResult
                )
            }
        }
    }

    fun isResultDeclaredForDate(
        dateKey: String,
        nowMillis: Long = System.currentTimeMillis(),
        settings: TournamentSettings = TournamentSettings()
    ): Boolean {
        val schedule = evaluate(nowMillis = nowMillis, settings = settings)
        return when {
            dateKey < schedule.todayDateKey -> true
            dateKey == schedule.todayDateKey -> schedule.isResultDeclaredToday
            else -> false
        }
    }

    fun formatCountdownHms(remainingMillis: Long): String {
        val safe = remainingMillis.coerceAtLeast(0L)
        val totalSeconds = (safe + 999L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}

object StudentContactPolicy {
    const val MIN_ADDRESS_LENGTH = 10
    const val MAX_ADDRESS_LENGTH = 300
    const val MAX_PROFILE_PICTURE_LENGTH = 45000

    val PRESET_AVATAR_KEYS = listOf(
        "preset:scholar",
        "preset:trophy",
        "preset:science",
        "preset:tamil_book",
        "preset:rocket",
        "preset:medal"
    )

    fun normalizePhoneNumber(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val digitsOnly = trimmed.filter { it.isDigit() }
        val tenDigits = when {
            digitsOnly.length == 10 -> digitsOnly
            digitsOnly.length == 11 && digitsOnly.startsWith("0") -> digitsOnly.drop(1)
            digitsOnly.length == 12 && digitsOnly.startsWith("91") -> digitsOnly.drop(2)
            else -> return trimmed.take(20)
        }
        return tenDigits
    }

    const val PHONE_HASH_SALT = "gk_phone_v1:"

    fun isValidPhoneNumber(raw: String?): Boolean {
        val normalized = normalizePhoneNumber(raw) ?: return false
        return normalized.length == 10 && normalized.first() in '6'..'9' && normalized.all { it.isDigit() }
    }

    fun toE164IndianPhone(raw: String?): String? {
        val normalized = normalizePhoneNumber(raw) ?: return null
        if (normalized.length != 10 || normalized.first() !in '6'..'9' || !normalized.all { it.isDigit() }) {
            return null
        }
        return "+91$normalized"
    }

    fun computePhoneHash(raw: String?): String? {
        val normalized = normalizePhoneNumber(raw) ?: return null
        if (normalized.length != 10 || normalized.first() !in '6'..'9' || !normalized.all { it.isDigit() }) {
            return null
        }
        return try {
            MessageDigest.getInstance("SHA-256")
                .digest("$PHONE_HASH_SALT$normalized".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    fun maskPhoneNumber(raw: String?): String {
        val normalized = normalizePhoneNumber(raw) ?: return ""
        return if (normalized.length == 10) {
            "+91 ${normalized.take(2)}••••${normalized.takeLast(4)}"
        } else {
            normalized
        }
    }

    fun normalizeAddress(raw: String?): String? {
        val cleaned = raw?.trim()?.replace(Regex("\\s+"), " ")?.take(MAX_ADDRESS_LENGTH).orEmpty()
        return cleaned.ifEmpty { null }
    }

    fun isValidAddress(raw: String?): Boolean {
        val normalized = normalizeAddress(raw) ?: return false
        return normalized.length in MIN_ADDRESS_LENGTH..MAX_ADDRESS_LENGTH
    }

    fun normalizeProfilePictureUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return if (isValidProfilePictureUrl(trimmed)) trimmed else null
    }

    fun isValidProfilePictureUrl(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return true
        val trimmed = raw.trim()
        if (trimmed.length > MAX_PROFILE_PICTURE_LENGTH) return false
        return trimmed in PRESET_AVATAR_KEYS ||
            trimmed.startsWith("data:image/jpeg;base64,") ||
            trimmed.startsWith("data:image/png;base64,") ||
            trimmed.startsWith("https://")
    }
}

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val displayName: String = "",
    val schoolName: String = "",
    val district: String? = null,
    val institutionType: String? = null,
    val gradeLevel: String = "அனைத்து வயது",
    val phoneNumber: String? = null,
    val phoneHash: String? = null,
    val phoneVerified: Boolean = false,
    val phoneVerifiedAt: Timestamp? = null,
    val address: String? = null,
    val profilePictureUrl: String? = null,
    val rewardPoints: Long = 0L,
    val totalScore: Long = 0L,
    val tournamentsCompleted: Long = 0L,
    val practiceTournamentsCompleted: Long = 0L,
    val currentStreak: Long = 0L,
    val bestStreak: Long = 0L,
    val lastPlayedDate: String? = null,
    val lastStreakDate: String? = null,
    val streakBonusPointsEarned: Long = 0L,
    val recentStreakDates: List<String> = emptyList(),
    val adRewardCountToday: Long = 0L,
    val adRewardDate: String? = null,
    val banned: Boolean = false,
    val banReason: String? = null,
    val bannedAt: Timestamp? = null,
    val managedByAdmin: Boolean = false,
    val clonedFromUid: String? = null,
    val createdByAdminUid: String? = null,
    val referralCode: String? = null,
    val referralCount: Long = 0L,
    val referralPointsEarned: Long = 0L,
    val lastCreditedReferralUid: String? = null,
    val lastPaidTournamentId: String? = null,
    val lastPracticeAttemptId: String? = null,
    val dailyPointsDate: String? = null,
    val dailyPointsEarned: Long = 0L,
    val securityRiskLevel: String = "none",
    val categoryStats: Map<String, Map<String, Long>> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasValidPhoneNumber: Boolean
        get() = StudentContactPolicy.isValidPhoneNumber(phoneNumber)

    val hasVerifiedPhoneNumber: Boolean
        get() = hasValidPhoneNumber && phoneVerified && !phoneHash.isNullOrBlank()

    val hasValidAddress: Boolean
        get() = StudentContactPolicy.isValidAddress(address)

    val hasCompleteGiftClaimContact: Boolean
        get() = hasValidPhoneNumber && hasValidAddress

    val hasVerifiedClaimContact: Boolean
        get() = hasVerifiedPhoneNumber && hasValidAddress
}

@Keep
@IgnoreExtraProperties
data class AdminUser(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val addedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val docId: String = "",
    val logId: String = "",
    val actionType: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val targetUid: String = "",
    val targetName: String = "",
    val summary: String = "",
    val reason: String? = null,
    val pointsDelta: Long = 0L,
    val previousPoints: Long = 0L,
    val newPoints: Long = 0L,
    val monthlySynced: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizQuestion(
    val id: String = "",
    val category: String = "பொது அறிவு",
    val difficulty: String = "நடுத்தரம்",
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanation: String = ""
)

@Keep
@IgnoreExtraProperties
data class TextbookQuestion(
    @DocumentId val docId: String = "",
    val standard: Int = 6,
    val subject: String = "தமிழ்",
    val category: String = "வகுப்பு 6 • தமிழ்",
    val difficulty: String = "நடுத்தரம்",
    val prompt: String = "",
    val correctAnswer: String = "",
    val wrongAnswers: List<String> = emptyList(),
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanation: String = "",
    val visibility: String = "public_question_bank",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toQuizQuestion(overrideId: String = docId): QuizQuestion = QuizQuestion(
        id = overrideId.ifBlank { docId },
        category = category.ifBlank { "வகுப்பு $standard • $subject" },
        difficulty = difficulty,
        prompt = prompt,
        options = options,
        correctIndex = correctIndex,
        explanation = explanation
    )

    /**
     * Combines [correctAnswer] and [wrongAnswers] fetched from Firestore and shuffles them fresh
     * for each quiz session, recalculating [QuizQuestion.correctIndex] dynamically.
     */
    fun toShuffledQuizQuestion(
        overrideId: String = docId,
        random: Random = Random.Default
    ): QuizQuestion {
        val cleanCorrect = correctAnswer.trim()
        val cleanWrongs = wrongAnswers
            .map { it.trim() }
            .filter { it.isNotBlank() && it != cleanCorrect }
            .distinct()

        val shuffledOptions: List<String>
        val newCorrectIndex: Int

        if (cleanCorrect.isNotBlank() && cleanWrongs.size >= 3) {
            shuffledOptions = (listOf(cleanCorrect) + cleanWrongs.take(3)).shuffled(random)
            newCorrectIndex = shuffledOptions.indexOf(cleanCorrect).coerceAtLeast(0)
        } else if (options.size >= 2 && correctIndex in options.indices) {
            val expectedCorrect = options[correctIndex]
            shuffledOptions = options.shuffled(random)
            newCorrectIndex = shuffledOptions.indexOf(expectedCorrect).coerceAtLeast(0)
        } else {
            shuffledOptions = options
            newCorrectIndex = correctIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
        }

        return QuizQuestion(
            id = overrideId.ifBlank { docId },
            category = category.ifBlank { "வகுப்பு $standard • $subject" },
            difficulty = difficulty,
            prompt = prompt,
            options = shuffledOptions,
            correctIndex = newCorrectIndex,
            explanation = explanation
        )
    }
}

@Keep
@IgnoreExtraProperties
data class DailyTournament(
    @DocumentId val docId: String = "",
    val dateKey: String = "",
    val title: String = "",
    val theme: String = "",
    val questions: List<QuizQuestion> = emptyList(),
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TournamentSubmission(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val studentName: String = "",
    val schoolName: String = "",
    val district: String? = null,
    val institutionType: String? = null,
    val gradeLevel: String = "",
    val score: Double = 0.0,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unansweredCount: Long = 0L,
    val totalQuestions: Long = DailyExamRules.TOTAL_QUESTIONS.toLong(),
    val passed: Boolean = false,
    val rank: Long = 1L,
    val adminRankOverride: Boolean = false,
    val durationMillis: Long = 0L,
    val pointsEarned: Long = 0L,
    val pointsAllocated: Boolean = false,
    val visibility: String = "public_leaderboard",
    @ServerTimestamp val submittedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthlyRanking(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val monthKey: String = "",
    val studentName: String = "",
    val schoolName: String = "",
    val district: String? = null,
    val institutionType: String? = null,
    val gradeLevel: String = "",
    val monthlyScore: Long = 0L,
    val tournamentsPlayed: Long = 0L,
    val totalDurationMillis: Long = 0L,
    val visibility: String = "public_leaderboard",
    @ServerTimestamp val lastSubmittedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val docId: String = "",
    val dateKey: String = "",
    val score: Double = 0.0,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unansweredCount: Long = 0L,
    val totalQuestions: Long = DailyExamRules.TOTAL_QUESTIONS.toLong(),
    val passed: Boolean = false,
    val rank: Long = 1L,
    val adminRankOverride: Boolean = false,
    val durationMillis: Long = 0L,
    val pointsEarned: Long = 0L,
    val pointsAllocated: Boolean = false,
    val selectedAnswers: List<Long> = emptyList(),
    val questions: List<QuizQuestion> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PracticeAttempt(
    @DocumentId val docId: String = "",
    val attemptId: String = "",
    val uid: String = "",
    val dateKey: String = "",
    val modeLabel: String = "",
    val score: Double = 0.0,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unansweredCount: Long = 0L,
    val totalQuestions: Long = PracticeTournamentRules.TOTAL_QUESTIONS.toLong(),
    val passed: Boolean = false,
    val durationMillis: Long = 0L,
    val pointsEarned: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val isPassedEffective: Boolean
        get() = passed || PracticeTournamentRules.isPassed(score)
}

object PrizeValuePolicy {
    const val POINTS_PER_FIFTY_RUPEES: Long = 1000L
    const val RUPEES_PER_THOUSAND_POINTS: Long = 50L
    const val POINTS_PER_RUPEE: Long = 20L
    const val MIN_REDEEM_POINTS: Long = 1000L
    const val MIN_REDEEM_RUPEES: Long = 50L
    val CASH_PAYOUT_SLABS: List<Long> = listOf(1000L, 2000L, 5000L, 10000L)

    private val UPI_ID_REGEX = Regex("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9.-]{2,40}$")

    fun pointsToRupees(points: Long): Double {
        return points.coerceAtLeast(0L).toDouble() / POINTS_PER_RUPEE.toDouble()
    }

    fun formatRupees(amount: Double): String {
        val safe = amount.coerceAtLeast(0.0)
        val rounded = kotlin.math.round(safe)
        return if (kotlin.math.abs(safe - rounded) < 0.005) {
            "₹${rounded.toLong()}"
        } else {
            String.format(Locale.US, "₹%.2f", safe)
        }
    }

    fun formatRupeeWorth(points: Long): String = formatRupees(pointsToRupees(points))

    fun isValidUpiId(rawUpiId: String): Boolean {
        val trimmed = rawUpiId.trim()
        return trimmed.length in 5..120 && UPI_ID_REGEX.matches(trimmed)
    }

    fun isEligibleForRedemption(
        currentPoints: Long,
        pointsCost: Long,
        requiresMonthlyTopRank: Boolean
    ): Boolean {
        if (requiresMonthlyTopRank && pointsCost == 0L) return true
        return currentPoints >= MIN_REDEEM_POINTS && pointsCost >= MIN_REDEEM_POINTS && currentPoints >= pointsCost
    }
}

object ReferralPolicy {
    const val BONUS_POINTS: Long = 100L
    const val CODE_PREFIX: String = "GKL"
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val CODE_REGEX = Regex("^[A-Z0-9]{6,16}$")

    fun codeForUid(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("gkleague-ref-v1:${uid.trim()}".toByteArray(Charsets.UTF_8))
        val suffix = buildString(6) {
            for (i in 0 until 6) {
                val idx = (digest[i].toInt() and 0xFF) % ALPHABET.length
                append(ALPHABET[idx])
            }
        }
        return "$CODE_PREFIX$suffix"
    }

    fun normalizeCode(raw: String): String {
        return raw.trim()
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9]"), "")
            .take(16)
    }

    fun isValidCodeFormat(raw: String): Boolean {
        val normalized = normalizeCode(raw)
        return CODE_REGEX.matches(normalized)
    }

    fun buildShareMessage(code: String, studentName: String): String {
        val cleanName = studentName.trim().ifBlank { "Vinaval மாணவர்" }
        val worth = PrizeValuePolicy.formatRupeeWorth(BONUS_POINTS)
        return "🏆 Vinaval-இல் சேர்ந்து தினசரி பொது அறிவுப் போட்டியில் வெல்லுங்கள்!\n" +
            "பதிவு செய்யும்போது (Sign Up) எனது பரிந்துரை குறியீட்டை உள்ளிடவும்:\n\n" +
            "🔑 குறியீடு: $code\n\n" +
            "நீங்கள் முதல் வினாடி வினாவை முடித்ததும் எனக்கு +$BONUS_POINTS பரிசுப் புள்ளிகள் ($worth மதிப்பு) கிடைக்கும்! — $cleanName"
    }
}

@Keep
@IgnoreExtraProperties
data class ReferralCodeRecord(
    @DocumentId val docId: String = "",
    val code: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val docId: String = "",
    val referredUid: String = "",
    val referredName: String = "",
    val referrerUid: String = "",
    val referrerName: String = "",
    val referralCode: String = "",
    val status: String = "pending",
    val rewardPoints: Long = ReferralPolicy.BONUS_POINTS,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val qualifiedAt: Timestamp? = null,
    @ServerTimestamp val creditedAt: Timestamp? = null
) {
    val isPending: Boolean get() = status == "pending"
    val isQualified: Boolean get() = status == "qualified"
    val isCredited: Boolean get() = status == "credited"
}

@Keep
@IgnoreExtraProperties
data class RewardClaim(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val rewardId: String = "",
    val rewardTitle: String = "",
    val rewardCategory: String = "gift_card",
    val pointsCost: Long = 0L,
    val cashValueRupees: Double? = null,
    val payoutMethod: String? = null,
    val payoutDestination: String? = null,
    val phoneNumber: String? = null,
    val deliveryAddress: String? = null,
    val claimCode: String = "",
    val status: String = "confirmed",
    val monthKey: String = "",
    @ServerTimestamp val claimedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportMessage(
    @DocumentId val docId: String = "",
    val messageId: String = "",
    val uid: String = "",
    val senderRole: String = "student",
    val topic: String = "பொது உதவி",
    val body: String = "",
    val status: String = "sent",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TournamentLobbyEntry(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val dateKey: String = "",
    val studentName: String = "",
    val schoolName: String = "",
    val district: String? = null,
    val institutionType: String? = null,
    val gradeLevel: String = "",
    val visibility: String = "public_lobby",
    @ServerTimestamp val joinedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RewardCatalogRecord(
    @DocumentId val docId: String = "",
    val rewardId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val category: String = "gift_card",
    val pointsCost: Long = PrizeValuePolicy.MIN_REDEEM_POINTS,
    val badgeText: String = "சிறப்பு",
    val requiresMonthlyTopRank: Boolean = false,
    val active: Boolean = true,
    val sortOrder: Int = 100,
    val visibility: String = "public_catalog",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toRewardCatalogItem(): RewardCatalogItem = RewardCatalogItem(
        id = rewardId.ifBlank { docId },
        title = title,
        subtitle = subtitle,
        category = RewardCategory.fromWire(category),
        pointsCost = pointsCost,
        badgeText = badgeText,
        requiresMonthlyTopRank = requiresMonthlyTopRank
    )
}

enum class RewardCategory(val wireValue: String, val label: String) {
    CASH_PAYOUT("cash_payout", "பணப் பரிசு"),
    GIFT_CARD("gift_card", "பரிசு அட்டை"),
    TECH_ACCESSORY("tech_accessory", "தொழில்நுட்பம்"),
    WINNER_CERTIFICATE("winner_certificate", "சான்றிதழ்");

    companion object {
        fun fromWire(raw: String): RewardCategory =
            entries.firstOrNull { it.wireValue == raw } ?: GIFT_CARD
    }
}

data class RewardCatalogItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: RewardCategory,
    val pointsCost: Long,
    val badgeText: String,
    val requiresMonthlyTopRank: Boolean = false
)

object LeagueTimeUtils {
    private val istZone: TimeZone = TimeZone.getTimeZone(TournamentScheduleEngine.IST_ZONE_ID)
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = istZone }
    private val monthFormat = SimpleDateFormat("yyyy-MM", Locale.US).apply { timeZone = istZone }
    private val prettyMonthFormat = SimpleDateFormat("MMMM yyyy", Locale("ta", "IN")).apply { timeZone = istZone }
    private val prettyDateFormat = SimpleDateFormat("dd MMM yyyy", Locale("ta", "IN")).apply { timeZone = istZone }
    private val clockFormat = SimpleDateFormat("HH:mm:ss", Locale.US).apply { timeZone = istZone }
    private val shortTimeFormat = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = istZone }
    private val auditDateTimeFormat = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).apply { timeZone = istZone }

    fun todayDateKey(now: Date = Date()): String = synchronized(dateFormat) { dateFormat.format(now) }

    fun tomorrowDateKey(now: Date = Date()): String {
        val cal = Calendar.getInstance(istZone).apply {
            time = now
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return synchronized(dateFormat) { dateFormat.format(cal.time) }
    }

    fun yesterdayDateKey(now: Date = Date()): String {
        val cal = Calendar.getInstance(istZone).apply {
            time = now
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return synchronized(dateFormat) { dateFormat.format(cal.time) }
    }

    fun dateKeyWithOffset(daysOffset: Int, now: Date = Date()): String {
        val cal = Calendar.getInstance(istZone).apply {
            time = now
            add(Calendar.DAY_OF_YEAR, daysOffset)
        }
        return synchronized(dateFormat) { dateFormat.format(cal.time) }
    }

    fun shortTamilWeekdayForDateKey(dateKey: String): String {
        val parsed = runCatching {
            synchronized(dateFormat) { dateFormat.parse(dateKey) }
        }.getOrNull() ?: return ""
        val cal = Calendar.getInstance(istZone).apply { time = parsed }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "ஞா"
            Calendar.MONDAY -> "தி"
            Calendar.TUESDAY -> "செ"
            Calendar.WEDNESDAY -> "பு"
            Calendar.THURSDAY -> "வி"
            Calendar.FRIDAY -> "வெ"
            Calendar.SATURDAY -> "ச"
            else -> ""
        }
    }

    fun currentMonthKey(now: Date = Date()): String = synchronized(monthFormat) { monthFormat.format(now) }

    fun monthKeyWithOffset(monthsBack: Int, now: Date = Date()): String {
        val cal = Calendar.getInstance(istZone).apply {
            time = now
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -monthsBack.coerceAtLeast(0))
        }
        return synchronized(monthFormat) { monthFormat.format(cal.time) }
    }

    fun prettyCurrentMonth(now: Date = Date()): String =
        synchronized(prettyMonthFormat) { prettyMonthFormat.format(now) }

    fun prettyMonthForKey(monthKey: String): String {
        val parsed = runCatching {
            synchronized(monthFormat) { monthFormat.parse(monthKey) }
        }.getOrNull()
        return if (parsed != null) {
            synchronized(prettyMonthFormat) { prettyMonthFormat.format(parsed) }
        } else {
            monthKey
        }
    }

    fun formatPrettyDateKey(dateKey: String): String {
        val parsed = runCatching {
            synchronized(dateFormat) { dateFormat.parse(dateKey) }
        }.getOrNull()
        return if (parsed != null) {
            synchronized(prettyDateFormat) { prettyDateFormat.format(parsed) }
        } else {
            dateKey
        }
    }

    fun formatIstDateTime(epochMillis: Long): String =
        synchronized(auditDateTimeFormat) { "${auditDateTimeFormat.format(Date(epochMillis))} IST" }

    fun formatRoleLabel(role: String): String = if (role == "admin") "நிர்வாகி" else "மாணவர்"

    fun istMillisForDateAndTime(dateKey: String, hour24: Int, minute: Int): Long {
        val parsedDate = runCatching {
            synchronized(dateFormat) { dateFormat.parse(dateKey) }
        }.getOrNull() ?: Date()
        val cal = Calendar.getInstance(istZone).apply {
            time = parsedDate
            set(Calendar.HOUR_OF_DAY, hour24.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun formatStopwatch(millis: Long): String {
        val safe = millis.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val tenths = (safe % 1000L) / 100L
        return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
    }

    fun formatCompactDuration(millis: Long): String {
        val safe = millis.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatSubmittedClock(timestamp: Timestamp?): String {
        if (timestamp == null) return "--:--:--"
        return synchronized(clockFormat) { clockFormat.format(timestamp.toDate()) }
    }

    fun formatShortTime(timestamp: Timestamp?): String {
        if (timestamp == null) return "--:--"
        return synchronized(shortTimeFormat) { shortTimeFormat.format(timestamp.toDate()) }
    }

    fun formatAuditDateTime(timestamp: Timestamp?): String {
        if (timestamp == null) return "Just now"
        return synchronized(auditDateTimeFormat) { auditDateTimeFormat.format(timestamp.toDate()) }
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

enum class PaidTournamentPhase {
    UPCOMING,
    LIVE_OPEN,
    AWAITING_RESULTS,
    RESULTS_DECLARED,
    CANCELLED
}

data class PaidTournamentEvaluation(
    val phase: PaidTournamentPhase,
    val windowStartMillis: Long,
    val windowEndMillis: Long,
    val resultMillis: Long,
    val millisUntilStart: Long,
    val millisUntilWindowClose: Long,
    val millisUntilResult: Long,
    val isRegistrationOpen: Boolean,
    val isExamOpen: Boolean,
    val isResultDeclared: Boolean
)

@Keep
@IgnoreExtraProperties
data class PaidTournamentConfig(
    @DocumentId val docId: String = "",
    val tournamentId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val dateKey: String = "",
    val slotType: String = SLOT_CUSTOM,
    val startHourIst: Int = 8,
    val startMinuteIst: Int = 0,
    val entryWindowMinutes: Int = 15,
    val resultHourIst: Int = 9,
    val resultMinuteIst: Int = 30,
    val entryFeePoints: Long = DEFAULT_ENTRY_FEE_POINTS,
    val firstPrizePoints: Long = DEFAULT_FIRST_PRIZE_POINTS,
    val secondThirdPrizePoints: Long = DEFAULT_SECOND_THIRD_PRIZE_POINTS,
    val topTenPrizePoints: Long = DEFAULT_TOP_TEN_PRIZE_POINTS,
    val passPrizePoints: Long = DEFAULT_PASS_PRIZE_POINTS,
    val totalQuestions: Int = DailyExamRules.TOTAL_QUESTIONS,
    val timeLimitMinutes: Int = DailyExamRules.TIME_LIMIT_MINUTES,
    val passMark: Double = DailyExamRules.PASS_MARK,
    val status: String = STATUS_ACTIVE,
    val hidden: Boolean = false,
    val cancelReason: String? = null,
    val createdByUid: String = "",
    val visibility: String = VISIBILITY_PUBLIC,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveId: String
        get() = tournamentId.ifBlank { docId }

    val isCancelled: Boolean
        get() = status == STATUS_CANCELLED

    val timeLimitMillis: Long
        get() = timeLimitMinutes.coerceIn(5, 30) * 60L * 1000L

    fun prizeForRank(rank: Int, passed: Boolean): Long {
        if (!passed) return 0L
        return when {
            rank == 1 -> firstPrizePoints.coerceAtLeast(0L)
            rank in 2..3 -> secondThirdPrizePoints.coerceAtLeast(0L)
            rank in 4..10 -> topTenPrizePoints.coerceAtLeast(0L)
            rank > 10 -> passPrizePoints.coerceAtLeast(0L)
            else -> 0L
        }
    }

    fun evaluate(nowMillis: Long = System.currentTimeMillis()): PaidTournamentEvaluation {
        val windowStartMillis = LeagueTimeUtils.istMillisForDateAndTime(
            dateKey = dateKey,
            hour24 = startHourIst,
            minute = startMinuteIst
        )
        val safeWindow = entryWindowMinutes.coerceIn(5, 120)
        val windowEndMillis = windowStartMillis + (safeWindow * 60L * 1000L)
        val rawResultMillis = LeagueTimeUtils.istMillisForDateAndTime(
            dateKey = dateKey,
            hour24 = resultHourIst,
            minute = resultMinuteIst
        )
        val minResultMillis = windowEndMillis + (timeLimitMinutes.coerceIn(5, 30) * 60L * 1000L)
        val resultMillis = maxOf(rawResultMillis, minResultMillis)

        if (isCancelled) {
            return PaidTournamentEvaluation(
                phase = PaidTournamentPhase.CANCELLED,
                windowStartMillis = windowStartMillis,
                windowEndMillis = windowEndMillis,
                resultMillis = resultMillis,
                millisUntilStart = 0L,
                millisUntilWindowClose = 0L,
                millisUntilResult = 0L,
                isRegistrationOpen = false,
                isExamOpen = false,
                isResultDeclared = false
            )
        }

        val phase = when {
            nowMillis < windowStartMillis -> PaidTournamentPhase.UPCOMING
            nowMillis < windowEndMillis -> PaidTournamentPhase.LIVE_OPEN
            nowMillis < resultMillis -> PaidTournamentPhase.AWAITING_RESULTS
            else -> PaidTournamentPhase.RESULTS_DECLARED
        }

        return PaidTournamentEvaluation(
            phase = phase,
            windowStartMillis = windowStartMillis,
            windowEndMillis = windowEndMillis,
            resultMillis = resultMillis,
            millisUntilStart = (windowStartMillis - nowMillis).coerceAtLeast(0L),
            millisUntilWindowClose = (windowEndMillis - nowMillis).coerceAtLeast(0L),
            millisUntilResult = (resultMillis - nowMillis).coerceAtLeast(0L),
            isRegistrationOpen = phase == PaidTournamentPhase.UPCOMING || phase == PaidTournamentPhase.LIVE_OPEN,
            isExamOpen = phase == PaidTournamentPhase.LIVE_OPEN,
            isResultDeclared = phase == PaidTournamentPhase.RESULTS_DECLARED
        )
    }

    fun formattedStartTimeIst(): String {
        val safeHour = startHourIst.coerceIn(0, 23)
        val safeMinute = startMinuteIst.coerceIn(0, 59)
        val hour12 = when {
            safeHour == 0 -> 12
            safeHour > 12 -> safeHour - 12
            else -> safeHour
        }
        val amPm = if (safeHour >= 12) "PM" else "AM"
        return String.format(Locale.US, "%d:%02d %s IST", hour12, safeMinute, amPm)
    }

    fun formattedResultTimeIst(): String {
        val safeHour = resultHourIst.coerceIn(0, 23)
        val safeMinute = resultMinuteIst.coerceIn(0, 59)
        val hour12 = when {
            safeHour == 0 -> 12
            safeHour > 12 -> safeHour - 12
            else -> safeHour
        }
        val amPm = if (safeHour >= 12) "PM" else "AM"
        return String.format(Locale.US, "%d:%02d %s IST", hour12, safeMinute, amPm)
    }

    fun formattedWindowRangeIst(): String {
        val startCal = Calendar.getInstance(TournamentScheduleEngine.istTimeZone()).apply {
            set(Calendar.HOUR_OF_DAY, startHourIst.coerceIn(0, 23))
            set(Calendar.MINUTE, startMinuteIst.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.MINUTE, entryWindowMinutes.coerceIn(5, 120))
        }
        val fmt = SimpleDateFormat("h:mm a", Locale.US).apply {
            timeZone = TournamentScheduleEngine.istTimeZone()
        }
        return "${fmt.format(startCal.time)} – ${fmt.format(endCal.time)} IST"
    }

    fun slotBadgeLabel(): String = when (slotType) {
        SLOT_MORNING_8AM -> "காலை 8:00 AM தினசரி போட்டி"
        SLOT_AFTERNOON_3PM -> "மதியம் 3:00 PM தினசரி போட்டி"
        else -> "நிர்வாகி சிறப்பு போட்டி"
    }

    companion object {
        const val SLOT_MORNING_8AM = "morning_8am"
        const val SLOT_AFTERNOON_3PM = "afternoon_3pm"
        const val SLOT_CUSTOM = "custom"
        const val STATUS_ACTIVE = "active"
        const val STATUS_CANCELLED = "cancelled"
        const val VISIBILITY_PUBLIC = "public_paid_tournament"

        const val DEFAULT_ENTRY_FEE_POINTS = 20L
        const val DEFAULT_FIRST_PRIZE_POINTS = 100L
        const val DEFAULT_SECOND_THIRD_PRIZE_POINTS = 50L
        const val DEFAULT_TOP_TEN_PRIZE_POINTS = 30L
        const val DEFAULT_PASS_PRIZE_POINTS = 15L

        fun morning8AmTournamentId(dateKey: String): String = "${dateKey}_morning_8am"
        fun afternoon3PmTournamentId(dateKey: String): String = "${dateKey}_afternoon_3pm"

        fun defaultMorning8Am(dateKey: String, createdByUid: String): PaidTournamentConfig {
            val id = morning8AmTournamentId(dateKey)
            return PaidTournamentConfig(
                docId = id,
                tournamentId = id,
                title = "காலை 8:00 AM சிறப்புப் புள்ளிகள் போட்டி",
                subtitle = "தினசரி காலை சமச்சீர் கல்வி பொது அறிவு சிறப்பு போட்டி",
                dateKey = dateKey,
                slotType = SLOT_MORNING_8AM,
                startHourIst = 8,
                startMinuteIst = 0,
                entryWindowMinutes = 15,
                resultHourIst = 9,
                resultMinuteIst = 30,
                entryFeePoints = DEFAULT_ENTRY_FEE_POINTS,
                firstPrizePoints = DEFAULT_FIRST_PRIZE_POINTS,
                secondThirdPrizePoints = DEFAULT_SECOND_THIRD_PRIZE_POINTS,
                topTenPrizePoints = DEFAULT_TOP_TEN_PRIZE_POINTS,
                passPrizePoints = DEFAULT_PASS_PRIZE_POINTS,
                totalQuestions = DailyExamRules.TOTAL_QUESTIONS,
                timeLimitMinutes = DailyExamRules.TIME_LIMIT_MINUTES,
                passMark = DailyExamRules.PASS_MARK,
                status = STATUS_ACTIVE,
                hidden = false,
                createdByUid = createdByUid,
                visibility = VISIBILITY_PUBLIC
            )
        }

        fun defaultAfternoon3Pm(dateKey: String, createdByUid: String): PaidTournamentConfig {
            val id = afternoon3PmTournamentId(dateKey)
            return PaidTournamentConfig(
                docId = id,
                tournamentId = id,
                title = "மதியம் 3:00 PM சிறப்புப் புள்ளிகள் போட்டி",
                subtitle = "தினசரி மதியம் சமச்சீர் கல்வி பொது அறிவு சிறப்பு போட்டி",
                dateKey = dateKey,
                slotType = SLOT_AFTERNOON_3PM,
                startHourIst = 15,
                startMinuteIst = 0,
                entryWindowMinutes = 15,
                resultHourIst = 16,
                resultMinuteIst = 30,
                entryFeePoints = DEFAULT_ENTRY_FEE_POINTS,
                firstPrizePoints = DEFAULT_FIRST_PRIZE_POINTS,
                secondThirdPrizePoints = DEFAULT_SECOND_THIRD_PRIZE_POINTS,
                topTenPrizePoints = DEFAULT_TOP_TEN_PRIZE_POINTS,
                passPrizePoints = DEFAULT_PASS_PRIZE_POINTS,
                totalQuestions = DailyExamRules.TOTAL_QUESTIONS,
                timeLimitMinutes = DailyExamRules.TIME_LIMIT_MINUTES,
                passMark = DailyExamRules.PASS_MARK,
                status = STATUS_ACTIVE,
                hidden = false,
                createdByUid = createdByUid,
                visibility = VISIBILITY_PUBLIC
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PaidTournamentRegistration(
    @DocumentId val docId: String = "",
    val registrationId: String = "",
    val tournamentId: String = "",
    val dateKey: String = "",
    val uid: String = "",
    val studentName: String = "",
    val schoolName: String = "",
    val district: String? = null,
    val institutionType: String? = null,
    val gradeLevel: String = "",
    val entryFeePaid: Long = PaidTournamentConfig.DEFAULT_ENTRY_FEE_POINTS,
    val refunded: Boolean = false,
    val visibility: String = PaidTournamentConfig.VISIBILITY_PUBLIC,
    @ServerTimestamp val registeredAt: Timestamp? = null,
    @ServerTimestamp val refundedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaidTournamentSubmission(
    @DocumentId val docId: String = "",
    val submissionId: String = "",
    val tournamentId: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val uid: String = "",
    val studentName: String = "",
    val schoolName: String = "",
    val district: String? = null,
    val institutionType: String? = null,
    val gradeLevel: String = "",
    val score: Double = 0.0,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unansweredCount: Long = 0L,
    val totalQuestions: Long = DailyExamRules.TOTAL_QUESTIONS.toLong(),
    val passed: Boolean = false,
    val rank: Long = 1L,
    val durationMillis: Long = 0L,
    val pointsEarned: Long = 0L,
    val pointsAllocated: Boolean = false,
    val visibility: String = PaidTournamentConfig.VISIBILITY_PUBLIC,
    @ServerTimestamp val submittedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaidQuizAttempt(
    @DocumentId val docId: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val dateKey: String = "",
    val score: Double = 0.0,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unansweredCount: Long = 0L,
    val totalQuestions: Long = DailyExamRules.TOTAL_QUESTIONS.toLong(),
    val passed: Boolean = false,
    val rank: Long = 1L,
    val durationMillis: Long = 0L,
    val entryFeePaid: Long = PaidTournamentConfig.DEFAULT_ENTRY_FEE_POINTS,
    val pointsEarned: Long = 0L,
    val pointsAllocated: Boolean = false,
    val selectedAnswers: List<Long> = emptyList(),
    val questions: List<QuizQuestion> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

object PointLedgerSource {
    const val PRACTICE_QUIZ = "practice_quiz"
    const val DAILY_EXAM_RESULT = "daily_exam_result"
    const val DAILY_STREAK = "daily_streak"
    const val REFERRAL_BONUS = "referral_bonus"
    const val PAID_ENTRY_FEE = "paid_entry_fee"
    const val PAID_PRIZE = "paid_prize"
    const val PAID_REFUND = "paid_refund"
    const val REWARD_REDEEM = "reward_redeem"
    const val CASH_PAYOUT = "cash_payout"
    const val ADMIN_ADJUST = "admin_adjust"

    fun label(source: String): String = when (source) {
        PRACTICE_QUIZ -> "Practice Quiz"
        DAILY_EXAM_RESULT -> "Daily Exam Result"
        DAILY_STREAK -> "Daily Streak Bonus"
        REFERRAL_BONUS -> "Referral Reward"
        PAID_ENTRY_FEE -> "Paid Entry Fee"
        PAID_PRIZE -> "Paid Tournament Prize"
        PAID_REFUND -> "Paid Refund"
        REWARD_REDEEM -> "Reward Redemption"
        CASH_PAYOUT -> "UPI Cash Payout"
        ADMIN_ADJUST -> "Admin Adjustment"
        else -> source
    }
}

@Keep
@IgnoreExtraProperties
data class PointLedgerEntry(
    @DocumentId val docId: String = "",
    val entryId: String = "",
    val uid: String = "",
    val dateKey: String = "",
    val source: String = PointLedgerSource.PRACTICE_QUIZ,
    val delta: Long = 0L,
    val balanceBefore: Long = 0L,
    val balanceAfter: Long = 0L,
    val referenceId: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object SecurityAlertType {
    const val DAILY_POINTS_CAP_EXCEEDED = "daily_points_cap_exceeded"
    const val DEVICE_INTEGRITY_RISK = "device_integrity_risk"
    const val EXAM_TAB_SWITCH_AUTOSUBMIT = "exam_tab_switch_autosubmit"
    const val SUSPICIOUS_EXAM_SPEED = "suspicious_exam_speed"

    fun label(type: String): String = when (type) {
        DAILY_POINTS_CAP_EXCEEDED -> "500 Pts/Day Limit Exceeded"
        DEVICE_INTEGRITY_RISK -> "Rooted / Tampered App"
        EXAM_TAB_SWITCH_AUTOSUBMIT -> "Exam App-Switch Auto-Submit"
        SUSPICIOUS_EXAM_SPEED -> "Suspicious Exam Speed"
        else -> type
    }
}

object SecurityAlertSeverity {
    const val HIGH = "high"
    const val MEDIUM = "medium"
    const val LOW = "low"
}

object SecurityAlertStatus {
    const val OPEN = "open"
    const val REVIEWED = "reviewed"
    const val DISMISSED = "dismissed"
}

@Keep
@IgnoreExtraProperties
data class SecurityAlert(
    @DocumentId val docId: String = "",
    val alertId: String = "",
    val uid: String = "",
    val studentName: String = "",
    val schoolName: String? = null,
    val district: String? = null,
    val alertType: String = SecurityAlertType.DAILY_POINTS_CAP_EXCEEDED,
    val severity: String = SecurityAlertSeverity.HIGH,
    val status: String = SecurityAlertStatus.OPEN,
    val summary: String = "",
    val details: String? = null,
    val dailyPointsSnapshot: Long = 0L,
    val totalPointsSnapshot: Long = 0L,
    val dateKey: String = "",
    val reviewedByUid: String? = null,
    @ServerTimestamp val reviewedAt: Timestamp? = null,
    val resolutionNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)


