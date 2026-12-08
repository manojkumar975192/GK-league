package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DailyExamRules
import com.example.data.PracticeTournamentRules
import com.example.data.TournamentScheduleEngine
import com.example.data.TournamentScheduleState
import com.example.data.TournamentWindowPhase
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.TimerUrgentCoral
import com.example.ui.theme.VerifiedEmerald
import java.util.Locale

private const val FULL_DAY_WAIT_MILLIS = 24L * 60L * 60L * 1000L
private const val ENTRY_WINDOW_MILLIS = TournamentScheduleEngine.ENTRY_WINDOW_MINUTES * 60L * 1000L

private data class TimeParts(
    val hours: Long,
    val minutes: Long,
    val seconds: Long
)

private fun splitRemainingTime(remainingMillis: Long): TimeParts {
    val safe = remainingMillis.coerceAtLeast(0L)
    val totalSeconds = (safe + 999L) / 1000L
    return TimeParts(
        hours = totalSeconds / 3600L,
        minutes = (totalSeconds % 3600L) / 60L,
        seconds = totalSeconds % 60L
    )
}

/**
 * Visual countdown timer component for the 8:00 PM – 8:15 PM IST Daily Tournament.
 * Displays an animated circular progress ring, pulsing LIVE indicator, segmented tabular
 * HH : MM : SS digit tiles, and a linear progress bar. Designed for dark/gradient hero cards.
 */
@Composable
fun TournamentCountdownTimerPanel(
    scheduleState: TournamentScheduleState,
    modifier: Modifier = Modifier
) {
    val liveSettings = scheduleState.settings
    val entryWindowMillis = liveSettings.entryWindowMinutes.coerceIn(5, 60) * 60L * 1000L
    val startTimeIst = liveSettings.formattedStartTimeIst()
    val windowRangeIst = liveSettings.formattedWindowRangeIst()
    val shortHourLabel = startTimeIst.removeSuffix(" IST").replace(":00", "")

    val parts = splitRemainingTime(scheduleState.millisUntilTransition)
    val isLive = scheduleState.phase == TournamentWindowPhase.LIVE_OPEN && !liveSettings.paused
    val isUrgentLive = isLive && scheduleState.millisUntilTransition <= 3L * 60L * 1000L

    val rawProgress = if (isLive) {
        (scheduleState.millisUntilTransition.toFloat() / entryWindowMillis.toFloat()).coerceIn(0f, 1f)
    } else {
        val waitCycle = (FULL_DAY_WAIT_MILLIS - entryWindowMillis).coerceAtLeast(1_000L).toFloat()
        (1f - (scheduleState.millisUntilTransition.toFloat() / waitCycle)).coerceIn(0.04f, 1f)
    }

    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "tournamentTimerProgress"
    )

    val ringAccent by animateColorAsState(
        targetValue = when {
            liveSettings.paused -> TimerUrgentCoral
            isUrgentLive -> TimerUrgentCoral
            isLive -> EmeraldLight
            else -> ChampionshipGold
        },
        animationSpec = spring(),
        label = "tournamentRingAccent"
    )

    val pulseTransition = rememberInfiniteTransition(label = "liveDotPulse")
    val livePulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotAlpha"
    )

    val labelText = when {
        liveSettings.paused -> "போட்டி தற்காலிகமாக நிறுத்தப்பட்டது"
        scheduleState.phase == TournamentWindowPhase.LIVE_OPEN -> "$windowRangeIst நுழைவு முடிய"
        scheduleState.phase == TournamentWindowPhase.UPCOMING_TODAY -> "இன்று $startTimeIst தொடங்க"
        else -> "நாளை $startTimeIst தொடங்க"
    }

    val formattedSpoken = TournamentScheduleEngine.formatCountdownHms(scheduleState.millisUntilTransition)

    Surface(
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isUrgentLive) ringAccent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.24f)
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "$labelText: $formattedSpoken"
            }
            .testTag("arena_ist_countdown_strip")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Circular Countdown Progress Dial
                CountdownCircularRing(
                    progress = animatedProgress,
                    activeColor = ringAccent,
                    trackColor = Color.White.copy(alpha = 0.18f),
                    strokeWidth = 5.5.dp,
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("tournament_timer_ring")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        if (isLive) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(livePulseAlpha)
                                    .clip(CircleShape)
                                    .background(ringAccent)
                            )
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = ringAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (liveSettings.paused) "PAUSED" else shortHourLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Header + Segmented Digital Flip-Style Tiles
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (parts.hours > 0L || !isLive) {
                            CountdownDigitTile(
                                value = String.format(Locale.US, "%02d", parts.hours),
                                unitLabel = stringResource(R.string.timer_unit_hours),
                                containerColor = Color.White.copy(alpha = 0.16f),
                                textColor = Color.White,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tournament_timer_hours")
                            )
                            TimerColonSeparator(color = Color.White.copy(alpha = 0.72f))
                        }
                        CountdownDigitTile(
                            value = String.format(Locale.US, "%02d", parts.minutes),
                            unitLabel = stringResource(R.string.timer_unit_minutes),
                            containerColor = Color.White.copy(alpha = 0.16f),
                            textColor = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tournament_timer_minutes")
                        )
                        TimerColonSeparator(color = Color.White.copy(alpha = 0.72f))
                        CountdownDigitTile(
                            value = String.format(Locale.US, "%02d", parts.seconds),
                            unitLabel = stringResource(R.string.timer_unit_seconds),
                            containerColor = if (isUrgentLive) ErrorCrimson.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.22f),
                            textColor = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tournament_timer_seconds")
                        )
                    }
                }
            }

            // Linear Window Depletion Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.18f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress.coerceIn(0.02f, 1f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color.White, ringAccent)
                            )
                        )
                )
            }
        }
    }
}

/**
 * Visual 5-minute practice round timer preview & unlock countdown panel for the Arena Practice Card.
 * - When practice is open: displays a luminous 05:00 circular practice dial + round pace indicator.
 * - When locked during the 8:00–8:15 PM live window: displays the live MM:SS countdown until unlock.
 */
@Composable
fun PracticeRoundTimerPreview(
    isPracticeAvailable: Boolean,
    millisUntilPracticeUnlock: Long,
    modifier: Modifier = Modifier
) {
    val parts = if (isPracticeAvailable) {
        TimeParts(hours = 0L, minutes = PracticeTournamentRules.TIME_LIMIT_MINUTES.toLong(), seconds = 0L)
    } else {
        splitRemainingTime(millisUntilPracticeUnlock)
    }

    val ringProgress by animateFloatAsState(
        targetValue = if (isPracticeAvailable) {
            1f
        } else {
            (millisUntilPracticeUnlock.toFloat() / ENTRY_WINDOW_MILLIS.toFloat()).coerceIn(0f, 1f)
        },
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "practicePreviewProgress"
    )

    val ringColor = if (isPracticeAvailable) VerifiedEmerald else PodiumGold
    val titleLabel = if (isPracticeAvailable) {
        stringResource(R.string.timer_practice_ready_label)
    } else {
        stringResource(R.string.timer_practice_unlocks_label)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(
            width = 1.dp,
            color = ringColor.copy(alpha = 0.35f)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("practice_round_timer_preview")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CountdownCircularRing(
                progress = ringProgress,
                activeColor = ringColor,
                trackColor = ringColor.copy(alpha = 0.16f),
                strokeWidth = 5.dp,
                modifier = Modifier.size(54.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (isPracticeAvailable) Icons.Filled.Timer else Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = ringColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isPracticeAvailable) "5m" else "${parts.minutes}m",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = ringColor
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = titleLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isPracticeAvailable) {
                        "10 வினாக்கள் • 05:00 நேரக் கணக்கு • உடனே தொடங்கலாம்"
                    } else {
                        "இரவு 8 மணி தேர்வு முடிந்தவுடன் 05:00 பயிற்சி திறக்கும்"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CountdownDigitTile(
                    value = String.format(Locale.US, "%02d", parts.minutes),
                    unitLabel = stringResource(R.string.timer_unit_minutes),
                    containerColor = if (isPracticeAvailable) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    textColor = if (isPracticeAvailable) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.widthIn(min = 44.dp)
                )
                TimerColonSeparator(color = ringColor)
                CountdownDigitTile(
                    value = String.format(Locale.US, "%02d", parts.seconds),
                    unitLabel = stringResource(R.string.timer_unit_seconds),
                    containerColor = if (isPracticeAvailable) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    textColor = if (isPracticeAvailable) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.widthIn(min = 44.dp)
                )
            }
        }
    }
}

/**
 * High-visibility live visual countdown timer bar for active timed rounds:
 * - 5-Minute Practice Rounds (300,000 ms)
 * - 8:00 PM Daily 10-Minute Tournament Rounds (600,000 ms)
 *
 * Features an animated circular countdown gauge, adaptive color transitions
 * (Indigo/Mint -> Gold Warning -> Pulsing Crimson Urgent), a full-width smooth
 * time depletion bar, and bold tabular MM:SS digital readout.
 */
@Composable
fun ActiveRoundCountdownTimerBar(
    remainingMillis: Long,
    totalDurationMillis: Long,
    isPracticeMode: Boolean,
    modifier: Modifier = Modifier
) {
    val safeTotal = totalDurationMillis.coerceAtLeast(1_000L)
    val safeRemaining = remainingMillis.coerceIn(0L, safeTotal)
    val fraction = (safeRemaining.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)

    val urgentThresholdMillis = if (isPracticeMode) 60_000L else 120_000L
    val warningThresholdMillis = if (isPracticeMode) 150_000L else 300_000L

    val isUrgent = safeRemaining <= urgentThresholdMillis
    val isWarning = !isUrgent && safeRemaining <= warningThresholdMillis

    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "activeRoundFraction"
    )

    val accentColor by animateColorAsState(
        targetValue = when {
            isUrgent -> ErrorCrimson
            isWarning -> PodiumGold
            isPracticeMode -> VerifiedEmerald
            else -> ArenaNavyDeep
        },
        animationSpec = spring(),
        label = "activeRoundAccent"
    )

    val urgentPulse = rememberInfiniteTransition(label = "urgentTimerPulse")
    val pulseAlpha by urgentPulse.animateFloat(
        initialValue = if (isUrgent) 0.55f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "urgentPulseAlpha"
    )

    val formattedTime = DailyExamRules.formatCountdown(safeRemaining)
    val roundLabel = if (isPracticeMode) {
        "5 நிமிடப் பயிற்சிச் சுற்று"
    } else {
        "இரவு 8 PM தேர்வு • 10 நிமிடம்"
    }
    val paceNote = when {
        isUrgent -> stringResource(R.string.timer_pace_urgent)
        isWarning -> stringResource(R.string.timer_pace_warning)
        else -> stringResource(R.string.timer_pace_calm)
    }

    val containerBg = when {
        isUrgent -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surface
    }

    Surface(
        color = containerBg,
        border = BorderStroke(
            width = if (isUrgent) 2.dp else 1.2.dp,
            color = accentColor.copy(alpha = if (isUrgent) pulseAlpha else 0.55f)
        ),
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "$roundLabel, ${formattedTime} மீதம்"
            }
            .testTag("quiz_stopwatch_chip")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (!isUrgent && isPracticeMode) Modifier.background(PastelGradients.MintAccentWash)
                    else if (!isUrgent) Modifier.background(PastelGradients.SoftCardWash)
                    else Modifier
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Circular Depleting Timer Ring
                CountdownCircularRing(
                    progress = animatedFraction,
                    activeColor = accentColor,
                    trackColor = accentColor.copy(alpha = 0.16f),
                    strokeWidth = 5.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("active_round_timer_ring")
                ) {
                    Icon(
                        imageVector = if (isUrgent) Icons.Filled.Bolt else Icons.Filled.Timer,
                        contentDescription = stringResource(R.string.timer_remaining_label),
                        tint = accentColor,
                        modifier = Modifier
                            .size(20.dp)
                            .alpha(if (isUrgent) pulseAlpha else 1f)
                    )
                }

                // Mode & Urgency Status
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = roundLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isUrgent) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = paceNote,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isUrgent || isWarning) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isUrgent) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Bold Tabular Digital Countdown Pill
                Surface(
                    color = accentColor,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("active_round_timer_digits")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFeatureSettings = "tnum",
                                letterSpacing = 0.6.sp
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = stringResource(R.string.timer_remaining_label),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = Color.White.copy(alpha = 0.86f)
                        )
                    }
                }
            }

            // Full-Width Animated Depletion Track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accentColor.copy(alpha = 0.16f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFraction.coerceIn(0.01f, 1f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(accentColor)
                )
            }
        }
    }
}

@Composable
private fun CountdownCircularRing(
    progress: Float,
    activeColor: Color,
    trackColor: Color,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
    centerContent: @Composable () -> Unit
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(
                width = (size.width - strokePx).coerceAtLeast(1f),
                height = (size.height - strokePx).coerceAtLeast(1f)
            )
            val topLeft = Offset(inset, inset)
            val strokeStyle = Stroke(width = strokePx, cap = StrokeCap.Round)

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = strokeStyle
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = strokeStyle
            )
        }
        centerContent()
    }
}

@Composable
private fun CountdownDigitTile(
    value: String,
    unitLabel: String,
    containerColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.ExtraBold,
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Text(
                text = unitLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = textColor.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TimerColonSeparator(color: Color) {
    Text(
        text = ":",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = color
    )
}
