package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DailyExamRules
import com.example.data.LeagueTimeUtils
import com.example.data.TournamentScheduleEngine
import com.example.data.TournamentScheduleState
import com.example.data.TournamentSubmission
import com.example.security.PointSecurityPolicy
import com.example.ui.components.ActiveRoundCountdownTimerBar
import com.example.ui.components.ExamAntiCheatWarningBadge
import com.example.ui.components.ExamAntiCheatWarningDialog
import com.example.ui.components.ExamAppSwitchMonitor
import com.example.ui.components.ExamCopyProtectionBox
import com.example.ui.components.ExamScreenCaptureGuard
import com.example.ui.components.FairPlaySecurityInfoDialog
import com.example.ui.components.FairPlayShieldBadge
import com.example.ui.components.LiveTournamentLeaderboardCard
import com.example.ui.components.SecureExamDialogProperties
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.PastelGradients
import com.example.viewmodel.QuizSessionState

@Composable
fun QuizSprintScreen(
    session: QuizSessionState,
    currentUid: String = "",
    scheduleState: TournamentScheduleState = TournamentScheduleEngine.evaluate(),
    dailyLeaderboard: List<TournamentSubmission> = emptyList(),
    isAdmin: Boolean = false,
    awaitingPostSubmitAd: Boolean = false,
    onAdminEditLeaderboardEntry: ((entry: TournamentSubmission, displayRank: Int) -> Unit)? = null,
    onSelectAnswer: (questionIndex: Int, optionIndex: Int) -> Unit,
    onClearAnswer: (questionIndex: Int) -> Unit,
    onNavigateQuestion: (Int) -> Unit,
    onSubmit: () -> Unit,
    onQuitAndSubmit: () -> Unit,
    onAutoSubmitAppSwitchViolation: (Int) -> Unit = {},
    onRetryPracticeReward: () -> Unit = {},
    onRetryLoad: () -> Unit,
    onClose: () -> Unit,
    onOpenLeaderboard: () -> Unit
) {
    val isActiveOfficialExam = !session.practiceMode &&
        !session.loading &&
        session.tournament != null &&
        session.submittedSummary == null
    val isActivePracticeTournament = session.practiceMode &&
        !session.loading &&
        session.tournament != null &&
        session.submittedSummary == null
    var showQuitConfirm by remember { mutableStateOf(false) }
    var showPracticeQuitConfirm by remember { mutableStateOf(false) }
    var showFairPlayInfo by remember { mutableStateOf(false) }
    var appSwitchWarnings by rememberSaveable(session.tournament?.docId) { mutableIntStateOf(0) }
    var activeWarningDialogStrike by remember { mutableStateOf<Int?>(null) }

    // Block screenshots, screen recording, and Recent Apps preview across live tests & answer review
    ExamScreenCaptureGuard(enabled = true)

    // 2-warning app-switch anti-cheat policy for Live Daily 8 PM & Paid Tournaments:
    // Strikes 1 & 2 show a secured warning dialog; Strike 3 immediately auto-submits and alerts Admin.
    ExamAppSwitchMonitor(
        enabled = isActiveOfficialExam && !session.submitting,
        currentStrikes = appSwitchWarnings,
        onAppSwitchViolation = { newStrike ->
            appSwitchWarnings = newStrike
            if (newStrike > PointSecurityPolicy.MAX_EXAM_APP_SWITCH_WARNINGS) {
                activeWarningDialogStrike = null
                onAutoSubmitAppSwitchViolation(newStrike)
            } else {
                activeWarningDialogStrike = newStrike
            }
        }
    )

    BackHandler {
        when {
            awaitingPostSubmitAd -> Unit
            isActiveOfficialExam -> {
                if (!session.submitting) {
                    showQuitConfirm = true
                }
            }
            isActivePracticeTournament -> {
                if (!session.submitting) {
                    showPracticeQuitConfirm = true
                }
            }
            else -> onClose()
        }
    }

    // நேரத் தேர்வின் நேர்மையைக் காக்க விளம்பரமில்லா, ஸ்கிரீன்ஷாட் மற்றும் நகலெடுப்புத் தடையுடன் முழுத்திரை அமைப்பு
    ExamCopyProtectionBox {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PastelGradients.ScreenBackdrop)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        when {
            session.loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.5.dp
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = if (session.practiceMode) "10 வினா சிறிய பயிற்சிப் போட்டி தயாராகிறது…"
                        else "இன்றைய 20 வினா தமிழ்நாடு பாடநூல் தேர்வு தயாராகிறது…",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (session.practiceMode) {
                            "10 வினாக்கள் • 5 நிமிடம் • பங்கேற்கும் ஒவ்வொருவருக்கும் +1 பரிசுப் புள்ளி."
                        } else {
                            "வகுப்பு 6–12 சமச்சீர் கல்வி • 20 வினாக்கள் • 10 நிமிடம் • தேர்ச்சி: 12 • தவறான விடை: -0.25."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            session.errorMessage != null && session.tournament == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 520.dp)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "வினாத்தாளை ஏற்ற முடியவில்லை",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = session.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = onClose,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.testTag("quiz_error_back_button")
                        ) {
                            Text("போட்டிப் பக்கம்")
                        }
                        Button(
                            onClick = onRetryLoad,
                            modifier = Modifier.testTag("quiz_error_retry_button")
                        ) {
                            Text("மீண்டும் முயற்சி")
                        }
                    }
                }
            }

            awaitingPostSubmitAd && session.submittedSummary != null && session.tournament != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp)
                        .testTag("quiz_preparing_results_view"),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.5.dp
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "முடிவுகள் தயாராகிறது…",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "உங்கள் மதிப்பெண் மற்றும் விடை விளக்கங்கள் உடனடியாகத் திறக்கப்படும்.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            session.submittedSummary != null && session.tournament != null -> {
                QuizResultsAndExplanations(
                    session = session,
                    currentUid = currentUid,
                    scheduleState = scheduleState,
                    dailyLeaderboard = dailyLeaderboard,
                    isAdmin = isAdmin,
                    onAdminEditLeaderboardEntry = onAdminEditLeaderboardEntry,
                    onRetryPracticeReward = onRetryPracticeReward,
                    onShowFairPlayInfo = { showFairPlayInfo = true },
                    onClose = onClose,
                    onOpenLeaderboard = onOpenLeaderboard
                )
            }

            session.tournament != null -> {
                ActiveQuizSprintContent(
                    session = session,
                    appSwitchWarnings = appSwitchWarnings,
                    onSelectAnswer = onSelectAnswer,
                    onClearAnswer = onClearAnswer,
                    onNavigateQuestion = onNavigateQuestion,
                    onSubmit = onSubmit,
                    onShowFairPlayInfo = { showFairPlayInfo = true },
                    onRequestClose = {
                        when {
                            isActiveOfficialExam -> {
                                if (!session.submitting) {
                                    showQuitConfirm = true
                                }
                            }
                            isActivePracticeTournament -> {
                                if (!session.submitting) {
                                    showPracticeQuitConfirm = true
                                }
                            }
                            else -> onClose()
                        }
                    }
                )
            }
        }
    }

    if (showFairPlayInfo) {
        FairPlaySecurityInfoDialog(
            onDismiss = { showFairPlayInfo = false }
        )
    }

    val warningStrikeToShow = activeWarningDialogStrike
    if (warningStrikeToShow != null && isActiveOfficialExam) {
        ExamAntiCheatWarningDialog(
            warningCount = warningStrikeToShow,
            onDismiss = { activeWarningDialogStrike = null }
        )
    }

    if (showQuitConfirm && isActiveOfficialExam) {
        val totalCount = session.tournament?.questions?.size ?: DailyExamRules.TOTAL_QUESTIONS
        val answeredCount = session.selectedAnswers.size
        AlertDialog(
            onDismissRequest = { showQuitConfirm = false },
            properties = SecureExamDialogProperties,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "தேர்வை நிறுத்தி வெளியேறவா?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "இப்போது வெளியேறினால் இதுவரை நீங்கள் குறித்த விடைகள் ($answeredCount / $totalCount) தானாகச் சமர்ப்பிக்கப்பட்டு, இன்றைய தேர்வு உடனடியாக முடிவடையும்.\n\nஒரு நாளைக்கு ஒரு முறை மட்டுமே தினசரி தேர்வு எழுத முடியும் — இன்று மீண்டும் எழுத முடியாது."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showQuitConfirm = false
                        onQuitAndSubmit()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_quit_end_exam_button")
                ) {
                    Text("வெளியேறி சமர்ப்பி")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showQuitConfirm = false },
                    modifier = Modifier.testTag("cancel_quit_continue_exam_button")
                ) {
                    Text("தொடர்ந்து எழுது")
                }
            }
        )
    }

    if (showPracticeQuitConfirm && isActivePracticeTournament) {
        AlertDialog(
            onDismissRequest = { showPracticeQuitConfirm = false },
            properties = SecureExamDialogProperties,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "பயிற்சிப் போட்டியிலிருந்து வெளியேறவா?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "இப்போது சமர்ப்பிக்காமல் வெளியேறினால் இந்தப் பயிற்சிப் போட்டியின் +1 பரிசுப் புள்ளி கிடைக்காது."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPracticeQuitConfirm = false
                        onClose()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_quit_practice_button")
                ) {
                    Text("வெளியேறு")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPracticeQuitConfirm = false },
                    modifier = Modifier.testTag("cancel_quit_practice_button")
                ) {
                    Text("தொடர்ந்து எழுது")
                }
            }
        )
    }
    }
}

@Composable
private fun ActiveQuizSprintContent(
    session: QuizSessionState,
    appSwitchWarnings: Int = 0,
    onSelectAnswer: (Int, Int) -> Unit,
    onClearAnswer: (Int) -> Unit,
    onNavigateQuestion: (Int) -> Unit,
    onSubmit: () -> Unit,
    onShowFairPlayInfo: () -> Unit,
    onRequestClose: () -> Unit
) {
    val tournament = session.tournament ?: return
    val questions = tournament.questions
    val currentQuestion = questions.getOrNull(session.currentIndex) ?: return
    val totalCount = questions.size
    val answeredCount = session.selectedAnswers.size
    val skippedCount = (totalCount - answeredCount).coerceAtLeast(0)
    val progress = if (totalCount > 0) (session.currentIndex + 1).toFloat() / totalCount.toFloat() else 0f

    var showQuestionPalette by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // மேல் பட்டி: வெளியேறு + தலைப்பு + பாதுகாப்பு முத்திரை
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onRequestClose,
                modifier = Modifier.testTag("quiz_close_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "தேர்விலிருந்து வெளியேறு",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        session.practiceMode -> tournament.title.ifBlank { "சிறிய பயிற்சிப் போட்டி (5 நிமிடம்)" }
                        session.paidTournamentConfig != null -> session.paidTournamentConfig.title
                        else -> "தினசரி 10 நிமிடத் தேர்வு"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "வினா ${session.currentIndex + 1} / $totalCount • $answeredCount பதிலளித்தவை",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!session.practiceMode && appSwitchWarnings > 0) {
                ExamAntiCheatWarningBadge(warnings = appSwitchWarnings)
            }
            FairPlayShieldBadge(
                compact = true,
                onClick = onShowFairPlayInfo,
                modifier = Modifier.testTag("quiz_fair_play_badge")
            )
        }

        // Visual Live Countdown Timer Bar (05:00 Practice Round / 10:00 8:00 PM Exam)
        ActiveRoundCountdownTimerBar(
            remainingMillis = session.remainingMillis,
            totalDurationMillis = session.timeLimitMillis,
            isPracticeMode = session.practiceMode,
            modifier = Modifier.fillMaxWidth()
        )

        LinearProgressIndicator(
            progress = { progress },
            color = ArenaNavyDeep,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
        )

        // High-Contrast Marking & Rule Strip
        Surface(
            color = Color.White,
            border = BorderStroke(1.dp, ArenaNavyDeep),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Rule,
                    contentDescription = null,
                    tint = ArenaNavyDeep,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (session.practiceMode) {
                        "சரி: +1 • தவறு: -0.25 • தவிர்த்தல்: 0 • தேர்ச்சி (6/$totalCount) = +2 புள்ளி"
                    } else {
                        "சரி: +1 • தவறு: -0.25 • தவிர்த்தல்: 0 • தேர்ச்சி: 12 / $totalCount"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = ArenaNavyDeep
                )
            }
        }

        // வினா எண் பட்டியல் (1-20 / 1-10) & முன்கூட்டிய சமர்ப்பிப்பு
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { showQuestionPalette = true },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .testTag("quiz_palette_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.GridView,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "வினா பட்டியல் ($answeredCount/$totalCount)",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            OutlinedButton(
                onClick = {
                    if (session.practiceMode) onSubmit()
                    else showSubmitConfirm = true
                },
                enabled = !session.submitting,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 42.dp)
                    .testTag("quiz_early_submit_button")
            ) {
                Text(
                    text = "சமர்ப்பி",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // வினா மற்றும் விருப்பத் தேர்வுகள்
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = ArenaNavyDeep,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = currentQuestion.category,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = currentQuestion.difficulty,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.5.dp, ArenaNavyDeep),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quiz_question_card")
            ) {
                Text(
                    text = "${session.currentIndex + 1}. ${currentQuestion.prompt}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = ArenaNavyDeep,
                    modifier = Modifier.padding(20.dp)
                )
            }

            val selectedIdx = session.selectedAnswers[session.currentIndex]
            val optionLetters = listOf("A", "B", "C", "D")

            currentQuestion.options.forEachIndexed { optIdx, optionText ->
                val isSelected = selectedIdx == optIdx
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) ArenaNavyDeep else Color.White,
                    animationSpec = spring(),
                    label = "optionBg"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) ArenaNavyDeep else MaterialTheme.colorScheme.outline,
                    animationSpec = spring(),
                    label = "optionBorder"
                )
                val optionTextColor = if (isSelected) Color.White else ArenaNavyDeep

                Surface(
                    onClick = { onSelectAnswer(session.currentIndex, optIdx) },
                    shape = RoundedCornerShape(14.dp),
                    color = bgColor,
                    border = BorderStroke(if (isSelected) 2.dp else 1.2.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .testTag("quiz_option_$optIdx")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = if (isSelected) Color.White else ArenaNavyDeep,
                            shape = CircleShape,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = optionLetters.getOrElse(optIdx) { "${optIdx + 1}" },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) ArenaNavyDeep else Color.White
                                )
                            }
                        }
                        Text(
                            text = optionText,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = optionTextColor,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "தேர்ந்தெடுக்கப்பட்டது",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (selectedIdx != null && !session.practiceMode) {
                TextButton(
                    onClick = { onClearAnswer(session.currentIndex) },
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("quiz_clear_answer_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RemoveCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "விடையை நீக்கு (தவிர்த்தல் — 0 மதிப்பெண்)",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (session.errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = session.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // கீழ் வழிசெலுத்தல் & சமர்ப்பிப்பு பொத்தான்கள்
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = { onNavigateQuestion(session.currentIndex - 1) },
                enabled = session.currentIndex > 0 && !session.submitting,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag("quiz_prev_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "முந்தைய வினா")
            }

            if (session.currentIndex < totalCount - 1) {
                Button(
                    onClick = { onNavigateQuestion(session.currentIndex + 1) },
                    enabled = !session.submitting,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("quiz_next_button")
                ) {
                    Text("அடுத்த வினா", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            } else {
                Button(
                    onClick = {
                        if (session.practiceMode) onSubmit()
                        else showSubmitConfirm = true
                    },
                    enabled = !session.submitting,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("quiz_submit_button")
                ) {
                    if (session.submitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("தேர்வு பதிவாகிறது…")
                    } else {
                        Icon(Icons.Filled.Bolt, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (session.practiceMode) "பயிற்சியை முடிக்கவும்"
                            else "தேர்வைச் சமர்ப்பிக்கவும்",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    // வினா எண் பட்டியல் சாளரம்
    if (showQuestionPalette) {
        AlertDialog(
            onDismissRequest = { showQuestionPalette = false },
            properties = SecureExamDialogProperties,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("வினா எண் பட்டியல் (1 – $totalCount)")
                    Text(
                        text = "பதிலளித்தவை: $answeredCount • தவிர்த்தவை: $skippedCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                ) {
                    items(totalCount) { idx ->
                        val isAnswered = session.selectedAnswers.containsKey(idx)
                        val isCurrent = idx == session.currentIndex
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isAnswered -> ArenaNavyDeep
                                else -> MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = if (isCurrent) 2.dp else 1.dp,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clickable {
                                    onNavigateQuestion(idx)
                                    showQuestionPalette = false
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isCurrent || isAnswered) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isAnswered) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQuestionPalette = false }) {
                    Text("மூடு")
                }
            }
        )
    }

    // சமர்ப்பிப்பு உறுதிப்படுத்தல் சாளரம்
    if (showSubmitConfirm) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            properties = SecureExamDialogProperties,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("தேர்வைச் சமர்ப்பிக்கவா?") },
            text = {
                Text(
                    text = "பதிலளித்த வினாக்கள்: $answeredCount / $totalCount\n" +
                        "தவிர்த்த வினாக்கள்: $skippedCount (0 மதிப்பெண்)\n\n" +
                        "சரி: +1 • தவறு: -0.25 • தேர்ச்சி: 12 மதிப்பெண். சமர்ப்பித்த பின் விடைகளை மாற்ற முடியாது."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        onSubmit()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_submit_exam_button")
                ) {
                    Text("ஆம், சமர்ப்பி")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) {
                    Text("தொடர்ந்து எழுது")
                }
            }
        )
    }
}

@Composable
private fun QuizResultsAndExplanations(
    session: QuizSessionState,
    currentUid: String,
    scheduleState: TournamentScheduleState,
    dailyLeaderboard: List<TournamentSubmission>,
    isAdmin: Boolean,
    onAdminEditLeaderboardEntry: ((TournamentSubmission, Int) -> Unit)?,
    onRetryPracticeReward: () -> Unit,
    onShowFairPlayInfo: () -> Unit,
    onClose: () -> Unit,
    onOpenLeaderboard: () -> Unit
) {
    val summary = session.submittedSummary ?: return
    val tournament = session.tournament ?: return
    val penaltyText = DailyExamRules.formatScore(summary.wrongCount * DailyExamRules.WRONG_PENALTY)
    val resultTimeLabel = scheduleState.settings.formattedResultTimeIst()
    val isPointsSettled = summary.pointsAllocated || scheduleState.isResultDeclaredToday

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quiz_results_summary_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PastelGradients.HeroBanner)
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = ChampionshipGold,
                        modifier = Modifier.size(44.dp)
                    )

                    if (!session.practiceMode) {
                        Surface(
                            color = if (summary.passed) Color.White else MaterialTheme.colorScheme.error,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (summary.passed) "தேர்ச்சி (PASS • ≥ 12)"
                                else "தோல்வி (FAIL • தேர்ச்சி: 12)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (summary.passed) ArenaNavyDeep else Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }
                    } else {
                        Surface(
                            color = if (summary.passed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag(
                                if (summary.passed) "practice_reward_earned_badge" else "practice_failed_badge"
                            )
                        ) {
                            Text(
                                text = if (summary.passed) {
                                    "தேர்ச்சி (≥ 6/10) • +${summary.pointsEarned} புள்ளி சேர்க்கப்பட்டது!"
                                } else {
                                    "தோல்வி (தேர்ச்சி ≥ 6/10) • 0 புள்ளி"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (summary.passed) MaterialTheme.colorScheme.onTertiary else Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Text(
                        text = when {
                            session.practiceMode && summary.timedOut -> "நேரம் முடிந்து பயிற்சிப் போட்டி பதிவானது!"
                            session.practiceMode -> "சிறிய பயிற்சிப் போட்டி நிறைவடைந்தது!"
                            summary.endedEarlyByQuit -> "தேர்வு இடைநிறுத்தப்பட்டு பதிவானது!"
                            summary.timedOut -> "நேரம் முடிந்து தேர்வு பதிவானது!"
                            else -> "தினசரி தேர்வு பதிவானது!"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "${DailyExamRules.formatScore(summary.score)} / ${summary.totalQuestions}",
                        style = MaterialTheme.typography.displayMedium,
                        color = Color.White
                    )

                    // சரி / தவறு / தவிர்த்தவை சுருக்கம்
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "சரி: ${summary.correctCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "தவறு: ${summary.wrongCount} (-$penaltyText)",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "தவிர்த்தவை: ${summary.unansweredCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "நேரம்: ${LeagueTimeUtils.formatStopwatch(summary.durationMillis)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        if (!session.practiceMode) {
                            val badgeText = when {
                                !summary.passed -> "0 புள்ளி (தோல்வி)"
                                isPointsSettled -> {
                                    val awarded = if (summary.pointsEarned > 0L) summary.pointsEarned else summary.projectedPoints
                                    "இறுதி இடம் #${summary.rank} • +$awarded புள்ளி ✓"
                                }
                                else -> "நேரலை இடம் #${summary.rank} • எதிர்பார்ப்பு +${summary.projectedPoints} புள்ளி"
                            }
                            Surface(
                                color = if (summary.passed) Color.White else Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("results_rank_points_badge")
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (summary.passed) ArenaNavyDeep else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            Surface(
                                color = if (summary.passed) Color.White else Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (summary.passed) {
                                        "தேர்ச்சிப் பரிசு: +${summary.pointsEarned} புள்ளி"
                                    } else {
                                        "0 புள்ளி (தேர்ச்சி ≥ 6)"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (summary.passed) ArenaNavyDeep else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (!session.practiceMode) {
                        Surface(
                            color = Color.White.copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("results_deferred_points_note")
                        ) {
                            Text(
                                text = if (isPointsSettled) {
                                    "அதிகாரப்பூர்வ போட்டி முடிவு ($resultTimeLabel) வெளியானது! உங்கள் இறுதித் தரவரிசைப்படி பரிசுப் புள்ளிகள் கணக்கில் சேர்க்கப்பட்டன."
                                } else {
                                    "போட்டி முடிந்த பின் இன்று $resultTimeLabel மணிக்கு அதிகாரப்பூர்வ முடிவு வெளியாகி, இறுதித் தரவரிசைப்படி புள்ளிகள் தானாக உங்கள் கணக்கில் சேர்க்கப்படும்."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    if (session.practiceMode && summary.rewardCreditError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = summary.rewardCreditError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onRetryPracticeReward,
                                    enabled = !session.submitting,
                                    modifier = Modifier.testTag("retry_practice_reward_button")
                                ) {
                                    Text(
                                        if (session.submitting) "பதிவாகிறது…" else "மீண்டும் +1 புள்ளி பெறுக"
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onClose,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("results_back_arena_button")
                        ) {
                            Text("போட்டிப் பக்கம்")
                        }
                        if (!session.practiceMode) {
                            Button(
                                onClick = {
                                    onClose()
                                    onOpenLeaderboard()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = ArenaNavyDeep
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("results_view_leaderboard_button")
                            ) {
                                Text("தரவரிசைப் பட்டியல்", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (!session.practiceMode) {
            item {
                LiveTournamentLeaderboardCard(
                    currentUid = currentUid,
                    scheduleState = scheduleState,
                    submissions = dailyLeaderboard,
                    maxVisibleRows = 10,
                    isAdmin = isAdmin,
                    onAdminEditEntry = onAdminEditLeaderboardEntry,
                    onViewFullLeaderboard = {
                        onClose()
                        onOpenLeaderboard()
                    },
                    testTagPrefix = "post_exam_live_leaderboard"
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "விடைகள் மற்றும் விளக்கங்கள் (${tournament.questions.size} வினாக்கள்)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                FairPlayShieldBadge(
                    compact = false,
                    onClick = onShowFairPlayInfo,
                    modifier = Modifier.testTag("review_fair_play_badge")
                )
            }
        }

        itemsIndexed(tournament.questions) { idx, question ->
            val chosen = session.selectedAnswers[idx] ?: -1
            val isSkipped = chosen < 0
            val isRight = chosen == question.correctIndex
            val markTag = when {
                isSkipped -> "தவிர்த்தது (0)"
                isRight -> "சரி (+1)"
                session.practiceMode -> "தவறு"
                else -> "தவறு (-0.25)"
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "வினா ${idx + 1} • ${question.category}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = markTag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isRight -> MaterialTheme.colorScheme.primary
                                    isSkipped -> MaterialTheme.colorScheme.onSurfaceVariant
                                    else -> MaterialTheme.colorScheme.error
                                }
                            )
                            Icon(
                                imageVector = when {
                                    isRight -> Icons.Filled.CheckCircle
                                    isSkipped -> Icons.Filled.RemoveCircleOutline
                                    else -> Icons.Filled.Cancel
                                },
                                contentDescription = markTag,
                                tint = when {
                                    isRight -> MaterialTheme.colorScheme.primary
                                    isSkipped -> MaterialTheme.colorScheme.onSurfaceVariant
                                    else -> MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = question.prompt,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!isSkipped && !isRight && chosen in question.options.indices) {
                        Text(
                            text = "உங்கள் விடை: ${question.options[chosen]}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        text = "சரியான விடை: ${question.options.getOrElse(question.correctIndex) { "" }}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (question.explanation.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = question.explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
