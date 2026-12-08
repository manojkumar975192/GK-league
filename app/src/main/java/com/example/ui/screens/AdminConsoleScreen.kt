package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.DrawerSurfaceLight
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminConsoleScreen(
    adminViewModel: AdminViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(adminViewModel) {
        adminViewModel.ensureRewardCatalogSeeded()
    }

    val studentsState by adminViewModel.studentsState.collectAsStateWithLifecycle()
    val tournamentSettings by adminViewModel.tournamentSettings.collectAsStateWithLifecycle()
    val upcomingDateKey by adminViewModel.upcomingDateKeyFlow.collectAsStateWithLifecycle()
    val questionsState by adminViewModel.questionsState.collectAsStateWithLifecycle()
    val lobbyState by adminViewModel.lobbyEntriesState.collectAsStateWithLifecycle()
    val rewardCatalogState by adminViewModel.rewardCatalogState.collectAsStateWithLifecycle()
    val rewardClaimsState by adminViewModel.rewardClaimsState.collectAsStateWithLifecycle()
    val auditLogsState by adminViewModel.auditLogsState.collectAsStateWithLifecycle()
    val adminUsersState by adminViewModel.adminUsersState.collectAsStateWithLifecycle()
    val busy by adminViewModel.busy.collectAsStateWithLifecycle()
    val feedback by adminViewModel.feedback.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showManageAdminsDialog by rememberSaveable { mutableStateOf(false) }

    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val questions = (questionsState as? UiState.Success)?.data.orEmpty()
    val lobbyEntries = (lobbyState as? UiState.Success)?.data.orEmpty()
    val claims = (rewardClaimsState as? UiState.Success)?.data.orEmpty()
    val pendingClaimsCount = claims.count { it.status != "issued" }
    val enrolledLobbyUids = remember(lobbyEntries) { lobbyEntries.map { it.uid }.toSet() }
    val managedStudents = remember(students) { students.filter { it.managedByAdmin } }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = Color.Transparent,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("admin_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Student App"
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.admin_console_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.admin_console_subtitle_ta),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showManageAdminsDialog = true },
                            modifier = Modifier.testTag("admin_manage_admins_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ManageAccounts,
                                contentDescription = "Manage Co-Admins"
                            )
                        }
                        IconButton(
                            onClick = { adminViewModel.refreshAll() },
                            modifier = Modifier.testTag("admin_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh Admin Data"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DrawerSurfaceLight,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.primary
                    )
                )
                if (busy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PastelGradients.ScreenBackdrop)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                // Compact Operational Summary Banner + Tab Switcher
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = ArenaNavyDeep),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_summary_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PastelGradients.HeroBanner)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                        imageVector = Icons.Filled.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = ChampionshipGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Live Database Control • நேரலை கட்டுப்பாடு",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Surface(
                                    color = if (tournamentSettings.paused) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        EmeraldLight.copy(alpha = 0.28f)
                                    },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (tournamentSettings.paused) "PAUSED" else tournamentSettings.formattedStartTimeIst(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdminSummaryMetric(
                                    label = "Students",
                                    value = "${students.size}",
                                    modifier = Modifier.weight(1f)
                                )
                                AdminSummaryMetric(
                                    label = "Questions",
                                    value = "${questions.size}",
                                    modifier = Modifier.weight(1f)
                                )
                                AdminSummaryMetric(
                                    label = "Lobby",
                                    value = "${lobbyEntries.size}",
                                    modifier = Modifier.weight(1f)
                                )
                                AdminSummaryMetric(
                                    label = "Pending Claims",
                                    value = "$pendingClaimsCount",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Action Feedback Banner
                    if (feedback != null) {
                        val fb = feedback!!
                        Surface(
                            color = if (fb.isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                            border = BorderStroke(
                                1.dp,
                                if (fb.isError) MaterialTheme.colorScheme.error else VerifiedEmerald
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_feedback_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = fb.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (fb.isError) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = { adminViewModel.dismissFeedback() },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Dismiss",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 4-Tab Segmented Navigation (Users, Exams, Rewards, Audit)
                    val tabTitles = listOf(
                        "Users" to Icons.Filled.Group,
                        "Exams" to Icons.Filled.EmojiEvents,
                        "Rewards" to Icons.Filled.CardGiftcard,
                        "Audit" to Icons.Filled.History
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_tab_switcher")
                    ) {
                        tabTitles.forEachIndexed { idx, (label, icon) ->
                            SegmentedButton(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabTitles.size),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = ArenaNavyDeep,
                                    activeContentColor = Color.White,
                                    inactiveContainerColor = MaterialTheme.colorScheme.surface,
                                    inactiveContentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("admin_tab_${label.lowercase()}")
                            )
                        }
                    }
                }

                // Active Admin Tab Content
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (selectedTab) {
                        0 -> AdminUsersTab(
                            studentsState = studentsState,
                            currentAdminUid = adminViewModel.currentAdminUid,
                            upcomingDateKey = upcomingDateKey,
                            tournamentSettings = tournamentSettings,
                            enrolledLobbyUids = enrolledLobbyUids,
                            busy = busy,
                            onRetry = { adminViewModel.refreshAll() },
                            onEditProfile = { uid, name, school, grade, reason, onDone ->
                                adminViewModel.editStudentProfile(
                                    targetUid = uid,
                                    displayName = name,
                                    schoolName = school,
                                    gradeLevel = grade,
                                    reason = reason,
                                    onSaved = onDone
                                )
                            },
                            onAdjustPoints = { uid, delta, reason, onDone ->
                                adminViewModel.adjustStudentPoints(
                                    targetUid = uid,
                                    pointsDelta = delta,
                                    reason = reason,
                                    onSaved = onDone
                                )
                            },
                            onToggleBan = { uid, banned, reason, onDone ->
                                adminViewModel.toggleStudentBan(
                                    targetUid = uid,
                                    banned = banned,
                                    reason = reason,
                                    onSaved = onDone
                                )
                            },
                            onCreateDuplicate = { name, school, grade, points, clonedFromUid, enroll, onDone ->
                                adminViewModel.createDuplicateUser(
                                    displayName = name,
                                    schoolName = school,
                                    gradeLevel = grade,
                                    startingPoints = points,
                                    clonedFromUid = clonedFromUid,
                                    enrollInUpcomingLobby = enroll,
                                    onSaved = onDone
                                )
                            },
                            onBulkGenerateDuplicates = { count, grade, points, enroll, onDone ->
                                adminViewModel.bulkGenerateDuplicateUsers(
                                    count = count,
                                    gradeLevel = grade,
                                    startingPoints = points,
                                    enrollInUpcomingLobby = enroll,
                                    onSaved = onDone
                                )
                            },
                            onDeleteDuplicate = { student, onDone ->
                                adminViewModel.deleteDuplicateUser(student = student, onDeleted = onDone)
                            },
                            onEnrollDuplicateLobby = { student, onDone ->
                                adminViewModel.enrollDuplicateUsersInLobby(
                                    students = listOf(student),
                                    onDone = onDone
                                )
                            },
                            onRemoveDuplicateLobby = { regId ->
                                adminViewModel.removeLobbyParticipant(regId)
                            },
                            onSubmitDuplicateScore = { student, correct, wrong, durationSec, rank, pointsEarned, onDone ->
                                adminViewModel.submitDuplicateTournamentScore(
                                    student = student,
                                    correctCount = correct,
                                    wrongCount = wrong,
                                    durationSeconds = durationSec,
                                    rank = rank,
                                    pointsEarned = pointsEarned,
                                    onDone = onDone
                                )
                            }
                        )

                        1 -> AdminTournamentsTab(
                            settings = tournamentSettings,
                            upcomingDateKey = upcomingDateKey,
                            managedStudents = managedStudents,
                            questionsState = questionsState,
                            lobbyState = lobbyState,
                            busy = busy,
                            onRetry = { adminViewModel.refreshAll() },
                            onSaveSettings = { hour, min, window, totalQ, timeLimit, passMark, paused, note ->
                                adminViewModel.saveTournamentSettings(
                                    startHourIst = hour,
                                    startMinuteIst = min,
                                    entryWindowMinutes = window,
                                    totalQuestions = totalQ,
                                    timeLimitMinutes = timeLimit,
                                    passMark = passMark,
                                    paused = paused,
                                    announcement = note
                                )
                            },
                            onSaveQuestion = { existing, std, subj, diff, prompt, correct, wrongs, exp, onDone ->
                                adminViewModel.saveQuestion(
                                    existing = existing,
                                    standard = std,
                                    subject = subj,
                                    difficulty = diff,
                                    prompt = prompt,
                                    correctAnswer = correct,
                                    wrongAnswers = wrongs,
                                    explanation = exp,
                                    onSaved = onDone
                                )
                            },
                            onDeleteQuestion = { qId -> adminViewModel.deleteQuestion(qId) },
                            onRemoveLobbyEntry = { regId -> adminViewModel.removeLobbyParticipant(regId) },
                            onEnrollManagedUsersInLobby = { selected, onDone ->
                                adminViewModel.enrollDuplicateUsersInLobby(
                                    students = selected,
                                    onDone = onDone
                                )
                            }
                        )

                        2 -> AdminRewardsTab(
                            catalogState = rewardCatalogState,
                            claimsState = rewardClaimsState,
                            students = students,
                            busy = busy,
                            onRetry = { adminViewModel.refreshAll() },
                            onSaveReward = { existing, title, subtitle, category, cost, badge, topRank, active, sortOrder, onDone ->
                                adminViewModel.saveRewardItem(
                                    existing = existing,
                                    title = title,
                                    subtitle = subtitle,
                                    category = category,
                                    pointsCost = cost,
                                    badgeText = badge,
                                    requiresMonthlyTopRank = topRank,
                                    active = active,
                                    sortOrder = sortOrder,
                                    onSaved = onDone
                                )
                            },
                            onToggleRewardActive = { rec, active -> adminViewModel.toggleRewardActive(rec, active) },
                            onDeleteReward = { rewardId -> adminViewModel.deleteRewardItem(rewardId) },
                            onUpdateClaimStatus = { uid, claimId, status ->
                                adminViewModel.updateClaimStatus(uid, claimId, status)
                            }
                        )

                        else -> AdminAuditTab(
                            auditLogsState = auditLogsState,
                            onRetry = { adminViewModel.refreshAll() }
                        )
                    }
                }
            }
        }
    }

    if (showManageAdminsDialog) {
        ManageCoAdminsDialog(
            adminUsersState = adminUsersState,
            currentAdminUid = adminViewModel.currentAdminUid,
            busy = busy,
            onAddCoAdmin = { uid, email, displayName, onDone ->
                adminViewModel.addCoAdmin(
                    targetUid = uid,
                    email = email,
                    displayName = displayName,
                    onSaved = onDone
                )
            },
            onRemoveCoAdmin = { uid, name ->
                adminViewModel.removeCoAdmin(targetUid = uid, targetName = name)
            },
            onDismiss = { showManageAdminsDialog = false }
        )
    }
}

@Composable
private fun AdminSummaryMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
