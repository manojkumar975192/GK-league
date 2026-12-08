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
    const val PARTICIPATION_REWARD_POINTS = 1L
}

enum class TournamentWindowPhase {
    UPCOMING_TODAY,
    LIVE_OPEN,
    CLOSED_FOR_TODAY
}

@Keep
@IgnoreExtraProperties
data class TournamentSettings(
    val startHourIst: Int = TournamentScheduleEngine.START_HOUR_IST,
    val startMinuteIst: Int = TournamentScheduleEngine.START_MINUTE_IST,
    val entryWindowMinutes: Int = TournamentScheduleEngine.ENTRY_WINDOW_MINUTES,
    val totalQuestions: Int = DailyExamRules.TOTAL_QUESTIONS,
    val timeLimitMinutes: Int = DailyExamRules.TIME_LIMIT_MINUTES,
    val passMark: Double = DailyExamRules.PASS_MARK,
    val paused: Boolean = false,
    val announcement: String? = null,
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
    val settings: TournamentSettings = TournamentSettings()
) {
    val isOfficialEntryOpen: Boolean
        get() = phase == TournamentWindowPhase.LIVE_OPEN && !settings.paused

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

        val windowStartCal = Calendar.getInstance(tz).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val windowStartMillis = windowStartCal.timeInMillis
        val windowEndMillis = windowStartMillis + (safeWindow * 60L * 1000L)

        return when {
            nowMillis < windowStartMillis -> TournamentScheduleState(
                phase = TournamentWindowPhase.UPCOMING_TODAY,
                nowMillis = nowMillis,
                millisUntilTransition = (windowStartMillis - nowMillis).coerceAtLeast(0L),
                todayDateKey = todayKey,
                currentMonthKey = monthKey,
                settings = settings
            )

            nowMillis < windowEndMillis -> TournamentScheduleState(
                phase = TournamentWindowPhase.LIVE_OPEN,
                nowMillis = nowMillis,
                millisUntilTransition = (windowEndMillis - nowMillis).coerceAtLeast(0L),
                todayDateKey = todayKey,
                currentMonthKey = monthKey,
                settings = settings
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
                    settings = settings
                )
            }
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

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val displayName: String = "",
    val schoolName: String = "",
    val gradeLevel: String = "அனைத்து வயது",
    val rewardPoints: Long = 0L,
    val totalScore: Long = 0L,
    val tournamentsCompleted: Long = 0L,
    val practiceTournamentsCompleted: Long = 0L,
    val currentStreak: Long = 0L,
    val bestStreak: Long = 0L,
    val lastPlayedDate: String? = null,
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
    val categoryStats: Map<String, Map<String, Long>> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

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
    val durationMillis: Long = 0L,
    val pointsEarned: Long = 0L,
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
    val durationMillis: Long = 0L,
    val pointsEarned: Long = PracticeTournamentRules.PARTICIPATION_REWARD_POINTS,
    @ServerTimestamp val createdAt: Timestamp? = null
)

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
        val cleanName = studentName.trim().ifBlank { "GK League மாணவர்" }
        val worth = PrizeValuePolicy.formatRupeeWorth(BONUS_POINTS)
        return "🏆 GK League-இல் சேர்ந்து தினசரி பொது அறிவுப் போட்டியில் வெல்லுங்கள்!\n" +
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
