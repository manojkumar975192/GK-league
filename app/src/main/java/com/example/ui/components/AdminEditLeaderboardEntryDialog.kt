package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DailyExamRules
import com.example.data.TournamentSubmission
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.VerifiedEmerald
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminEditLeaderboardEntryDialog(
    entry: TournamentSubmission,
    currentDisplayRank: Int,
    passMark: Double = DailyExamRules.PASS_MARK,
    maxDurationSeconds: Int = DailyExamRules.TIME_LIMIT_MINUTES * 60,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        rank: Int,
        adminRankOverride: Boolean,
        totalQuestions: Int,
        correctCount: Int,
        wrongCount: Int,
        score: Double,
        passed: Boolean,
        durationSeconds: Int,
        pointsEarned: Long,
        pointsAllocated: Boolean,
        reason: String?
    ) -> Unit
) {
    val initialRank = if (entry.adminRankOverride && entry.rank >= 1L) {
        entry.rank.toInt()
    } else {
        currentDisplayRank.coerceAtLeast(1)
    }
    val initialTotal = entry.totalQuestions.toInt().coerceIn(5, 50)
    val initialCorrect = entry.correctCount.toInt().coerceIn(0, initialTotal)
    val initialWrong = entry.wrongCount.toInt().coerceIn(0, initialTotal - initialCorrect)
    val autoFormulaScore = DailyExamRules.calculateNetScore(initialCorrect, initialWrong)
    val hasInitialCustomScore = abs(entry.score - autoFormulaScore) > 0.01
    val initialDurationSec = ((entry.durationMillis / 1000L).toInt()).coerceIn(1, maxDurationSeconds.coerceAtLeast(60))
    val initialAllocated = entry.pointsAllocated || entry.pointsEarned > 0L
    val initialPassed = entry.passed || entry.score >= passMark
    val initialTierPts = if (entry.pointsEarned > 0L) {
        entry.pointsEarned
    } else {
        DailyExamRules.rewardPointsForRank(initialRank, initialPassed)
    }

    var rankText by remember(entry) { mutableStateOf(initialRank.toString()) }
    var adminRankOverride by remember(entry) { mutableStateOf(entry.adminRankOverride) }
    var totalQuestionsText by remember(entry) { mutableStateOf(initialTotal.toString()) }
    var correctCountText by remember(entry) { mutableStateOf(initialCorrect.toString()) }
    var wrongCountText by remember(entry) { mutableStateOf(initialWrong.toString()) }
    var customScoreOverride by remember(entry) { mutableStateOf(hasInitialCustomScore) }
    var scoreText by remember(entry) { mutableStateOf(DailyExamRules.formatScore(entry.score)) }
    var passed by remember(entry) { mutableStateOf(initialPassed) }
    var durationSecondsText by remember(entry) { mutableStateOf(initialDurationSec.toString()) }
    var selectedPoints by remember(entry) { mutableLongStateOf(initialTierPts) }
    var pointsAllocated by remember(entry) { mutableStateOf(initialAllocated) }
    var reasonText by remember(entry) { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val parsedTotal = totalQuestionsText.toIntOrNull()?.coerceIn(5, 50) ?: initialTotal
    val parsedCorrect = correctCountText.toIntOrNull()?.coerceIn(0, parsedTotal) ?: 0
    val parsedWrong = wrongCountText.toIntOrNull()?.coerceIn(0, (parsedTotal - parsedCorrect).coerceAtLeast(0)) ?: 0
    val computedUnanswered = (parsedTotal - parsedCorrect - parsedWrong).coerceAtLeast(0)
    val formulaNetScore = DailyExamRules.calculateNetScore(parsedCorrect, parsedWrong)
    val effectiveNetScore = if (customScoreOverride) {
        scoreText.toDoubleOrNull() ?: formulaNetScore
    } else {
        formulaNetScore
    }
    val parsedRank = rankText.toIntOrNull()?.coerceAtLeast(1) ?: initialRank

    val prevCreditedPoints = if (entry.pointsAllocated || entry.pointsEarned > 0L) entry.pointsEarned else 0L
    val newCreditedPoints = if (!passed) 0L else if (pointsAllocated) selectedPoints else 0L
    val walletDelta = newCreditedPoints - prevCreditedPoints

    fun recalcAutoScoreAndTier(
        newCorrectText: String = correctCountText,
        newWrongText: String = wrongCountText,
        newRankText: String = rankText
    ) {
        val tot = totalQuestionsText.toIntOrNull()?.coerceIn(5, 50) ?: initialTotal
        val c = newCorrectText.toIntOrNull()?.coerceIn(0, tot) ?: 0
        val w = newWrongText.toIntOrNull()?.coerceIn(0, (tot - c).coerceAtLeast(0)) ?: 0
        val net = DailyExamRules.calculateNetScore(c, w)
        if (!customScoreOverride) {
            scoreText = DailyExamRules.formatScore(net)
        }
        val effectiveScore = if (customScoreOverride) (scoreText.toDoubleOrNull() ?: net) else net
        val autoPassed = effectiveScore >= passMark
        passed = autoPassed
        val r = newRankText.toIntOrNull()?.coerceAtLeast(1) ?: initialRank
        selectedPoints = DailyExamRules.rewardPointsForRank(r, autoPassed)
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = null,
                    tint = ArenaNavyDeep
                )
                Column {
                    Text(
                        text = "Edit Live Leaderboard Entry",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${entry.studentName} • ${entry.schoolName} (${entry.dateKey})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("admin_edit_leaderboard_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Rank & Pin Override Section
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "1. Rank & Position • தரவரிசை",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = ArenaNavyDeep
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = rankText,
                                onValueChange = { raw ->
                                    val clean = raw.filter(Char::isDigit).take(6)
                                    rankText = clean
                                    if (clean.isNotBlank() && clean.toIntOrNull() != currentDisplayRank) {
                                        adminRankOverride = true
                                    }
                                    recalcAutoScoreAndTier(newRankText = clean)
                                },
                                label = { Text("Rank (#)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_lb_rank_input")
                            )
                            OutlinedTextField(
                                value = durationSecondsText,
                                onValueChange = { raw ->
                                    durationSecondsText = raw.filter(Char::isDigit).take(4)
                                },
                                label = { Text("Time (sec)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_lb_duration_input")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = null,
                                    tint = if (adminRankOverride) ArenaNavyDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column {
                                    Text(
                                        text = "Pin Custom Rank Position",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "குறிப்பிட்ட தரவரிசை இடத்தில் நிலைநிறுத்து",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = adminRankOverride,
                                onCheckedChange = { adminRankOverride = it },
                                modifier = Modifier.testTag("admin_lb_pin_rank_switch")
                            )
                        }
                    }
                }

                // 2. Quiz Answers Breakdown (Correct, Wrong, Unanswered, Total)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "2. Quiz Breakdown • வினாடி வினா விவரம்",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = ArenaNavyDeep
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = correctCountText,
                                onValueChange = { raw ->
                                    val clean = raw.filter(Char::isDigit).take(2)
                                    correctCountText = clean
                                    recalcAutoScoreAndTier(newCorrectText = clean)
                                },
                                label = { Text("Correct (✓)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_lb_correct_input")
                            )
                            OutlinedTextField(
                                value = wrongCountText,
                                onValueChange = { raw ->
                                    val clean = raw.filter(Char::isDigit).take(2)
                                    wrongCountText = clean
                                    recalcAutoScoreAndTier(newWrongText = clean)
                                },
                                label = { Text("Wrong (✗)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_lb_wrong_input")
                            )
                            OutlinedTextField(
                                value = totalQuestionsText,
                                onValueChange = { raw ->
                                    val clean = raw.filter(Char::isDigit).take(2)
                                    totalQuestionsText = clean
                                    recalcAutoScoreAndTier()
                                },
                                label = { Text("Total Qs") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_lb_total_input")
                            )
                        }

                        Text(
                            text = "Skipped / Unanswered (⏭): $computedUnanswered • Formula Net Score: ${DailyExamRules.formatScore(formulaNetScore)} (−0.25/wrong)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Custom Net Score Override",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "மதிப்பெண்ணை நேரடியாக மாற்ற",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = customScoreOverride,
                                onCheckedChange = { enabled ->
                                    customScoreOverride = enabled
                                    if (!enabled) {
                                        scoreText = DailyExamRules.formatScore(formulaNetScore)
                                    }
                                },
                                modifier = Modifier.testTag("admin_lb_custom_score_switch")
                            )
                        }

                        if (customScoreOverride) {
                            OutlinedTextField(
                                value = scoreText,
                                onValueChange = { raw ->
                                    scoreText = raw.filter { it.isDigit() || it == '.' || it == '-' }.take(6)
                                    val parsed = scoreText.toDoubleOrNull()
                                    if (parsed != null) {
                                        passed = parsed >= passMark
                                    }
                                },
                                label = { Text("Net Score (-$parsedTotal to $parsedTotal)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_lb_score_input")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Exam Pass Status (தேர்ச்சி நிலை)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (passed) "Passed (தேர்ச்சி • Eligible for points)" else "Failed (தேர்ச்சி இல்லை • 0 pts)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (passed) VerifiedEmerald else ErrorCrimson
                                )
                            }
                            Switch(
                                checked = passed,
                                onCheckedChange = { isPass ->
                                    passed = isPass
                                    selectedPoints = if (isPass) {
                                        DailyExamRules.rewardPointsForRank(parsedRank, true)
                                    } else {
                                        0L
                                    }
                                },
                                modifier = Modifier.testTag("admin_lb_passed_switch")
                            )
                        }
                    }
                }

                // 3. Reward Points & Immediate vs Result-Time Allocation
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "3. Reward Points & Wallet Sync • பரிசுப் புள்ளிகள்",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = ArenaNavyDeep
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0L, 5L, 10L, 20L, 50L).forEach { tierPts ->
                                val selected = (if (passed) selectedPoints else 0L) == tierPts
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (tierPts > 0L && !passed) {
                                            passed = true
                                        }
                                        selectedPoints = tierPts
                                    },
                                    label = { Text("+$tierPts pts") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ArenaNavyDeep,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("admin_lb_points_chip_$tierPts")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Allocate Points to Wallet Now",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (pointsAllocated) {
                                        "உடனடியாக மாணவர் கணக்கில் சேர்க்கப்படும் (Wallet Δ ${if (walletDelta >= 0) "+$walletDelta" else "$walletDelta"} pts)"
                                    } else {
                                        "முடிவு நேரத்தில் (Result Time) தானாக ஒதுக்கப்படும்"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (pointsAllocated) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = pointsAllocated,
                                onCheckedChange = { pointsAllocated = it },
                                modifier = Modifier.testTag("admin_lb_allocate_now_switch")
                            )
                        }
                    }
                }

                // 4. Live Preview Banner
                Surface(
                    color = ArenaNavyDeep,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (pointsAllocated) Icons.Filled.Verified else Icons.Filled.Leaderboard,
                            contentDescription = null,
                            tint = ChampionshipGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Preview: Rank #$parsedRank${if (adminRankOverride) " (Pinned)" else ""} • Score ${DailyExamRules.formatScore(effectiveNetScore)}/$parsedTotal",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "✓$parsedCorrect  ✗$parsedWrong  ⏭$computedUnanswered • " +
                                    if (pointsAllocated) "+$newCreditedPoints pts Allocated" else "Pending Result Time (+${if (passed) selectedPoints else 0L} projected)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it.take(200) },
                    label = { Text("Audit Log Reason (Optional) • திருத்தக் காரணம்") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_lb_reason_input")
                )

                if (localError != null) {
                    Text(
                        text = localError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rankVal = rankText.toIntOrNull()
                    val totalVal = totalQuestionsText.toIntOrNull()
                    val correctVal = correctCountText.toIntOrNull()
                    val wrongVal = wrongCountText.toIntOrNull()
                    val durSecVal = durationSecondsText.toIntOrNull()
                    val scoreVal = if (customScoreOverride) scoreText.toDoubleOrNull() else formulaNetScore

                    when {
                        rankVal == null || rankVal < 1 ->
                            localError = "Rank must be at least 1."
                        totalVal == null || totalVal !in 5..50 ->
                            localError = "Total questions must be between 5 and 50."
                        correctVal == null || correctVal < 0 || correctVal > totalVal ->
                            localError = "Correct count must be between 0 and $totalVal."
                        wrongVal == null || wrongVal < 0 || (correctVal + wrongVal) > totalVal ->
                            localError = "Correct + Wrong answers cannot exceed Total Questions ($totalVal)."
                        scoreVal == null || scoreVal < -totalVal.toDouble() || scoreVal > totalVal.toDouble() ->
                            localError = "Net score must be between -$totalVal and $totalVal."
                        durSecVal == null || durSecVal !in 1..maxDurationSeconds.coerceAtLeast(60) ->
                            localError = "Completion time must be between 1 and ${maxDurationSeconds.coerceAtLeast(60)} seconds."
                        else -> {
                            localError = null
                            onSave(
                                rankVal,
                                adminRankOverride,
                                totalVal,
                                correctVal,
                                wrongVal,
                                scoreVal,
                                passed,
                                durSecVal,
                                if (passed) selectedPoints else 0L,
                                pointsAllocated,
                                reasonText.trim().ifBlank { null }
                            )
                        }
                    }
                },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArenaNavyDeep,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("admin_lb_save_button")
            ) {
                Text(if (busy) "Saving…" else "Save Changes • சேமி")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy
            ) {
                Text("Cancel")
            }
        }
    )
}
