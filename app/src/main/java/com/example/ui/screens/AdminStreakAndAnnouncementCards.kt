package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.example.data.AnnouncementPriority
import com.example.data.StreakSettings
import com.example.data.TournamentSettings
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.VerifiedEmerald

/**
 * Dedicated Admin Announcement Composer with Title, Message, Priority styling & Live Preview.
 * Publishes directly to `app_config/tournament_settings` and writes an audit log entry.
 */
@Composable
internal fun AdminAnnouncementComposerCard(
    settings: TournamentSettings,
    busy: Boolean,
    onSaveAnnouncement: (title: String?, message: String?, priority: String?) -> Unit
) {
    var title by remember { mutableStateOf(settings.announcementTitle.orEmpty()) }
    var message by remember { mutableStateOf(settings.announcement.orEmpty()) }
    var priority by remember { mutableStateOf(AnnouncementPriority.normalize(settings.announcementPriority)) }

    LaunchedEffect(settings.announcementTitle, settings.announcement, settings.announcementPriority) {
        title = settings.announcementTitle.orEmpty()
        message = settings.announcement.orEmpty()
        priority = AnnouncementPriority.normalize(settings.announcementPriority)
    }

    val hasLiveContent = title.isNotBlank() || message.isNotBlank()

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_announcement_composer_card")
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
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = ArenaNavyDeep
                    )
                    Column {
                        Text(
                            text = "App-Wide Announcement • அறிவிப்பு பலகை",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Shown live on Arena & Tournament Lobby screens",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!settings.announcement.isNullOrBlank() || !settings.announcementTitle.isNullOrBlank()) {
                    AdminStatusPill(
                        text = "LIVE",
                        color = VerifiedEmerald
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Announcement Title (Optional) • தலைப்பு") },
                placeholder = { Text("e.g., Sunday Mega GK Championship") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_announcement_title_input")
            )

            OutlinedTextField(
                value = message,
                onValueChange = { message = it.take(240) },
                label = { Text("Announcement Message • அறிவிப்பு செய்தி") },
                placeholder = { Text("Enter message shown to all students across Tamil Nadu…") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_announcement_message_input")
            )

            Text(
                text = "Priority Level • முன்னுரிமை",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options = listOf(
                    Triple(AnnouncementPriority.INFO, "Info", ArenaNavyDeep),
                    Triple(AnnouncementPriority.IMPORTANT, "Important", ChampionshipGold),
                    Triple(AnnouncementPriority.URGENT, "Urgent", ErrorCrimson)
                )
                options.forEach { (key, label, color) ->
                    FilterChip(
                        selected = priority == key,
                        onClick = { priority = key },
                        label = { Text(label, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = color,
                            selectedLabelColor = if (key == AnnouncementPriority.IMPORTANT) ArenaNavyDeep else Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_announcement_priority_$key")
                    )
                }
            }

            // Live Student Banner Preview
            if (hasLiveContent) {
                val (previewBg, previewBorder, previewAccent, previewIcon) = when (priority) {
                    AnnouncementPriority.URGENT -> Quadruple(
                        MaterialTheme.colorScheme.errorContainer,
                        ErrorCrimson,
                        ErrorCrimson,
                        Icons.Filled.Warning
                    )
                    AnnouncementPriority.IMPORTANT -> Quadruple(
                        ChampionshipGold.copy(alpha = 0.2f),
                        ChampionshipGold,
                        ArenaNavyDeep,
                        Icons.Filled.NotificationsActive
                    )
                    else -> Quadruple(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        ArenaNavyDeep.copy(alpha = 0.45f),
                        ArenaNavyDeep,
                        Icons.Filled.Campaign
                    )
                }
                Surface(
                    color = previewBg,
                    border = BorderStroke(1.dp, previewBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = previewIcon,
                            contentDescription = null,
                            tint = previewAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "PREVIEW • ${AnnouncementPriority.label(priority)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = previewAccent
                            )
                            if (title.isNotBlank()) {
                                Text(
                                    text = title.trim(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (message.isNotBlank()) {
                                Text(
                                    text = message.trim(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onSaveAnnouncement(
                            title.trim().ifBlank { null },
                            message.trim().ifBlank { null },
                            priority
                        )
                    },
                    enabled = !busy && hasLiveContent,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_publish_announcement_button")
                ) {
                    Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Publish Live • வெளியிடு", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        title = ""
                        message = ""
                        priority = AnnouncementPriority.INFO
                        onSaveAnnouncement(null, null, AnnouncementPriority.INFO)
                    },
                    enabled = !busy && (!settings.announcement.isNullOrBlank() || !settings.announcementTitle.isNullOrBlank() || hasLiveContent),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(0.8f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_clear_announcement_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = null,
                        tint = ErrorCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear", color = ErrorCrimson, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Admin Daily Streak Bonus Configuration Card backed by `app_config/streak_settings`.
 * Configures live escalating daily bonuses (Day 1..5+) and Milestone bonuses (Day 3/7/14/30).
 */
@Composable
internal fun AdminStreakSettingsCard(
    streakSettings: StreakSettings,
    busy: Boolean,
    onSaveStreakSettings: (StreakSettings) -> Unit
) {
    var enabled by remember { mutableStateOf(streakSettings.enabled) }
    var d1 by remember { mutableStateOf(streakSettings.day1Bonus.toString()) }
    var d2 by remember { mutableStateOf(streakSettings.day2Bonus.toString()) }
    var d3 by remember { mutableStateOf(streakSettings.day3Bonus.toString()) }
    var d4 by remember { mutableStateOf(streakSettings.day4Bonus.toString()) }
    var d5 by remember { mutableStateOf(streakSettings.day5PlusBonus.toString()) }
    var m3 by remember { mutableStateOf(streakSettings.milestone3Bonus.toString()) }
    var m7 by remember { mutableStateOf(streakSettings.milestone7Bonus.toString()) }
    var m14 by remember { mutableStateOf(streakSettings.milestone14Bonus.toString()) }
    var m30 by remember { mutableStateOf(streakSettings.milestone30Bonus.toString()) }
    var formError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(streakSettings) {
        enabled = streakSettings.enabled
        d1 = streakSettings.day1Bonus.toString()
        d2 = streakSettings.day2Bonus.toString()
        d3 = streakSettings.day3Bonus.toString()
        d4 = streakSettings.day4Bonus.toString()
        d5 = streakSettings.day5PlusBonus.toString()
        m3 = streakSettings.milestone3Bonus.toString()
        m7 = streakSettings.milestone7Bonus.toString()
        m14 = streakSettings.milestone14Bonus.toString()
        m30 = streakSettings.milestone30Bonus.toString()
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_streak_settings_card")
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
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = ChampionshipGold
                    )
                    Column {
                        Text(
                            text = "Daily Streak Bonus Rules • தொடர் போனஸ்",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (enabled) "Active for student daily check-ins" else "Streak bonuses currently paused",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    modifier = Modifier.testTag("admin_streak_enabled_switch")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Escalating Daily Bonus (0–50 pts)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StreakNumberField("Day 1", d1, { d1 = it }, Modifier.weight(1f), "admin_streak_day1_input")
                StreakNumberField("Day 2", d2, { d2 = it }, Modifier.weight(1f), "admin_streak_day2_input")
                StreakNumberField("Day 3", d3, { d3 = it }, Modifier.weight(1f), "admin_streak_day3_input")
                StreakNumberField("Day 4", d4, { d4 = it }, Modifier.weight(1f), "admin_streak_day4_input")
                StreakNumberField("Day 5+", d5, { d5 = it }, Modifier.weight(1f), "admin_streak_day5_input")
            }

            Text(
                text = "Milestone Bonus Points (0–500 pts)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StreakNumberField("3 Days", m3, { m3 = it }, Modifier.weight(1f), "admin_streak_m3_input")
                StreakNumberField("7 Days", m7, { m7 = it }, Modifier.weight(1f), "admin_streak_m7_input")
                StreakNumberField("14 Days", m14, { m14 = it }, Modifier.weight(1f), "admin_streak_m14_input")
                StreakNumberField("30 Days", m30, { m30 = it }, Modifier.weight(1f), "admin_streak_m30_input")
            }

            if (formError != null) {
                Text(
                    text = formError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val v1 = d1.toIntOrNull()
                        val v2 = d2.toIntOrNull()
                        val v3 = d3.toIntOrNull()
                        val v4 = d4.toIntOrNull()
                        val v5 = d5.toIntOrNull()
                        val vm3 = m3.toIntOrNull()
                        val vm7 = m7.toIntOrNull()
                        val vm14 = m14.toIntOrNull()
                        val vm30 = m30.toIntOrNull()

                        when {
                            listOf(v1, v2, v3, v4, v5).any { it == null || it !in 0..50 } ->
                                formError = "Daily bonuses must be whole numbers between 0 and 50."
                            listOf(vm3, vm7, vm14, vm30).any { it == null || it !in 0..500 } ->
                                formError = "Milestone bonuses must be whole numbers between 0 and 500."
                            else -> {
                                formError = null
                                onSaveStreakSettings(
                                    StreakSettings(
                                        enabled = enabled,
                                        day1Bonus = v1!!,
                                        day2Bonus = v2!!,
                                        day3Bonus = v3!!,
                                        day4Bonus = v4!!,
                                        day5PlusBonus = v5!!,
                                        milestone3Bonus = vm3!!,
                                        milestone7Bonus = vm7!!,
                                        milestone14Bonus = vm14!!,
                                        milestone30Bonus = vm30!!
                                    )
                                )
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
                        .weight(1.4f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_save_streak_rules_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Streak Rules", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        val defaults = StreakSettings()
                        enabled = defaults.enabled
                        d1 = defaults.day1Bonus.toString()
                        d2 = defaults.day2Bonus.toString()
                        d3 = defaults.day3Bonus.toString()
                        d4 = defaults.day4Bonus.toString()
                        d5 = defaults.day5PlusBonus.toString()
                        m3 = defaults.milestone3Bonus.toString()
                        m7 = defaults.milestone7Bonus.toString()
                        m14 = defaults.milestone14Bonus.toString()
                        m30 = defaults.milestone30Bonus.toString()
                        formError = null
                    },
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(0.8f)
                        .heightIn(min = 48.dp)
                        .testTag("admin_reset_streak_defaults_button")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Defaults", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StreakNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit).take(3)) },
        label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = modifier.testTag(tag)
    )
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
