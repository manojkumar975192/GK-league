package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Immutable daily streak check-in receipt stored at
 * `students/{uid}/streak_checkins/{YYYY-MM-DD}`.
 */
@Keep
@IgnoreExtraProperties
data class StreakCheckIn(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val dateKey: String = "",
    val streakDay: Long = 1L,
    val dailyBonus: Long = 1L,
    val milestoneBonus: Long = 0L,
    val totalBonus: Long = 1L,
    val sourceType: String = StreakSourceType.PRACTICE_TEST,
    @ServerTimestamp val createdAt: Timestamp? = null
)

object StreakSourceType {
    const val DAILY_EXAM = "daily_exam"
    const val PAID_TOURNAMENT = "paid_tournament"
    const val PRACTICE_TEST = "practice_test"

    fun labelTa(sourceType: String): String = when (sourceType) {
        DAILY_EXAM -> "தினசரி 8 மணித் தேர்வு"
        PAID_TOURNAMENT -> "சிறப்புப் புள்ளிகள் போட்டி"
        else -> "சிறிய பயிற்சித் தேர்வு"
    }
}

data class StreakMilestone(
    val targetDays: Long,
    val bonusPoints: Long,
    val titleTa: String,
    val subtitleTa: String
)

data class StreakDaySlot(
    val dateKey: String,
    val shortDayTa: String,
    val dayOfMonth: String,
    val isToday: Boolean,
    val completed: Boolean
)

enum class StreakStatus {
    COMPLETED_TODAY,
    AT_RISK_TODAY,
    READY_TO_START
}

data class StreakProgressSnapshot(
    val todayDateKey: String,
    val displayStreakDays: Long,
    val bestStreakDays: Long,
    val lifetimeBonusPoints: Long,
    val status: StreakStatus,
    val nextQualifyingStreakDay: Long,
    val nextDailyBonusPoints: Long,
    val nextMilestoneBonusPoints: Long,
    val nextTotalBonusPoints: Long,
    val weekSlots: List<StreakDaySlot>
)

sealed interface StreakBonusClaimResult {
    data object AlreadyClaimed : StreakBonusClaimResult
    data class Awarded(
        val dateKey: String,
        val streakDay: Long,
        val dailyBonus: Long,
        val milestoneBonus: Long,
        val totalBonus: Long,
        val bestStreak: Long,
        val sourceType: String
    ) : StreakBonusClaimResult
}

/**
 * Live admin-configurable Daily Streak Bonus rules stored at `app_config/streak_settings`.
 */
@Keep
@IgnoreExtraProperties
data class StreakSettings(
    val enabled: Boolean = true,
    val day1Bonus: Int = 1,
    val day2Bonus: Int = 2,
    val day3Bonus: Int = 3,
    val day4Bonus: Int = 4,
    val day5PlusBonus: Int = 5,
    val milestone3Bonus: Int = 5,
    val milestone7Bonus: Int = 15,
    val milestone14Bonus: Int = 35,
    val milestone30Bonus: Int = 75,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun normalized(): StreakSettings = copy(
        day1Bonus = day1Bonus.coerceIn(0, 50),
        day2Bonus = day2Bonus.coerceIn(0, 50),
        day3Bonus = day3Bonus.coerceIn(0, 50),
        day4Bonus = day4Bonus.coerceIn(0, 50),
        day5PlusBonus = day5PlusBonus.coerceIn(0, 50),
        milestone3Bonus = milestone3Bonus.coerceIn(0, 500),
        milestone7Bonus = milestone7Bonus.coerceIn(0, 500),
        milestone14Bonus = milestone14Bonus.coerceIn(0, 500),
        milestone30Bonus = milestone30Bonus.coerceIn(0, 500)
    )
}

/**
 * Pure deterministic rules for the Daily Streak Bonus Tracker.
 * Matches the exact validation formulas enforced in `firestore.rules`.
 */
object DailyStreakRules {
    const val MAX_DAILY_BONUS_POINTS: Long = 5L
    const val MAX_RECENT_DATES_STORED: Int = 14

    val dailyBonusLadder: List<Pair<Int, Long>> = dailyBonusLadderFor(StreakSettings())

    fun dailyBonusLadderFor(settings: StreakSettings = StreakSettings()): List<Pair<Int, Long>> {
        val cfg = settings.normalized()
        if (!cfg.enabled) {
            return listOf(1 to 0L, 2 to 0L, 3 to 0L, 4 to 0L, 5 to 0L)
        }
        return listOf(
            1 to cfg.day1Bonus.toLong(),
            2 to cfg.day2Bonus.toLong(),
            3 to cfg.day3Bonus.toLong(),
            4 to cfg.day4Bonus.toLong(),
            5 to cfg.day5PlusBonus.toLong()
        )
    }

    val milestones: List<StreakMilestone> = milestonesFor(StreakSettings())

    fun milestonesFor(settings: StreakSettings = StreakSettings()): List<StreakMilestone> {
        val cfg = settings.normalized()
        return listOf(
            StreakMilestone(
                targetDays = 3L,
                bonusPoints = if (cfg.enabled) cfg.milestone3Bonus.toLong() else 0L,
                titleTa = "3 நாள் தொடர் வெற்றியாளர்",
                subtitleTa = "தொடர்ந்து 3 நாட்கள் தேர்வு எழுதுங்கள்"
            ),
            StreakMilestone(
                targetDays = 7L,
                bonusPoints = if (cfg.enabled) cfg.milestone7Bonus.toLong() else 0L,
                titleTa = "வார சாம்பியன் (7 நாட்கள்)",
                subtitleTa = "ஒரு முழு வாரம் தினமும் பங்கேற்கவும்"
            ),
            StreakMilestone(
                targetDays = 14L,
                bonusPoints = if (cfg.enabled) cfg.milestone14Bonus.toLong() else 0L,
                titleTa = "இரு வார சாதனையாளர் (14 நாட்கள்)",
                subtitleTa = "தொடர்ந்து 14 நாட்கள் இடைவிடா முயற்சி"
            ),
            StreakMilestone(
                targetDays = 30L,
                bonusPoints = if (cfg.enabled) cfg.milestone30Bonus.toLong() else 0L,
                titleTa = "மாதத் தொடர் மாஸ்டர் (30 நாட்கள்)",
                subtitleTa = "30 நாட்கள் தொடர்ந்து தேர்வில் கலக்குங்கள்"
            )
        )
    }

    fun dailyBonusForStreakDay(
        streakDay: Long,
        settings: StreakSettings = StreakSettings()
    ): Long {
        val cfg = settings.normalized()
        if (!cfg.enabled || streakDay < 1L) return 0L
        return when {
            streakDay >= 5L -> cfg.day5PlusBonus.toLong()
            streakDay == 4L -> cfg.day4Bonus.toLong()
            streakDay == 3L -> cfg.day3Bonus.toLong()
            streakDay == 2L -> cfg.day2Bonus.toLong()
            else -> cfg.day1Bonus.toLong()
        }
    }

    fun milestoneBonusForStreakDay(
        streakDay: Long,
        settings: StreakSettings = StreakSettings()
    ): Long {
        val cfg = settings.normalized()
        if (!cfg.enabled) return 0L
        return when (streakDay) {
            3L -> cfg.milestone3Bonus.toLong()
            7L -> cfg.milestone7Bonus.toLong()
            14L -> cfg.milestone14Bonus.toLong()
            30L -> cfg.milestone30Bonus.toLong()
            else -> 0L
        }
    }

    fun totalBonusForStreakDay(
        streakDay: Long,
        settings: StreakSettings = StreakSettings()
    ): Long = dailyBonusForStreakDay(streakDay, settings) + milestoneBonusForStreakDay(streakDay, settings)

    /**
     * Computes the streak day count that will be reached when the student completes
     * a qualifying quiz/tournament on [todayDateKey].
     */
    fun computeNextStreakDay(
        student: StudentProfile,
        todayDateKey: String = LeagueTimeUtils.todayDateKey(),
        yesterdayDateKey: String = LeagueTimeUtils.yesterdayDateKey()
    ): Long {
        val lastEffectiveDate = student.lastStreakDate ?: student.lastPlayedDate
        return when {
            lastEffectiveDate == yesterdayDateKey -> student.currentStreak.coerceAtLeast(0L) + 1L
            lastEffectiveDate == todayDateKey && student.lastStreakDate == null && student.currentStreak >= 1L ->
                student.currentStreak
            else -> 1L
        }
    }

    fun evaluateProgress(
        student: StudentProfile,
        checkIns: List<StreakCheckIn>,
        todayDateKey: String = LeagueTimeUtils.todayDateKey(),
        yesterdayDateKey: String = LeagueTimeUtils.yesterdayDateKey(),
        settings: StreakSettings = StreakSettings()
    ): StreakProgressSnapshot {
        val completedDateSet = buildSet {
            addAll(student.recentStreakDates)
            student.lastStreakDate?.takeIf { it.isNotBlank() }?.let { add(it) }
            checkIns.forEach { if (it.dateKey.isNotBlank()) add(it.dateKey) }
        }

        val completedToday = student.lastStreakDate == todayDateKey ||
            checkIns.any { it.dateKey == todayDateKey }
        val lastEffectiveDate = student.lastStreakDate ?: student.lastPlayedDate
        val playedYesterday = lastEffectiveDate == yesterdayDateKey ||
            completedDateSet.contains(yesterdayDateKey)

        val displayStreak = when {
            completedToday -> student.currentStreak.coerceAtLeast(1L)
            playedYesterday -> student.currentStreak.coerceAtLeast(1L)
            else -> 0L
        }

        val status = when {
            completedToday -> StreakStatus.COMPLETED_TODAY
            displayStreak > 0L -> StreakStatus.AT_RISK_TODAY
            else -> StreakStatus.READY_TO_START
        }

        val nextStreakDay = if (completedToday) {
            displayStreak + 1L
        } else {
            computeNextStreakDay(student, todayDateKey, yesterdayDateKey)
        }

        val weekSlots = (-6..0).map { offset ->
            val key = LeagueTimeUtils.dateKeyWithOffset(offset)
            StreakDaySlot(
                dateKey = key,
                shortDayTa = LeagueTimeUtils.shortTamilWeekdayForDateKey(key),
                dayOfMonth = key.takeLast(2).trimStart('0').ifEmpty { "0" },
                isToday = offset == 0,
                completed = completedDateSet.contains(key)
            )
        }

        val nextDaily = dailyBonusForStreakDay(nextStreakDay, settings)
        val nextMilestone = milestoneBonusForStreakDay(nextStreakDay, settings)

        return StreakProgressSnapshot(
            todayDateKey = todayDateKey,
            displayStreakDays = displayStreak,
            bestStreakDays = maxOf(student.bestStreak, displayStreak),
            lifetimeBonusPoints = student.streakBonusPointsEarned,
            status = status,
            nextQualifyingStreakDay = nextStreakDay,
            nextDailyBonusPoints = nextDaily,
            nextMilestoneBonusPoints = nextMilestone,
            nextTotalBonusPoints = nextDaily + nextMilestone,
            weekSlots = weekSlots
        )
    }
}
