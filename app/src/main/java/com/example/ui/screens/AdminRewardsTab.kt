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
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PrizeValuePolicy
import com.example.data.RewardCatalogRecord
import com.example.data.RewardCategory
import com.example.data.RewardClaim
import com.example.data.StudentProfile
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.PodiumGold
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.UiState

private enum class ClaimsFilter(val label: String) {
    ALL("All Claims"),
    PENDING("Pending"),
    CASH("Cash Payouts"),
    ISSUED("Issued")
}

@Composable
fun AdminRewardsTab(
    catalogState: UiState<List<RewardCatalogRecord>>,
    claimsState: UiState<List<RewardClaim>>,
    students: List<StudentProfile>,
    openSecurityAlertCountByUid: Map<String, Int> = emptyMap(),
    busy: Boolean,
    onRetry: () -> Unit,
    onInspectLedger: ((uid: String, studentName: String) -> Unit)? = null,
    onSaveReward: (
        existing: RewardCatalogRecord?,
        title: String,
        subtitle: String,
        category: RewardCategory,
        pointsCost: Long,
        badgeText: String,
        requiresMonthlyTopRank: Boolean,
        active: Boolean,
        sortOrder: Int,
        onDone: () -> Unit
    ) -> Unit,
    onToggleRewardActive: (RewardCatalogRecord, Boolean) -> Unit,
    onDeleteReward: (String) -> Unit,
    onUpdateClaimStatus: (studentUid: String, claimId: String, newStatus: String) -> Unit
) {
    var showRewardDialog by remember { mutableStateOf(false) }
    var editingReward by remember { mutableStateOf<RewardCatalogRecord?>(null) }
    var confirmDeleteReward by remember { mutableStateOf<RewardCatalogRecord?>(null) }
    var claimsFilter by rememberSaveable { mutableStateOf(ClaimsFilter.ALL) }

    val studentByUid = remember(students) {
        students.associateBy { it.uid }
    }
    val catalogItems = (catalogState as? UiState.Success)?.data.orEmpty()
    val allClaims = (claimsState as? UiState.Success)?.data.orEmpty()
    val filteredClaims = remember(allClaims, claimsFilter) {
        when (claimsFilter) {
            ClaimsFilter.ALL -> allClaims
            ClaimsFilter.PENDING -> allClaims.filter { it.status != "issued" }
            ClaimsFilter.CASH -> allClaims.filter { RewardCategory.fromWire(it.rewardCategory) == RewardCategory.CASH_PAYOUT }
            ClaimsFilter.ISSUED -> allClaims.filter { it.status == "issued" }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_rewards_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Reward Catalog Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Reward Store Catalog", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "பரிசுக் கடை பட்டியல் (${catalogItems.size} items)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = {
                        editingReward = null
                        showRewardDialog = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("admin_add_reward_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Reward", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        when (catalogState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item { AdminErrorCard(message = catalogState.message, onRetry = onRetry) }
            }

            is UiState.Success -> {
                if (catalogItems.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Reward catalog is empty. Tap 'Add Reward' to publish an item.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(catalogItems, key = { it.rewardId.ifBlank { it.docId } }) { item ->
                        AdminRewardCatalogCard(
                            record = item,
                            busy = busy,
                            onToggleActive = { active -> onToggleRewardActive(item, active) },
                            onEdit = {
                                editingReward = item
                                showRewardDialog = true
                            },
                            onDelete = { confirmDeleteReward = item }
                        )
                    }
                }
            }
        }

        // 2. Student Reward Claims Fulfillment Section
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Student Reward Claims", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "மாணவர் பரிசு கோரிக்கைகள் (${allClaims.size} total)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ClaimsFilter.entries) { f ->
                        FilterChip(
                            selected = claimsFilter == f,
                            onClick = { claimsFilter = f },
                            label = { Text(f.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArenaNavyDeep,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        when (claimsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item { AdminErrorCard(message = claimsState.message, onRetry = onRetry) }
            }

            is UiState.Success -> {
                if (filteredClaims.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No student reward claims in this view • கோரிக்கைகள் இல்லை",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(filteredClaims, key = { "${it.uid}_${it.docId.ifBlank { it.claimCode }}" }) { claim ->
                        val studentProfile = studentByUid[claim.uid]
                        val resolvedName = studentProfile?.displayName ?: claim.uid.take(12)
                        AdminRewardClaimCard(
                            claim = claim,
                            studentName = resolvedName,
                            phoneNumber = claim.phoneNumber?.takeIf { it.isNotBlank() }
                                ?: studentProfile?.phoneNumber,
                            phoneVerified = studentProfile?.hasVerifiedPhoneNumber == true,
                            deliveryAddress = claim.deliveryAddress?.takeIf { it.isNotBlank() }
                                ?: studentProfile?.address,
                            openSecurityAlertCount = openSecurityAlertCountByUid[claim.uid] ?: 0,
                            busy = busy,
                            onInspectLedger = onInspectLedger?.let { cb ->
                                { cb(claim.uid, resolvedName) }
                            },
                            onToggleIssued = {
                                val nextStatus = if (claim.status == "issued") "confirmed" else "issued"
                                onUpdateClaimStatus(claim.uid, claim.docId, nextStatus)
                            }
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showRewardDialog) {
        RewardEditorDialog(
            existing = editingReward,
            defaultSortOrder = catalogItems.size + 1,
            busy = busy,
            onDismiss = { showRewardDialog = false },
            onSave = { title, subtitle, cat, cost, badge, topRank, active, sort ->
                onSaveReward(editingReward, title, subtitle, cat, cost, badge, topRank, active, sort) {
                    showRewardDialog = false
                }
            }
        )
    }

    confirmDeleteReward?.let { rec ->
        AlertDialog(
            onDismissRequest = { confirmDeleteReward = null },
            title = { Text("Delete Reward Item?") },
            text = { Text("Remove \"${rec.title}\" permanently from the Reward Store?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReward(rec.rewardId.ifBlank { rec.docId })
                        confirmDeleteReward = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteReward = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminRewardCatalogCard(
    record: RewardCatalogRecord,
    busy: Boolean,
    onToggleActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val category = RewardCategory.fromWire(record.category)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (record.active) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outline
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_reward_card_${record.rewardId}")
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    AdminStatusPill(text = category.label, color = ArenaNavyDeep)
                    AdminStatusPill(
                        text = if (record.active) "ACTIVE" else "HIDDEN",
                        color = if (record.active) VerifiedEmerald else PodiumGold
                    )
                }
                Switch(
                    checked = record.active,
                    onCheckedChange = onToggleActive,
                    enabled = !busy
                )
            }

            Text(
                text = record.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = record.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val costText = if (record.pointsCost == 0L) {
                    "0 pts (Free)"
                } else {
                    "${record.pointsCost} pts (${PrizeValuePolicy.formatRupeeWorth(record.pointsCost)})"
                }
                Text(
                    text = "$costText • ${record.badgeText}" +
                        if (record.requiresMonthlyTopRank) " • Top 3 Only" else "",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(onClick = onEdit, enabled = !busy, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit Reward", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, enabled = !busy, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete Reward", tint = ErrorCrimson, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminRewardClaimCard(
    claim: RewardClaim,
    studentName: String,
    phoneNumber: String?,
    phoneVerified: Boolean = false,
    deliveryAddress: String?,
    openSecurityAlertCount: Int = 0,
    busy: Boolean,
    onInspectLedger: (() -> Unit)? = null,
    onToggleIssued: () -> Unit
) {
    val isIssued = claim.status == "issued"
    val isCash = RewardCategory.fromWire(claim.rewardCategory) == RewardCategory.CASH_PAYOUT
    val rupeeAmount = claim.cashValueRupees ?: PrizeValuePolicy.pointsToRupees(claim.pointsCost)
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (openSecurityAlertCount > 0) 1.5.dp else 1.dp,
            color = when {
                openSecurityAlertCount > 0 -> ErrorCrimson.copy(alpha = 0.7f)
                isCash && !isIssued -> VerifiedEmerald.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_claim_card_${claim.docId.ifBlank { claim.claimCode }}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = claim.rewardTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isCash) {
                        AdminStatusPill(
                            text = "CASH",
                            color = VerifiedEmerald
                        )
                    }
                    AdminStatusPill(
                        text = when {
                            isIssued && isCash -> "PAID"
                            isIssued -> "ISSUED"
                            else -> "PENDING"
                        },
                        color = if (isIssued) VerifiedEmerald else PodiumGold
                    )
                }
                if (openSecurityAlertCount > 0) {
                    AdminStatusPill(
                        text = "⚠ $openSecurityAlertCount OPEN SECURITY ALERT",
                        color = ErrorCrimson
                    )
                }
                val valueSummary = if (claim.pointsCost > 0L) {
                    "${claim.pointsCost} pts (${PrizeValuePolicy.formatRupees(rupeeAmount)})"
                } else {
                    "Free Top-3 Prize"
                }
                Text(
                    text = "Student: $studentName • $valueSummary",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!claim.payoutDestination.isNullOrBlank()) {
                    Surface(
                        color = VerifiedEmerald.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "UPI: ${claim.payoutDestination} • ${PrizeValuePolicy.formatRupees(rupeeAmount)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VerifiedEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (!phoneNumber.isNullOrBlank() || !deliveryAddress.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Phone: ${phoneNumber?.ifBlank { "—" } ?: "—"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!phoneNumber.isNullOrBlank()) {
                                    AdminStatusPill(
                                        text = if (phoneVerified) "OTP Verified ✓" else "Unverified",
                                        color = if (phoneVerified) VerifiedEmerald else PodiumGold
                                    )
                                }
                            }
                            Text(
                                text = "Address: ${deliveryAddress?.ifBlank { "—" } ?: "—"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Text(
                    text = "Code: ${claim.claimCode} • ${claim.monthKey}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isIssued) {
                    OutlinedButton(
                        onClick = onToggleIssued,
                        enabled = !busy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = VerifiedEmerald, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isCash) "Paid" else "Issued", style = MaterialTheme.typography.labelSmall)
                    }
                } else {
                    Button(
                        onClick = onToggleIssued,
                        enabled = !busy,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VerifiedEmerald,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isCash) "Mark Paid" else "Mark Issued",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (onInspectLedger != null) {
                    OutlinedButton(
                        onClick = onInspectLedger,
                        enabled = !busy,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("claim_inspect_ledger_${claim.docId.ifBlank { claim.claimCode }}")
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ledger", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun RewardEditorDialog(
    existing: RewardCatalogRecord?,
    defaultSortOrder: Int,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        subtitle: String,
        category: RewardCategory,
        pointsCost: Long,
        badgeText: String,
        requiresMonthlyTopRank: Boolean,
        active: Boolean,
        sortOrder: Int
    ) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var subtitle by remember(existing) { mutableStateOf(existing?.subtitle.orEmpty()) }
    var category by remember(existing) { mutableStateOf(RewardCategory.fromWire(existing?.category ?: "gift_card")) }
    var pointsCostText by remember(existing) {
        mutableStateOf((existing?.pointsCost ?: PrizeValuePolicy.MIN_REDEEM_POINTS).toString())
    }
    var badgeText by remember(existing) { mutableStateOf(existing?.badgeText ?: "சிறப்பு") }
    var sortOrderText by remember(existing) { mutableStateOf((existing?.sortOrder ?: defaultSortOrder).toString()) }
    var requiresTopRank by remember(existing) { mutableStateOf(existing?.requiresMonthlyTopRank ?: false) }
    var active by remember(existing) { mutableStateOf(existing?.active ?: true) }
    var localError by remember { mutableStateOf<String?>(null) }

    val parsedCostPreview = pointsCostText.toLongOrNull()
    val isCostValidPreview = parsedCostPreview != null && (
        (requiresTopRank && parsedCostPreview == 0L) ||
            parsedCostPreview in PrizeValuePolicy.MIN_REDEEM_POINTS..1_000_000L
        )
    val availableCategories = remember(category) {
        RewardCategory.entries.filter { it != RewardCategory.CASH_PAYOUT || category == RewardCategory.CASH_PAYOUT }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(
                text = if (existing == null) "Add Reward • புதிய பரிசு" else "Edit Reward • பரிசு திருத்தம்",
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
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Reward Title • பரிசுப் பெயர்") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Description • விளக்கம்") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category • பிரிவு", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableCategories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pointsCostText,
                        onValueChange = { pointsCostText = it.filter(Char::isDigit) },
                        label = { Text("Points Cost") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sortOrderText,
                        onValueChange = { sortOrderText = it.filter(Char::isDigit) },
                        label = { Text("Sort Order") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Surface(
                    color = if (isCostValidPreview) {
                        VerifiedEmerald.copy(alpha = 0.10f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val previewText = when {
                        parsedCostPreview == null -> "Enter a valid points cost (min 1,000 pts = ₹50)"
                        requiresTopRank && parsedCostPreview == 0L -> "Free Monthly Top-3 Winner Certificate"
                        parsedCostPreview < PrizeValuePolicy.MIN_REDEEM_POINTS ->
                            "Paid rewards require min ${PrizeValuePolicy.MIN_REDEEM_POINTS} pts (₹50)"
                        parsedCostPreview > 1_000_000L -> "Maximum 1,000,000 points"
                        else -> "Worth ${PrizeValuePolicy.formatRupeeWorth(parsedCostPreview)} • 1,000 pts = ₹50"
                    }
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isCostValidPreview) VerifiedEmerald else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                OutlinedTextField(
                    value = badgeText,
                    onValueChange = { badgeText = it.take(40) },
                    label = { Text("Badge Label • முத்திரை") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Requires Monthly Top 3 Rank", style = MaterialTheme.typography.labelMedium)
                    Switch(checked = requiresTopRank, onCheckedChange = { requiresTopRank = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Visible in Student Store", style = MaterialTheme.typography.labelMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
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
                    val cost = pointsCostText.toLongOrNull()
                    val sort = sortOrderText.toIntOrNull() ?: defaultSortOrder
                    val validCost = cost != null && (
                        (requiresTopRank && cost == 0L) ||
                            cost in PrizeValuePolicy.MIN_REDEEM_POINTS..1_000_000L
                        )
                    when {
                        title.trim().length < 2 -> localError = "Reward title must be at least 2 characters."
                        subtitle.trim().length < 2 -> localError = "Description must be at least 2 characters."
                        !validCost -> localError =
                            "Paid rewards must cost at least ${PrizeValuePolicy.MIN_REDEEM_POINTS} pts (₹50), or 0 pts for Monthly Top-3 prizes."
                        else -> {
                            localError = null
                            onSave(
                                title.trim(),
                                subtitle.trim(),
                                category,
                                cost!!,
                                badgeText.trim().ifBlank { "சிறப்பு" },
                                requiresTopRank,
                                active,
                                sort.coerceIn(0, 10_000)
                            )
                        }
                    }
                },
                enabled = !busy
            ) {
                Text(if (busy) "Saving…" else "Save Reward")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        }
    )
}
