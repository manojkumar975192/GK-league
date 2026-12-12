package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DailyExamRules
import com.example.data.PaidTournamentConfig
import com.example.data.PaidTournamentRegistration
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCobalt
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.PodiumGoldDeep
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPaidTournamentsManagerCard(
    todayDateKey: String,
    paidTournamentsState: UiState<List<PaidTournamentConfig>>,
    paidRegistrationsState: UiState<List<PaidTournamentRegistration>>,
    busy: Boolean,
    onSeedTodayDefaultPaidTournaments: (String) -> Unit,
    onSavePaidTournament: (
        existing: PaidTournamentConfig?,
        title: String,
        subtitle: String,
        dateKey: String,
        slotType: String,
        startHourIst: Int,
        startMinuteIst: Int,
        entryWindowMinutes: Int,
        resultHourIst: Int,
        resultMinuteIst: Int,
        entryFeePoints: Long,
        firstPrizePoints: Long,
        secondThirdPrizePoints: Long,
        topTenPrizePoints: Long,
        passPrizePoints: Long,
        totalQuestions: Int,
        timeLimitMinutes: Int,
        passMark: Double,
        hidden: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onTogglePaidTournamentHidden: (PaidTournamentConfig, Boolean) -> Unit,
    onCancelPaidTournamentAndRefund: (PaidTournamentConfig, String?, onDone: () -> Unit) -> Unit
) {
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingTournament by remember { mutableStateOf<PaidTournamentConfig?>(null) }
    var cancelingTournament by remember { mutableStateOf<PaidTournamentConfig?>(null) }

    val allTournaments = (paidTournamentsState as? UiState.Success)?.data.orEmpty()
    val allRegistrations = (paidRegistrationsState as? UiState.Success)?.data.orEmpty()
    val regCountByTournament = remember(allRegistrations) {
        allRegistrations.filter { !it.refunded }.groupingBy { it.tournamentId }.eachCount()
    }
    val refundedCountByTournament = remember(allRegistrations) {
        allRegistrations.filter { it.refunded }.groupingBy { it.tournamentId }.eachCount()
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_paid_tournaments_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = ChampionshipGold
                    )
                    Column {
                        Text(
                            text = "Extra Paid Tournaments (8 AM, 3 PM & Custom)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "சிறப்புப் புள்ளிகள் போட்டிகள் • உருவாக்கு, பரிசு/புள்ளி/நேரம் திருத்து, மறை & ரத்து செய்",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        editingTournament = null
                        showEditorDialog = true
                    },
                    enabled = !busy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("admin_create_paid_tournament_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create Paid Tournament", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { onSeedTodayDefaultPaidTournaments(todayDateKey) },
                    enabled = !busy,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("admin_seed_daily_paid_tournaments_button")
                ) {
                    Icon(Icons.Filled.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ensure Today 8 AM & 3 PM", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }

            when (paidTournamentsState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }

                is UiState.Error -> {
                    Text(
                        text = paidTournamentsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                is UiState.Success -> {
                    if (allTournaments.isEmpty()) {
                        Text(
                            text = "No paid tournaments found. Tap 'Ensure Today 8 AM & 3 PM' or 'Create Paid Tournament'.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        allTournaments.forEachIndexed { idx, item ->
                            if (idx > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            val tId = item.effectiveId
                            val activeRegs = regCountByTournament[tId] ?: 0
                            val refundedRegs = refundedCountByTournament[tId] ?: 0
                            AdminPaidTournamentRow(
                                tournament = item,
                                activeRegisteredCount = activeRegs,
                                refundedCount = refundedRegs,
                                busy = busy,
                                onEdit = {
                                    editingTournament = item
                                    showEditorDialog = true
                                },
                                onToggleHidden = { newHidden ->
                                    onTogglePaidTournamentHidden(item, newHidden)
                                },
                                onRequestCancel = {
                                    cancelingTournament = item
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        AdminPaidTournamentEditorDialog(
            existing = editingTournament,
            defaultDateKey = todayDateKey,
            busy = busy,
            onDismiss = { showEditorDialog = false },
            onSave = { title, subtitle, dateKey, slotType, sh, sm, win, rh, rm, fee, p1, p23, p410, pPass, totalQ, dur, passMark, hidden ->
                onSavePaidTournament(
                    editingTournament,
                    title,
                    subtitle,
                    dateKey,
                    slotType,
                    sh,
                    sm,
                    win,
                    rh,
                    rm,
                    fee,
                    p1,
                    p23,
                    p410,
                    pPass,
                    totalQ,
                    dur,
                    passMark,
                    hidden
                ) {
                    showEditorDialog = false
                }
            }
        )
    }

    cancelingTournament?.let { target ->
        val activeRegs = regCountByTournament[target.effectiveId] ?: 0
        AdminCancelPaidTournamentDialog(
            tournament = target,
            activeRegisteredCount = activeRegs,
            busy = busy,
            onDismiss = { cancelingTournament = null },
            onConfirmCancel = { reason ->
                onCancelPaidTournamentAndRefund(target, reason) {
                    cancelingTournament = null
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminPaidTournamentRow(
    tournament: PaidTournamentConfig,
    activeRegisteredCount: Int,
    refundedCount: Int,
    busy: Boolean,
    onEdit: () -> Unit,
    onToggleHidden: (Boolean) -> Unit,
    onRequestCancel: () -> Unit
) {
    val tId = tournament.effectiveId
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("admin_paid_tournament_row_$tId"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = ElectricCobalt.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = tournament.slotBadgeLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ElectricCobalt,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = when {
                            tournament.isCancelled -> ErrorCrimson.copy(alpha = 0.14f)
                            tournament.hidden -> ChampionshipGold.copy(alpha = 0.18f)
                            else -> VerifiedEmerald.copy(alpha = 0.14f)
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = when {
                                tournament.isCancelled -> "CANCELLED (REFUNDED)"
                                tournament.hidden -> "HIDDEN FROM STUDENTS"
                                else -> "VISIBLE & ACTIVE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                tournament.isCancelled -> ErrorCrimson
                                tournament.hidden -> PodiumGoldDeep
                                else -> VerifiedEmerald
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = tournament.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "Date: ${tournament.dateKey} • Exam: ${tournament.formattedWindowRangeIst()} • Result: ${tournament.formattedResultTimeIst()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Entry Fee: ${tournament.entryFeePoints} pts • Prizes: #1 +${tournament.firstPrizePoints} | #2-3 +${tournament.secondThirdPrizePoints} | #4-10 +${tournament.topTenPrizePoints} | Pass +${tournament.passPrizePoints}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ArenaNavyDeep
                )

                Text(
                    text = "Registered: $activeRegisteredCount student(s)" +
                        if (refundedCount > 0) " • Refunded: $refundedCount student(s)" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Admin Action Controls: Edit, Hide/Show toggle, Cancel & Auto-Refund
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = onEdit,
                enabled = !busy,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .testTag("admin_edit_paid_tournament_$tId")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Edit Fee / Prize / Time", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { onToggleHidden(!tournament.hidden) },
                enabled = !busy,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .testTag("admin_hide_paid_tournament_$tId")
            ) {
                Icon(
                    imageVector = if (tournament.hidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (tournament.hidden) "Unhide" else "Hide",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!tournament.isCancelled) {
                OutlinedButton(
                    onClick = onRequestCancel,
                    enabled = !busy,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ErrorCrimson),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCrimson),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("admin_cancel_paid_tournament_$tId")
                ) {
                    Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Cancel & Refund", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminPaidTournamentEditorDialog(
    existing: PaidTournamentConfig?,
    defaultDateKey: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        subtitle: String,
        dateKey: String,
        slotType: String,
        startHourIst: Int,
        startMinuteIst: Int,
        entryWindowMinutes: Int,
        resultHourIst: Int,
        resultMinuteIst: Int,
        entryFeePoints: Long,
        firstPrizePoints: Long,
        secondThirdPrizePoints: Long,
        topTenPrizePoints: Long,
        passPrizePoints: Long,
        totalQuestions: Int,
        timeLimitMinutes: Int,
        passMark: Double,
        hidden: Boolean
    ) -> Unit
) {
    var slotType by remember {
        mutableStateOf(existing?.slotType ?: PaidTournamentConfig.SLOT_CUSTOM)
    }
    var title by remember {
        mutableStateOf(
            existing?.title ?: "நிர்வாகி சிறப்புப் புள்ளிகள் போட்டி"
        )
    }
    var subtitle by remember {
        mutableStateOf(
            existing?.subtitle ?: "தமிழ்நாடு சமச்சீர் கல்வி பொது அறிவு சிறப்பு போட்டி"
        )
    }
    var dateKey by remember {
        mutableStateOf(existing?.dateKey?.ifBlank { defaultDateKey } ?: defaultDateKey)
    }
    var startHourText by remember {
        mutableStateOf((existing?.startHourIst ?: 11).toString())
    }
    var startMinuteText by remember {
        mutableStateOf((existing?.startMinuteIst ?: 0).toString())
    }
    var entryWindowText by remember {
        mutableStateOf((existing?.entryWindowMinutes ?: 15).toString())
    }
    var resultHourText by remember {
        mutableStateOf((existing?.resultHourIst ?: 12).toString())
    }
    var resultMinuteText by remember {
        mutableStateOf((existing?.resultMinuteIst ?: 30).toString())
    }
    var entryFeeText by remember {
        mutableStateOf((existing?.entryFeePoints ?: PaidTournamentConfig.DEFAULT_ENTRY_FEE_POINTS).toString())
    }
    var firstPrizeText by remember {
        mutableStateOf((existing?.firstPrizePoints ?: PaidTournamentConfig.DEFAULT_FIRST_PRIZE_POINTS).toString())
    }
    var secondThirdPrizeText by remember {
        mutableStateOf((existing?.secondThirdPrizePoints ?: PaidTournamentConfig.DEFAULT_SECOND_THIRD_PRIZE_POINTS).toString())
    }
    var topTenPrizeText by remember {
        mutableStateOf((existing?.topTenPrizePoints ?: PaidTournamentConfig.DEFAULT_TOP_TEN_PRIZE_POINTS).toString())
    }
    var passPrizeText by remember {
        mutableStateOf((existing?.passPrizePoints ?: PaidTournamentConfig.DEFAULT_PASS_PRIZE_POINTS).toString())
    }
    var totalQuestionsText by remember {
        mutableStateOf((existing?.totalQuestions ?: DailyExamRules.TOTAL_QUESTIONS).toString())
    }
    var timeLimitText by remember {
        mutableStateOf((existing?.timeLimitMinutes ?: DailyExamRules.TIME_LIMIT_MINUTES).toString())
    }
    var passMarkText by remember {
        mutableStateOf((existing?.passMark ?: DailyExamRules.PASS_MARK).toInt().toString())
    }
    var hidden by remember {
        mutableStateOf(existing?.hidden ?: false)
    }
    var formError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "Create Paid Tournament" else "Edit Paid Tournament",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing == null) {
                    Text(
                        text = "Tournament Slot Type:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = slotType == PaidTournamentConfig.SLOT_CUSTOM,
                            onClick = { slotType = PaidTournamentConfig.SLOT_CUSTOM },
                            label = { Text("Custom Special") }
                        )
                        FilterChip(
                            selected = slotType == PaidTournamentConfig.SLOT_MORNING_8AM,
                            onClick = {
                                slotType = PaidTournamentConfig.SLOT_MORNING_8AM
                                title = "காலை 8:00 AM சிறப்புப் புள்ளிகள் போட்டி"
                                startHourText = "8"
                                startMinuteText = "0"
                                resultHourText = "9"
                                resultMinuteText = "30"
                            },
                            label = { Text("Morning 8:00 AM") }
                        )
                        FilterChip(
                            selected = slotType == PaidTournamentConfig.SLOT_AFTERNOON_3PM,
                            onClick = {
                                slotType = PaidTournamentConfig.SLOT_AFTERNOON_3PM
                                title = "மதியம் 3:00 PM சிறப்புப் புள்ளிகள் போட்டி"
                                startHourText = "15"
                                startMinuteText = "0"
                                resultHourText = "16"
                                resultMinuteText = "30"
                            },
                            label = { Text("Afternoon 3:00 PM") }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Tournament Title • போட்டி தலைப்பு") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_paid_title_input")
                )

                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it.take(200) },
                    label = { Text("Subtitle / Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = dateKey,
                        onValueChange = { dateKey = it.take(10) },
                        label = { Text("Date (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("admin_paid_date_input")
                    )
                    OutlinedTextField(
                        value = entryFeeText,
                        onValueChange = { entryFeeText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Entry Fee (Pts)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_paid_entry_fee_input")
                    )
                }

                Text(
                    text = "Schedule & Result Time (IST 24-Hour):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = startHourText,
                        onValueChange = { startHourText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Start Hr") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = startMinuteText,
                        onValueChange = { startMinuteText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Start Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = entryWindowText,
                        onValueChange = { entryWindowText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Window(m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = resultHourText,
                        onValueChange = { resultHourText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Result Hr IST") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = resultMinuteText,
                        onValueChange = { resultMinuteText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Result Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Prize Points Per Rank Tier (ಪரிசுப் புள்ளிகள்):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = firstPrizeText,
                        onValueChange = { firstPrizeText = it.filter(Char::isDigit).take(6) },
                        label = { Text("#1 Prize (Pts)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_paid_first_prize_input")
                    )
                    OutlinedTextField(
                        value = secondThirdPrizeText,
                        onValueChange = { secondThirdPrizeText = it.filter(Char::isDigit).take(6) },
                        label = { Text("#2-#3 (Pts)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = topTenPrizeText,
                        onValueChange = { topTenPrizeText = it.filter(Char::isDigit).take(6) },
                        label = { Text("#4-#10 (Pts)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = passPrizeText,
                        onValueChange = { passPrizeText = it.filter(Char::isDigit).take(6) },
                        label = { Text("11+ Pass (Pts)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = totalQuestionsText,
                        onValueChange = { totalQuestionsText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Questions") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = timeLimitText,
                        onValueChange = { timeLimitText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Mins") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = passMarkText,
                        onValueChange = { passMarkText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Pass Mark") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hide Tournament from Students",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (hidden) "Hidden • மாணவர்களுக்குத் தெரியாது" else "Visible • மாணவர்களுக்குத் தெரியும்",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = hidden,
                        onCheckedChange = { hidden = it }
                    )
                }

                if (formError != null) {
                    Text(
                        text = formError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val cleanDate = dateKey.trim()
                    val sh = startHourText.toIntOrNull()
                    val sm = startMinuteText.toIntOrNull()
                    val win = entryWindowText.toIntOrNull()
                    val rh = resultHourText.toIntOrNull()
                    val rm = resultMinuteText.toIntOrNull()
                    val fee = entryFeeText.toLongOrNull()
                    val p1 = firstPrizeText.toLongOrNull()
                    val p23 = secondThirdPrizeText.toLongOrNull()
                    val p410 = topTenPrizeText.toLongOrNull()
                    val pPass = passPrizeText.toLongOrNull()
                    val tq = totalQuestionsText.toIntOrNull()
                    val tl = timeLimitText.toIntOrNull()
                    val pm = passMarkText.toDoubleOrNull()

                    when {
                        cleanTitle.length < 3 -> formError = "Title must be at least 3 characters."
                        !Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanDate) ->
                            formError = "Date must be YYYY-MM-DD."
                        sh == null || sh !in 0..23 -> formError = "Start hour must be 0..23."
                        sm == null || sm !in 0..59 -> formError = "Start minute must be 0..59."
                        win == null || win !in 5..120 -> formError = "Window must be 5..120 mins."
                        rh == null || rh !in 0..23 -> formError = "Result hour must be 0..23."
                        rm == null || rm !in 0..59 -> formError = "Result minute must be 0..59."
                        fee == null || fee < 1L -> formError = "Entry fee must be at least 1 point."
                        p1 == null || p1 < 1L -> formError = "First prize must be at least 1 point."
                        p23 == null || p23 < 0L -> formError = "2nd/3rd prize must be 0 or more."
                        p410 == null || p410 < 0L -> formError = "4th-10th prize must be 0 or more."
                        pPass == null || pPass < 0L -> formError = "Pass prize must be 0 or more."
                        tq == null || tq !in 5..30 -> formError = "Questions must be 5..30."
                        tl == null || tl !in 5..30 -> formError = "Duration must be 5..30 mins."
                        pm == null || pm < 1.0 || pm > tq.toDouble() -> formError = "Pass mark must be 1..$tq."
                        else -> {
                            formError = null
                            onSave(
                                cleanTitle,
                                subtitle.trim(),
                                cleanDate,
                                slotType,
                                sh,
                                sm,
                                win,
                                rh,
                                rm,
                                fee,
                                p1,
                                p23,
                                p410,
                                pPass,
                                tq,
                                tl,
                                pm,
                                hidden
                            )
                        }
                    }
                },
                enabled = !busy,
                modifier = Modifier.testTag("admin_paid_save_button")
            ) {
                Text("Save Tournament")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AdminCancelPaidTournamentDialog(
    tournament: PaidTournamentConfig,
    activeRegisteredCount: Int,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirmCancel: (String?) -> Unit
) {
    var reason by remember { mutableStateOf("நிர்வாகக் காரணங்களால் போட்டி ரத்து செய்யப்பட்டது") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Cancel Paid Tournament & Auto-Refund?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Are you sure you want to cancel '${tournament.title}' (${tournament.dateKey} • ${tournament.formattedStartTimeIst()})?",
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "• All $activeRegisteredCount registered student(s) will automatically receive a full refund of their entry fee (${tournament.entryFeePoints} points each) back into their wallet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(200) },
                    label = { Text("Cancellation Reason (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmCancel(reason.trim().ifBlank { null }) },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                modifier = Modifier.testTag("admin_confirm_cancel_paid_tournament_button")
            ) {
                Text("Cancel & Refund All")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Keep Active")
            }
        }
    )
}
