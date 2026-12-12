package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.data.DailyStreakRules
import com.example.data.LeagueTimeUtils
import com.example.data.StreakCheckIn
import com.example.data.StreakDaySlot
import com.example.data.StreakMilestone
import com.example.data.StreakProgressSnapshot
import com.example.data.StreakSourceType
import com.example.data.StreakSettings
import com.example.data.StreakStatus
import com.example.data.StudentProfile
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.PodiumGold
import com.example.viewmodel.RewardFeedback
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreakTrackerScreen(
    student: StudentProfile,
    todayDateKey: String,
    checkInsState: UiState<List<StreakCheckIn>>,
    qualifyingSourceToday: String?,
    claimingBonus: Boolean,
    feedback: RewardFeedback?,
    streakSettings: StreakSettings = StreakSettings(),
    onClaimTodayBonus: (String) -> Unit,
    onDismissFeedback: () -> Unit,
    onStartPractice: () -> Unit,
    onOpenDailyLobby: () -> Unit,
    onOpenPaidTournaments: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val checkIns = (checkInsState as? UiState.Success)?.data.orEmpty()
    val snapshot = remember(student, checkIns, todayDateKey, streakSettings) {
        DailyStreakRules.evaluateProgress(
            student = student,
            checkIns = checkIns,
            todayDateKey = todayDateKey,
            settings = streakSettings
        )
    }
    val todayCheckIn = remember(checkIns, todayDateKey) {
        checkIns.firstOrNull { it.dateKey == todayDateKey }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("streak_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.settings_back_desc)
                            )
                        }
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.streak_screen_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .testTag("streak_points_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = PodiumGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${student.rewardPoints} புள்ளி",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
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
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .testTag("streak_tracker_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (feedback != null) {
                    item(key = "streak_feedback") {
                        StreakFeedbackBanner(
                            feedback = feedback,
                            onDismiss = onDismissFeedback
                        )
                    }
                }

                item(key = "hero_card") {
                    StreakHeroFlameCard(snapshot = snapshot)
                }

                item(key = "week_strip") {
                    SevenDayStreakStripCard(snapshot = snapshot)
                }

                item(key = "today_action") {
                    TodayStreakActionCard(
                        snapshot = snapshot,
                        todayCheckIn = todayCheckIn,
                        qualifyingSourceToday = qualifyingSourceToday,
                        claimingBonus = claimingBonus,
                        onClaimTodayBonus = onClaimTodayBonus,
                        onStartPractice = onStartPractice,
                        onOpenDailyLobby = onOpenDailyLobby,
                        onOpenPaidTournaments = onOpenPaidTournaments
                    )
                }

                item(key = "daily_ladder") {
                    DailyEscalatingBonusLadderCard(
                        snapshot = snapshot,
                        streakSettings = streakSettings
                    )
                }

                item(key = "milestone_roadmap") {
                    MilestoneRoadmapCard(
                        snapshot = snapshot,
                        streakSettings = streakSettings
                    )
                }

                item(key = "history_header") {
                    Text(
                        text = "சமீபத்திய தொடர் போனஸ் வரலாறு",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                when (checkInsState) {
                    is UiState.Loading -> {
                        item(key = "history_loading") {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        text = "தொடர் போனஸ் பதிவுகள் ஏற்றப்படுகின்றன…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    is UiState.Error -> {
                        item(key = "history_error") {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = checkInsState.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        if (checkIns.isEmpty()) {
                            item(key = "history_empty") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = PodiumGold,
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Text(
                                            text = "இன்னும் தொடர் போனஸ் பதிவுகள் இல்லை",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "இன்று எந்தவொரு வினாடி வினா அல்லது போட்டியை முடித்தவுடன் உங்கள் முதல் தொடர் போனஸ் தானாகவே சேர்க்கப்படும்!",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            items(checkIns, key = { it.dateKey.ifBlank { it.docId } }) { entry ->
                                StreakCheckInHistoryRow(entry = entry)
                            }
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun StreakFeedbackBanner(
    feedback: RewardFeedback,
    onDismiss: () -> Unit
) {
    val containerColor = if (feedback.isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = if (feedback.isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("streak_feedback_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (feedback.isError) Icons.Filled.ErrorOutline else Icons.Filled.LocalFireDepartment,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = feedback.message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("streak_feedback_dismiss")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "மூடு",
                    tint = contentColor
                )
            }
        }
    }
}

@Composable
private fun StreakHeroFlameCard(snapshot: StreakProgressSnapshot) {
    val statusText = when (snapshot.status) {
        StreakStatus.COMPLETED_TODAY -> "இன்று தொடர் பாதுகாக்கப்பட்டது ✓"
        StreakStatus.AT_RISK_TODAY -> "இன்று தேர்வு எழுதித் தொடரைக் காக்கவும்"
        StreakStatus.READY_TO_START -> "இன்றே புதிய தொடரைத் தொடங்குங்கள்"
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("streak_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PastelGradients.HeroBanner)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (snapshot.status == StreakStatus.COMPLETED_TODAY) {
                            Icons.Filled.CheckCircle
                        } else {
                            Icons.Filled.LocalFireDepartment
                        },
                        contentDescription = null,
                        tint = ChampionshipGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(2.dp, ChampionshipGold.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = "தொடர் சுடர்",
                        tint = ChampionshipGold,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${snapshot.displayStreakDays}",
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "நாள் தொடர்",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    Text(
                        text = "தினமும் ஒரு வினாடி வினா அல்லது போட்டி முடித்தால் போனஸ் தானாகச் சேரும்",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeroStatChip(
                    label = "சிறந்த தொடர்",
                    value = "${snapshot.bestStreakDays} நாட்கள்",
                    modifier = Modifier.weight(1f)
                )
                HeroStatChip(
                    label = "பெற்ற தொடர் போனஸ்",
                    value = "+${snapshot.lifetimeBonusPoints} புள்ளி",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SevenDayStreakStripCard(snapshot: StreakProgressSnapshot) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("streak_week_strip_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "கடந்த 7 நாட்கள்",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = LeagueTimeUtils.formatPrettyDateKey(snapshot.todayDateKey),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                snapshot.weekSlots.forEach { slot ->
                    WeekDaySlotItem(slot = slot)
                }
            }
        }
    }
}

@Composable
private fun WeekDaySlotItem(slot: StreakDaySlot) {
    val circleColor = when {
        slot.completed -> MaterialTheme.colorScheme.primary
        slot.isToday -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderStroke = when {
        slot.isToday && !slot.completed -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        slot.isToday && slot.completed -> BorderStroke(2.dp, ChampionshipGold)
        else -> null
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = slot.shortDayTa,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (slot.isToday) FontWeight.Bold else FontWeight.Medium,
            color = if (slot.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            color = circleColor,
            shape = CircleShape,
            border = borderStroke,
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (slot.completed) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = "முடிந்தது",
                        tint = ChampionshipGold,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = slot.dayOfMonth,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (slot.isToday) FontWeight.Bold else FontWeight.Medium,
                        color = if (slot.isToday) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
        Text(
            text = if (slot.isToday) "இன்று" else slot.dayOfMonth,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (slot.isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (slot.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TodayStreakActionCard(
    snapshot: StreakProgressSnapshot,
    todayCheckIn: StreakCheckIn?,
    qualifyingSourceToday: String?,
    claimingBonus: Boolean,
    onClaimTodayBonus: (String) -> Unit,
    onStartPractice: () -> Unit,
    onOpenDailyLobby: () -> Unit,
    onOpenPaidTournaments: () -> Unit
) {
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (snapshot.status == StreakStatus.COMPLETED_TODAY) {
                    PastelGradients.MintAccentWash
                } else {
                    PastelGradients.SoftCardWash
                }
            )
            .testTag("streak_today_action_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                snapshot.status == StreakStatus.COMPLETED_TODAY -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (todayCheckIn != null) {
                                    "இன்று +${todayCheckIn.totalBonus} புள்ளிகள் பெறப்பட்டது!"
                                } else {
                                    "இன்றைய தொடர் போனஸ் சேர்க்கப்பட்டது!"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val tomorrowExtra = if (snapshot.nextMilestoneBonusPoints > 0L) {
                                " (+${snapshot.nextDailyBonusPoints} தினசரி + ${snapshot.nextMilestoneBonusPoints} மைல்கல்)"
                            } else {
                                ""
                            }
                            Text(
                                text = "நாளை (நாள் ${snapshot.nextQualifyingStreakDay}) தேர்வு முடித்தால் +${snapshot.nextTotalBonusPoints} புள்ளிகள்$tomorrowExtra காத்திருக்கிறது!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                qualifyingSourceToday != null -> {
                    Text(
                        text = "இன்றைய தொடர் போனஸ் தயாராக உள்ளது!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "இன்று நீங்கள் ஏற்கனவே தேர்வு முடித்துவிட்டீர்கள். நாள் ${snapshot.nextQualifyingStreakDay} போனஸ் (+${snapshot.nextTotalBonusPoints} புள்ளிகள்) பெற கீழே தட்டவும்.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { onClaimTodayBonus(qualifyingSourceToday) },
                        enabled = !claimingBonus,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("streak_claim_today_button")
                    ) {
                        if (claimingBonus) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = "இன்றைய +${snapshot.nextTotalBonusPoints} புள்ளி போனஸைப் பெறுக",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                else -> {
                    val milestoneCallout = if (snapshot.nextMilestoneBonusPoints > 0L) {
                        " (+${snapshot.nextDailyBonusPoints} தினசரி + ${snapshot.nextMilestoneBonusPoints} மைல்கல் போனஸ்!)"
                    } else {
                        ""
                    }
                    Text(
                        text = "இன்றைய போனஸ்: +${snapshot.nextTotalBonusPoints} புள்ளிகள்",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "நாள் ${snapshot.nextQualifyingStreakDay} தொடரை அடைய இன்று எந்தவொரு பயிற்சித் தேர்வு, 8:00 PM தேர்வு அல்லது சிறப்புப் போட்டியை முடிக்கவும்$milestoneCallout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onStartPractice,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("streak_start_practice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "சிறிய பயிற்சித் தேர்வு தொடங்கு",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenDailyLobby,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("streak_open_daily_lobby_button")
                        ) {
                            Text(
                                text = "8:00 PM லாபி",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenPaidTournaments,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("streak_open_paid_tournaments_button")
                        ) {
                            Text(
                                text = "சிறப்புப் போட்டிகள்",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyEscalatingBonusLadderCard(
    snapshot: StreakProgressSnapshot,
    streakSettings: StreakSettings = StreakSettings()
) {
    val activeTierDay = if (snapshot.status == StreakStatus.COMPLETED_TODAY) {
        snapshot.displayStreakDays.coerceIn(1L, 5L).toInt()
    } else {
        snapshot.nextQualifyingStreakDay.coerceIn(1L, 5L).toInt()
    }
    val ladder = remember(streakSettings) { DailyStreakRules.dailyBonusLadderFor(streakSettings) }
    val normalizedCfg = remember(streakSettings) { streakSettings.normalized() }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("streak_daily_ladder_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "தினசரி தொடர் போனஸ் விகிதம்",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (normalizedCfg.enabled) {
                        "ஒவ்வொரு தொடர் நாளுக்கும் போனஸ் உயரும் (நாள் 5+ தினமும் +${normalizedCfg.day5PlusBonus} புள்ளிகள்)"
                    } else {
                        "தொடர் போனஸ் புள்ளிகள் தற்போது நிர்வாகியால் தற்காலிகமாக நிறுத்தப்பட்டுள்ளன"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ladder.forEach { (day, bonus) ->
                    val isCurrent = day == activeTierDay
                    val isPassed = snapshot.displayStreakDays >= day.toLong()
                    val container = when {
                        isCurrent -> MaterialTheme.colorScheme.primary
                        isPassed -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    }
                    val content = when {
                        isCurrent -> MaterialTheme.colorScheme.onPrimary
                        isPassed -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Surface(
                        color = container,
                        shape = RoundedCornerShape(14.dp),
                        border = if (!isCurrent) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        } else null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (day == 5) "நாள் 5+" else "நாள் $day",
                                style = MaterialTheme.typography.labelSmall,
                                color = content.copy(alpha = 0.85f),
                                maxLines = 1
                            )
                            Text(
                                text = "+$bonus",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = content
                            )
                            Text(
                                text = "புள்ளி",
                                style = MaterialTheme.typography.labelSmall,
                                color = content.copy(alpha = 0.82f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestoneRoadmapCard(
    snapshot: StreakProgressSnapshot,
    streakSettings: StreakSettings = StreakSettings()
) {
    val liveMilestones = remember(streakSettings) { DailyStreakRules.milestonesFor(streakSettings) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("streak_milestone_roadmap_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Stars,
                    contentDescription = null,
                    tint = PodiumGold,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = "மைல்கல் கூடுதல் போனஸ்",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "தினசரி போனஸுடன் சேர்ந்து கூடுதலாகக் கிடைக்கும்",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            liveMilestones.forEachIndexed { idx, milestone ->
                if (idx > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                }
                MilestoneRowItem(
                    milestone = milestone,
                    currentStreak = snapshot.displayStreakDays,
                    bestStreak = snapshot.bestStreakDays
                )
            }
        }
    }
}

@Composable
private fun MilestoneRowItem(
    milestone: StreakMilestone,
    currentStreak: Long,
    bestStreak: Long
) {
    val unlocked = currentStreak >= milestone.targetDays || bestStreak >= milestone.targetDays
    val progressDays = currentStreak.coerceAtMost(milestone.targetDays)
    val progressFraction = (progressDays.toFloat() / milestone.targetDays.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = if (unlocked) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                shape = CircleShape,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (unlocked) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "வென்றது",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "${milestone.targetDays}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = milestone.titleTa,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = milestone.subtitleTa,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                color = if (unlocked) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "+${milestone.bonusPoints} புள்ளி",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (unlocked) {
                        MaterialTheme.colorScheme.onTertiary
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LinearProgressIndicator(
                progress = { if (unlocked) 1f else progressFraction },
                color = if (unlocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )
            Text(
                text = if (unlocked) "வென்றது ✓" else "$progressDays/${milestone.targetDays} நாட்கள்",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (unlocked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StreakCheckInHistoryRow(entry: StreakCheckIn) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("streak_history_item_${entry.dateKey}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = PodiumGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "நாள் ${entry.streakDay} • ${LeagueTimeUtils.formatPrettyDateKey(entry.dateKey)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = StreakSourceType.labelTa(entry.sourceType),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (entry.milestoneBonus > 0L) {
                    Text(
                        text = "+${entry.dailyBonus} தினசரி + ${entry.milestoneBonus} மைல்கல் போனஸ்",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "+${entry.totalBonus} புள்ளி",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
