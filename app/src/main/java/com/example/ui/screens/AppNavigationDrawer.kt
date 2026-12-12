package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.StudentProfile
import com.example.ui.components.StudentAvatar
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.PastelGradients

enum class DrawerDestination(
    val labelRes: Int,
    val subtitle: String,
    val icon: ImageVector,
    val testTag: String
) {
    DASHBOARD(
        labelRes = R.string.drawer_dashboard,
        subtitle = "தினசரி தேர்வு & பயிற்சி",
        icon = Icons.Filled.Dashboard,
        testTag = "drawer_item_dashboard"
    ),
    TOURNAMENT_LOBBY(
        labelRes = R.string.drawer_tournament_lobby,
        subtitle = "இரவு 8 PM பங்கேற்பாளர்கள் & Join",
        icon = Icons.Filled.Groups,
        testTag = "drawer_item_tournament_lobby"
    ),
    PAID_TOURNAMENTS(
        labelRes = R.string.drawer_paid_tournaments,
        subtitle = "காலை 8 AM, மதியம் 3 PM & சிறப்புப் போட்டிகள்",
        icon = Icons.Filled.EmojiEvents,
        testTag = "drawer_item_paid_tournaments"
    ),
    EDIT_PROFILE(
        labelRes = R.string.drawer_edit_profile,
        subtitle = "படம், கைபேசி எண் & முகவரி",
        icon = Icons.Filled.Person,
        testTag = "drawer_item_edit_profile"
    ),
    HISTORY(
        labelRes = R.string.drawer_history,
        subtitle = "தேர்வுகள், பயிற்சி & பரிசுகள்",
        icon = Icons.Filled.History,
        testTag = "drawer_item_history"
    ),
    REWARD_STORE(
        labelRes = R.string.drawer_reward_store,
        subtitle = "பரிசு அட்டைகள் & சான்றிதழ்",
        icon = Icons.Filled.CardGiftcard,
        testTag = "drawer_item_reward_store"
    ),
    STREAK_TRACKER(
        labelRes = R.string.drawer_streak_tracker,
        subtitle = "தினசரி (+1–+5) & மைல்கல் போனஸ்",
        icon = Icons.Filled.LocalFireDepartment,
        testTag = "drawer_item_streak_tracker"
    ),
    REFER_AND_EARN(
        labelRes = R.string.drawer_refer_earn,
        subtitle = "+100 புள்ளிகள் (₹5) / நண்பர்",
        icon = Icons.Filled.GroupAdd,
        testTag = "drawer_item_refer_earn"
    ),
    RULES(
        labelRes = R.string.drawer_rules,
        subtitle = "8 PM தேர்வு & மதிப்பெண் விதி",
        icon = Icons.Filled.Gavel,
        testTag = "drawer_item_rules"
    ),
    CHAT_US(
        labelRes = R.string.drawer_chat_us,
        subtitle = "Firestore நேரலை ஆதரவு",
        icon = Icons.AutoMirrored.Filled.Chat,
        testTag = "drawer_item_chat_us"
    ),
    HELP(
        labelRes = R.string.drawer_help,
        subtitle = "கேள்விகள் & வழிகாட்டி",
        icon = Icons.AutoMirrored.Filled.HelpOutline,
        testTag = "drawer_item_help"
    ),
    SETTINGS(
        labelRes = R.string.drawer_settings,
        subtitle = "ஒளி/இருள் முறை & வண்ணத் தீம்",
        icon = Icons.Filled.Settings,
        testTag = "drawer_item_settings"
    ),
    ADMIN_CONSOLE(
        labelRes = R.string.drawer_admin_console,
        subtitle = "Users, Tournaments & Rewards",
        icon = Icons.Filled.AdminPanelSettings,
        testTag = "drawer_item_admin_console"
    )
}

enum class DrawerOverlayScreen {
    TOURNAMENT_LOBBY,
    PAID_TOURNAMENTS,
    EDIT_PROFILE,
    HISTORY,
    STREAK_TRACKER,
    REFER_AND_EARN,
    RULES,
    CHAT_US,
    HELP,
    SETTINGS,
    ADMIN_CONSOLE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GKLeagueTopBar(
    title: String,
    rewardPoints: Long,
    isAdmin: Boolean = false,
    onOpenDrawer: () -> Unit,
    onPointsClick: () -> Unit,
    onOpenAdminConsole: () -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            navigationIcon = {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("hamburger_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = stringResource(R.string.drawer_open_desc)
                    )
                }
            },
            title = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            actions = {
                if (isAdmin) {
                    IconButton(
                        onClick = onOpenAdminConsole,
                        modifier = Modifier.testTag("topbar_admin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = stringResource(R.string.admin_console_title),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    onClick = onPointsClick,
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .heightIn(min = 36.dp)
                        .testTag("topbar_points_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = "லீக் புள்ளிகள்",
                            tint = ChampionshipGold,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "$rewardPoints புள்ளி",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.primary
            )
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun GKLeagueDrawerSheet(
    student: StudentProfile,
    activeDestination: DrawerDestination?,
    isAdmin: Boolean = false,
    onSelectDestination: (DrawerDestination) -> Unit,
    onSignOut: () -> Unit
) {
    val initial = student.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "த"

    val primaryItems = listOf(
        DrawerDestination.DASHBOARD,
        DrawerDestination.TOURNAMENT_LOBBY,
        DrawerDestination.PAID_TOURNAMENTS,
        DrawerDestination.EDIT_PROFILE,
        DrawerDestination.HISTORY,
        DrawerDestination.REWARD_STORE,
        DrawerDestination.STREAK_TRACKER,
        DrawerDestination.REFER_AND_EARN
    )
    val supportItems = listOf(
        DrawerDestination.SETTINGS,
        DrawerDestination.RULES,
        DrawerDestination.CHAT_US,
        DrawerDestination.HELP
    )

    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("hamburger_drawer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Pastel-Indigo Gradient Student Header Card
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PastelGradients.HeroBanner)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudentAvatar(
                            profilePictureUrl = student.profilePictureUrl,
                            displayName = student.displayName.ifBlank { "தமிழ் மாணவர்" },
                            size = 48.dp,
                            borderColor = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.testTag("drawer_student_avatar")
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = student.displayName.ifBlank { "தமிழ் மாணவர்" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = student.schoolName.ifBlank { "Vinaval மாணவர்" },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EmojiEvents,
                                    contentDescription = null,
                                    tint = ChampionshipGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${student.rewardPoints} புள்ளி",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = student.gradeLevel.ifBlank { "வகுப்பு" },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            DrawerSectionLabel(text = "முதன்மைப் பிரிவுகள்")

            primaryItems.forEach { dest ->
                DrawerNavItemRow(
                    destination = dest,
                    selected = activeDestination == dest,
                    onClick = { onSelectDestination(dest) }
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            DrawerSectionLabel(text = "அமைப்புகள் & ஆதரவு")

            supportItems.forEach { dest ->
                DrawerNavItemRow(
                    destination = dest,
                    selected = activeDestination == dest,
                    onClick = { onSelectDestination(dest) }
                )
            }

            if (isAdmin) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                DrawerSectionLabel(text = "Admin Control • நிர்வாகம்")
                DrawerNavItemRow(
                    destination = DrawerDestination.ADMIN_CONSOLE,
                    selected = activeDestination == DrawerDestination.ADMIN_CONSOLE,
                    onClick = { onSelectDestination(DrawerDestination.ADMIN_CONSOLE) }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(6.dp))

            OutlinedButton(
                onClick = onSignOut,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("drawer_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.drawer_sign_out),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
    )
}

@Composable
private fun DrawerNavItemRow(
    destination: DrawerDestination,
    selected: Boolean,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        selected = selected,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = destination.icon,
                contentDescription = stringResource(destination.labelRes)
            )
        },
        label = {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = stringResource(destination.labelRes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = destination.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
            selectedTextColor = MaterialTheme.colorScheme.onPrimary,
            unselectedContainerColor = Color.Transparent,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = Modifier
            .heightIn(min = 52.dp)
            .testTag(destination.testTag)
    )
}
