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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdminAuditLog
import com.example.data.AdminRepository
import com.example.data.AdminUser
import com.example.data.LeagueTimeUtils
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.UiState

private enum class AuditFilter(val label: String) {
    ALL("All • அனைத்தும்"),
    SECURITY("Security"),
    STREAK("Streaks"),
    DIRECTORY("Directory"),
    CONFIG("Announcements & Exams"),
    POINTS("Points"),
    PROFILE("Profile"),
    MANAGED("Managed & Lobby"),
    BAN("Ban / Unban"),
    ADMINS("Admins")
}

@Composable
fun AdminAuditTab(
    auditLogsState: UiState<List<AdminAuditLog>>,
    onRetry: () -> Unit
) {
    var filter by rememberSaveable { mutableStateOf(AuditFilter.ALL) }
    val allLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()
    val filteredLogs = remember(allLogs, filter) {
        allLogs.filter { log ->
            when (filter) {
                AuditFilter.ALL -> true
                AuditFilter.SECURITY -> log.actionType in setOf("review_security_alert", "dismiss_security_alert")
                AuditFilter.STREAK -> log.actionType in setOf("edit_streak", "update_streak_settings")
                AuditFilter.DIRECTORY -> log.actionType in setOf(
                    "save_institution",
                    "verify_institution",
                    "delete_institution"
                )
                AuditFilter.CONFIG -> log.actionType in setOf(
                    "update_announcement",
                    "save_paid_tournament",
                    "cancel_paid_tournament",
                    "edit_leaderboard_entry"
                )
                AuditFilter.MANAGED -> log.actionType in setOf(
                    "create_duplicate_user",
                    "bulk_create_duplicates",
                    "delete_duplicate_user",
                    "enroll_duplicate_lobby",
                    "submit_duplicate_score"
                )
                AuditFilter.POINTS -> log.actionType == "adjust_points"
                AuditFilter.PROFILE -> log.actionType == "edit_profile"
                AuditFilter.BAN -> log.actionType == "ban_student" || log.actionType == "unban_student"
                AuditFilter.ADMINS -> log.actionType == "add_admin" || log.actionType == "remove_admin"
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_audit_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AuditFilter.entries) { item ->
                    FilterChip(
                        selected = filter == item,
                        onClick = { filter = item },
                        label = { Text(item.label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArenaNavyDeep,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("admin_audit_filter_${item.name.lowercase()}")
                    )
                }
            }
        }

        when (auditLogsState) {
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
                                text = auditLogsState.message,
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
                if (filteredLogs.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "No audit log records yet.",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Profile edits, point adjustments, duplicate user actions, and account bans are recorded here immutably.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredLogs, key = { it.logId.ifBlank { it.docId } }) { log ->
                        AdminAuditLogCard(log = log)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun AdminAuditLogCard(log: AdminAuditLog) {
    val (actionLabel, actionIcon, accentColor) = when (log.actionType) {
        "adjust_points" -> Triple(
            "POINTS",
            Icons.Filled.Stars,
            if (log.pointsDelta < 0) ErrorCrimson else VerifiedEmerald
        )
        "edit_profile" -> Triple("PROFILE", Icons.Filled.Edit, ArenaNavyDeep)
        "verify_id" -> Triple("VERIFY ID", Icons.Filled.VerifiedUser, VerifiedEmerald)
        "ban_student" -> Triple("BAN", Icons.Filled.Block, ErrorCrimson)
        "unban_student" -> Triple("UNBAN", Icons.Filled.CheckCircle, VerifiedEmerald)
        "create_duplicate_user" -> Triple("DUPLICATE USER", Icons.Filled.PersonAdd, ArenaNavyDeep)
        "bulk_create_duplicates" -> Triple("BULK DUPLICATES", Icons.Filled.GroupAdd, ArenaNavyDeep)
        "delete_duplicate_user" -> Triple("DELETE DUP", Icons.Filled.Delete, ErrorCrimson)
        "enroll_duplicate_lobby" -> Triple("LOBBY ENROLL", Icons.Filled.Groups, VerifiedEmerald)
        "submit_duplicate_score" -> Triple("TOURNAMENT SCORE", Icons.Filled.EmojiEvents, PodiumGold)
        "edit_leaderboard_entry" -> Triple("LEADERBOARD EDIT", Icons.Filled.EmojiEvents, ArenaNavyDeep)
        "save_paid_tournament" -> Triple("PAID EXAM", Icons.Filled.EmojiEvents, ArenaNavyDeep)
        "cancel_paid_tournament" -> Triple("CANCEL EXAM", Icons.Filled.Block, ErrorCrimson)
        "edit_streak" -> Triple("STREAK EDIT", Icons.Filled.LocalFireDepartment, PodiumGold)
        "update_streak_settings" -> Triple("STREAK RULES", Icons.Filled.LocalFireDepartment, ArenaNavyDeep)
        "update_announcement" -> Triple("ANNOUNCEMENT", Icons.Filled.Campaign, ArenaNavyDeep)
        "save_institution" -> Triple("TN DIRECTORY", Icons.Filled.AccountBalance, ArenaNavyDeep)
        "verify_institution" -> Triple("VERIFY INST", Icons.Filled.Verified, VerifiedEmerald)
        "delete_institution" -> Triple("DELETE INST", Icons.Filled.Delete, ErrorCrimson)
        "review_security_alert" -> Triple("SECURITY REVIEW", Icons.Filled.Security, VerifiedEmerald)
        "dismiss_security_alert" -> Triple("SECURITY DISMISS", Icons.Filled.Security, ArenaNavyDeep)
        else -> Triple("ADMIN ROLE", Icons.Filled.AdminPanelSettings, ArenaNavyDeep)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_audit_card_${log.logId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AuditBadge(label = actionLabel, icon = actionIcon, accent = accentColor)
                    if (log.pointsDelta != 0L) {
                        val deltaText = if (log.pointsDelta > 0) "+${log.pointsDelta} pts" else "${log.pointsDelta} pts"
                        Surface(
                            color = accentColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = deltaText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (log.monthlySynced) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = null,
                                    tint = ArenaNavyDeep,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "Top 100 Synced",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ArenaNavyDeep
                                )
                            }
                        }
                    }
                }

                Text(
                    text = LeagueTimeUtils.formatAuditDateTime(log.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = log.targetName.ifBlank { log.targetUid },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = log.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (!log.reason.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Reason: ${log.reason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Text(
                text = "By: ${log.adminEmail}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AuditBadge(
    label: String,
    icon: ImageVector,
    accent: Color
) {
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
fun ManageCoAdminsDialog(
    adminUsersState: UiState<List<AdminUser>>,
    currentAdminUid: String,
    busy: Boolean,
    onAddCoAdmin: (uid: String, email: String, displayName: String, onDone: () -> Unit) -> Unit,
    onRemoveCoAdmin: (uid: String, displayName: String) -> Unit,
    onDismiss: () -> Unit
) {
    var targetUid by remember { mutableStateOf("") }
    var targetEmail by remember { mutableStateOf("") }
    var targetName by remember { mutableStateOf("") }

    val coAdmins = (adminUsersState as? UiState.Success)?.data.orEmpty()
    val canAdd = targetUid.trim().length >= 4 &&
        targetEmail.trim().contains("@") &&
        targetName.trim().length >= 2

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(
                text = "Admin Access Roster • நிர்வாகிகள்",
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
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Root Owner (Always Authorized)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ArenaNavyDeep
                        )
                        Text(
                            text = AdminRepository.ROOT_ADMIN_EMAIL,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Text(
                    text = "Firestore Co-Admins (${coAdmins.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                if (coAdmins.isEmpty()) {
                    Text(
                        text = "No additional co-admins added yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    coAdmins.forEach { admin ->
                        val isSelf = admin.uid == currentAdminUid
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = admin.displayName.ifBlank { admin.email },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${admin.email} • ${admin.uid.take(10)}…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveCoAdmin(admin.uid, admin.displayName) },
                                    enabled = !busy && !isSelf,
                                    modifier = Modifier.testTag("admin_remove_coadmin_${admin.uid}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Revoke Co-Admin",
                                        tint = if (isSelf) MaterialTheme.colorScheme.onSurfaceVariant else ErrorCrimson
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Add Co-Admin • துணை நிர்வாகி சேர்",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = targetUid,
                    onValueChange = { targetUid = it.trim().take(128) },
                    label = { Text("Firebase User UID") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_coadmin_uid_input")
                )

                OutlinedTextField(
                    value = targetEmail,
                    onValueChange = { targetEmail = it.take(120) },
                    label = { Text("Co-Admin Email") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_coadmin_email_input")
                )

                OutlinedTextField(
                    value = targetName,
                    onValueChange = { targetName = it.take(80) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_coadmin_name_input")
                )

                Button(
                    onClick = {
                        onAddCoAdmin(targetUid, targetEmail, targetName) {
                            targetUid = ""
                            targetEmail = ""
                            targetName = ""
                        }
                    },
                    enabled = !busy && canAdd,
                    colors = ButtonDefaults.buttonColors(containerColor = ArenaNavyDeep, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_add_coadmin_button")
                ) {
                    Text("Grant Co-Admin Access", fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Done")
            }
        }
    )
}
