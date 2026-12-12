package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.TournamentScheduleEngine
import com.example.data.TournamentScheduleState
import com.example.data.TournamentSubmission
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.PodiumBronze
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.PodiumSilver
import com.example.ui.theme.VerifiedEmerald

@Composable
fun TournamentResultStatusBanner(
    scheduleState: TournamentScheduleState,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "result_status"
) {
    val resultTimeLabel = scheduleState.settings.formattedResultTimeIst()
    val isDeclared = scheduleState.isResultDeclaredToday
    val countdownText = TournamentScheduleEngine.formatCountdownHms(scheduleState.millisUntilResult)

    Surface(
        color = if (isDeclared) {
            VerifiedEmerald.copy(alpha = 0.12f)
        } else {
            ArenaNavyDeep
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isDeclared) VerifiedEmerald else ChampionshipGold.copy(alpha = 0.7f)
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_banner")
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
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (isDeclared) VerifiedEmerald.copy(alpha = 0.2f)
                        else ChampionshipGold.copy(alpha = 0.22f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isDeclared) Icons.Filled.Verified else Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = if (isDeclared) VerifiedEmerald else ChampionshipGold,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isDeclared) {
                        "அதிகாரப்பூர்வ முடிவு வெளியானது ($resultTimeLabel)"
                    } else {
                        "நேரலை தரவரிசை • முடிவு நேரம்: $resultTimeLabel"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isDeclared) MaterialTheme.colorScheme.onSurface else Color.White
                )
                Text(
                    text = if (isDeclared) {
                        "இறுதித் தரவரிசையின் அடிப்படையில் பரிசுப் புள்ளிகள் (50 / 20 / 10 / 5) கணக்கில் சேர்க்கப்பட்டன."
                    } else {
                        "போட்டி முடிந்ததும் $resultTimeLabel மணிக்கு இறுதித் தரவரிசைப்படி புள்ளிகள் தானாக வழங்கப்படும்."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDeclared) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        Color.White.copy(alpha = 0.85f)
                    }
                )
            }

            if (!isDeclared) {
                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("${testTagPrefix}_countdown_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = ChampionshipGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = countdownText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiveTournamentLeaderboardCard(
    currentUid: String,
    scheduleState: TournamentScheduleState,
    submissions: List<TournamentSubmission>,
    maxVisibleRows: Int = 10,
    isAdmin: Boolean = false,
    onAdminEditEntry: ((entry: TournamentSubmission, displayRank: Int) -> Unit)? = null,
    onViewFullLeaderboard: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "live_tournament_leaderboard"
) {
    val resultTimeLabel = scheduleState.settings.formattedResultTimeIst()
    val isDeclared = scheduleState.isResultDeclaredToday
    val myIndex = submissions.indexOfFirst { it.uid == currentUid }
    val myRank = if (myIndex >= 0) myIndex + 1 else null
    val mySubmission = if (myIndex >= 0) submissions[myIndex] else null
    val visibleRows = submissions.take(maxVisibleRows)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, ArenaNavyDeep.copy(alpha = 0.25f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(ArenaNavyDeep),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Leaderboard,
                            contentDescription = null,
                            tint = ChampionshipGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isDeclared) {
                                "இன்றைய அதிகாரப்பூர்வ தரவரிசை"
                            } else {
                                "நேரலை போட்டித் தரவரிசை (LIVE)"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isDeclared) {
                                "முடிவு வெளியானது ($resultTimeLabel) • புள்ளிகள் வழங்கப்பட்டன"
                            } else {
                                "முடிவு & புள்ளிகள் ஒதுக்கீடு: $resultTimeLabel • ${submissions.size} போட்டியாளர்கள்"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = if (isDeclared) VerifiedEmerald else ArenaNavyDeep,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("${testTagPrefix}_status_pill")
                ) {
                    Text(
                        text = if (isDeclared) "FINAL" else "LIVE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            TournamentResultStatusBanner(
                scheduleState = scheduleState,
                testTagPrefix = "${testTagPrefix}_status"
            )

            if (submissions.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTagPrefix}_empty")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "இன்றைய போட்டியில் இதுவரை சமர்ப்பிப்புகள் இல்லை",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "மாணவர்கள் தேர்வை முடித்தவுடன் நேரலைத் தரவரிசை இங்கே உடனுக்குடன் தோன்றும்.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleRows.forEachIndexed { idx, entry ->
                        val rank = idx + 1
                        LiveLeaderboardEntryRow(
                            rank = rank,
                            entry = entry,
                            isCurrentUser = entry.uid == currentUid,
                            isResultDeclared = isDeclared,
                            showAdminEdit = isAdmin && onAdminEditEntry != null,
                            onAdminEdit = { onAdminEditEntry?.invoke(entry, rank) },
                            testTag = "${testTagPrefix}_row_$rank"
                        )
                    }

                    if (myRank != null && mySubmission != null && myRank > maxVisibleRows) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        LiveLeaderboardEntryRow(
                            rank = myRank,
                            entry = mySubmission,
                            isCurrentUser = true,
                            isResultDeclared = isDeclared,
                            showAdminEdit = isAdmin && onAdminEditEntry != null,
                            onAdminEdit = { onAdminEditEntry?.invoke(mySubmission, myRank) },
                            testTag = "${testTagPrefix}_my_pinned_row"
                        )
                    }
                }
            }

            if (onViewFullLeaderboard != null) {
                OutlinedButton(
                    onClick = onViewFullLeaderboard,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ArenaNavyDeep),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("${testTagPrefix}_open_full_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Leaderboard,
                        contentDescription = null,
                        tint = ArenaNavyDeep,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "முழு நேரலை தரவரிசைப் பட்டியலைப் பார்க்க",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ArenaNavyDeep
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveLeaderboardEntryRow(
    rank: Int,
    entry: TournamentSubmission,
    isCurrentUser: Boolean,
    isResultDeclared: Boolean,
    showAdminEdit: Boolean = false,
    onAdminEdit: (() -> Unit)? = null,
    testTag: String
) {
    val passed = entry.passed || DailyExamRules.isPassed(entry.score)
    val rewardPts = DailyExamRules.rewardPointsForRank(rank = rank, passed = passed)
    val allocated = isResultDeclared || entry.pointsAllocated || entry.pointsEarned > 0L
    val effectivePoints = if (entry.pointsAllocated || entry.pointsEarned > 0L) {
        entry.pointsEarned
    } else {
        rewardPts
    }

    val badgeColor = when (rank) {
        1 -> PodiumGold
        2 -> PodiumSilver
        3 -> PodiumBronze
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeTextColor = when (rank) {
        1, 2, 3 -> Color.White
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isCurrentUser) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isCurrentUser) 1.5.dp else 1.dp,
            color = if (isCurrentUser) ArenaNavyDeep else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isCurrentUser) Modifier.background(PastelGradients.SoftCardWash)
                    else Modifier
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = badgeTextColor
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.studentName.ifBlank { "தமிழ் மாணவர்" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isCurrentUser) {
                        Surface(
                            color = ArenaNavyDeep,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "நீங்கள்",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (entry.adminRankOverride) {
                        Surface(
                            color = ChampionshipGold.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "PINNED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ArenaNavyDeep,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${entry.schoolName} • ✓${entry.correctCount} ✗${entry.wrongCount} ⏭${entry.unansweredCount} • ${LeagueTimeUtils.formatStopwatch(entry.durationMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${DailyExamRules.formatScore(entry.score)}/${entry.totalQuestions}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = ArenaNavyDeep
                )
                Surface(
                    color = when {
                        !passed -> MaterialTheme.colorScheme.errorContainer
                        allocated -> VerifiedEmerald.copy(alpha = 0.16f)
                        else -> ChampionshipGold.copy(alpha = 0.22f)
                    },
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = when {
                            !passed -> "0 புள்ளி"
                            allocated -> "+$effectivePoints புள்ளி ✓"
                            else -> "எதிர்பார்ப்பு +$rewardPts"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            !passed -> MaterialTheme.colorScheme.onErrorContainer
                            allocated -> VerifiedEmerald
                            else -> ArenaNavyDeep
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (showAdminEdit && onAdminEdit != null) {
                IconButton(
                    onClick = onAdminEdit,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("${testTag}_admin_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit student leaderboard entry",
                        tint = ArenaNavyDeep,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
