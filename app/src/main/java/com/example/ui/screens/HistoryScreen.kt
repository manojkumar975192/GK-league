package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.PracticeAttempt
import com.example.data.PrizeValuePolicy
import com.example.data.QuizAttempt
import com.example.data.RewardCategory
import com.example.data.RewardClaim
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.DrawerSurfaceLight
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.UiState

private enum class HistoryFilter(val label: String, val tag: String) {
    ALL("அனைத்தும்", "history_filter_all"),
    DAILY("தினசரி தேர்வு", "history_filter_daily"),
    PRACTICE("பயிற்சி", "history_filter_practice"),
    REWARDS("பரிசுகள்", "history_filter_rewards")
}

private sealed interface HistoryTimelineItem {
    val key: String
    val sortMillis: Long

    data class DailyExamItem(val attempt: QuizAttempt, override val sortMillis: Long) : HistoryTimelineItem {
        override val key: String = "daily_${attempt.dateKey}_${attempt.docId}"
    }

    data class PracticeQuizItem(val attempt: PracticeAttempt, override val sortMillis: Long) : HistoryTimelineItem {
        override val key: String = "practice_${attempt.attemptId.ifBlank { attempt.docId }}"
    }

    data class RewardClaimItem(val claim: RewardClaim, override val sortMillis: Long) : HistoryTimelineItem {
        override val key: String = "claim_${claim.docId}_${claim.claimCode}"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    dailyAttemptsState: UiState<List<QuizAttempt>>,
    practiceAttemptsState: UiState<List<PracticeAttempt>>,
    rewardClaimsState: UiState<List<RewardClaim>>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedFilter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }

    val dailyList = (dailyAttemptsState as? UiState.Success)?.data.orEmpty()
    val practiceList = (practiceAttemptsState as? UiState.Success)?.data.orEmpty()
    val claimsList = (rewardClaimsState as? UiState.Success)?.data.orEmpty()

    val isLoadingAll = dailyAttemptsState is UiState.Loading &&
        practiceAttemptsState is UiState.Loading &&
        rewardClaimsState is UiState.Loading

    val firstError = listOfNotNull(
        (dailyAttemptsState as? UiState.Error)?.message,
        (practiceAttemptsState as? UiState.Error)?.message,
        (rewardClaimsState as? UiState.Error)?.message
    ).firstOrNull()

    val timelineItems = remember(dailyList, practiceList, claimsList, selectedFilter) {
        val all = buildList<HistoryTimelineItem> {
            if (selectedFilter == HistoryFilter.ALL || selectedFilter == HistoryFilter.DAILY) {
                dailyList.forEach { attempt ->
                    add(
                        HistoryTimelineItem.DailyExamItem(
                            attempt = attempt,
                            sortMillis = attempt.createdAt?.toDate()?.time ?: 0L
                        )
                    )
                }
            }
            if (selectedFilter == HistoryFilter.ALL || selectedFilter == HistoryFilter.PRACTICE) {
                practiceList.forEach { attempt ->
                    add(
                        HistoryTimelineItem.PracticeQuizItem(
                            attempt = attempt,
                            sortMillis = attempt.createdAt?.toDate()?.time ?: 0L
                        )
                    )
                }
            }
            if (selectedFilter == HistoryFilter.ALL || selectedFilter == HistoryFilter.REWARDS) {
                claimsList.forEach { claim ->
                    add(
                        HistoryTimelineItem.RewardClaimItem(
                            claim = claim,
                            sortMillis = claim.claimedAt?.toDate()?.time ?: 0L
                        )
                    )
                }
            }
        }
        all.sortedByDescending { it.sortMillis }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.drawer_history),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "தினசரி தேர்வுகள், பயிற்சிகள் & பரிசுகள்",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("history_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "பின்செல்"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DrawerSurfaceLight,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(PastelGradients.ScreenBackdrop),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("history_list"),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Summary Strip
                item(key = "history_summary") {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PastelGradients.HeroBanner)
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HistoryStatPill("தினசரி தேர்வு", "${dailyList.size}", Modifier.weight(1f))
                            HistoryStatPill("பயிற்சிகள்", "${practiceList.size}", Modifier.weight(1f))
                            HistoryStatPill("பரிசுகள்", "${claimsList.size}", Modifier.weight(1f))
                        }
                    }
                }

                // Filter Chips
                item(key = "history_filters") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(HistoryFilter.entries) { filter ->
                            val isSelected = selectedFilter == filter
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedFilter = filter },
                                label = {
                                    Text(
                                        text = filter.label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ArenaNavyDeep,
                                    selectedLabelColor = Color.White,
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.testTag(filter.tag)
                            )
                        }
                    }
                }

                if (firstError != null) {
                    item(key = "history_error") {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = firstError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                if (isLoadingAll) {
                    item(key = "history_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                } else if (timelineItems.isEmpty()) {
                    item(key = "history_empty") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_empty_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = "இந்தப் பிரிவில் இன்னும் பதிவுகள் இல்லை",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "தினசரி 20 வினா தேர்வு, 10 வினா பயிற்சிப் போட்டி அல்லது பரிசுக் கடையில் பங்கேற்றவுடன் உங்கள் வரலாறு இங்கே நேரலையில் தோன்றும்.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(items = timelineItems, key = { it.key }) { item ->
                        when (item) {
                            is HistoryTimelineItem.DailyExamItem -> DailyAttemptHistoryCard(item.attempt)
                            is HistoryTimelineItem.PracticeQuizItem -> PracticeAttemptHistoryCard(item.attempt)
                            is HistoryTimelineItem.RewardClaimItem -> RewardClaimHistoryCard(item.claim)
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun HistoryStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun DailyAttemptHistoryCard(attempt: QuizAttempt) {
    val passed = attempt.passed || DailyExamRules.isPassed(attempt.score)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = ArenaNavyDeep,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "தினசரி தேர்வு",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "தினசரி 20 வினா தேர்வு • ${attempt.dateKey}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "சரி ${attempt.correctCount} • தவறு ${attempt.wrongCount} • நேரம் ${LeagueTimeUtils.formatCompactDuration(attempt.durationMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (passed) "தேர்ச்சி • தற்காலிக இடம் #${attempt.rank}" else "தோல்வி (தேர்ச்சி ≥ 12)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${DailyExamRules.formatScore(attempt.score)}/${attempt.totalQuestions}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "+${attempt.pointsEarned} புள்ளி",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PracticeAttemptHistoryCard(attempt: PracticeAttempt) {
    val passed = attempt.isPassedEffective
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.MenuBook,
                        contentDescription = "சிறிய பயிற்சிப் போட்டி",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = attempt.modeLabel.ifBlank { "சிறிய பயிற்சிப் போட்டி" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${attempt.dateKey} • சரி ${attempt.correctCount} • தவறு ${attempt.wrongCount} • ${LeagueTimeUtils.formatCompactDuration(attempt.durationMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (passed) "தேர்ச்சி (≥ 6/10)" else "தோல்வி (தேர்ச்சி ≥ 6/10)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (passed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                )
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${DailyExamRules.formatScore(attempt.score)}/${attempt.totalQuestions}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    color = if (attempt.pointsEarned > 0L) ArenaNavyDeep else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (attempt.pointsEarned > 0L) "+${attempt.pointsEarned} புள்ளி" else "0 புள்ளி",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (attempt.pointsEarned > 0L) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RewardClaimHistoryCard(claim: RewardClaim) {
    val isCash = RewardCategory.fromWire(claim.rewardCategory) == RewardCategory.CASH_PAYOUT
    val rupeeAmount = claim.cashValueRupees ?: PrizeValuePolicy.pointsToRupees(claim.pointsCost)
    val isIssued = claim.status == "issued"
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(
            width = 1.dp,
            color = if (isCash) VerifiedEmerald.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = if (isCash) VerifiedEmerald.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isCash) VerifiedEmerald.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isCash) Icons.Filled.CurrencyRupee else Icons.Filled.CardGiftcard,
                        contentDescription = if (isCash) "பணப் பரிசுப் பதிவு" else "பரிசுப் பதிவு",
                        tint = if (isCash) VerifiedEmerald else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = claim.rewardTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!claim.payoutDestination.isNullOrBlank()) {
                    Text(
                        text = "UPI: ${claim.payoutDestination}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = VerifiedEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "குறியீடு: ${claim.claimCode} • ${if (isIssued) "வழங்கப்பட்டது" else "நிலுவையில்"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                if (claim.pointsCost > 0L) {
                    Text(
                        text = PrizeValuePolicy.formatRupees(rupeeAmount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = VerifiedEmerald
                    )
                    Text(
                        text = "-${claim.pointsCost} புள்ளி",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "இலவசம்",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
