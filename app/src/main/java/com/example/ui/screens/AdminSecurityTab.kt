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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LeagueTimeUtils
import com.example.data.PointLedgerEntry
import com.example.data.PointLedgerSource
import com.example.data.SecurityAlert
import com.example.data.SecurityAlertSeverity
import com.example.data.SecurityAlertStatus
import com.example.data.SecurityAlertType
import com.example.data.StudentProfile
import com.example.security.PointSecurityPolicy
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.UiState

private enum class SecurityStatusFilter(val label: String) {
    OPEN("Open"),
    ALL("All"),
    REVIEWED("Reviewed"),
    DISMISSED("Dismissed")
}

private enum class SecurityTypeFilter(val label: String, val wireValue: String?) {
    ALL("All Alerts", null),
    DAILY_CAP("500/Day Cap", SecurityAlertType.DAILY_POINTS_CAP_EXCEEDED),
    INTEGRITY("Device Tamper", SecurityAlertType.DEVICE_INTEGRITY_RISK),
    TAB_SWITCH("Exam Leave", SecurityAlertType.EXAM_TAB_SWITCH_AUTOSUBMIT),
    SPEED("Speed Flag", SecurityAlertType.SUSPICIOUS_EXAM_SPEED)
}

@Composable
fun AdminSecurityTab(
    alertsState: UiState<List<SecurityAlert>>,
    students: List<StudentProfile>,
    busy: Boolean,
    onRetry: () -> Unit,
    onInspectLedger: (uid: String, studentName: String) -> Unit,
    onReviewAlert: (alert: SecurityAlert, note: String?, onDone: () -> Unit) -> Unit,
    onDismissAlert: (alert: SecurityAlert, note: String?, onDone: () -> Unit) -> Unit,
    onBanStudent: (uid: String, reason: String, onDone: () -> Unit) -> Unit
) {
    var statusFilter by rememberSaveable { mutableStateOf(SecurityStatusFilter.OPEN) }
    var typeFilter by rememberSaveable { mutableStateOf(SecurityTypeFilter.ALL) }
    var triagingAlert by remember { mutableStateOf<Pair<SecurityAlert, Boolean>?>(null) } // alert to isDismiss
    var confirmingBanAlert by remember { mutableStateOf<SecurityAlert?>(null) }

    val studentByUid = remember(students) { students.associateBy { it.uid } }
    val allAlerts = (alertsState as? UiState.Success)?.data.orEmpty()
    val openCount = remember(allAlerts) { allAlerts.count { it.status == SecurityAlertStatus.OPEN } }
    val capCount = remember(allAlerts) {
        allAlerts.count { it.status == SecurityAlertStatus.OPEN && it.alertType == SecurityAlertType.DAILY_POINTS_CAP_EXCEEDED }
    }

    val filteredAlerts = remember(allAlerts, statusFilter, typeFilter) {
        allAlerts.filter { alert ->
            val statusMatches = when (statusFilter) {
                SecurityStatusFilter.OPEN -> alert.status == SecurityAlertStatus.OPEN
                SecurityStatusFilter.ALL -> true
                SecurityStatusFilter.REVIEWED -> alert.status == SecurityAlertStatus.REVIEWED
                SecurityStatusFilter.DISMISSED -> alert.status == SecurityAlertStatus.DISMISSED
            }
            val typeMatches = typeFilter.wireValue == null || alert.alertType == typeFilter.wireValue
            statusMatches && typeMatches
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_security_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Active Protection Summary Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (openCount > 0) ErrorCrimson.copy(alpha = 0.55f) else VerifiedEmerald.copy(alpha = 0.45f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_security_policy_card")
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (openCount > 0) Icons.Filled.GppBad else Icons.Filled.GppGood,
                                contentDescription = null,
                                tint = if (openCount > 0) ErrorCrimson else VerifiedEmerald,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text(
                                    text = "Fraud & Integrity Guard • பாதுகாப்பு மையம்",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Hard cap: ${PointSecurityPolicy.DAILY_POINTS_HARD_CAP} pts/day • 2-strike exam anti-cheat • Tamper lock",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        AdminStatusPill(
                            text = if (openCount > 0) "$openCount OPEN" else "ALL CLEAR",
                            color = if (openCount > 0) ErrorCrimson else VerifiedEmerald
                        )
                    }
                    if (capCount > 0) {
                        Surface(
                            color = ErrorCrimson.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "⚠ $capCount active 500 pts/day limit violation alert(s) require admin review.",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = ErrorCrimson,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Status Filter Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SecurityStatusFilter.entries) { f ->
                    FilterChip(
                        selected = statusFilter == f,
                        onClick = { statusFilter = f },
                        label = {
                            val label = if (f == SecurityStatusFilter.OPEN && openCount > 0) {
                                "${f.label} ($openCount)"
                            } else {
                                f.label
                            }
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArenaNavyDeep,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("admin_security_status_${f.name.lowercase()}")
                    )
                }
            }
        }

        // Alert Type Filter Row
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SecurityTypeFilter.entries) { tf ->
                    FilterChip(
                        selected = typeFilter == tf,
                        onClick = { typeFilter = tf },
                        label = { Text(tf.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("admin_security_type_${tf.name.lowercase()}")
                    )
                }
            }
        }

        when (alertsState) {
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
                item { AdminErrorCard(message = alertsState.message, onRetry = onRetry) }
            }

            is UiState.Success -> {
                if (filteredAlerts.isEmpty()) {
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
                                    .padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = VerifiedEmerald,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = "No security alerts in this view",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Attempts to exceed 500 points/day, rooted/tampered APKs, and exam anti-cheat violations will appear here live with instant admin notifications.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredAlerts, key = { it.alertId.ifBlank { it.docId } }) { alert ->
                        val student = studentByUid[alert.uid]
                        SecurityAlertCard(
                            alert = alert,
                            isBanned = student?.banned == true,
                            busy = busy,
                            onInspectLedger = { onInspectLedger(alert.uid, alert.studentName) },
                            onMarkReviewed = { triagingAlert = alert to false },
                            onDismiss = { triagingAlert = alert to true },
                            onBanStudent = { confirmingBanAlert = alert }
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    triagingAlert?.let { (alert, isDismiss) ->
        var note by remember(alert.alertId, isDismiss) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { if (!busy) triagingAlert = null },
            title = {
                Text(
                    text = if (isDismiss) "Dismiss Security Alert?" else "Mark Alert Reviewed",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${alert.studentName} • ${SecurityAlertType.label(alert.alertType)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(240) },
                        label = { Text("Resolution note (optional)") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (isDismiss) {
                            onDismissAlert(alert, note.ifBlank { null }) { triagingAlert = null }
                        } else {
                            onReviewAlert(alert, note.ifBlank { null }) { triagingAlert = null }
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDismiss) ArenaNavyDeep else VerifiedEmerald,
                        contentColor = Color.White
                    )
                ) {
                    Text(if (isDismiss) "Dismiss Alert" else "Mark Reviewed")
                }
            },
            dismissButton = {
                TextButton(onClick = { triagingAlert = null }, enabled = !busy) {
                    Text("Cancel")
                }
            }
        )
    }

    confirmingBanAlert?.let { alert ->
        var reason by remember(alert.alertId) {
            mutableStateOf("Security violation: ${SecurityAlertType.label(alert.alertType)} (${alert.summary.take(100)})")
        }
        AlertDialog(
            onDismissRequest = { if (!busy) confirmingBanAlert = null },
            title = { Text("Ban Flagged Student?", fontWeight = FontWeight.Bold, color = ErrorCrimson) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Banning ${alert.studentName} immediately locks their account from exams, points, and rewards.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(200) },
                        label = { Text("Ban reason") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBanStudent(alert.uid, reason.ifBlank { "Security policy violation" }) {
                            confirmingBanAlert = null
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ErrorCrimson,
                        contentColor = Color.White
                    )
                ) {
                    Text("Confirm Ban")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingBanAlert = null }, enabled = !busy) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SecurityAlertCard(
    alert: SecurityAlert,
    isBanned: Boolean,
    busy: Boolean,
    onInspectLedger: () -> Unit,
    onMarkReviewed: () -> Unit,
    onDismiss: () -> Unit,
    onBanStudent: () -> Unit
) {
    val severityColor = when (alert.severity) {
        SecurityAlertSeverity.HIGH -> ErrorCrimson
        SecurityAlertSeverity.MEDIUM -> PodiumGold
        else -> ArenaNavyDeep
    }
    val typeIcon = when (alert.alertType) {
        SecurityAlertType.DAILY_POINTS_CAP_EXCEEDED -> Icons.Filled.Warning
        SecurityAlertType.DEVICE_INTEGRITY_RISK -> Icons.Filled.GppBad
        SecurityAlertType.SUSPICIOUS_EXAM_SPEED -> Icons.Filled.Speed
        else -> Icons.Filled.Security
    }
    val isOpen = alert.status == SecurityAlertStatus.OPEN
    val timeLabel = remember(alert.createdAt) {
        alert.createdAt?.toDate()?.time?.let { LeagueTimeUtils.formatIstDateTime(it) } ?: alert.dateKey
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isOpen && alert.severity == SecurityAlertSeverity.HIGH) 1.5.dp else 1.dp,
            color = if (isOpen) severityColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_security_alert_${alert.alertId}")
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
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = null,
                        tint = severityColor,
                        modifier = Modifier.size(18.dp)
                    )
                    AdminStatusPill(
                        text = SecurityAlertType.label(alert.alertType).uppercase(),
                        color = severityColor
                    )
                    AdminStatusPill(
                        text = alert.status.uppercase(),
                        color = when (alert.status) {
                            SecurityAlertStatus.OPEN -> ErrorCrimson
                            SecurityAlertStatus.REVIEWED -> VerifiedEmerald
                            else -> ArenaNavyDeep
                        }
                    )
                }
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = alert.studentName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isBanned) {
                        AdminStatusPill(text = "BANNED", color = ErrorCrimson)
                    }
                }
                val locationText = listOfNotNull(
                    alert.district?.takeIf { it.isNotBlank() },
                    alert.schoolName?.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (locationText.isNotBlank()) {
                    Text(
                        text = locationText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = alert.summary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (!alert.details.isNullOrBlank()) {
                Text(
                    text = alert.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Daily Earned: ${alert.dailyPointsSnapshot} / ${PointSecurityPolicy.DAILY_POINTS_HARD_CAP} pts",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (alert.dailyPointsSnapshot > PointSecurityPolicy.DAILY_POINTS_HARD_CAP) {
                            ErrorCrimson
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Text(
                        text = "Wallet: ${alert.totalPointsSnapshot} pts",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!alert.resolutionNote.isNullOrBlank()) {
                Text(
                    text = "Admin Note: ${alert.resolutionNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VerifiedEmerald,
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    OutlinedButton(
                        onClick = onInspectLedger,
                        enabled = !busy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("security_ledger_btn_${alert.alertId}")
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Point Ledger", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (isOpen) {
                    item {
                        Button(
                            onClick = onMarkReviewed,
                            enabled = !busy,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VerifiedEmerald,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .testTag("security_review_btn_${alert.alertId}")
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Review", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !busy,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .testTag("security_dismiss_btn_${alert.alertId}")
                        ) {
                            Text("Dismiss", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (!isBanned) {
                    item {
                        OutlinedButton(
                            onClick = onBanStudent,
                            enabled = !busy,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCrimson),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .testTag("security_ban_btn_${alert.alertId}")
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ban", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Immutable Point-Audit Ledger modal allowing Admins to verify every single credit/debit
 * on a student's account before approving UPI cash payouts or investigating fraud alerts.
 */
@Composable
fun StudentPointLedgerDialog(
    studentUid: String,
    studentName: String,
    ledgerState: UiState<List<PointLedgerEntry>>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Point Ledger • புள்ளிகள் கணக்கு",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$studentName (${studentUid.take(10)}…)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 420.dp)
            ) {
                when (ledgerState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        Text(
                            text = ledgerState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    is UiState.Success -> {
                        val entries = ledgerState.data
                        if (entries.isEmpty()) {
                            Text(
                                text = "No immutable point ledger transactions recorded yet for this student.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("student_point_ledger_list")
                            ) {
                                items(entries, key = { it.entryId.ifBlank { it.docId } }) { entry ->
                                    val isCredit = entry.delta >= 0L
                                    val deltaColor = if (isCredit) VerifiedEmerald else ErrorCrimson
                                    val sign = if (isCredit) "+" else ""
                                    val timeStr = entry.createdAt?.toDate()?.time?.let {
                                        LeagueTimeUtils.formatIstDateTime(it)
                                    } ?: entry.dateKey
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = PointLedgerSource.label(entry.source),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Surface(
                                                    color = deltaColor.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = "$sign${entry.delta} pts",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = deltaColor,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (entry.note.isNotBlank()) {
                                                Text(
                                                    text = entry.note,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "Balance: ${entry.balanceBefore} → ${entry.balanceAfter}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = timeStr,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArenaNavyDeep,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("student_point_ledger_close_btn")
            ) {
                Text("Close")
            }
        }
    )
}
