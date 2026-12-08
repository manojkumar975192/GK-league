package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LeagueTimeUtils
import com.example.data.StudentProfile
import com.example.data.TextbookQuestion
import com.example.data.TournamentLobbyEntry
import com.example.data.TournamentSettings
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.UiState

@Composable
fun AdminTournamentsTab(
    settings: TournamentSettings,
    upcomingDateKey: String,
    managedStudents: List<StudentProfile>,
    questionsState: UiState<List<TextbookQuestion>>,
    lobbyState: UiState<List<TournamentLobbyEntry>>,
    busy: Boolean,
    onRetry: () -> Unit,
    onSaveSettings: (
        startHourIst: Int,
        startMinuteIst: Int,
        entryWindowMinutes: Int,
        totalQuestions: Int,
        timeLimitMinutes: Int,
        passMark: Double,
        paused: Boolean,
        announcement: String?
    ) -> Unit,
    onSaveQuestion: (
        existing: TextbookQuestion?,
        standard: Int,
        subject: String,
        difficulty: String,
        prompt: String,
        correctAnswer: String,
        wrongAnswers: List<String>,
        explanation: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteQuestion: (String) -> Unit,
    onRemoveLobbyEntry: (String) -> Unit,
    onEnrollManagedUsersInLobby: (List<StudentProfile>, onDone: () -> Unit) -> Unit
) {
    // Schedule Form State synced with live Firestore TournamentSettings
    var startHourText by remember { mutableStateOf(settings.startHourIst.toString()) }
    var startMinuteText by remember { mutableStateOf(settings.startMinuteIst.toString()) }
    var entryWindowText by remember { mutableStateOf(settings.entryWindowMinutes.toString()) }
    var totalQuestionsText by remember { mutableStateOf(settings.totalQuestions.toString()) }
    var timeLimitText by remember { mutableStateOf(settings.timeLimitMinutes.toString()) }
    var passMarkText by remember { mutableStateOf(settings.passMark.toInt().toString()) }
    var paused by remember { mutableStateOf(settings.paused) }
    var announcement by remember { mutableStateOf(settings.announcement.orEmpty()) }
    var scheduleFormError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(settings) {
        startHourText = settings.startHourIst.toString()
        startMinuteText = settings.startMinuteIst.toString()
        entryWindowText = settings.entryWindowMinutes.toString()
        totalQuestionsText = settings.totalQuestions.toString()
        timeLimitText = settings.timeLimitMinutes.toString()
        passMarkText = settings.passMark.toInt().toString()
        paused = settings.paused
        announcement = settings.announcement.orEmpty()
    }

    // Question Bank Filters & Editor Dialog State
    var selectedStandard by rememberSaveable { mutableIntStateOf(0) } // 0 = All
    var questionSearch by rememberSaveable { mutableStateOf("") }
    var visibleLimit by rememberSaveable { mutableIntStateOf(20) }
    var showQuestionDialog by remember { mutableStateOf(false) }
    var editingQuestion by remember { mutableStateOf<TextbookQuestion?>(null) }
    var confirmDeleteQuestion by remember { mutableStateOf<TextbookQuestion?>(null) }
    var confirmRemoveLobby by remember { mutableStateOf<TournamentLobbyEntry?>(null) }
    var showBulkEnrollDialog by remember { mutableStateOf(false) }

    val allQuestions = (questionsState as? UiState.Success)?.data.orEmpty()
    val filteredQuestions = remember(allQuestions, selectedStandard, questionSearch) {
        val q = questionSearch.trim()
        allQuestions.filter { item ->
            val stdMatch = selectedStandard == 0 || item.standard == selectedStandard
            val textMatch = q.isEmpty() ||
                item.prompt.contains(q, ignoreCase = true) ||
                item.subject.contains(q, ignoreCase = true) ||
                item.correctAnswer.contains(q, ignoreCase = true)
            stdMatch && textMatch
        }
    }
    val lobbyEntries = (lobbyState as? UiState.Success)?.data.orEmpty()
    val managedUids = remember(managedStudents) { managedStudents.map { it.uid }.toSet() }
    val enrolledUids = remember(lobbyEntries) { lobbyEntries.map { it.uid }.toSet() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_tournaments_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Schedule & Rules Config Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_schedule_card")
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Tournament Schedule & Rules", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "தினசரி போட்டி நேரம் & விதிகள் • ${settings.formattedWindowRangeIst()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = startHourText,
                            onValueChange = { startHourText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Hour IST (0-23)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = startMinuteText,
                            onValueChange = { startMinuteText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Min (0-59)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = entryWindowText,
                            onValueChange = { entryWindowText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Window (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            label = { Text("Duration (m)") },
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

                    OutlinedTextField(
                        value = announcement,
                        onValueChange = { announcement = it.take(200) },
                        label = { Text("Live Announcement Banner (Optional) • அறிவிப்பு") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PauseCircle,
                                contentDescription = null,
                                tint = if (paused) ErrorCrimson else VerifiedEmerald
                            )
                            Column {
                                Text("Pause Official Tournament", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (paused) "போட்டி தற்காலிகமாக நிறுத்தப்பட்டது" else "Active as scheduled • இயங்குகிறது",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = paused,
                            onCheckedChange = { paused = it },
                            modifier = Modifier.testTag("admin_pause_tournament_switch")
                        )
                    }

                    if (scheduleFormError != null) {
                        Text(
                            text = scheduleFormError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = {
                            val h = startHourText.toIntOrNull()
                            val m = startMinuteText.toIntOrNull()
                            val w = entryWindowText.toIntOrNull()
                            val q = totalQuestionsText.toIntOrNull()
                            val t = timeLimitText.toIntOrNull()
                            val p = passMarkText.toDoubleOrNull()
                            when {
                                h == null || h !in 0..23 -> scheduleFormError = "Start hour must be 0..23."
                                m == null || m !in 0..59 -> scheduleFormError = "Start minute must be 0..59."
                                w == null || w !in 5..60 -> scheduleFormError = "Entry window must be 5..60 minutes."
                                q == null || q !in 5..50 -> scheduleFormError = "Total questions must be 5..50."
                                t == null || t !in 5..30 -> scheduleFormError = "Time limit must be 5..30 minutes."
                                p == null || p < 1.0 || p > q.toDouble() -> scheduleFormError = "Pass mark must be 1..$q."
                                else -> {
                                    scheduleFormError = null
                                    onSaveSettings(h, m, w, q, t, p, paused, announcement.trim().ifBlank { null })
                                }
                            }
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArenaNavyDeep,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("admin_save_schedule_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Schedule Live • அமைப்புகளை சேமி")
                    }
                }
            }
        }

        // 2. Upcoming Lobby Roster Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_lobby_card")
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Upcoming Lobby Roster", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "போட்டி லாபி ($upcomingDateKey • ${lobbyEntries.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = { showBulkEnrollDialog = true },
                            enabled = !busy,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArenaNavyDeep,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("admin_lobby_add_managed_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GroupAdd,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Add Managed",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    when (lobbyState) {
                        is UiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        is UiState.Error -> AdminErrorCard(message = lobbyState.message, onRetry = onRetry)
                        is UiState.Success -> {
                            if (lobbyEntries.isEmpty()) {
                                Text(
                                    text = "No students registered in the upcoming lobby yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                lobbyEntries.forEachIndexed { idx, entry ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "${idx + 1}. ${entry.studentName}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (entry.uid in managedUids) {
                                                    AdminStatusPill(
                                                        text = "MANAGED",
                                                        color = ArenaNavyDeep
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${entry.schoolName} • ${LeagueTimeUtils.formatShortTime(entry.joinedAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { confirmRemoveLobby = entry },
                                            enabled = !busy
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Remove from lobby",
                                                tint = ErrorCrimson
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

        // 3. Question Bank Manager Header + Add Button + Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Question Bank • வினா வங்கி", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${filteredQuestions.size} of ${allQuestions.size} questions",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = {
                            editingQuestion = null
                            showQuestionDialog = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArenaNavyDeep,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("admin_add_question_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Question", style = MaterialTheme.typography.labelMedium)
                    }
                }

                OutlinedTextField(
                    value = questionSearch,
                    onValueChange = { questionSearch = it },
                    placeholder = { Text("Search questions or subjects • வினாவைத் தேடு") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedStandard == 0,
                            onClick = { selectedStandard = 0 },
                            label = { Text("All Std") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArenaNavyDeep,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                    items((6..12).toList()) { std ->
                        FilterChip(
                            selected = selectedStandard == std,
                            onClick = { selectedStandard = std },
                            label = { Text("Std $std") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArenaNavyDeep,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        // Question List
        when (questionsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item { AdminErrorCard(message = questionsState.message, onRetry = onRetry) }
            }

            is UiState.Success -> {
                val visibleQuestions = filteredQuestions.take(visibleLimit)
                items(visibleQuestions, key = { it.docId }) { q ->
                    AdminQuestionCard(
                        question = q,
                        busy = busy,
                        onEdit = {
                            editingQuestion = q
                            showQuestionDialog = true
                        },
                        onDelete = { confirmDeleteQuestion = q }
                    )
                }
                if (filteredQuestions.size > visibleLimit) {
                    item {
                        OutlinedButton(
                            onClick = { visibleLimit += 25 },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Load More Questions (${filteredQuestions.size - visibleLimit} remaining)")
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showQuestionDialog) {
        QuestionEditorDialog(
            existing = editingQuestion,
            busy = busy,
            onDismiss = { showQuestionDialog = false },
            onSave = { std, subj, diff, prompt, correct, wrongs, exp ->
                onSaveQuestion(editingQuestion, std, subj, diff, prompt, correct, wrongs, exp) {
                    showQuestionDialog = false
                }
            }
        )
    }

    confirmDeleteQuestion?.let { q ->
        AlertDialog(
            onDismissRequest = { confirmDeleteQuestion = null },
            title = { Text("Delete Question?") },
            text = { Text("Permanently remove this question from Firestore?\n\n${q.prompt}") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteQuestion(q.docId)
                        confirmDeleteQuestion = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteQuestion = null }) { Text("Cancel") }
            }
        )
    }

    confirmRemoveLobby?.let { entry ->
        AlertDialog(
            onDismissRequest = { confirmRemoveLobby = null },
            title = { Text("Remove Lobby Participant?") },
            text = { Text("Remove ${entry.studentName} from the upcoming tournament lobby?") },
            confirmButton = {
                Button(
                    onClick = {
                        val regId = entry.docId.ifBlank { "${entry.dateKey}_${entry.uid}" }
                        onRemoveLobbyEntry(regId)
                        confirmRemoveLobby = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveLobby = null }) { Text("Cancel") }
            }
        )
    }

    if (showBulkEnrollDialog) {
        val availableManaged = remember(managedStudents, enrolledUids) {
            managedStudents.filter { !it.banned && it.uid !in enrolledUids }
        }
        BulkEnrollManagedLobbyDialog(
            availableManagedStudents = availableManaged,
            upcomingDateKey = upcomingDateKey,
            busy = busy,
            onDismiss = { showBulkEnrollDialog = false },
            onEnrollSelected = { chosen ->
                onEnrollManagedUsersInLobby(chosen) {
                    showBulkEnrollDialog = false
                }
            }
        )
    }
}

@Composable
private fun AdminQuestionCard(
    question: TextbookQuestion,
    busy: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "Std ${question.standard} • ${question.subject}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Row {
                    IconButton(onClick = onEdit, enabled = !busy, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit Question", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, enabled = !busy, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete Question", tint = ErrorCrimson, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Text(
                text = question.prompt,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Answer: ${question.correctAnswer.ifBlank { question.options.getOrNull(question.correctIndex).orEmpty() }}",
                style = MaterialTheme.typography.labelSmall,
                color = VerifiedEmerald,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuestionEditorDialog(
    existing: TextbookQuestion?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        standard: Int,
        subject: String,
        difficulty: String,
        prompt: String,
        correctAnswer: String,
        wrongAnswers: List<String>,
        explanation: String
    ) -> Unit
) {
    val existingWrongs = remember(existing) {
        if (existing == null) listOf("", "", "")
        else if (existing.wrongAnswers.size >= 3) existing.wrongAnswers.take(3)
        else {
            val ans = existing.correctAnswer.ifBlank { existing.options.getOrNull(existing.correctIndex).orEmpty() }
            val derived = existing.options.filter { it != ans }
            List(3) { idx -> derived.getOrElse(idx) { "" } }
        }
    }
    var standard by remember(existing) { mutableIntStateOf(existing?.standard ?: 10) }
    var subject by remember(existing) { mutableStateOf(existing?.subject ?: "அறிவியல்") }
    var difficulty by remember(existing) { mutableStateOf(existing?.difficulty ?: "நடுத்தரம்") }
    var prompt by remember(existing) { mutableStateOf(existing?.prompt.orEmpty()) }
    var correctAnswer by remember(existing) {
        mutableStateOf(
            existing?.correctAnswer?.ifBlank { existing.options.getOrNull(existing.correctIndex).orEmpty() }.orEmpty()
        )
    }
    var wrong1 by remember(existing) { mutableStateOf(existingWrongs[0]) }
    var wrong2 by remember(existing) { mutableStateOf(existingWrongs[1]) }
    var wrong3 by remember(existing) { mutableStateOf(existingWrongs[2]) }
    var explanation by remember(existing) { mutableStateOf(existing?.explanation.orEmpty()) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(
                text = if (existing == null) "Add Question • புதிய வினா" else "Edit Question • வினா திருத்தம்",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Standard • வகுப்பு (6–12)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((6..12).toList()) { std ->
                        FilterChip(
                            selected = standard == std,
                            onClick = { standard = std },
                            label = { Text("$std") }
                        )
                    }
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject • பாடம்") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("எளிது", "நடுத்தரம்", "கடினம்").forEach { diff ->
                        FilterChip(
                            selected = difficulty == diff,
                            onClick = { difficulty = diff },
                            label = { Text(diff) }
                        )
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Question Prompt • வினா") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = correctAnswer,
                    onValueChange = { correctAnswer = it },
                    label = { Text("Correct Answer • சரியான விடை") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = wrong1,
                    onValueChange = { wrong1 = it },
                    label = { Text("Wrong Option 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = wrong2,
                    onValueChange = { wrong2 = it },
                    label = { Text("Wrong Option 2") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = wrong3,
                    onValueChange = { wrong3 = it },
                    label = { Text("Wrong Option 3") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    label = { Text("Explanation • விளக்கம்") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (localError != null) {
                    Text(
                        text = localError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val wrongs = listOf(wrong1.trim(), wrong2.trim(), wrong3.trim())
                    when {
                        subject.trim().length < 2 -> localError = "Subject is required."
                        prompt.trim().length < 5 -> localError = "Question prompt must be at least 5 characters."
                        correctAnswer.trim().isEmpty() -> localError = "Correct answer is required."
                        wrongs.any { it.isEmpty() } -> localError = "All 3 wrong options are required."
                        wrongs.any { it.equals(correctAnswer.trim(), ignoreCase = true) } || wrongs.distinct().size != 3 ->
                            localError = "All 4 options must be distinct."
                        explanation.trim().length < 3 -> localError = "Explanation is required."
                        else -> {
                            localError = null
                            onSave(standard, subject.trim(), difficulty, prompt.trim(), correctAnswer.trim(), wrongs, explanation.trim())
                        }
                    }
                },
                enabled = !busy
            ) {
                Text(if (busy) "Saving…" else "Save Question")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        }
    )
}
