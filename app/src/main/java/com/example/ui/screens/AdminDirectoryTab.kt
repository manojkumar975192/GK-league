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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.InstitutionDirectoryEntry
import com.example.data.InstitutionType
import com.example.data.TamilNaduDistricts
import com.example.ui.components.DistrictPickerDialog
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.UiState

private enum class DirectoryFilter(val label: String) {
    ALL("All • அனைத்தும்"),
    PENDING("Needs Review"),
    VERIFIED("Verified"),
    SCHOOLS("Schools • பள்ளி"),
    COLLEGES("Colleges • கல்லூரி")
}

@Composable
fun AdminDirectoryTab(
    institutionsState: UiState<List<InstitutionDirectoryEntry>>,
    busy: Boolean,
    onRetry: () -> Unit,
    onSaveInstitution: (
        existing: InstitutionDirectoryEntry?,
        name: String,
        type: String,
        district: String,
        verified: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onSetVerified: (entry: InstitutionDirectoryEntry, verified: Boolean) -> Unit,
    onDeleteInstitution: (entry: InstitutionDirectoryEntry, onDone: () -> Unit) -> Unit,
    onSeedToFirebase: () -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf(DirectoryFilter.ALL) }
    var selectedDistrict by rememberSaveable { mutableStateOf<String?>(null) }
    var visibleLimit by rememberSaveable { mutableIntStateOf(30) }
    var showDistrictFilterDialog by remember { mutableStateOf(false) }

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<InstitutionDirectoryEntry?>(null) }
    var confirmDeleteEntry by remember { mutableStateOf<InstitutionDirectoryEntry?>(null) }

    val allEntries = (institutionsState as? UiState.Success)?.data.orEmpty()
    val verifiedCount = remember(allEntries) { allEntries.count { it.verified } }
    val pendingCount = remember(allEntries) { allEntries.count { !it.verified } }

    val filteredEntries = remember(allEntries, searchQuery, activeFilter, selectedDistrict) {
        val q = searchQuery.trim()
        val canonicalDistrict = selectedDistrict?.let { TamilNaduDistricts.findByName(it)?.englishName ?: it }
        allEntries.filter { entry ->
            val filterOk = when (activeFilter) {
                DirectoryFilter.ALL -> true
                DirectoryFilter.PENDING -> !entry.verified
                DirectoryFilter.VERIFIED -> entry.verified
                DirectoryFilter.SCHOOLS -> entry.type == InstitutionType.SCHOOL
                DirectoryFilter.COLLEGES -> entry.type == InstitutionType.COLLEGE
            }
            val districtOk = canonicalDistrict == null ||
                entry.district.equals(canonicalDistrict, ignoreCase = true)
            val queryOk = q.isEmpty() ||
                entry.name.contains(q, ignoreCase = true) ||
                entry.district.contains(q, ignoreCase = true) ||
                TamilNaduDistricts.tamilLabelFor(entry.district).contains(q, ignoreCase = true)
            filterOk && districtOk && queryOk
        }.sortedWith(
            compareBy<InstitutionDirectoryEntry> { it.verified } // Pending review items first
                .thenBy { it.district.lowercase() }
                .thenBy { it.name.lowercase() }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_directory_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Summary Strip & Primary Actions
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_directory_summary_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tamil Nadu Institutions Directory",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "தமிழ்நாடு 38 மாவட்ட பள்ளி & கல்லூரி பட்டியல்",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (pendingCount > 0) {
                            AdminStatusPill(
                                text = "$pendingCount PENDING",
                                color = ChampionshipGold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DirectoryMetricTile(
                            label = "Total",
                            value = "${allEntries.size}",
                            accent = ArenaNavyDeep,
                            modifier = Modifier.weight(1f)
                        )
                        DirectoryMetricTile(
                            label = "Verified",
                            value = "$verifiedCount",
                            accent = VerifiedEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        DirectoryMetricTile(
                            label = "Needs Review",
                            value = "$pendingCount",
                            accent = if (pendingCount > 0) ChampionshipGold else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                editingEntry = null
                                showEditorDialog = true
                            },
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
                                .testTag("admin_add_institution_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "+ Add Institution",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onSeedToFirebase,
                            enabled = !busy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ArenaNavyDeep),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("admin_sync_directory_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = null,
                                tint = ArenaNavyDeep,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sync Firebase",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = ArenaNavyDeep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. Search + District Filter + Status Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        visibleLimit = 30
                    },
                    placeholder = { Text("Search school, college or district • தேடு") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear Search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_directory_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showDistrictFilterDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selectedDistrict != null) ArenaNavyDeep else MaterialTheme.colorScheme.outline
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_directory_district_filter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = if (selectedDistrict != null) ArenaNavyDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = selectedDistrict?.let { dist ->
                                "District: ${TamilNaduDistricts.findByName(dist)?.bilingualLabel() ?: dist}"
                            } ?: "All 38 TN Districts • அனைத்து மாவட்டங்கள்",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selectedDistrict != null) ArenaNavyDeep else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (selectedDistrict != null) {
                        IconButton(
                            onClick = { selectedDistrict = null },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("admin_directory_clear_district_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear District Filter"
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DirectoryFilter.entries) { filter ->
                        val count = when (filter) {
                            DirectoryFilter.ALL -> allEntries.size
                            DirectoryFilter.PENDING -> pendingCount
                            DirectoryFilter.VERIFIED -> verifiedCount
                            DirectoryFilter.SCHOOLS -> allEntries.count { it.type == InstitutionType.SCHOOL }
                            DirectoryFilter.COLLEGES -> allEntries.count { it.type == InstitutionType.COLLEGE }
                        }
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = {
                                activeFilter = filter
                                visibleLimit = 30
                            },
                            label = {
                                Text(
                                    text = "${filter.label} ($count)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArenaNavyDeep,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("admin_directory_filter_${filter.name.lowercase()}")
                        )
                    }
                }

                Text(
                    text = "Showing ${minOf(filteredEntries.size, visibleLimit)} of ${filteredEntries.size} matching institutions",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. Institution List
        when (institutionsState) {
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
                    AdminErrorCard(
                        message = institutionsState.message,
                        onRetry = onRetry
                    )
                }
            }

            is UiState.Success -> {
                if (filteredEntries.isEmpty()) {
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
                                    imageVector = Icons.Filled.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = "No matching institutions found.",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Try clearing filters or tap '+ Add Institution' to add a school or college directly to Firebase.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    val visibleItems = filteredEntries.take(visibleLimit)
                    items(visibleItems, key = { it.effectiveId.ifBlank { "${it.district}_${it.name}" } }) { entry ->
                        AdminInstitutionCard(
                            entry = entry,
                            busy = busy,
                            onToggleVerified = { onSetVerified(entry, !entry.verified) },
                            onEdit = {
                                editingEntry = entry
                                showEditorDialog = true
                            },
                            onDelete = { confirmDeleteEntry = entry }
                        )
                    }

                    if (filteredEntries.size > visibleLimit) {
                        item {
                            OutlinedButton(
                                onClick = { visibleLimit += 30 },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_directory_load_more")
                            ) {
                                Text(
                                    text = "Load More (${filteredEntries.size - visibleLimit} remaining)",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showDistrictFilterDialog) {
        DistrictPickerDialog(
            selectedDistrict = selectedDistrict,
            allowClear = true,
            onSelectDistrict = {
                selectedDistrict = it
                visibleLimit = 30
            },
            onDismiss = { showDistrictFilterDialog = false }
        )
    }

    if (showEditorDialog) {
        AdminInstitutionEditorDialog(
            existing = editingEntry,
            busy = busy,
            onDismiss = { showEditorDialog = false },
            onSave = { name, type, district, verified ->
                onSaveInstitution(editingEntry, name, type, district, verified) {
                    showEditorDialog = false
                }
            }
        )
    }

    confirmDeleteEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { if (!busy) confirmDeleteEntry = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    tint = ErrorCrimson,
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    text = "Delete Institution? • நிறுவனத்தை நீக்கவா?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Permanently remove \"${entry.name}\" (${entry.district}) from the live Firebase directory? This action is recorded in the Admin Audit Log.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteInstitution(entry) {
                            confirmDeleteEntry = null
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson, contentColor = Color.White),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("admin_confirm_delete_institution_button")
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDeleteEntry = null },
                    enabled = !busy,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DirectoryMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.09f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminInstitutionCard(
    entry: InstitutionDirectoryEntry,
    busy: Boolean,
    onToggleVerified: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isCollege = entry.type == InstitutionType.COLLEGE
    val borderColor = if (entry.verified) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        ChampionshipGold.copy(alpha = 0.85f)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_institution_card_${entry.effectiveId}")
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
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (isCollege) ArenaNavyDeep.copy(alpha = 0.12f) else VerifiedEmerald.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isCollege) Icons.Filled.AccountBalance else Icons.Filled.School,
                                contentDescription = null,
                                tint = if (isCollege) ArenaNavyDeep else VerifiedEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${TamilNaduDistricts.findByName(entry.district)?.bilingualLabel() ?: entry.district} • ${InstitutionType.labelTamil(entry.type)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                if (entry.verified) {
                    Surface(
                        color = VerifiedEmerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                tint = VerifiedEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "VERIFIED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = VerifiedEmerald
                            )
                        }
                    }
                } else {
                    Surface(
                        color = ChampionshipGold.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HourglassTop,
                                contentDescription = null,
                                tint = ArenaNavyDeep,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "PENDING",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ArenaNavyDeep
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onToggleVerified,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (entry.verified) MaterialTheme.colorScheme.surfaceVariant else VerifiedEmerald,
                        contentColor = if (entry.verified) MaterialTheme.colorScheme.onSurfaceVariant else Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_verify_institution_${entry.effectiveId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (entry.verified) "Unverify" else "Verify",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onEdit,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_edit_institution_${entry.effectiveId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Edit",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onDelete,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.75f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_delete_institution_${entry.effectiveId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete Institution",
                        tint = ErrorCrimson,
                        modifier = Modifier.size(16.dp)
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
        }
    }
}

@Composable
private fun AdminInstitutionEditorDialog(
    existing: InstitutionDirectoryEntry?,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, type: String, district: String, verified: Boolean) -> Unit
) {
    var name by remember(existing?.effectiveId) { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember(existing?.effectiveId) { mutableStateOf(existing?.type ?: InstitutionType.SCHOOL) }
    var district by remember(existing?.effectiveId) { mutableStateOf(existing?.district.orEmpty()) }
    var verified by remember(existing?.effectiveId) { mutableStateOf(existing?.verified ?: true) }
    var showDistrictPicker by remember { mutableStateOf(false) }

    val canSave = name.trim().length >= 3 && TamilNaduDistricts.isValidDistrict(district)

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Text(
                text = if (existing == null) "Add TN Institution • புதிய நிறுவனம்" else "Edit Institution • நிறுவனம் திருத்து",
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
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(120) },
                    label = { Text("Institution Name • பள்ளி / கல்லூரி பெயர்") },
                    placeholder = { Text("e.g., Govt Higher Secondary School, Madurai") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_inst_name_input")
                )

                Text(
                    text = "Institution Type • வகை",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = type == InstitutionType.SCHOOL,
                        onClick = { type = InstitutionType.SCHOOL },
                        label = { Text("School • பள்ளி") },
                        leadingIcon = { Icon(Icons.Filled.School, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArenaNavyDeep,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_inst_type_school")
                    )
                    FilterChip(
                        selected = type == InstitutionType.COLLEGE,
                        onClick = { type = InstitutionType.COLLEGE },
                        label = { Text("College • கல்லூரி") },
                        leadingIcon = { Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArenaNavyDeep,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_inst_type_college")
                    )
                }

                Text(
                    text = "Tamil Nadu District • மாவட்டம்",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(
                    onClick = { showDistrictPicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("admin_inst_district_picker_button")
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (district.isBlank()) {
                            "Select Tamil Nadu District…"
                        } else {
                            TamilNaduDistricts.findByName(district)?.bilingualLabel() ?: district
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Verified Official Listing",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (verified) "Shows verified badge in student picker" else "Marked as pending review",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = verified,
                        onCheckedChange = { verified = it },
                        modifier = Modifier.testTag("admin_inst_verified_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), type, district, verified) },
                enabled = !busy && canSave,
                colors = ButtonDefaults.buttonColors(containerColor = ArenaNavyDeep, contentColor = Color.White),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_save_institution_button")
            ) {
                Text(if (busy) "Saving…" else "Save Institution", fontWeight = FontWeight.Bold)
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

    if (showDistrictPicker) {
        DistrictPickerDialog(
            selectedDistrict = district.ifBlank { null },
            allowClear = false,
            onSelectDistrict = { picked ->
                if (!picked.isNullOrBlank()) district = picked
            },
            onDismiss = { showDistrictPicker = false }
        )
    }
}
