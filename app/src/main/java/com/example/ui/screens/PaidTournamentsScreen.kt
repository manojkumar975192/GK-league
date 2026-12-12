package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DailyExamRules
import com.example.data.LeagueTimeUtils
import com.example.data.PaidQuizAttempt
import com.example.data.PaidTournamentConfig
import com.example.data.PaidTournamentPhase
import com.example.data.PaidTournamentRegistration
import com.example.data.PaidTournamentSubmission
import com.example.data.InstitutionDirectoryEntry
import com.example.data.InstitutionDirectoryUtils
import com.example.data.InstitutionType
import com.example.data.LeaderboardFilterEngine
import com.example.data.LeaderboardFilterState
import com.example.data.PrizeValuePolicy
import com.example.data.StudentProfile
import com.example.data.TamilNaduDistricts
import com.example.data.TournamentScheduleEngine
import com.example.security.DeviceIntegrityReport
import com.example.ui.components.DeviceIntegrityLockBanner
import com.example.ui.components.DualStateRankBadge
import com.example.ui.components.LeaderboardFilterBar
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.PodiumGoldDeep
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.RewardFeedback
import com.example.viewmodel.UiState

private enum class PaidTournamentFilter(val label: String) {
    TODAY("இன்று (8 AM & 3 PM)"),
    ALL("அனைத்துப் போட்டிகள்"),
    MY_JOINED("எனது பதிவுகள்"),
    RESULTS("முடிவுகள்")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PaidTournamentsScreen(
    currentUid: String,
    todayDateKey: String,
    nowMillis: Long,
    studentProfile: StudentProfile?,
    paidTournamentsState: UiState<List<PaidTournamentConfig>>,
    paidRegistrationsState: UiState<List<PaidTournamentRegistration>>,
    myPaidAttemptsState: UiState<List<PaidQuizAttempt>>,
    selectedLeaderboardTournamentId: String?,
    selectedLeaderboardState: UiState<List<PaidTournamentSubmission>>,
    registeringTournamentId: String?,
    feedback: RewardFeedback?,
    isAdminUser: Boolean,
    institutionDirectory: List<InstitutionDirectoryEntry> = emptyList(),
    deviceIntegrityReport: DeviceIntegrityReport = DeviceIntegrityReport(),
    onDismissFeedback: () -> Unit,
    onRegisterTournament: (PaidTournamentConfig) -> Unit,
    onStartOrReviewPaidTournament: (PaidTournamentConfig, Boolean) -> Unit,
    onSelectTournamentLeaderboard: (String?) -> Unit,
    onRefresh: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    onBack: () -> Unit
) {
    val isIntegrityLocked = deviceIntegrityReport.shouldLockSensitiveFeatures
    BackHandler(onBack = onBack)

    LaunchedEffect(todayDateKey) {
        onRefresh()
    }

    var selectedFilter by rememberSaveable { mutableStateOf(PaidTournamentFilter.TODAY) }
    var confirmRegisterTournament by remember { mutableStateOf<PaidTournamentConfig?>(null) }

    val allVisibleTournaments = remember(paidTournamentsState) {
        (paidTournamentsState as? UiState.Success)?.data
            .orEmpty()
            .filter { !it.hidden }
    }
    val allRegistrations = remember(paidRegistrationsState) {
        (paidRegistrationsState as? UiState.Success)?.data.orEmpty()
    }
    val myRegistrationsByTournament = remember(allRegistrations, currentUid) {
        allRegistrations.filter { it.uid == currentUid }.associateBy { it.tournamentId }
    }
    val participantCountByTournament = remember(allRegistrations) {
        allRegistrations
            .filter { !it.refunded }
            .groupingBy { it.tournamentId }
            .eachCount()
    }
    val myAttemptsByTournament = remember(myPaidAttemptsState) {
        (myPaidAttemptsState as? UiState.Success)?.data
            .orEmpty()
            .associateBy { it.tournamentId.ifBlank { it.docId } }
    }

    val filteredTournaments = remember(
        allVisibleTournaments,
        selectedFilter,
        todayDateKey,
        myRegistrationsByTournament,
        myAttemptsByTournament,
        nowMillis
    ) {
        when (selectedFilter) {
            PaidTournamentFilter.TODAY -> {
                val todayItems = allVisibleTournaments.filter { it.dateKey == todayDateKey }
                if (todayItems.isNotEmpty()) todayItems else allVisibleTournaments
            }
            PaidTournamentFilter.ALL -> allVisibleTournaments
            PaidTournamentFilter.MY_JOINED -> allVisibleTournaments.filter {
                myRegistrationsByTournament.containsKey(it.effectiveId) ||
                    myAttemptsByTournament.containsKey(it.effectiveId)
            }
            PaidTournamentFilter.RESULTS -> allVisibleTournaments.filter {
                it.evaluate(nowMillis).isResultDeclared || myAttemptsByTournament.containsKey(it.effectiveId)
            }
        }
    }

    val activeLeaderboardConfig = remember(selectedLeaderboardTournamentId, allVisibleTournaments) {
        if (selectedLeaderboardTournamentId.isNullOrBlank()) null
        else allVisibleTournaments.firstOrNull { it.effectiveId == selectedLeaderboardTournamentId }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "சிறப்புப் புள்ளிகள் போட்டிகள்",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "காலை 8:00 AM, மதியம் 3:00 PM & நிர்வாகி சிறப்புப் போட்டிகள்",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("paid_tournaments_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "பின்செல்"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("paid_tournaments_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "புதுப்பி"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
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
                    .widthIn(max = 680.dp)
                    .testTag("paid_tournaments_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    PaidTournamentsHeroBanner(
                        studentPoints = studentProfile?.rewardPoints ?: 0L,
                        todayDateKey = todayDateKey,
                        isAdminUser = isAdminUser,
                        onOpenAdminConsole = onOpenAdminConsole
                    )
                }

                if (isIntegrityLocked) {
                    item {
                        DeviceIntegrityLockBanner(
                            report = deviceIntegrityReport,
                            featureLabel = "சிறப்புப் புள்ளிகள் போட்டிகள்"
                        )
                    }
                }

                if (feedback != null) {
                    item {
                        PaidTournamentFeedbackCard(
                            feedback = feedback,
                            onDismiss = onDismissFeedback
                        )
                    }
                }

                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaidTournamentFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("paid_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                when (paidTournamentsState) {
                    is UiState.Loading -> {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("சிறப்புப் புள்ளிகள் போட்டிகள் ஏற்றப்படுகின்றன...")
                                }
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = paidTournamentsState.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    OutlinedButton(onClick = onRefresh) {
                                        Text("மீண்டும் முயற்சி செய்")
                                    }
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        if (filteredTournaments.isEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.EmojiEvents,
                                            contentDescription = null,
                                            tint = ElectricCobalt,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Text(
                                            text = "இந்தப் பிரிவில் தற்போது போட்டிகள் எதுவும் இல்லை",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "தினமும் காலை 8:00 AM மற்றும் மதியம் 3:00 PM போட்டிகள் தானாகத் தயாராகும்.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(
                                items = filteredTournaments,
                                key = { it.effectiveId }
                            ) { tournament ->
                                val tId = tournament.effectiveId
                                PaidTournamentItemCard(
                                    tournament = tournament,
                                    nowMillis = nowMillis,
                                    studentPoints = studentProfile?.rewardPoints ?: 0L,
                                    myRegistration = myRegistrationsByTournament[tId],
                                    myAttempt = myAttemptsByTournament[tId],
                                    participantCount = participantCountByTournament[tId] ?: 0,
                                    isRegistering = registeringTournamentId == tId,
                                    isIntegrityLocked = isIntegrityLocked,
                                    onRequestRegister = {
                                        if (!isIntegrityLocked) confirmRegisterTournament = tournament
                                    },
                                    onStartExam = {
                                        if (!isIntegrityLocked) onStartOrReviewPaidTournament(tournament, false)
                                    },
                                    onReviewExam = {
                                        onStartOrReviewPaidTournament(tournament, true)
                                    },
                                    onOpenLeaderboard = {
                                        onSelectTournamentLeaderboard(tId)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Registration Confirmation Dialog (deducts points entry fee immediately)
    val pendingReg = confirmRegisterTournament
    if (pendingReg != null) {
        val currentPts = studentProfile?.rewardPoints ?: 0L
        val hasEnoughPoints = currentPts >= pendingReg.entryFeePoints
        AlertDialog(
            onDismissRequest = { confirmRegisterTournament = null },
            title = {
                Text(
                    text = "போட்டியில் பதிவு செய் (${pendingReg.entryFeePoints} புள்ளிகள்)",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${pendingReg.title} (${pendingReg.dateKey} • ${pendingReg.formattedStartTimeIst()}) போட்டியில் சேர விரும்புகிறீர்களா?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "• நுழைவுக் கட்டணம்: -${pendingReg.entryFeePoints} புள்ளிகள் (இப்போதே கழிக்கப்படும்)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "• முதலிடப் பரிசு (#1): +${pendingReg.firstPrizePoints} புள்ளிகள் (${PrizeValuePolicy.formatRupeeWorth(pendingReg.firstPrizePoints)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = VerifiedEmerald,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "• முடிவு நேரம்: ${pendingReg.formattedResultTimeIst()} அன்று பரிசுப் புள்ளிகள் கணக்கில் சேர்க்கப்படும்",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "• உங்கள் தற்போதைய இருப்பு: $currentPts புள்ளிகள்",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasEnoughPoints) MaterialTheme.colorScheme.onSurfaceVariant else ErrorCrimson,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (!hasEnoughPoints) {
                        Text(
                            text = "உங்கள் கணக்கில் போதுமான புள்ளிகள் இல்லை (${pendingReg.entryFeePoints} புள்ளிகள் தேவை). பயிற்சிப் போட்டி அல்லது தினசரி போட்டியில் விளையாடி புள்ளிகள் சேர்க்கவும்!",
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorCrimson,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = pendingReg
                        confirmRegisterTournament = null
                        onRegisterTournament(target)
                    },
                    enabled = hasEnoughPoints,
                    modifier = Modifier.testTag("confirm_paid_tournament_register_button")
                ) {
                    Text("-${pendingReg.entryFeePoints} புள்ளிகள் செலுத்திப் பதிவு செய்")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRegisterTournament = null }) {
                    Text("ரத்து")
                }
            }
        )
    }

    // Paid Tournament Live Leaderboard & Results Dialog
    if (activeLeaderboardConfig != null) {
        PaidTournamentLeaderboardDialog(
            tournament = activeLeaderboardConfig,
            currentUid = currentUid,
            nowMillis = nowMillis,
            leaderboardState = selectedLeaderboardState,
            institutionDirectory = institutionDirectory,
            onDismiss = { onSelectTournamentLeaderboard(null) }
        )
    }
}

@Composable
private fun PaidTournamentsHeroBanner(
    studentPoints: Long,
    todayDateKey: String,
    isAdminUser: Boolean,
    onOpenAdminConsole: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("paid_tournaments_hero_card"),
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(PastelGradients.HeroBanner)
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = ChampionshipGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "புள்ளிகள் நுழைவுக் கட்டண சிறப்புப் போட்டிகள்",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stars,
                                contentDescription = null,
                                tint = PodiumGoldDeep,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "$studentPoints புள்ளிகள்",
                                style = MaterialTheme.typography.labelLarge,
                                color = ArenaNavyDeep,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                Text(
                    text = "தினமும் காலை 8:00 AM & மதியம் 3:00 PM போட்டிகள்",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "உங்கள் புள்ளிகளை நுழைவுக் கட்டணமாகச் செலுத்தி (இயல்புநிலை: 20 புள்ளிகள்) சிறப்புப் போட்டிகளில் பங்கேற்று 100 புள்ளிகள் வரை பரிசு வெல்லுங்கள்! போட்டி ரத்து செய்யப்பட்டால் புள்ளிகள் தானாகத் திருப்பி அளிக்கப்படும்.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.92f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "இன்றைய தேதி: ${LeagueTimeUtils.formatPrettyDateKey(todayDateKey)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isAdminUser) {
                        Surface(
                            onClick = onOpenAdminConsole,
                            color = Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("paid_tournaments_admin_manage_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "நிர்வாகி: உருவாக்கு / திருத்து",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaidTournamentFeedbackCard(
    feedback: RewardFeedback,
    onDismiss: () -> Unit
) {
    val bg = if (feedback.isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val fg = if (feedback.isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("paid_tournament_feedback_banner"),
        colors = CardDefaults.cardColors(containerColor = bg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = feedback.message,
                color = fg,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) {
                Text("மூடு", color = fg, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaidTournamentItemCard(
    tournament: PaidTournamentConfig,
    nowMillis: Long,
    studentPoints: Long,
    myRegistration: PaidTournamentRegistration?,
    myAttempt: PaidQuizAttempt?,
    participantCount: Int,
    isRegistering: Boolean,
    isIntegrityLocked: Boolean = false,
    onRequestRegister: () -> Unit,
    onStartExam: () -> Unit,
    onReviewExam: () -> Unit,
    onOpenLeaderboard: () -> Unit
) {
    val tId = tournament.effectiveId
    val eval = remember(tournament, nowMillis) { tournament.evaluate(nowMillis) }
    val isRegistered = myRegistration != null && !myRegistration.refunded
    val wasRefunded = myRegistration?.refunded == true

    val slotIcon = when (tournament.slotType) {
        PaidTournamentConfig.SLOT_MORNING_8AM -> Icons.Default.WbSunny
        PaidTournamentConfig.SLOT_AFTERNOON_3PM -> Icons.Default.WbTwilight
        else -> Icons.Default.EmojiEvents
    }

    val (phaseLabel, phaseBg, phaseFg) = when (eval.phase) {
        PaidTournamentPhase.UPCOMING -> Triple(
            "வரவிருக்கும் போட்டி • முன்பதிவு திறந்துள்ளது",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        PaidTournamentPhase.LIVE_OPEN -> Triple(
            "தேர்வு நடைபெறுகிறது • LIVE OPEN",
            VerifiedEmerald.copy(alpha = 0.16f),
            VerifiedEmerald
        )
        PaidTournamentPhase.AWAITING_RESULTS -> Triple(
            "நேரடித் தரவரிசை • முடிவுக்காக காத்திருக்கிறது",
            ChampionshipGold.copy(alpha = 0.18f),
            PodiumGoldDeep
        )
        PaidTournamentPhase.RESULTS_DECLARED -> Triple(
            "முடிவு வெளியானது • பரிசுப் புள்ளிகள் வழங்கப்பட்டன",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        PaidTournamentPhase.CANCELLED -> Triple(
            "ரத்து செய்யப்பட்டது • புள்ளிகள் திருப்பியளிக்கப்பட்டன",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("paid_tournament_card_$tId"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (eval.phase == PaidTournamentPhase.LIVE_OPEN) 1.5.dp else 1.dp,
            color = when (eval.phase) {
                PaidTournamentPhase.LIVE_OPEN -> VerifiedEmerald
                PaidTournamentPhase.CANCELLED -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top badges: Slot Type + Live Phase
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = slotIcon,
                            contentDescription = null,
                            tint = ElectricCobalt,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = tournament.slotBadgeLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCobalt
                        )
                    }
                }

                Surface(
                    color = phaseBg,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = phaseLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = phaseFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Title & Date/Time info
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tournament.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                if (tournament.subtitle.isNotBlank()) {
                    Text(
                        text = tournament.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Schedule & Entry Fee Summary Row
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaidInfoPill(
                    label = "தேதி",
                    value = LeagueTimeUtils.formatPrettyDateKey(tournament.dateKey)
                )
                PaidInfoPill(
                    label = "நுழைவு நேரம்",
                    value = tournament.formattedWindowRangeIst()
                )
                PaidInfoPill(
                    label = "முடிவு நேரம்",
                    value = tournament.formattedResultTimeIst()
                )
                PaidInfoPill(
                    label = "நுழைவுக் கட்டணம்",
                    value = "${tournament.entryFeePoints} புள்ளிகள்",
                    highlightColor = ElectricCobalt
                )
                PaidInfoPill(
                    label = "பங்கேற்பாளர்கள்",
                    value = "$participantCount மாணவர்கள்"
                )
            }

            // Prize Breakdown Box
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🏆 பரிசுப் புள்ளிகள் விவரம் (${tournament.totalQuestions} வினா • ${tournament.timeLimitMinutes} நிமிடம்)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ArenaNavyDeep
                        )
                        Text(
                            text = "தேர்ச்சி: ${DailyExamRules.formatScore(tournament.passMark)}+",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PrizeTierBadge(rankLabel = "தரம் #1", points = tournament.firstPrizePoints, isTop = true)
                        PrizeTierBadge(rankLabel = "தரம் #2–#3", points = tournament.secondThirdPrizePoints)
                        PrizeTierBadge(rankLabel = "தரம் #4–#10", points = tournament.topTenPrizePoints)
                        PrizeTierBadge(rankLabel = "11+ தேர்ச்சி", points = tournament.passPrizePoints)
                    }
                }
            }

            // Countdown or Cancellation Notice
            when (eval.phase) {
                PaidTournamentPhase.UPCOMING -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = ElectricCobalt,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "தேர்வு தொடங்க இன்னும்: ${TournamentScheduleEngine.formatCountdownHms(eval.millisUntilStart)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCobalt
                        )
                    }
                }

                PaidTournamentPhase.LIVE_OPEN -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = VerifiedEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "நுழைவு நேரம் முடிய இன்னும்: ${TournamentScheduleEngine.formatCountdownHms(eval.millisUntilWindowClose)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VerifiedEmerald
                        )
                    }
                }

                PaidTournamentPhase.AWAITING_RESULTS -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = PodiumGoldDeep,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "முடிவு மற்றும் பரிசுப் புள்ளிகள் வெளியாக இன்னும்: ${TournamentScheduleEngine.formatCountdownHms(eval.millisUntilResult)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = PodiumGoldDeep
                        )
                    }
                }

                PaidTournamentPhase.CANCELLED -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cancel,
                                contentDescription = null,
                                tint = ErrorCrimson,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = if (wasRefunded) {
                                        "போட்டி ரத்து செய்யப்பட்டது • உங்கள் நுழைவுக் கட்டணம் +${myRegistration?.entryFeePaid ?: tournament.entryFeePoints} புள்ளிகள் கணக்கில் திருப்பி அளிக்கப்பட்டது."
                                    } else {
                                        "இந்தப் போட்டி நிர்வாகியால் ரத்து செய்யப்பட்டது • பதிவு செய்த அனைவருக்கும் புள்ளிகள் தானாகத் திருப்பி அளிக்கப்பட்டன."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (!tournament.cancelReason.isNullOrBlank()) {
                                    Text(
                                        text = "காரணம்: ${tournament.cancelReason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }

                PaidTournamentPhase.RESULTS_DECLARED -> Unit
            }

            // Student Attempt Summary (if already played)
            if (myAttempt != null) {
                val passedFlag = myAttempt.passed || myAttempt.score >= tournament.passMark
                val rankInt = myAttempt.rank.toInt().coerceAtLeast(1)
                val projectedPts = tournament.prizeForRank(rankInt, passedFlag)
                val earnedPts = if (myAttempt.pointsAllocated || myAttempt.pointsEarned > 0L) {
                    myAttempt.pointsEarned
                } else {
                    projectedPts
                }
                Surface(
                    color = VerifiedEmerald.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "✅ நீங்கள் இந்தத் தேர்வை எழுதிவிட்டீர்கள்",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = VerifiedEmerald
                            )
                            Text(
                                text = "மதிப்பெண்: ${DailyExamRules.formatScore(myAttempt.score)}/${myAttempt.totalQuestions} • தரம்: #$rankInt",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Surface(
                            color = VerifiedEmerald,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (myAttempt.pointsAllocated || eval.isResultDeclared) {
                                    "+$earnedPts புள்ளிகள் சேர்க்கப்பட்டது"
                                } else {
                                    "எதிர்பார்க்கும் பரிசு: +$projectedPts புள்ளிகள்"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    eval.phase == PaidTournamentPhase.CANCELLED -> {
                        OutlinedButton(
                            onClick = onOpenLeaderboard,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Leaderboard,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("விவரங்கள்")
                        }
                    }

                    myAttempt != null -> {
                        OutlinedButton(
                            onClick = onReviewExam,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("paid_review_button_$tId")
                        ) {
                            Text("விடைத்தாள் பார்வை")
                        }
                        Button(
                            onClick = onOpenLeaderboard,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("paid_leaderboard_button_$tId")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Leaderboard,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("தரவரிசை")
                        }
                    }

                    eval.phase == PaidTournamentPhase.UPCOMING -> {
                        if (isRegistered) {
                            Surface(
                                color = VerifiedEmerald.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = VerifiedEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "பதிவு செய்யப்பட்டது ✓ (${tournament.formattedStartTimeIst()}-க்கு தொடங்கும்)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = VerifiedEmerald
                                    )
                                }
                            }
                        } else {
                            Button(
                                onClick = onRequestRegister,
                                enabled = !isRegistering && !isIntegrityLocked,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("paid_register_button_$tId")
                            ) {
                                if (isRegistering) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text("பதிவு செய் (-${tournament.entryFeePoints} புள்ளிகள்)")
                            }
                        }
                    }

                    eval.phase == PaidTournamentPhase.LIVE_OPEN -> {
                        if (isRegistered) {
                            Button(
                                onClick = onStartExam,
                                enabled = !isIntegrityLocked,
                                colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("paid_start_exam_button_$tId")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("தேர்வைத் தொடங்கு (LIVE)")
                            }
                        } else {
                            Button(
                                onClick = onRequestRegister,
                                enabled = !isRegistering && !isIntegrityLocked,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("paid_register_button_$tId")
                            ) {
                                Text("இப்போதே பதிவு செய் (-${tournament.entryFeePoints} புள்ளிகள்)")
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenLeaderboard,
                            modifier = Modifier.testTag("paid_leaderboard_button_$tId")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Leaderboard,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    else -> {
                        Button(
                            onClick = onOpenLeaderboard,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("paid_leaderboard_button_$tId")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Leaderboard,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (eval.isResultDeclared) {
                                    "இறுதித் தரவரிசை & பரிசு முடிவுகளைப் பார்"
                                } else {
                                    "நேரடித் தரவரிசையைப் பார் (Live Leaderboard)"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaidInfoPill(
    label: String,
    value: String,
    highlightColor: Color? = null
) {
    Surface(
        color = highlightColor?.copy(alpha = 0.1f) ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = highlightColor ?: MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PrizeTierBadge(
    rankLabel: String,
    points: Long,
    isTop: Boolean = false
) {
    Surface(
        color = if (isTop) ChampionshipGold.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isTop) ChampionshipGold else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "$rankLabel:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "+$points புள்ளிகள்",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (isTop) PodiumGoldDeep else VerifiedEmerald
            )
        }
    }
}

@Composable
private fun PaidTournamentLeaderboardDialog(
    tournament: PaidTournamentConfig,
    currentUid: String,
    nowMillis: Long,
    leaderboardState: UiState<List<PaidTournamentSubmission>>,
    institutionDirectory: List<InstitutionDirectoryEntry> = emptyList(),
    onDismiss: () -> Unit
) {
    val eval = remember(tournament, nowMillis) { tournament.evaluate(nowMillis) }
    var selectedDistrict by rememberSaveable(tournament.effectiveId) { mutableStateOf<String?>(null) }
    var selectedInstitution by rememberSaveable(tournament.effectiveId) { mutableStateOf<String?>(null) }
    var govtAspirantOnly by rememberSaveable(tournament.effectiveId) { mutableStateOf(false) }

    val filterState = LeaderboardFilterState(
        selectedDistrict = selectedDistrict,
        selectedInstitution = selectedInstitution,
        govtAspirantOnly = govtAspirantOnly
    )
    val isFiltered = filterState.hasAnyFilter
    val directoryIndex = remember(institutionDirectory) {
        LeaderboardFilterEngine.buildNameToDistrictIndex(institutionDirectory)
    }
    val rawEntries = remember(leaderboardState) {
        (leaderboardState as? UiState.Success)?.data.orEmpty()
    }
    val rankedEntries = remember(rawEntries) {
        rawEntries.mapIndexed { idx, sub ->
            val stateRank = sub.rank.toInt().takeIf { it >= 1 } ?: (idx + 1)
            stateRank to sub
        }
    }
    val filteredEntries = remember(rankedEntries, filterState, directoryIndex) {
        LeaderboardFilterEngine.applyFilters(
            rankedEntries = rankedEntries,
            filter = filterState,
            directoryByNormalizedName = directoryIndex,
            studentNameOf = { it.studentName },
            schoolNameOf = { it.schoolName },
            districtOf = { it.district },
            institutionTypeOf = { it.institutionType }
        )
    }
    val extraInstitutions = remember(rawEntries, directoryIndex) {
        rawEntries.mapNotNull { sub ->
            val school = sub.schoolName.trim()
            if (school.length < 2 || InstitutionType.isGovtAspirant(sub.institutionType, school)) return@mapNotNull null
            val dist = LeaderboardFilterEngine.resolveDistrict(sub.district, school, directoryIndex)
                .ifBlank { "Chennai" }
            InstitutionDirectoryEntry(
                institutionId = InstitutionDirectoryUtils.buildInstitutionId(dist, school),
                name = school,
                type = sub.institutionType ?: InstitutionType.SCHOOL,
                district = dist,
                normalizedKey = InstitutionDirectoryUtils.buildNormalizedKey(dist, school),
                verified = false
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = tournament.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = if (eval.isResultDeclared) {
                        "இறுதி முடிவு வெளியானது (${tournament.formattedResultTimeIst()})"
                    } else {
                        "நேரடித் தரவரிசை • முடிவு நேரம்: ${tournament.formattedResultTimeIst()}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (eval.isResultDeclared) VerifiedEmerald else PodiumGoldDeep,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(410.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LeaderboardFilterBar(
                    filterState = filterState,
                    directory = institutionDirectory,
                    extraInstitutions = extraInstitutions,
                    shownCount = if (leaderboardState is UiState.Success) filteredEntries.size else null,
                    totalCount = if (leaderboardState is UiState.Success) rawEntries.size else null,
                    testTagPrefix = "paid_lb_filter",
                    onFilterChange = { updated ->
                        selectedDistrict = updated.selectedDistrict
                        selectedInstitution = updated.selectedInstitution
                        govtAspirantOnly = updated.govtAspirantOnly
                    }
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when (leaderboardState) {
                        is UiState.Loading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = leaderboardState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        is UiState.Success -> {
                            if (rawEntries.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "இன்னும் யாரும் தேர்வு முடிவைச் சமர்ப்பிக்கவில்லை.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else if (filteredEntries.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "தேர்ந்தெடுத்த வடிகட்டிக்குப் பொருந்தும் மாணவர்கள் இல்லை.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        TextButton(
                                            onClick = {
                                                selectedDistrict = null
                                                selectedInstitution = null
                                                govtAspirantOnly = false
                                            }
                                        ) {
                                            Text("வடிகட்டியை நீக்கு")
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(filteredEntries, key = { it.item.docId.ifBlank { it.item.uid } }) { dual ->
                                        val sub = dual.item
                                        val displayRank = if (isFiltered) dual.filteredRank else dual.overallStateRank
                                        val stateRank = dual.overallStateRank
                                        val passedFlag = sub.passed || sub.score >= tournament.passMark
                                        // Prize payouts are ALWAYS computed from overall state rank
                                        val prizePts = tournament.prizeForRank(stateRank, passedFlag)
                                        val isMe = sub.uid == currentUid
                                        val resolvedDist = LeaderboardFilterEngine.resolveDistrict(
                                            explicitDistrict = sub.district,
                                            schoolName = sub.schoolName,
                                            directoryByNormalizedName = directoryIndex
                                        )
                                        val distLabel = TamilNaduDistricts.tamilLabelFor(resolvedDist).ifBlank { null }

                                        Surface(
                                            color = if (isMe) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            border = if (isMe) BorderStroke(1.dp, ElectricCobalt) else null
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(30.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                when (displayRank) {
                                                                    1 -> ChampionshipGold
                                                                    2, 3 -> ElectricCobalt
                                                                    else -> MaterialTheme.colorScheme.surface
                                                                }
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = "#$displayRank",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (displayRank <= 3) Color.White else MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        Text(
                                                            text = sub.studentName + if (isMe) " (நீங்கள்)" else "",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (isFiltered) {
                                                            DualStateRankBadge(overallStateRank = stateRank)
                                                        }
                                                        val schoolDistLine = listOfNotNull(
                                                            sub.schoolName.takeIf { it.isNotBlank() },
                                                            distLabel
                                                        ).joinToString(" • ")
                                                        if (schoolDistLine.isNotBlank()) {
                                                            Text(
                                                                text = schoolDistLine,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        Text(
                                                            text = "${DailyExamRules.formatScore(sub.score)}/${sub.totalQuestions} • ${LeagueTimeUtils.formatStopwatch(sub.durationMillis)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Surface(
                                                    color = if (prizePts > 0L) VerifiedEmerald.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = if (prizePts > 0L) "+$prizePts புள்ளிகள்" else "0 புள்ளி",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (prizePts > 0L) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("மூடு")
            }
        }
    )
}
