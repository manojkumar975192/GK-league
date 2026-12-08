package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.StudentProfile
import com.example.data.TournamentSettings
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.UiState

private enum class StudentFilter(val label: String) {
    ALL("All • அனைத்தும்"),
    MANAGED("Managed • நகல்"),
    BANNED("Banned")
}

private sealed interface ActiveUserDialog {
    data class EditProfile(val student: StudentProfile) : ActiveUserDialog
    data class AdjustPoints(val student: StudentProfile) : ActiveUserDialog
    data class ToggleBan(val student: StudentProfile) : ActiveUserDialog
    data class CreateOrCloneDuplicate(val cloneSource: StudentProfile?) : ActiveUserDialog
    data object BulkGenerateDuplicates : ActiveUserDialog
    data class ManageDuplicateTournament(val student: StudentProfile) : ActiveUserDialog
    data class ConfirmDeleteDuplicate(val student: StudentProfile) : ActiveUserDialog
}

@Composable
fun AdminUsersTab(
    studentsState: UiState<List<StudentProfile>>,
    currentAdminUid: String,
    upcomingDateKey: String,
    tournamentSettings: TournamentSettings,
    enrolledLobbyUids: Set<String>,
    busy: Boolean,
    onRetry: () -> Unit,
    onEditProfile: (
        uid: String,
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        reason: String?,
        onDone: () -> Unit
    ) -> Unit,
    onAdjustPoints: (
        uid: String,
        pointsDelta: Long,
        reason: String,
        onDone: () -> Unit
    ) -> Unit,
    onToggleBan: (
        uid: String,
        banned: Boolean,
        reason: String?,
        onDone: () -> Unit
    ) -> Unit,
    onCreateDuplicate: (
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        startingPoints: Long,
        clonedFromUid: String?,
        enrollInUpcomingLobby: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onBulkGenerateDuplicates: (
        count: Int,
        gradeLevel: String,
        startingPoints: Long,
        enrollInUpcomingLobby: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteDuplicate: (student: StudentProfile, onDone: () -> Unit) -> Unit,
    onEnrollDuplicateLobby: (student: StudentProfile, onDone: () -> Unit) -> Unit,
    onRemoveDuplicateLobby: (registrationId: String) -> Unit,
    onSubmitDuplicateScore: (
        student: StudentProfile,
        correctCount: Int,
        wrongCount: Int,
        durationSeconds: Int,
        rank: Int,
        pointsEarned: Long,
        onDone: () -> Unit
    ) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(StudentFilter.ALL) }
    var activeDialog by remember { mutableStateOf<ActiveUserDialog?>(null) }

    val allStudents = (studentsState as? UiState.Success)?.data.orEmpty()
    val filterCounts = remember(allStudents) {
        mapOf(
            StudentFilter.ALL to allStudents.size,
            StudentFilter.MANAGED to allStudents.count { it.managedByAdmin },
            StudentFilter.BANNED to allStudents.count { it.banned }
        )
    }

    val filteredStudents = remember(allStudents, searchQuery, filter) {
        val q = searchQuery.trim()
        allStudents.filter { s ->
            val matchesFilter = when (filter) {
                StudentFilter.ALL -> true
                StudentFilter.MANAGED -> s.managedByAdmin
                StudentFilter.BANNED -> s.banned
            }
            val matchesQuery = q.isEmpty() ||
                s.displayName.contains(q, ignoreCase = true) ||
                s.schoolName.contains(q, ignoreCase = true) ||
                s.uid.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_users_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search name, school or UID • மாணவரைத் தேடு") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_users_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { activeDialog = ActiveUserDialog.CreateOrCloneDuplicate(cloneSource = null) },
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_create_duplicate_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "+ Single User",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { activeDialog = ActiveUserDialog.BulkGenerateDuplicates },
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ArenaNavyDeep),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_bulk_duplicates_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.GroupAdd,
                        contentDescription = null,
                        tint = ArenaNavyDeep,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Bulk Generate",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ArenaNavyDeep,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StudentFilter.entries) { item ->
                    val count = filterCounts[item] ?: 0
                    FilterChip(
                        selected = filter == item,
                        onClick = { filter = item },
                        label = {
                            Text(
                                text = "${item.label} ($count)",
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArenaNavyDeep,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("admin_users_filter_${item.name.lowercase()}")
                    )
                }
            }
        }

        when (studentsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = studentsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArenaNavyDeep,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            is UiState.Success -> {
                if (filteredStudents.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No matching student profiles found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(filteredStudents, key = { it.uid.ifBlank { it.docId } }) { student ->
                        AdminStudentCard(
                            student = student,
                            isCurrentAdmin = student.uid == currentAdminUid,
                            isEnrolledInLobby = student.uid in enrolledLobbyUids,
                            busy = busy,
                            onEditProfile = { activeDialog = ActiveUserDialog.EditProfile(student) },
                            onAdjustPoints = { activeDialog = ActiveUserDialog.AdjustPoints(student) },
                            onToggleBan = { activeDialog = ActiveUserDialog.ToggleBan(student) },
                            onClone = { activeDialog = ActiveUserDialog.CreateOrCloneDuplicate(cloneSource = student) },
                            onManageTournament = { activeDialog = ActiveUserDialog.ManageDuplicateTournament(student) },
                            onDeleteDuplicate = { activeDialog = ActiveUserDialog.ConfirmDeleteDuplicate(student) }
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    when (val dialog = activeDialog) {
        is ActiveUserDialog.EditProfile -> {
            EditStudentProfileDialog(
                student = dialog.student,
                busy = busy,
                onDismiss = { activeDialog = null },
                onSave = { name, school, grade, reason ->
                    onEditProfile(
                        dialog.student.uid,
                        name,
                        school,
                        grade,
                        reason
                    ) { activeDialog = null }
                }
            )
        }

        is ActiveUserDialog.AdjustPoints -> {
            AdjustStudentPointsDialog(
                student = dialog.student,
                busy = busy,
                onDismiss = { activeDialog = null },
                onConfirm = { delta, reason ->
                    onAdjustPoints(dialog.student.uid, delta, reason) { activeDialog = null }
                }
            )
        }

        is ActiveUserDialog.ToggleBan -> {
            ToggleStudentBanDialog(
                student = dialog.student,
                busy = busy,
                onDismiss = { activeDialog = null },
                onConfirm = { banned, reason ->
                    onToggleBan(dialog.student.uid, banned, reason) { activeDialog = null }
                }
            )
        }

        is ActiveUserDialog.CreateOrCloneDuplicate -> {
            CreateOrCloneDuplicateUserDialog(
                cloneSource = dialog.cloneSource,
                upcomingDateKey = upcomingDateKey,
                busy = busy,
                onDismiss = { activeDialog = null },
                onCreate = { name, school, grade, points, clonedFromUid, enroll ->
                    onCreateDuplicate(
                        name,
                        school,
                        grade,
                        points,
                        clonedFromUid,
                        enroll
                    ) { activeDialog = null }
                }
            )
        }

        is ActiveUserDialog.BulkGenerateDuplicates -> {
            BulkGenerateDuplicatesDialog(
                upcomingDateKey = upcomingDateKey,
                busy = busy,
                onDismiss = { activeDialog = null },
                onGenerate = { count, grade, points, enroll ->
                    onBulkGenerateDuplicates(count, grade, points, enroll) {
                        activeDialog = null
                    }
                }
            )
        }

        is ActiveUserDialog.ManageDuplicateTournament -> {
            val regId = "${upcomingDateKey}_${dialog.student.uid}"
            ManageDuplicateTournamentDialog(
                student = dialog.student,
                settings = tournamentSettings,
                upcomingDateKey = upcomingDateKey,
                isEnrolledInLobby = dialog.student.uid in enrolledLobbyUids,
                busy = busy,
                onDismiss = { activeDialog = null },
                onEnrollLobby = {
                    onEnrollDuplicateLobby(dialog.student) { activeDialog = null }
                },
                onRemoveFromLobby = {
                    onRemoveDuplicateLobby(regId)
                    activeDialog = null
                },
                onSubmitScore = { correct, wrong, durationSec, rank, pointsEarned ->
                    onSubmitDuplicateScore(
                        dialog.student,
                        correct,
                        wrong,
                        durationSec,
                        rank,
                        pointsEarned
                    ) { activeDialog = null }
                }
            )
        }

        is ActiveUserDialog.ConfirmDeleteDuplicate -> {
            ConfirmDeleteDuplicateDialog(
                student = dialog.student,
                busy = busy,
                onDismiss = { activeDialog = null },
                onConfirmDelete = {
                    onDeleteDuplicate(dialog.student) { activeDialog = null }
                }
            )
        }

        null -> Unit
    }
}

@Composable
private fun AdminStudentCard(
    student: StudentProfile,
    isCurrentAdmin: Boolean,
    isEnrolledInLobby: Boolean,
    busy: Boolean,
    onEditProfile: () -> Unit,
    onAdjustPoints: () -> Unit,
    onToggleBan: () -> Unit,
    onClone: () -> Unit,
    onManageTournament: () -> Unit,
    onDeleteDuplicate: () -> Unit
) {
    val initial = student.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
    val borderColor = if (student.banned) ErrorCrimson else MaterialTheme.colorScheme.outlineVariant

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_student_card_${student.uid}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (student.banned) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (student.banned) ErrorCrimson else MaterialTheme.colorScheme.onPrimaryContainer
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
                            text = student.displayName.ifBlank { "Unnamed Student" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isCurrentAdmin) {
                            Surface(
                                color = ArenaNavyDeep.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "YOU",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ArenaNavyDeep,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${student.schoolName} • ${student.gradeLevel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "UID: ${student.uid.take(12)}…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = ArenaNavyDeep,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${student.rewardPoints} pts",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ArenaNavyDeep
                        )
                    }
                }
            }

            // Status Badges Row
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (student.managedByAdmin) {
                    item {
                        AdminStatusPill(
                            text = "ADMIN MANAGED",
                            color = ArenaNavyDeep
                        )
                    }
                }
                if (isEnrolledInLobby) {
                    item {
                        AdminStatusPill(
                            text = "IN 8 PM LOBBY",
                            color = VerifiedEmerald
                        )
                    }
                }
                if (student.banned) {
                    item {
                        StudentStatusPill(
                            label = "BANNED",
                            icon = Icons.Filled.Block,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = ErrorCrimson
                        )
                    }
                }
                item {
                    Text(
                        text = "Exams: ${student.tournamentsCompleted} • Practice: ${student.practiceTournamentsCompleted}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (student.banned && !student.banReason.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Ban Reason: ${student.banReason}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Dedicated Admin CRUD Quick Controls (>= 48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEditProfile,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_edit_profile_${student.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Profile", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                Button(
                    onClick = onAdjustPoints,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_adjust_points_${student.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Stars,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Points", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = onToggleBan,
                    enabled = !busy && !isCurrentAdmin,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (student.banned) VerifiedEmerald else ErrorCrimson.copy(alpha = 0.75f)
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_toggle_ban_${student.uid}")
                ) {
                    Icon(
                        imageVector = if (student.banned) Icons.Filled.CheckCircle else Icons.Filled.Block,
                        contentDescription = null,
                        tint = if (student.banned) VerifiedEmerald else ErrorCrimson,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (student.banned) "Unban" else "Ban",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (student.banned) VerifiedEmerald else ErrorCrimson,
                        maxLines = 1
                    )
                }
            }

            // Duplicate / Clone & Managed Tournament Control Row (>= 48dp touch targets)
            if (student.managedByAdmin) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onManageTournament,
                        enabled = !busy && !student.banned,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VerifiedEmerald,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_dup_tournament_${student.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Tournament",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onClone,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_clone_student_${student.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Clone Student",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Clone",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onDeleteDuplicate,
                        enabled = !busy,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.75f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_dup_delete_${student.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete Duplicate User",
                            tint = ErrorCrimson,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ErrorCrimson,
                            maxLines = 1
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onClone,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ArenaNavyDeep.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_clone_student_${student.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        tint = ArenaNavyDeep,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Clone as Managed User • நகல் உருவாக்கு",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = ArenaNavyDeep
                    )
                }
            }
        }
    }
}

@Composable
private fun StudentStatusPill(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

@Composable
internal fun AdminStatusPill(
    text: String,
    color: Color
) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
internal fun AdminErrorCard(
    message: String,
    onRetry: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArenaNavyDeep,
                    contentColor = Color.White
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Retry")
            }
        }
    }
}

