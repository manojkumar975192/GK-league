package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.data.StudentProfile
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.VerifiedEmerald

@Composable
internal fun EditStudentProfileDialog(
    student: StudentProfile,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        reason: String?
    ) -> Unit
) {
    var name by remember(student.uid) { mutableStateOf(student.displayName) }
    var school by remember(student.uid) { mutableStateOf(student.schoolName) }
    var grade by remember(student.uid) { mutableStateOf(student.gradeLevel) }
    var reason by remember(student.uid) { mutableStateOf("") }

    val isValid = name.trim().length >= 2 && school.trim().length >= 2

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(
                text = "Edit Student Profile • சுயவிவரம் திருத்து",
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
                    text = "UID: ${student.uid}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Student Name • பெயர்") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_edit_name_input")
                )

                OutlinedTextField(
                    value = school,
                    onValueChange = { school = it.take(120) },
                    label = { Text("School / College • பள்ளி") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_edit_school_input")
                )

                OutlinedTextField(
                    value = grade,
                    onValueChange = { grade = it.take(40) },
                    label = { Text("Grade / Level • வகுப்பு") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_edit_grade_input")
                )

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(240) },
                    label = { Text("Audit Note (Optional) • குறிப்பு") },
                    placeholder = { Text("e.g., Corrected spelling of school name") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_edit_reason_input")
                )

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = null,
                            tint = ArenaNavyDeep,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Monthly Top 100 display info & Admin Audit Log update automatically.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, school, grade, reason.ifBlank { null }) },
                enabled = !busy && isValid,
                colors = ButtonDefaults.buttonColors(containerColor = ArenaNavyDeep, contentColor = Color.White),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_save_profile_button")
            ) {
                Text("Save Profile", fontWeight = FontWeight.Bold)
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
internal fun AdjustStudentPointsDialog(
    student: StudentProfile,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (pointsDelta: Long, reason: String) -> Unit
) {
    var deltaInput by remember(student.uid) { mutableStateOf("") }
    var reason by remember(student.uid) { mutableStateOf("") }

    val parsedDelta = deltaInput.trim().toLongOrNull() ?: 0L
    val projectedBalance = (student.rewardPoints + parsedDelta).coerceIn(0L, 1_000_000L)
    val canSubmit = parsedDelta != 0L && reason.trim().length >= 2

    val quickDeltas = listOf(-100L, -50L, -25L, 10L, 25L, 50L, 100L)

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(
                text = "Adjust Points • புள்ளிகள் சரிசெய்",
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
                    fontWeight = FontWeight.SemiBold
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Current Balance",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${student.rewardPoints} pts",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Projected New Balance",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$projectedBalance pts",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    parsedDelta > 0 -> VerifiedEmerald
                                    parsedDelta < 0 -> ErrorCrimson
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }

                Text(
                    text = "Quick Adjustment • விரைவு மாற்றம்",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickDeltas) { delta ->
                        val label = if (delta > 0) "+$delta" else "$delta"
                        FilterChip(
                            selected = parsedDelta == delta,
                            onClick = { deltaInput = label },
                            label = { Text(label, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (delta > 0) VerifiedEmerald else ErrorCrimson,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("admin_points_chip_$delta")
                        )
                    }
                }

                OutlinedTextField(
                    value = deltaInput,
                    onValueChange = { raw ->
                        val cleaned = raw.filterIndexed { idx, ch ->
                            ch.isDigit() || ((ch == '-' || ch == '+') && idx == 0)
                        }.take(8)
                        deltaInput = cleaned
                    },
                    label = { Text("Signed Points Delta (e.g. +50 or -25)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_points_delta_input")
                )

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(240) },
                    label = { Text("Audit Reason (Required) • காரணம்") },
                    placeholder = { Text("e.g., Tie-breaker bonus / Penalty deduction") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_points_reason_input")
                )

                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = null,
                            tint = VerifiedEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Atomically updates wallet points, syncs Monthly Top 100 score, and writes an immutable Audit Log.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(parsedDelta, reason) },
                enabled = !busy && canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (parsedDelta < 0) ErrorCrimson else ArenaNavyDeep,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_confirm_points_button")
            ) {
                Text("Apply Points", fontWeight = FontWeight.Bold)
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
internal fun ToggleStudentBanDialog(
    student: StudentProfile,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (banned: Boolean, reason: String?) -> Unit
) {
    val targetBanned = !student.banned
    var reason by remember(student.uid) { mutableStateOf(student.banReason.orEmpty()) }
    val canConfirm = !targetBanned || reason.trim().length >= 3

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = {
            Icon(
                imageVector = if (targetBanned) Icons.Filled.Block else Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = if (targetBanned) ErrorCrimson else VerifiedEmerald,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (targetBanned) {
                    "Ban Student Account • கணக்கை தடைசெய்"
                } else {
                    "Lift Account Ban • தடையை நீக்கு"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (targetBanned) {
                        "Banning ${student.displayName} immediately locks their app with a suspension screen and blocks all tournament, practice, lobby, chat, and reward writes in Firestore."
                    } else {
                        "Restore full access for ${student.displayName} (${student.schoolName})? Their suspension reason and lock screen will be cleared immediately."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (targetBanned) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(240) },
                        label = { Text("Ban Reason (Shown to Student) • தடைக் காரணம்") },
                        placeholder = { Text("e.g., Fair-play violation") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_ban_reason_input")
                    )
                } else if (!student.banReason.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Previous Ban Reason: ${student.banReason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(targetBanned, if (targetBanned) reason.trim() else null) },
                enabled = !busy && canConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (targetBanned) ErrorCrimson else VerifiedEmerald,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_confirm_ban_button")
            ) {
                Text(
                    text = if (targetBanned) "Confirm Ban" else "Unban Student",
                    fontWeight = FontWeight.Bold
                )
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
