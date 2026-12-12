package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.ads.DebugTestRewardedAdDialog
import com.example.ads.RewardedAdController
import com.example.ads.RewardedAdStatus
import com.example.data.DailyExamRules
import com.example.data.LeagueTimeUtils
import com.example.data.PracticeTournamentRules
import com.example.data.QuestionBankSummary
import com.example.data.QuizAttempt
import com.example.data.StudentProfile
import com.example.data.TamilNaduTextbookData
import com.example.data.TournamentScheduleEngine
import com.example.data.TournamentScheduleState
import com.example.data.TournamentSubmission
import com.example.data.TournamentWindowPhase
import com.example.notifications.ExamNotificationToggleBar
import com.example.ui.components.PracticeRoundTimerPreview
import com.example.ui.components.TournamentCountdownTimerPanel
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.PastelGradients

private sealed interface PendingPracticeRequest {
    val title: String

    data object Mixed : PendingPracticeRequest {
        override val title: String = "சிறிய பயிற்சிப் போட்டி • சமச்சீர் (6–12)"
    }

    data class Standard(val standard: Int) : PendingPracticeRequest {
        override val title: String = "வகுப்பு $standard சிறிய பயிற்சிப் போட்டி"
    }

    data class Subject(val subject: String) : PendingPracticeRequest {
        override val title: String = "$subject சிறிய பயிற்சிப் போட்டி"
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

@Composable
fun ArenaScreen(
    student: StudentProfile,
    todayDateKey: String,
    scheduleState: TournamentScheduleState,
    todayAttempt: QuizAttempt?,
    dailyLeaderboard: List<TournamentSubmission>,
    lobbyParticipantCount: Int = 0,
    questionBankSummary: QuestionBankSummary = QuestionBankSummary(),
    rewardedAdController: RewardedAdController,
    abandonedExamNotice: String? = null,
    scheduleNotice: String? = null,
    recoveringAbandonedExam: Boolean = false,
    onDismissAbandonedNotice: () -> Unit = {},
    onDismissScheduleNotice: () -> Unit = {},
    onStartDailyTournament: () -> Unit,
    onReviewDailyResults: () -> Unit,
    onOpenTournamentLobby: () -> Unit,
    onOpenPaidTournaments: () -> Unit = {},
    onStartPracticeMixed: () -> Unit,
    onStartPracticeStandard: (Int) -> Unit,
    onStartPracticeSubject: (String) -> Unit,
    onOpenLeaderboard: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findHostActivity() }
    val adStatus by rewardedAdController.status.collectAsStateWithLifecycle()

    var pendingPractice by remember { mutableStateOf<PendingPracticeRequest?>(null) }
    var practiceAdError by remember { mutableStateOf<String?>(null) }
    var showDebugTestAd by remember { mutableStateOf(false) }

    val myRank = dailyLeaderboard.indexOfFirst { it.uid == student.uid }
        .takeIf { it >= 0 }
        ?.plus(1)
    val hasCompletedOfficialToday = todayAttempt != null
    val isPracticeAvailable = scheduleState.isPracticeAvailable(hasCompletedOfficialToday)
    val scheduleCountdownText = TournamentScheduleEngine.formatCountdownHms(scheduleState.millisUntilTransition)

    fun requestPracticeUnlock(request: PendingPracticeRequest) {
        if (!isPracticeAvailable) return
        practiceAdError = null
        showDebugTestAd = false
        pendingPractice = request
        when (adStatus) {
            is RewardedAdStatus.Ready -> Unit
            is RewardedAdStatus.Unavailable -> rewardedAdController.preload(force = true)
            is RewardedAdStatus.Loading -> rewardedAdController.preload(force = false)
        }
    }

    fun launchUnlockedPractice(request: PendingPracticeRequest) {
        when (request) {
            PendingPracticeRequest.Mixed -> onStartPracticeMixed()
            is PendingPracticeRequest.Standard -> onStartPracticeStandard(request.standard)
            is PendingPracticeRequest.Subject -> onStartPracticeSubject(request.subject)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PastelGradients.ScreenBackdrop),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Student Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "வணக்கம், ${student.displayName.substringBefore(" ")}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${student.schoolName} • ${student.gradeLevel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("arena_points_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = "புள்ளிகள்",
                                tint = ChampionshipGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${student.rewardPoints} புள்ளி",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }

            // Notice banner when a previously closed/abandoned daily exam was auto-submitted
            if (abandonedExamNotice != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("arena_abandoned_exam_notice")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = abandonedExamNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Medium
                            )
                            OutlinedButton(
                                onClick = onDismissAbandonedNotice,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("சரி", color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
            }

            // Schedule Notice Banner when student taps official tournament outside 8:00–8:15 PM IST
            if (scheduleNotice != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("arena_schedule_notice")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = scheduleNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Medium
                            )
                            OutlinedButton(
                                onClick = onDismissScheduleNotice,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("சரி", color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                }
            }

            // Live Admin Announcement Banner (when configured in Admin Console)
            val liveAnnouncement = scheduleState.settings.announcement?.trim().orEmpty()
            val liveAnnouncementTitle = scheduleState.settings.announcementTitle?.trim().orEmpty()
            val livePriority = com.example.data.AnnouncementPriority.normalize(
                scheduleState.settings.announcementPriority
            )
            if (liveAnnouncement.isNotEmpty() || liveAnnouncementTitle.isNotEmpty()) {
                item {
                    val containerColor = when (livePriority) {
                        com.example.data.AnnouncementPriority.URGENT -> MaterialTheme.colorScheme.errorContainer
                        com.example.data.AnnouncementPriority.IMPORTANT -> MaterialTheme.colorScheme.tertiaryContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    }
                    val borderColor = when (livePriority) {
                        com.example.data.AnnouncementPriority.URGENT -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                        com.example.data.AnnouncementPriority.IMPORTANT -> ChampionshipGold.copy(alpha = 0.85f)
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    }
                    val accentTextColor = when (livePriority) {
                        com.example.data.AnnouncementPriority.URGENT -> MaterialTheme.colorScheme.error
                        com.example.data.AnnouncementPriority.IMPORTANT -> MaterialTheme.colorScheme.onTertiaryContainer
                        else -> MaterialTheme.colorScheme.primary
                    }
                    val bodyTextColor = when (livePriority) {
                        com.example.data.AnnouncementPriority.URGENT -> MaterialTheme.colorScheme.onErrorContainer
                        com.example.data.AnnouncementPriority.IMPORTANT -> MaterialTheme.colorScheme.onTertiaryContainer
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = containerColor),
                        border = BorderStroke(1.dp, borderColor),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("arena_admin_announcement_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = liveAnnouncementTitle.ifBlank {
                                    com.example.data.AnnouncementPriority.label(livePriority)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentTextColor
                            )
                            if (liveAnnouncement.isNotEmpty()) {
                                Text(
                                    text = liveAnnouncement,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = bodyTextColor
                                )
                            }
                        }
                    }
                }
            }

            // Hero Daily Test Card (Live Admin Schedule • 20 Questions • 10 Mins • Pass 12)
            item {
                val liveSettings = scheduleState.settings
                val startTimeLabel = liveSettings.formattedStartTimeIst()
                val windowRangeLabel = liveSettings.formattedWindowRangeIst()

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = ArenaNavyDeep),
                    border = BorderStroke(1.dp, ArenaNavyDeep),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_tournament_hero_card")
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_arena_hero_bw),
                            contentDescription = "தினசரி தமிழ் GK தேர்வு",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(PastelGradients.HeroPhotoScrim)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val badgeBg = when {
                                    liveSettings.paused -> MaterialTheme.colorScheme.error
                                    scheduleState.phase == TournamentWindowPhase.LIVE_OPEN -> MaterialTheme.colorScheme.tertiary
                                    scheduleState.phase == TournamentWindowPhase.UPCOMING_TODAY -> MaterialTheme.colorScheme.secondary
                                    else -> Color.White.copy(alpha = 0.22f)
                                }
                                val badgeFg = when {
                                    liveSettings.paused -> MaterialTheme.colorScheme.onError
                                    scheduleState.phase == TournamentWindowPhase.LIVE_OPEN -> MaterialTheme.colorScheme.onTertiary
                                    scheduleState.phase == TournamentWindowPhase.UPCOMING_TODAY -> MaterialTheme.colorScheme.onSecondary
                                    else -> Color.White
                                }
                                val badgeText = when {
                                    liveSettings.paused -> "தற்காலிகமாக நிறுத்தப்பட்டது"
                                    scheduleState.phase == TournamentWindowPhase.LIVE_OPEN -> "நேரலை • $windowRangeLabel"
                                    scheduleState.phase == TournamentWindowPhase.UPCOMING_TODAY -> "தினமும் $windowRangeLabel"
                                    else -> "இன்றைய நுழைவு முடிந்தது"
                                }
                                Surface(
                                    color = badgeBg,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("arena_schedule_badge")
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeFg,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "$todayDateKey • ${dailyLeaderboard.size} பேர்",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = "தினசரி ${liveSettings.totalQuestions} வினா தேர்வு ($startTimeLabel)",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = "${liveSettings.totalQuestions} வினாக்கள் • ${liveSettings.timeLimitMinutes} நிமிடம் • தேர்ச்சி: ${DailyExamRules.formatScore(liveSettings.passMark)} • தவறு: -0.25 • ஒரு நாளைக்கு ஒரு தேர்வு",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )

                            // Visual Countdown Timer Panel
                            TournamentCountdownTimerPanel(
                                scheduleState = scheduleState,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // Daily Exam Start Notification Alert Toggle (Auto-Enabled + On/Off Switch)
                            ExamNotificationToggleBar(
                                startTimeLabel = startTimeLabel,
                                testTagPrefix = "arena_exam_alert"
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            if (todayAttempt != null) {
                                val attemptPassed = todayAttempt.passed || DailyExamRules.isPassed(todayAttempt.score)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = Color.White
                                            )
                                            Column {
                                                Text(
                                                    text = "${DailyExamRules.formatScore(todayAttempt.score)}/${todayAttempt.totalQuestions} • ${if (attemptPassed) "தேர்ச்சி" else "தோல்வி"}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = Color.White
                                                )
                                                Text(
                                                    text = "${myRank?.let { "இடம் #$it • " } ?: ""}+${todayAttempt.pointsEarned} புள்ளி",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.White.copy(alpha = 0.85f)
                                                )
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = onReviewDailyResults,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = ArenaNavyDeep
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 50.dp)
                                            .testTag("review_daily_results_button")
                                    ) {
                                        Text("விடைகள்", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            } else if (scheduleState.isOfficialEntryOpen && !liveSettings.paused) {
                                Button(
                                    onClick = onStartDailyTournament,
                                    enabled = !recoveringAbandonedExam,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = ArenaNavyDeep
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 54.dp)
                                        .testTag("start_daily_tournament_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (recoveringAbandonedExam) "முந்தைய தேர்வு பதிவாகிறது…"
                                        else stringResource(R.string.arena_start_tournament),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            } else {
                                Button(
                                    onClick = onStartDailyTournament,
                                    enabled = false,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        disabledContainerColor = Color.White.copy(alpha = 0.22f),
                                        disabledContentColor = Color.White.copy(alpha = 0.9f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 54.dp)
                                        .testTag("start_daily_tournament_button")
                                ) {
                                    Icon(Icons.Filled.LockClock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            liveSettings.paused -> "போட்டி நிர்வாகியால் நிறுத்தப்பட்டுள்ளது"
                                            scheduleState.phase == TournamentWindowPhase.UPCOMING_TODAY ->
                                                "$startTimeLabel-க்கு திறக்கும் ($scheduleCountdownText)"
                                            else ->
                                                "இன்றைய தேர்வு முடிந்தது • நாளை $startTimeLabel"
                                        },
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            // 1-Tap Entry to 8:00 PM Tournament Lobby (Participants + Join Countdown)
                            OutlinedButton(
                                onClick = onOpenTournamentLobby,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.12f),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("open_tournament_lobby_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = ChampionshipGold,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (lobbyParticipantCount > 0) {
                                        "${stringResource(R.string.arena_open_lobby_cta)} ($lobbyParticipantCount பேர்)"
                                    } else {
                                        stringResource(R.string.arena_open_lobby_cta)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Extra Paid Tournaments Card (Daily 8:00 AM & 3:00 PM IST + Admin Special Tournaments)
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("arena_paid_tournaments_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PastelGradients.SoftCardWash)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = ArenaNavyDeep,
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.EmojiEvents,
                                        contentDescription = null,
                                        tint = ChampionshipGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "காலை 8:00 AM & மதியம் 3:00 PM போட்டி",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "புள்ளிகள் நுழைவு",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "சிறப்புப் புள்ளிகள் போட்டிகள் (Extra Paid Tournaments)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "தினமும் காலை 8:00 AM மற்றும் மதியம் 3:00 PM சிறப்புப் போட்டிகள் மற்றும் நிர்வாகி நடத்தும் சிறப்புப் போட்டிகளில் புள்ளிகள் செலுத்திப் பங்கேற்று 100 புள்ளிகள் வரை பரிசு வெல்லுங்கள்!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = onOpenPaidTournaments,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("arena_open_paid_tournaments_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.arena_open_paid_tournaments_cta),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Small Practice Tournament Spotlight Card (Open during remaining time • Ad-Gated • 10Q • 5m • +1 pt)
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = if (isPracticeAvailable) 1.5.dp else 1.dp,
                        color = if (isPracticeAvailable) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("practice_tournament_hero_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isPracticeAvailable) Modifier.background(PastelGradients.MintAccentWash)
                                else Modifier
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (isPracticeAvailable) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (isPracticeAvailable) {
                                        "இப்போது திறந்துள்ளது • விளம்பரத்துடன்"
                                    } else {
                                        "இரவு 8 மணி நேரலை முடிந்த பின் திறக்கும்"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPracticeAvailable) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = ArenaNavyDeep,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "+${PracticeTournamentRules.PASS_REWARD_POINTS} புள்ளி (தேர்ச்சி ≥ 6/10)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "சிறிய பயிற்சிப் போட்டி (10 வினா • 5 நிமிடம்)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isPracticeAvailable) {
                                "மற்ற நேரங்களில் எப்போது வேண்டுமானாலும் விளம்பரம் பார்த்து 10 வினா (5 நிமிடம்) பயிற்சிப் போட்டியில் பங்கேற்கலாம் • சரி: +1, தவறு: -0.25 • 6/10 தேர்ச்சி பெற்றால் +2 பரிசுப் புள்ளிகள்!"
                            } else {
                                "இப்போது இரவு 8:00 – 8:15 PM IST தினசரி 20 வினா தேர்வு நேரலையில் உள்ளது! அதை முடித்த உடனேயே சிறிய பயிற்சிப் போட்டி திறக்கும்."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Visual 5-Minute Practice Round Countdown / Ready Dial
                        PracticeRoundTimerPreview(
                            isPracticeAvailable = isPracticeAvailable,
                            millisUntilPracticeUnlock = scheduleState.millisUntilTransition,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = { requestPracticeUnlock(PendingPracticeRequest.Mixed) },
                            enabled = isPracticeAvailable,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("start_mixed_practice_tournament_button")
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isPracticeAvailable) {
                                    "விளம்பரம் பார்த்து பயிற்சிப் போட்டி தொடங்கு (+${PracticeTournamentRules.PASS_REWARD_POINTS} புள்ளி)"
                                } else {
                                    "முதலில் இரவு 8 மணி தினசரி தேர்வில் பங்கேற்கவும்"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Rank-Based Daily Reward Tiers Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("daily_reward_tiers_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "தினசரி தரவரிசைப் பரிசுப் புள்ளிகள்",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "20 வினா • 10 நிமிடம் • தேர்ச்சி: 12 • தவறான விடை: -0.25",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        RewardTierRow(rankLabel = "இடம் 1 – 10 (தேர்ச்சி)", pointsLabel = "50 புள்ளிகள்", highlighted = true)
                        RewardTierRow(rankLabel = "இடம் 11 – 20 (தேர்ச்சி)", pointsLabel = "20 புள்ளிகள்")
                        RewardTierRow(rankLabel = "இடம் 21 – 30 (தேர்ச்சி)", pointsLabel = "10 புள்ளிகள்")
                        RewardTierRow(rankLabel = "பிற தேர்ச்சியாளர்கள் (31+)", pointsLabel = "5 புள்ளிகள்")
                        RewardTierRow(rankLabel = "தோல்வி (12-க்கு கீழ்)", pointsLabel = "0 புள்ளிகள்", isFail = true)
                    }
                }
            }

            // Quick Pulse Stats Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArenaStatPill(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.LocalFireDepartment,
                        label = "தொடர் நாட்கள்",
                        value = "${student.currentStreak} நாள்"
                    )
                    ArenaStatPill(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.Timer,
                        label = "இன்றைய இடம்",
                        value = myRank?.let { "#$it" } ?: "—"
                    )
                    ArenaStatPill(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.School,
                        label = "தேர்வுகள்",
                        value = "${student.tournamentsCompleted}"
                    )
                }
            }

            // Today's Top Rankers Snapshot
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "இன்றைய முன்னணி பட்டியல்",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = onOpenLeaderboard,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("arena_view_full_board_button")
                            ) {
                                Text("முழு பட்டியல்", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        if (dailyLeaderboard.isEmpty()) {
                            Text(
                                text = "இன்று இன்னும் யாரும் சமர்ப்பிக்கவில்லை — 12+ மதிப்பெண் எடுத்து முதல் 10 இடத்தில் 50 புள்ளிகள் வெல்லுங்கள்!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            dailyLeaderboard.take(3).forEachIndexed { idx, entry ->
                                val passed = entry.passed || DailyExamRules.isPassed(entry.score)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            color = if (idx == 0) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceContainer,
                                            shape = CircleShape,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "#${idx + 1}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (idx == 0) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                        Column {
                                            Text(
                                                text = entry.studentName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${if (passed) "தேர்ச்சி" else "தோல்வி"} • ${LeagueTimeUtils.formatStopwatch(entry.durationMillis)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (passed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${DailyExamRules.formatScore(entry.score)}/${entry.totalQuestions}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Tamil Nadu Samacheer Kalvi Class 6–12 Ad-Gated Small Practice Tournaments (10Q • 5m • +2 pts)
            item {
                val totalBankLabel = "%,d+".format(questionBankSummary.totalCount)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.arena_practice_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("arena_question_bank_count_pill")
                        ) {
                            Text(
                                text = "$totalBankLabel வினாக்கள்",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "வகுப்பு 6 முதல் 12 சமச்சீர் கல்வி பாடநூல் வினா வங்கி ($totalBankLabel வினாக்கள்) — ஒவ்வொரு பயிற்சிப் போட்டியும் விளம்பரத்துடன் திறக்கும் • 10 வினாக்கள் • 5 நிமிடம் • +${PracticeTournamentRules.PASS_REWARD_POINTS} புள்ளி.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(TamilNaduTextbookData.STANDARDS) { _, std ->
                            val stdCount = questionBankSummary.countsByStandard[std] ?: 1150
                            Card(
                                onClick = { requestPracticeUnlock(PendingPracticeRequest.Standard(std)) },
                                enabled = isPracticeAvailable,
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(
                                    1.2.dp,
                                    if (isPracticeAvailable) ArenaNavyDeep else MaterialTheme.colorScheme.outlineVariant
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                modifier = Modifier
                                    .width(164.dp)
                                    .testTag("practice_standard_card_$std")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = ArenaNavyDeep,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "%,d+ வினாக்கள்".format(stdCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = "வகுப்பு $std",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = ArenaNavyDeep
                                    )
                                    Text(
                                        text = if (isPracticeAvailable) {
                                            "10 வினா • +${PracticeTournamentRules.PASS_REWARD_POINTS} புள்ளி →"
                                        } else {
                                            "8:15 PM-க்கு பின் திறக்கும்"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPracticeAvailable) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(TamilNaduTextbookData.SUBJECTS) { idx, subject ->
                            val isHigherSecondary = subject in TamilNaduTextbookData.HIGHER_SECONDARY_SUBJECTS
                            val subjectCount = questionBankSummary.countsBySubject[subject]
                            Card(
                                onClick = { requestPracticeUnlock(PendingPracticeRequest.Subject(subject)) },
                                enabled = isPracticeAvailable,
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isHigherSecondary) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                modifier = Modifier
                                    .width(184.dp)
                                    .testTag("practice_card_$idx")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = subject,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isHigherSecondary) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "11–12",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (subjectCount != null && subjectCount > 0) {
                                        Text(
                                            text = "%,d வினாக்கள்".format(subjectCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = if (isPracticeAvailable) {
                                            "10 வினா • 5 நிமிடம் • +${PracticeTournamentRules.PASS_REWARD_POINTS} புள்ளி →"
                                        } else {
                                            "8:15 PM-க்கு பின் திறக்கும்"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }

    // Strict Rewarded Ad Unlock Dialog for every Small Practice Tournament
    val activeRequest = pendingPractice
    if (activeRequest != null && showDebugTestAd && BuildConfig.DEBUG) {
        DebugTestRewardedAdDialog(
            onRewardEarned = {
                val unlocked = activeRequest
                showDebugTestAd = false
                pendingPractice = null
                practiceAdError = null
                launchUnlockedPractice(unlocked)
            },
            onDismissedWithoutReward = {
                showDebugTestAd = false
                practiceAdError = "பயிற்சிப் போட்டியைத் திறக்க முழு விளம்பரத்தையும் பார்க்க வேண்டும்."
            }
        )
    } else if (activeRequest != null) {
        AlertDialog(
            onDismissRequest = {
                pendingPractice = null
                practiceAdError = null
                showDebugTestAd = false
            },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = activeRequest.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "10 வினாக்கள் • 5 நிமிடம் • -0.25 தவறு • தேர்ச்சி (6/10) = +2 புள்ளி",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "இந்த சிறிய பயிற்சிப் போட்டியைத் திறக்க முழு விளம்பரத்தைப் பார்க்கவும். சரியான விடைக்கு +1, தவறான விடைக்கு -0.25 மதிப்பெண். 6/10 மதிப்பெண் பெற்று தேர்ச்சி பெற்றால் +2 பரிசுப் புள்ளிகள் கிடைக்கும் (தோல்விக்கு 0 புள்ளி).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (adStatus is RewardedAdStatus.Loading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "விளம்பரம் தயாராகிறது…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (adStatus is RewardedAdStatus.Unavailable) {
                        Text(
                            text = (adStatus as RewardedAdStatus.Unavailable).reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (BuildConfig.DEBUG && adStatus !is RewardedAdStatus.Ready) {
                        OutlinedButton(
                            onClick = {
                                practiceAdError = null
                                showDebugTestAd = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("open_debug_test_rewarded_ad_button")
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("சோதனை விளம்பரம் இயக்கு (Debug Test Ad)")
                        }
                    }
                    if (practiceAdError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = practiceAdError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                when (adStatus) {
                    is RewardedAdStatus.Ready -> {
                        Button(
                            onClick = {
                                practiceAdError = null
                                rewardedAdController.show(
                                    activity = activity,
                                    onRewardEarned = {
                                        val unlocked = activeRequest
                                        pendingPractice = null
                                        practiceAdError = null
                                        launchUnlockedPractice(unlocked)
                                    },
                                    onError = { errMsg ->
                                        practiceAdError = errMsg
                                    },
                                    onDismissedWithoutReward = {
                                        practiceAdError =
                                            "பயிற்சிப் போட்டியைத் திறக்க முழு விளம்பரத்தையும் பார்க்க வேண்டும்."
                                    }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            modifier = Modifier.testTag("confirm_watch_ad_unlock_practice_button")
                        ) {
                            Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("விளம்பரம் பார்த்து திற")
                        }
                    }

                    is RewardedAdStatus.Loading -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            modifier = Modifier.testTag("loading_practice_ad_button")
                        ) {
                            Text("விளம்பரம் ஏற்றப்படுகிறது…")
                        }
                    }

                    is RewardedAdStatus.Unavailable -> {
                        Button(
                            onClick = {
                                practiceAdError = null
                                rewardedAdController.preload(force = true)
                            },
                            modifier = Modifier.testTag("retry_load_practice_ad_button")
                        ) {
                            Text("விளம்பரத்தை மீண்டும் ஏற்று")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingPractice = null
                        practiceAdError = null
                        showDebugTestAd = false
                    },
                    modifier = Modifier.testTag("cancel_practice_ad_dialog_button")
                ) {
                    Text("ரத்து செய்")
                }
            }
        )
    }
}

@Composable
private fun RewardTierRow(
    rankLabel: String,
    pointsLabel: String,
    highlighted: Boolean = false,
    isFail: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = rankLabel,
            style = MaterialTheme.typography.bodySmall,
            color = if (isFail) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
        Surface(
            color = when {
                highlighted -> ArenaNavyDeep
                isFail -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceContainer
            },
            shape = RoundedCornerShape(50)
        ) {
            Text(
                text = pointsLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = when {
                    highlighted -> Color.White
                    isFail -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun ArenaStatPill(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
