package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyExamRules
import com.example.data.LeagueTimeUtils
import com.example.data.QuizAttempt
import com.example.data.TournamentLobbyEntry
import com.example.data.TournamentScheduleState
import com.example.data.TournamentSubmission
import com.example.data.TournamentWindowPhase
import com.example.notifications.ExamNotificationToggleBar
import com.example.ui.components.LiveTournamentLeaderboardCard
import com.example.ui.components.TournamentCountdownTimerPanel
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.DrawerSurfaceLight
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.PodiumBronze
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.PodiumSilver
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentLobbyScreen(
    currentUid: String,
    scheduleState: TournamentScheduleState,
    todayAttempt: QuizAttempt?,
    dailyLeaderboard: List<TournamentSubmission> = emptyList(),
    isAdmin: Boolean = false,
    onAdminEditLeaderboardEntry: ((entry: TournamentSubmission, displayRank: Int) -> Unit)? = null,
    participantsState: UiState<List<TournamentLobbyEntry>>,
    joiningLobby: Boolean,
    lobbyError: String?,
    onJoinLobby: () -> Unit,
    onStartLiveExam: () -> Unit,
    onOpenFullLeaderboard: (() -> Unit)? = null,
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var countdownTriggered by rememberSaveable(scheduleState.upcomingTournamentDateKey) {
        mutableStateOf(false)
    }

    val participants = (participantsState as? UiState.Success)?.data.orEmpty()
    val hasJoined = participants.any { it.uid == currentUid }
    val upcomingDateKey = scheduleState.upcomingTournamentDateKey
    val prettyUpcomingDate = LeagueTimeUtils.formatPrettyDateKey(upcomingDateKey)
    val dayDescriptor = when (scheduleState.phase) {
        TournamentWindowPhase.LIVE_OPEN -> "இன்று நேரலை"
        TournamentWindowPhase.UPCOMING_TODAY -> "இன்று"
        TournamentWindowPhase.CLOSED_FOR_TODAY -> "நாளை"
    }
    val liveSettings = scheduleState.settings
    val startTimeIst = liveSettings.formattedStartTimeIst()
    val windowRangeIst = liveSettings.formattedWindowRangeIst()
    val canStartExamNow = scheduleState.isOfficialEntryOpen && !liveSettings.paused && todayAttempt == null

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = Color.Transparent,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("lobby_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "பின்செல்"
                            )
                        }
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.lobby_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        Surface(
                            color = ArenaNavyDeep,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .testTag("lobby_header_count_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = ChampionshipGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${participants.size} பேர்",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DrawerSurfaceLight,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.primary
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PastelGradients.ScreenBackdrop)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("tournament_lobby_list"),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Upcoming 8:00 PM Tournament Hero + Join CTA + Triggered Countdown Panel
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = ArenaNavyDeep),
                        border = BorderStroke(1.dp, ArenaNavyDeep),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lobby_hero_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PastelGradients.HeroBanner)
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Status + Date Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = when {
                                        liveSettings.paused -> MaterialTheme.colorScheme.error
                                        scheduleState.isOfficialEntryOpen -> EmeraldLight.copy(alpha = 0.25f)
                                        else -> Color.White.copy(alpha = 0.18f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            liveSettings.paused -> Color.White.copy(alpha = 0.6f)
                                            scheduleState.isOfficialEntryOpen -> EmeraldLight
                                            else -> Color.White.copy(alpha = 0.3f)
                                        }
                                    ),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("lobby_status_badge")
                                ) {
                                    Text(
                                        text = when {
                                            liveSettings.paused -> "தற்காலிகமாக நிறுத்தப்பட்டது"
                                            scheduleState.isOfficialEntryOpen -> stringResource(R.string.lobby_live_badge)
                                            else -> stringResource(R.string.lobby_upcoming_badge)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }

                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("lobby_date_badge")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CalendarMonth,
                                            contentDescription = null,
                                            tint = ChampionshipGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "$dayDescriptor • $prettyUpcomingDate",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            // Prominent 8:00 PM Start Time Display
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("lobby_start_time_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(ChampionshipGold.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Schedule,
                                            contentDescription = stringResource(R.string.lobby_start_time_label),
                                            tint = ChampionshipGold,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.lobby_start_time_label),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                        Text(
                                            text = startTimeIst,
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.testTag("lobby_start_time_value")
                                        )
                                        Text(
                                            text = "நுழைவு நேரம்: $windowRangeIst • முடிவு நேரம்: ${liveSettings.formattedResultTimeIst()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }

                            val lobbyAnnouncement = liveSettings.announcement?.trim().orEmpty()
                            val lobbyAnnouncementTitle = liveSettings.announcementTitle?.trim().orEmpty()
                            val lobbyPriority = com.example.data.AnnouncementPriority.normalize(
                                liveSettings.announcementPriority
                            )
                            if (lobbyAnnouncement.isNotEmpty() || lobbyAnnouncementTitle.isNotEmpty()) {
                                Surface(
                                    color = if (lobbyPriority == com.example.data.AnnouncementPriority.URGENT) {
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.28f)
                                    } else {
                                        Color.White.copy(alpha = 0.14f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (lobbyPriority == com.example.data.AnnouncementPriority.URGENT) {
                                            MaterialTheme.colorScheme.errorContainer
                                        } else {
                                            ChampionshipGold.copy(alpha = 0.55f)
                                        }
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        if (lobbyAnnouncementTitle.isNotEmpty()) {
                                            Text(
                                                text = lobbyAnnouncementTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = ChampionshipGold
                                            )
                                        }
                                        if (lobbyAnnouncement.isNotEmpty()) {
                                            Text(
                                                text = lobbyAnnouncement,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }

                            // Compact Exam Metadata Pills
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LobbyMetaPill(
                                    label = "${liveSettings.totalQuestions} வினாக்கள்",
                                    modifier = Modifier.weight(1f)
                                )
                                LobbyMetaPill(
                                    label = "${liveSettings.timeLimitMinutes} நிமிடம்",
                                    modifier = Modifier.weight(1f)
                                )
                                LobbyMetaPill(
                                    label = "50 புள்ளி வரை",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Daily Exam Start Notification Alert Toggle (Auto-Enabled + On/Off Switch)
                            ExamNotificationToggleBar(
                                startTimeLabel = startTimeIst,
                                testTagPrefix = "lobby_exam_alert"
                            )

                            // 'Join' Button — Registers in Firestore & Triggers Countdown Timer Component
                            if (!countdownTriggered) {
                                Button(
                                    onClick = {
                                        countdownTriggered = true
                                        onJoinLobby()
                                    },
                                    enabled = !joiningLobby,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = ArenaNavyDeep
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 54.dp)
                                        .testTag("lobby_join_button")
                                ) {
                                    if (joiningLobby) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = ArenaNavyDeep
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    } else {
                                        Icon(
                                            imageVector = if (hasJoined) Icons.Filled.Timer else Icons.Filled.HowToReg,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text(
                                        text = if (hasJoined) {
                                            stringResource(R.string.lobby_join_countdown_cta)
                                        } else {
                                            stringResource(R.string.lobby_join_cta)
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Triggered Visual Countdown Timer Panel
                            AnimatedVisibility(
                                visible = countdownTriggered,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("lobby_triggered_countdown_section"),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        color = EmeraldLight.copy(alpha = 0.22f),
                                        border = BorderStroke(1.dp, EmeraldLight.copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (joiningLobby) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = Color.White
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = null,
                                                    tint = EmeraldLight,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Text(
                                                text = if (joiningLobby) {
                                                    "லாபியில் பதிவு செய்யப்படுகிறது…"
                                                } else {
                                                    stringResource(R.string.lobby_joined_status)
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                        }
                                    }

                                    TournamentCountdownTimerPanel(
                                        scheduleState = scheduleState,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    if (canStartExamNow) {
                                        Button(
                                            onClick = onStartLiveExam,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color.White,
                                                contentColor = ArenaNavyDeep
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                                .testTag("lobby_start_exam_now_button")
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.lobby_enter_live_exam),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Error notice if Firestore registration failed
                if (lobbyError != null) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lobby_error_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = lobbyError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                OutlinedButton(
                                    onClick = onDismissError,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("சரி", color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }
                        }
                    }
                }

                // 1.5 Live Tournament Leaderboard & Result Time Status Card
                item {
                    LiveTournamentLeaderboardCard(
                        currentUid = currentUid,
                        scheduleState = scheduleState,
                        submissions = dailyLeaderboard,
                        maxVisibleRows = 10,
                        isAdmin = isAdmin,
                        onAdminEditEntry = onAdminEditLeaderboardEntry,
                        onViewFullLeaderboard = onOpenFullLeaderboard,
                        testTagPrefix = "lobby_live_leaderboard"
                    )
                }

                // 2. Registered Participants Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.lobby_participants_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "$dayDescriptor $startTimeIst • நேரலைப் பட்டியல்",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("lobby_participants_count_badge")
                        ) {
                            Text(
                                text = "${participants.size} பேர்",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // 3. Registered Participants List (Firestore Real-Time States)
                when (participantsState) {
                    is UiState.Loading -> {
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
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = "பதிவு செய்த போட்டியாளர்கள் ஏற்றப்படுகிறார்கள்…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = participantsState.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = onRetry,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("lobby_retry_button")
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("மீண்டும் முயற்சி")
                                    }
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        if (participants.isEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(20.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("lobby_participants_empty_card")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(PastelGradients.SoftCardWash)
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.EmojiEvents,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                        Text(
                                            text = stringResource(R.string.lobby_participants_empty_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = stringResource(R.string.lobby_participants_empty_body),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = participants,
                                key = { _, entry -> entry.uid.ifBlank { entry.docId } }
                            ) { index, entry ->
                                LobbyParticipantCard(
                                    position = index + 1,
                                    entry = entry,
                                    isCurrentUser = entry.uid == currentUid
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun LobbyMetaPill(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun LobbyParticipantCard(
    position: Int,
    entry: TournamentLobbyEntry,
    isCurrentUser: Boolean
) {
    val initial = entry.studentName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "த"
    val badgeBg = when (position) {
        1 -> PodiumGold
        2 -> PodiumSilver
        3 -> PodiumBronze
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = when (position) {
        1, 2, 3 -> Color.White
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isCurrentUser) 1.6.dp else 1.dp,
            color = if (isCurrentUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lobby_participant_card_${entry.uid}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isCurrentUser) Modifier.background(PastelGradients.SoftCardWash)
                    else Modifier
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Registration Order Badge
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$position",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = badgeFg
                )
            }

            // Student Initial Avatar
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrentUser) ArenaNavyDeep
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isCurrentUser) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            // Name, School & Grade
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = entry.studentName.ifBlank { "தமிழ் மாணவர்" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isCurrentUser) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = stringResource(R.string.lobby_you_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${entry.schoolName} • ${entry.gradeLevel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Joined Time Pill
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = LeagueTimeUtils.formatShortTime(entry.joinedAt),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
