package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StudentProfile
import com.example.data.TournamentSettings
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.VerifiedEmerald

@Composable
internal fun CreateOrCloneDuplicateUserDialog(
    cloneSource: StudentProfile?,
    upcomingDateKey: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        startingPoints: Long,
        clonedFromUid: String?,
        enrollInUpcomingLobby: Boolean
    ) -> Unit
) {
    var name by remember(cloneSource?.uid) {
        mutableStateOf(
            if (cloneSource != null) "${cloneSource.displayName.take(65)} (2)" else ""
        )
    }
    var school by remember(cloneSource?.uid) {
        mutableStateOf(cloneSource?.schoolName ?: "அரசு மேல்நிலைப் பள்ளி, சென்னை")
    }
    var grade by remember(cloneSource?.uid) {
        mutableStateOf(cloneSource?.gradeLevel ?: "வகுப்பு 10")
    }
    var pointsText by remember(cloneSource?.uid) {
        mutableStateOf((cloneSource?.rewardPoints ?: 50L).toString())
    }
    var enrollInLobby by remember(cloneSource?.uid) { mutableStateOf(true) }

    val parsedPoints = pointsText.trim().toLongOrNull()?.coerceIn(0L, 1_000_000L) ?: 50L
    val isValid = name.trim().length >= 2 && school.trim().length >= 2

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Filled.PersonAdd,
                contentDescription = null,
                tint = ArenaNavyDeep,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = if (cloneSource != null) {
                    "Clone as Managed User • நகல் மாணவர்"
                } else {
                    "Create Duplicate User • புதிய நிர்வாக கணக்கு"
                },
                style = MaterialTheme.typography.titleMedium,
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
                if (cloneSource != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Cloning from: ${cloneSource.displayName} (${cloneSource.schoolName})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Student Name • மாணவர் பெயர்") },
                    placeholder = { Text("e.g., காவ்யா சுப்பிரமணியன்") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_dup_name_input")
                )

                OutlinedTextField(
                    value = school,
                    onValueChange = { school = it.take(120) },
                    label = { Text("School / College • பள்ளி") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_dup_school_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = grade,
                        onValueChange = { grade = it.take(40) },
                        label = { Text("Grade / Level • வகுப்பு") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("admin_dup_grade_input")
                    )
                    OutlinedTextField(
                        value = pointsText,
                        onValueChange = { pointsText = it.filter(Char::isDigit).take(7) },
                        label = { Text("Points") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("admin_dup_points_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add to 8:00 PM Lobby",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Auto-enroll in $upcomingDateKey tournament",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enrollInLobby,
                        onCheckedChange = { enrollInLobby = it },
                        modifier = Modifier.testTag("admin_dup_enroll_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        name,
                        school,
                        grade,
                        parsedPoints,
                        cloneSource?.uid,
                        enrollInLobby
                    )
                },
                enabled = !busy && isValid,
                colors = ButtonDefaults.buttonColors(containerColor = ArenaNavyDeep, contentColor = Color.White),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_dup_create_confirm")
            ) {
                Text(if (cloneSource != null) "Clone User" else "Create User", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun BulkGenerateDuplicatesDialog(
    upcomingDateKey: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (
        count: Int,
        gradeLevel: String,
        startingPoints: Long,
        enrollInUpcomingLobby: Boolean
    ) -> Unit
) {
    val countOptions = listOf(3, 5, 10, 15)
    var selectedCount by remember { mutableIntStateOf(5) }
    var grade by remember { mutableStateOf("வகுப்பு 10") }
    var pointsText by remember { mutableStateOf("50") }
    var enrollInLobby by remember { mutableStateOf(true) }

    val parsedPoints = pointsText.trim().toLongOrNull()?.coerceIn(0L, 1_000_000L) ?: 50L

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Filled.GroupAdd,
                contentDescription = null,
                tint = ArenaNavyDeep,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Bulk Generate Users • மொத்தமாக உருவாக்கு",
                style = MaterialTheme.typography.titleMedium,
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
                Text(
                    text = "Creates authentic Tamil Nadu student profiles flagged as admin-managed in Firestore (visible as regular participants in public lobby & leaderboards).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Number of Duplicate Users",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(countOptions) { count ->
                        FilterChip(
                            selected = selectedCount == count,
                            onClick = { selectedCount = count },
                            label = { Text("$count Users", fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArenaNavyDeep,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("admin_bulk_count_$count")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = grade,
                        onValueChange = { grade = it.take(40) },
                        label = { Text("Grade / Class") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = pointsText,
                        onValueChange = { pointsText = it.filter(Char::isDigit).take(7) },
                        label = { Text("Start Pts") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enroll All in 8:00 PM Lobby",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tournament date: $upcomingDateKey",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enrollInLobby,
                        onCheckedChange = { enrollInLobby = it },
                        modifier = Modifier.testTag("admin_bulk_enroll_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onGenerate(
                        selectedCount,
                        grade,
                        parsedPoints,
                        enrollInLobby
                    )
                },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = ArenaNavyDeep, contentColor = Color.White),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_bulk_generate_confirm")
            ) {
                Text("Generate $selectedCount Users", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun ManageDuplicateTournamentDialog(
    student: StudentProfile,
    settings: TournamentSettings,
    upcomingDateKey: String,
    isEnrolledInLobby: Boolean,
    busy: Boolean,
    onDismiss: () -> Unit,
    onEnrollLobby: () -> Unit,
    onRemoveFromLobby: () -> Unit,
    onSubmitScore: (
        correctCount: Int,
        wrongCount: Int,
        durationSeconds: Int,
        rank: Int,
        pointsEarned: Long
    ) -> Unit
) {
    var mode by remember(student.uid) { mutableIntStateOf(0) } // 0 = Lobby, 1 = Post Score
    val totalQ = settings.totalQuestions.coerceIn(5, 50)
    val maxSeconds = (settings.timeLimitMinutes.coerceIn(5, 30) * 60)

    var correctText by remember(student.uid) { mutableStateOf((totalQ - 3).coerceAtLeast(1).toString()) }
    var wrongText by remember(student.uid) { mutableStateOf("2") }
    var durationSecText by remember(student.uid) { mutableStateOf("240") }
    var rankText by remember(student.uid) { mutableStateOf("5") }
    var selectedPointsTier by remember(student.uid) { mutableLongStateOf(50L) }

    val correct = (correctText.toIntOrNull() ?: 0).coerceIn(0, totalQ)
    val wrong = (wrongText.toIntOrNull() ?: 0).coerceIn(0, totalQ - correct)
    val unanswered = (totalQ - correct - wrong).coerceAtLeast(0)
    val netScore = correct - (wrong * 0.25)
    val passed = netScore >= settings.passMark
    val durationSec = (durationSecText.toIntOrNull() ?: 180).coerceIn(5, maxSeconds)
    val rank = (rankText.toIntOrNull() ?: 1).coerceIn(1, 1000)
    val effectivePoints = if (passed) selectedPointsTier else 0L

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = PodiumGold,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Tournament Control • போட்டி கட்டுப்பாடு",
                style = MaterialTheme.typography.titleMedium,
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
                Text(
                    text = "${student.displayName} • ${student.schoolName}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Upcoming Tournament: $upcomingDateKey (${settings.formattedStartTimeIst()})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = ArenaNavyDeep,
                            activeContentColor = Color.White
                        ),
                        label = { Text("8:00 PM Lobby", style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("admin_dup_mode_lobby")
                    )
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = ArenaNavyDeep,
                            activeContentColor = Color.White
                        ),
                        label = { Text("Post Score", style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("admin_dup_mode_score")
                    )
                }

                if (mode == 0) {
                    Surface(
                        color = if (isEnrolledInLobby) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (isEnrolledInLobby) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isEnrolledInLobby) {
                                    "Currently registered in the $upcomingDateKey 8:00 PM Tournament Lobby."
                                } else {
                                    "Not yet registered in the $upcomingDateKey Tournament Lobby."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    // Controlled Tournament Score Entry
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = correctText,
                            onValueChange = { correctText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Correct (/$totalQ)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_dup_score_correct")
                        )
                        OutlinedTextField(
                            value = wrongText,
                            onValueChange = { wrongText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Wrong (-0.25)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_dup_score_wrong")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = durationSecText,
                            onValueChange = { durationSecText = it.filter(Char::isDigit).take(4) },
                            label = { Text("Time (sec)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = rankText,
                            onValueChange = { rankText = it.filter(Char::isDigit).take(4) },
                            label = { Text("Rank") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        color = if (passed) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Net Score: $netScore / $totalQ",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Skipped: $unanswered • Pass Mark: ${settings.passMark}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            AdminStatusPill(
                                text = if (passed) "PASS +$effectivePoints pts" else "FAIL 0 pts",
                                color = if (passed) VerifiedEmerald else ErrorCrimson
                            )
                        }
                    }

                    if (passed) {
                        Text(
                            text = "Rank-Tier Points to Credit (Daily + Monthly Top 100)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(50L, 20L, 10L, 5L)) { pts ->
                                FilterChip(
                                    selected = selectedPointsTier == pts,
                                    onClick = { selectedPointsTier = pts },
                                    label = { Text("+$pts pts", fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VerifiedEmerald,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (mode == 0) {
                if (isEnrolledInLobby) {
                    OutlinedButton(
                        onClick = onRemoveFromLobby,
                        enabled = !busy,
                        border = BorderStroke(1.dp, ErrorCrimson),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_dup_remove_lobby_confirm")
                    ) {
                        Text("Remove from Lobby", color = ErrorCrimson, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onEnrollLobby,
                        enabled = !busy && !student.banned,
                        colors = ButtonDefaults.buttonColors(containerColor = ArenaNavyDeep, contentColor = Color.White),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_dup_join_lobby_confirm")
                    ) {
                        Text("Add to 8:00 PM Lobby", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Button(
                    onClick = { onSubmitScore(correct, wrong, durationSec, rank, effectivePoints) },
                    enabled = !busy && !student.banned,
                    colors = ButtonDefaults.buttonColors(containerColor = ArenaNavyDeep, contentColor = Color.White),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_dup_post_score_confirm")
                ) {
                    Text("Post Live Score", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
internal fun BulkEnrollManagedLobbyDialog(
    availableManagedStudents: List<StudentProfile>,
    upcomingDateKey: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onEnrollSelected: (List<StudentProfile>) -> Unit
) {
    var selectedUids by remember(availableManagedStudents) {
        mutableStateOf(availableManagedStudents.map { it.uid }.toSet())
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(
                text = "Add Managed Users to Lobby • போட்டியில் சேர்",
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
                Text(
                    text = "Upcoming 8:00 PM Tournament ($upcomingDateKey)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (availableManagedStudents.isEmpty()) {
                    Text(
                        text = "All active admin-managed duplicate users are already enrolled in this tournament lobby. Create or bulk-generate more in the Users tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedUids.size} of ${availableManagedStudents.size} selected",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = {
                                selectedUids = if (selectedUids.size == availableManagedStudents.size) {
                                    emptySet()
                                } else {
                                    availableManagedStudents.map { it.uid }.toSet()
                                }
                            }
                        ) {
                            Text(if (selectedUids.size == availableManagedStudents.size) "Clear All" else "Select All")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    availableManagedStudents.forEach { student ->
                        val checked = student.uid in selectedUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedUids = if (checked) selectedUids - student.uid else selectedUids + student.uid
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedUids = if (isChecked) selectedUids + student.uid else selectedUids - student.uid
                                }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${student.schoolName} • ${student.gradeLevel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = availableManagedStudents.filter { it.uid in selectedUids }
                    onEnrollSelected(chosen)
                },
                enabled = !busy && selectedUids.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = ArenaNavyDeep, contentColor = Color.White),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_bulk_enroll_confirm")
            ) {
                Text("Enroll (${selectedUids.size})", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun ConfirmDeleteDuplicateDialog(
    student: StudentProfile,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = null,
                tint = ErrorCrimson,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Delete Duplicate User • கணக்கை நீக்கு",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "Permanently remove admin-managed account ${student.displayName} (${student.schoolName}) and any upcoming tournament lobby registration? An audit log entry will be recorded.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson, contentColor = Color.White),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_dup_delete_confirm")
            ) {
                Text("Delete User", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
