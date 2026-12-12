package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.InstitutionDirectoryEntry
import com.example.data.InstitutionDirectoryUtils
import com.example.data.InstitutionType
import com.example.data.LeaderboardFilterState
import com.example.data.TamilNaduDistrict
import com.example.data.TamilNaduDistricts
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.OnVerifiedEmeraldContainer
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldContainer

/**
 * Searchable dialog listing all 38 official Tamil Nadu districts with bilingual Tamil + English names.
 */
@Composable
fun DistrictPickerDialog(
    selectedDistrict: String?,
    allowClear: Boolean = false,
    onSelectDistrict: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val filteredDistricts = remember(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            TamilNaduDistricts.ALL_38
        } else {
            val aliasHit = TamilNaduDistricts.findByName(q)
            TamilNaduDistricts.ALL_38.filter { d ->
                d.englishName.contains(q, ignoreCase = true) ||
                    d.tamilName.contains(q, ignoreCase = true) ||
                    (aliasHit != null && aliasHit.englishName == d.englishName)
            }
        }
    }
    val canonicalSelected = remember(selectedDistrict) {
        TamilNaduDistricts.findByName(selectedDistrict)?.englishName
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 580.dp)
                .testTag("district_picker_dialog")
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "மாவட்டம் தேர்ந்தெடுக்கவும்",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "தமிழ்நாட்டின் 38 மாவட்டங்கள் (All 38 TN Districts)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("district_picker_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "மூடு")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(40) },
                    placeholder = { Text("மாவட்டம் தேடு (எ.கா: சென்னை / Madurai)…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "நீக்கு")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("district_picker_search_input")
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (allowClear && query.isBlank()) {
                        item(key = "all_districts") {
                            DistrictPickerRow(
                                title = "அனைத்து மாவட்டங்கள்",
                                subtitle = "தமிழ்நாடு முழுவதும் (All 38 Districts)",
                                selected = canonicalSelected == null,
                                tag = "district_option_all",
                                onClick = {
                                    onSelectDistrict(null)
                                    onDismiss()
                                }
                            )
                        }
                    }

                    items(filteredDistricts, key = { it.englishName }) { district ->
                        DistrictPickerRow(
                            title = district.tamilName,
                            subtitle = district.englishName,
                            selected = canonicalSelected.equals(district.englishName, ignoreCase = true),
                            tag = "district_option_${district.englishName.lowercase()}",
                            onClick = {
                                onSelectDistrict(district.englishName)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DistrictPickerRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "தேர்ந்தெடுக்கப்பட்டது",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Searchable dialog for choosing a Tamil Nadu School, College, or Government Exam Aspirant option,
 * with optional "+ Add Unlisted Institution" flow for profile editing.
 */
@Composable
fun InstitutionPickerDialog(
    directory: List<InstitutionDirectoryEntry>,
    selectedDistrict: String?,
    selectedInstitutionName: String?,
    isGovtAspirantSelected: Boolean,
    includeGovtAspirant: Boolean = true,
    allowClear: Boolean = false,
    allowAddUnlisted: Boolean = false,
    extraLeaderboardInstitutions: List<InstitutionDirectoryEntry> = emptyList(),
    onSelectInstitution: (InstitutionDirectoryEntry) -> Unit,
    onSelectGovtAspirant: () -> Unit,
    onClearSelection: () -> Unit = {},
    onRequestAddUnlisted: (initialQuery: String) -> Unit = {},
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf("all") } // all | school | college
    var scopeToDistrict by rememberSaveable(selectedDistrict) {
        mutableStateOf(!selectedDistrict.isNullOrBlank())
    }

    val canonicalDistrict = remember(selectedDistrict) {
        TamilNaduDistricts.findByName(selectedDistrict)?.englishName
    }

    val mergedDirectory = remember(directory, extraLeaderboardInstitutions) {
        if (extraLeaderboardInstitutions.isEmpty()) directory
        else InstitutionDirectoryUtils.mergeDirectories(directory, extraLeaderboardInstitutions)
    }

    val filteredEntries = remember(mergedDirectory, query, typeFilter, scopeToDistrict, canonicalDistrict) {
        val q = query.trim()
        mergedDirectory.filter { entry ->
            val districtOk = !scopeToDistrict || canonicalDistrict == null ||
                entry.district.equals(canonicalDistrict, ignoreCase = true)
            val typeOk = when (typeFilter) {
                InstitutionType.SCHOOL -> entry.type == InstitutionType.SCHOOL
                InstitutionType.COLLEGE -> entry.type == InstitutionType.COLLEGE
                else -> true
            }
            val queryOk = q.isEmpty() ||
                entry.name.contains(q, ignoreCase = true) ||
                entry.district.contains(q, ignoreCase = true) ||
                TamilNaduDistricts.tamilLabelFor(entry.district).contains(q, ignoreCase = true)
            districtOk && typeOk && queryOk
        }.take(160)
    }

    val selectedNorm = remember(selectedInstitutionName) {
        selectedInstitutionName?.let { InstitutionDirectoryUtils.normalizeName(it) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 640.dp)
                .testTag("institution_picker_dialog")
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "பள்ளி / கல்லூரி தேர்ந்தெடுக்கவும்",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (scopeToDistrict && canonicalDistrict != null) {
                                "${TamilNaduDistricts.bilingualLabelFor(canonicalDistrict)} • Firebase பட்டியல்"
                            } else {
                                "தமிழ்நாடு முழுவதும் (${mergedDirectory.size}+ பள்ளிகள் & கல்லூரிகள்)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("institution_picker_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "மூடு")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(80) },
                    placeholder = { Text("பள்ளி / கல்லூரி பெயர் தேடு…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "நீக்கு")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("institution_picker_search_input")
                )

                // Type filter chips + optional district scope toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = typeFilter == "all",
                        onClick = { typeFilter = "all" },
                        label = { Text("அனைத்தும்") },
                        modifier = Modifier.testTag("institution_type_all")
                    )
                    FilterChip(
                        selected = typeFilter == InstitutionType.SCHOOL,
                        onClick = { typeFilter = InstitutionType.SCHOOL },
                        label = { Text("பள்ளிகள்") },
                        modifier = Modifier.testTag("institution_type_school")
                    )
                    FilterChip(
                        selected = typeFilter == InstitutionType.COLLEGE,
                        onClick = { typeFilter = InstitutionType.COLLEGE },
                        label = { Text("கல்லூரிகள்") },
                        modifier = Modifier.testTag("institution_type_college")
                    )
                    if (canonicalDistrict != null) {
                        FilterChip(
                            selected = scopeToDistrict,
                            onClick = { scopeToDistrict = !scopeToDistrict },
                            label = {
                                Text(
                                    text = if (scopeToDistrict) {
                                        TamilNaduDistricts.tamilLabelFor(canonicalDistrict)
                                    } else {
                                        "அனைத்து மாவட்டங்கள்"
                                    }
                                )
                            },
                            modifier = Modifier.testTag("institution_scope_district_chip")
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (allowClear && query.isBlank()) {
                        item(key = "inst_clear_all") {
                            Surface(
                                color = if (selectedInstitutionName.isNullOrBlank() && !isGovtAspirantSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        onClearSelection()
                                        onDismiss()
                                    }
                                    .testTag("institution_option_all")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "அனைத்து பள்ளிகள் & கல்லூரிகள் (All)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (selectedInstitutionName.isNullOrBlank() && !isGovtAspirantSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "தேர்ந்தெடுக்கப்பட்டது",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Pinned Government Exam Aspirant Option (single unified option)
                    if (includeGovtAspirant) {
                        item(key = "inst_govt_exam_aspirant") {
                            Surface(
                                color = if (isGovtAspirantSelected) {
                                    VerifiedEmeraldContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                },
                                border = BorderStroke(
                                    width = if (isGovtAspirantSelected) 1.5.dp else 1.dp,
                                    color = if (isGovtAspirantSelected) VerifiedEmerald else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable {
                                        onSelectGovtAspirant()
                                        onDismiss()
                                    }
                                    .testTag("institution_option_govt_aspirant")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WorkOutline,
                                        contentDescription = null,
                                        tint = if (isGovtAspirantSelected) VerifiedEmerald else ArenaNavyDeep,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "அரசுத் தேர்வு பயிற்சியாளர்",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isGovtAspirantSelected) OnVerifiedEmeraldContainer else MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = "Government Exam Aspirant (TNPSC / UPSC / SSC / TET / Police)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isGovtAspirantSelected) {
                                                OnVerifiedEmeraldContainer.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                            }
                                        )
                                    }
                                    if (isGovtAspirantSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "தேர்ந்தெடுக்கப்பட்டது",
                                            tint = VerifiedEmerald
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredEntries.isEmpty()) {
                        item(key = "inst_empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "பொருந்தும் பள்ளி அல்லது கல்லூரி இல்லை",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (scopeToDistrict && canonicalDistrict != null) {
                                    TextButton(onClick = { scopeToDistrict = false }) {
                                        Text("தமிழ்நாடு முழுவதும் தேடு")
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredEntries, key = { it.effectiveId.ifBlank { "${it.district}_${it.name}" } }) { entry ->
                            val isSelected = !isGovtAspirantSelected &&
                                selectedNorm != null &&
                                InstitutionDirectoryUtils.normalizeName(entry.name) == selectedNorm
                            val isCollege = entry.type == InstitutionType.COLLEGE
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .clickable {
                                        onSelectInstitution(entry)
                                        onDismiss()
                                    }
                                    .testTag("institution_item_${entry.effectiveId}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isCollege) Icons.Filled.AccountBalance else Icons.Filled.School,
                                        contentDescription = null,
                                        tint = if (isCollege) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = entry.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "${InstitutionType.labelTamil(entry.type)} • ${TamilNaduDistricts.tamilLabelFor(entry.district)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (entry.verified) {
                                                Icon(
                                                    imageVector = Icons.Filled.Verified,
                                                    contentDescription = "சரிபார்க்கப்பட்டது",
                                                    tint = VerifiedEmerald,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "தேர்ந்தெடுக்கப்பட்டது",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (allowAddUnlisted) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    OutlinedButton(
                        onClick = { onRequestAddUnlisted(query.trim()) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ArenaNavyDeep),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("institution_add_unlisted_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = ArenaNavyDeep,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "என் பள்ளி / கல்லூரியைச் சேர் (Add Unlisted)",
                            color = ArenaNavyDeep,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dialog enabling a student to add an unlisted Tamil Nadu school or college to Firebase Firestore.
 */
@Composable
fun AddUnlistedInstitutionDialog(
    initialName: String,
    initialDistrict: String?,
    onSubmit: (
        name: String,
        type: String,
        district: String,
        onDone: (InstitutionDirectoryEntry) -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onAdded: (InstitutionDirectoryEntry) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var type by rememberSaveable { mutableStateOf(InstitutionType.SCHOOL) }
    var district by rememberSaveable {
        mutableStateOf(TamilNaduDistricts.findByName(initialDistrict)?.englishName ?: "Chennai")
    }
    var showDistrictPicker by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                text = "புதிய பள்ளி / கல்லூரி சேர்",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "உங்கள் பள்ளி அல்லது கல்லூரி பட்டியலில் இல்லையெனில் இங்கே சேர்க்கவும். இது Firebase பட்டியலில் சேமிக்கப்பட்டு அனைத்து மாணவர்களுக்கும் தெரியும்.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(120)
                        errorMessage = null
                    },
                    label = { Text("பள்ளி / கல்லூரி முழுப் பெயர்") },
                    placeholder = { Text("எ.கா: அரசு மேல்நிலைப் பள்ளி, போரூர்") },
                    singleLine = true,
                    enabled = !saving,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_unlisted_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == InstitutionType.SCHOOL,
                        onClick = { if (!saving) type = InstitutionType.SCHOOL },
                        label = { Text("பள்ளி (School)") },
                        modifier = Modifier.testTag("add_unlisted_type_school")
                    )
                    FilterChip(
                        selected = type == InstitutionType.COLLEGE,
                        onClick = { if (!saving) type = InstitutionType.COLLEGE },
                        label = { Text("கல்லூரி (College)") },
                        modifier = Modifier.testTag("add_unlisted_type_college")
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = !saving) { showDistrictPicker = true }
                        .testTag("add_unlisted_district_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = TamilNaduDistricts.bilingualLabelFor(district),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "மாவட்டம் மாற்று"
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    saving = true
                    errorMessage = null
                    onSubmit(
                        name.trim(),
                        type,
                        district,
                        { entry ->
                            saving = false
                            onAdded(entry)
                        },
                        { err ->
                            saving = false
                            errorMessage = err
                        }
                    )
                },
                enabled = !saving && name.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArenaNavyDeep,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("add_unlisted_save_button")
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("சேர்த்து தேர்ந்தெடு")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !saving,
                modifier = Modifier.testTag("add_unlisted_cancel_button")
            ) {
                Text("ரத்து")
            }
        }
    )

    if (showDistrictPicker) {
        DistrictPickerDialog(
            selectedDistrict = district,
            allowClear = false,
            onSelectDistrict = { picked ->
                if (!picked.isNullOrBlank()) {
                    district = picked
                }
            },
            onDismiss = { showDistrictPicker = false }
        )
    }
}

/**
 * Reusable District + School/College + Government Exam Aspirant filter bar
 * shared across all 4 leaderboards (Top 100, Monthly History, Daily Speed, Paid Tournaments).
 */
@Composable
fun LeaderboardFilterBar(
    filterState: LeaderboardFilterState,
    directory: List<InstitutionDirectoryEntry>,
    extraInstitutions: List<InstitutionDirectoryEntry> = emptyList(),
    shownCount: Int? = null,
    totalCount: Int? = null,
    testTagPrefix: String = "lb_filter",
    onFilterChange: (LeaderboardFilterState) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDistrictPicker by remember { mutableStateOf(false) }
    var showInstitutionPicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. District Filter Chip
            val hasDistrict = !filterState.selectedDistrict.isNullOrBlank()
            FilterChip(
                selected = hasDistrict,
                onClick = { showDistrictPicker = true },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = if (hasDistrict) Icons.Filled.Close else Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (hasDistrict) "மாவட்ட வடிகட்டி நீக்கு" else "மாவட்டம் தேர்ந்தெடு",
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(enabled = hasDistrict) {
                                onFilterChange(filterState.copy(selectedDistrict = null))
                            }
                    )
                },
                label = {
                    Text(
                        text = if (hasDistrict) {
                            TamilNaduDistricts.tamilLabelFor(filterState.selectedDistrict)
                        } else {
                            "மாவட்டம்"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ArenaNavyDeep,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White,
                    selectedTrailingIconColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .testTag("${testTagPrefix}_district_chip")
            )

            // 2. School / College Filter Chip
            val hasInstitution = !filterState.selectedInstitution.isNullOrBlank()
            FilterChip(
                selected = hasInstitution,
                onClick = { showInstitutionPicker = true },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.School,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = if (hasInstitution) Icons.Filled.Close else Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (hasInstitution) "பள்ளி வடிகட்டி நீக்கு" else "பள்ளி/கல்லூரி தேர்ந்தெடு",
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(enabled = hasInstitution) {
                                onFilterChange(filterState.copy(selectedInstitution = null))
                            }
                    )
                },
                label = {
                    Text(
                        text = if (hasInstitution) {
                            filterState.selectedInstitution.orEmpty().take(20)
                        } else {
                            "பள்ளி / கல்லூரி"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ArenaNavyDeep,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White,
                    selectedTrailingIconColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .testTag("${testTagPrefix}_institution_chip")
            )

            // 3. One-Tap Government Exam Aspirant Chip
            FilterChip(
                selected = filterState.govtAspirantOnly,
                onClick = {
                    val nextAspirant = !filterState.govtAspirantOnly
                    onFilterChange(
                        filterState.copy(
                            govtAspirantOnly = nextAspirant,
                            selectedInstitution = if (nextAspirant) null else filterState.selectedInstitution
                        )
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (filterState.govtAspirantOnly) Icons.Filled.Check else Icons.Filled.WorkOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("அரசுத் தேர்வு", maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VerifiedEmerald,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .testTag("${testTagPrefix}_govt_aspirant_chip")
            )
        }

        // Active Filter Summary Banner + Clear All
        if (filterState.hasFacetFilter) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_active_summary")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FilterList,
                            contentDescription = null,
                            tint = ArenaNavyDeep,
                            modifier = Modifier.size(15.dp)
                        )
                        val countText = if (shownCount != null && totalCount != null) {
                            "$shownCount / $totalCount • "
                        } else {
                            ""
                        }
                        Text(
                            text = "${countText}வடிகட்டிய தரம் + மாநிலத் தரம்",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "நீக்கு",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ArenaNavyDeep,
                        modifier = Modifier
                            .clickable {
                                onFilterChange(
                                    filterState.copy(
                                        selectedDistrict = null,
                                        selectedInstitution = null,
                                        govtAspirantOnly = false
                                    )
                                )
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("${testTagPrefix}_clear_all_button")
                    )
                }
            }
        }
    }

    if (showDistrictPicker) {
        DistrictPickerDialog(
            selectedDistrict = filterState.selectedDistrict,
            allowClear = true,
            onSelectDistrict = { picked ->
                onFilterChange(filterState.copy(selectedDistrict = picked))
            },
            onDismiss = { showDistrictPicker = false }
        )
    }

    if (showInstitutionPicker) {
        InstitutionPickerDialog(
            directory = directory,
            selectedDistrict = filterState.selectedDistrict,
            selectedInstitutionName = filterState.selectedInstitution,
            isGovtAspirantSelected = filterState.govtAspirantOnly,
            includeGovtAspirant = true,
            allowClear = true,
            allowAddUnlisted = false,
            extraLeaderboardInstitutions = extraInstitutions,
            onSelectInstitution = { entry ->
                onFilterChange(
                    filterState.copy(
                        selectedInstitution = entry.name,
                        govtAspirantOnly = false
                    )
                )
            },
            onSelectGovtAspirant = {
                onFilterChange(
                    filterState.copy(
                        selectedInstitution = null,
                        govtAspirantOnly = true
                    )
                )
            },
            onClearSelection = {
                onFilterChange(
                    filterState.copy(
                        selectedInstitution = null,
                        govtAspirantOnly = false
                    )
                )
            },
            onDismiss = { showInstitutionPicker = false }
        )
    }
}

/**
 * Compact dual-rank pill shown next to a student's name/row when a leaderboard is filtered,
 * displaying their original statewide rank alongside the filtered rank badge.
 */
@Composable
fun DualStateRankBadge(
    overallStateRank: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = "மாநிலம் #$overallStateRank",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
