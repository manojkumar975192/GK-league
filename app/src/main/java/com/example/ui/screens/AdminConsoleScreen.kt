package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.example.data.SecurityAlertStatus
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
    initialTab: Int = 0,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(adminViewModel) {
        adminViewModel.ensureRewardCatalogSeeded()
    }

    val studentsState by adminViewModel.studentsState.collectAsStateWithLifecycle()
    val tournamentSettings by adminViewModel.tournamentSettings.collectAsStateWithLifecycle()
    val streakSettings by adminViewModel.streakSettings.collectAsStateWithLifecycle()
    val institutionsState by adminViewModel.institutionsState.collectAsStateWithLifecycle()
    val builtInQuestions by adminViewModel.builtInQuestions.collectAsStateWithLifecycle()
    val upcomingDateKey by adminViewModel.upcomingDateKeyFlow.collectAsStateWithLifecycle()
    val todayDateKey by adminViewModel.todayDateKeyFlow.collectAsStateWithLifecycle()
    val questionsState by adminViewModel.questionsState.collectAsStateWithLifecycle()
    val lobbyState by adminViewModel.lobbyEntriesState.collectAsStateWithLifecycle()
    val liveLeaderboardState by adminViewModel.liveLeaderboardState.collectAsStateWithLifecycle()
    val rewardCatalogState by adminViewModel.rewardCatalogState.collectAsStateWithLifecycle()
    val rewardClaimsState by adminViewModel.rewardClaimsState.collectAsStateWithLifecycle()
    val securityAlertsState by adminViewModel.securityAlertsState.collectAsStateWithLifecycle()
    val inspectedLedgerStudent by adminViewModel.inspectedLedgerStudent.collectAsStateWithLifecycle()
    val inspectedStudentLedgerState by adminViewModel.inspectedStudentLedgerState.collectAsStateWithLifecycle()
    val auditLogsState by adminViewModel.auditLogsState.collectAsStateWithLifecycle()
    val adminUsersState by adminViewModel.adminUsersState.collectAsStateWithLifecycle()
    val paidTournamentsState by adminViewModel.paidTournamentsState.collectAsStateWithLifecycle()
    val paidRegistrationsState by adminViewModel.paidRegistrationsState.collectAsStateWithLifecycle()
    val busy by adminViewModel.busy.collectAsStateWithLifecycle()
    val feedback by adminViewModel.feedback.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 5)) }
    LaunchedEffect(initialTab) {
        if (initialTab in 0..5) {
            selectedTab = initialTab
        }
    }
    var showManageAdminsDialog by rememberSaveable { mutableStateOf(false) }

    val students = (studentsState as? UiState.Success)?.data.orEmpty()
    val questions = (questionsState as? UiState.Success)?.data.orEmpty()
    val institutions = (institutionsState as? UiState.Success)?.data.orEmpty()
    val unverifiedInstitutionsCount = remember(institutions) { institutions.count { !it.verified } }
    val totalCombinedQuestions = remember(questions, builtInQuestions) {
        val customIds = questions.map { it.docId.ifBlank { it.prompt } }.toSet()
        questions.size + builtInQuestions.count { it.docId.ifBlank { it.prompt } !in customIds }
    }
    val lobbyEntries = (lobbyState as? UiState.Success)?.data.orEmpty()
    val claims = (rewardClaimsState as? UiState.Success)?.data.orEmpty()
    val pendingClaimsCount = claims.count { it.status != "issued" }
    val securityAlerts = (securityAlertsState as? UiState.Success)?.data.orEmpty()
    val openSecurityAlertsCount = remember(securityAlerts) {
        securityAlerts.count { it.status == SecurityAlertStatus.OPEN }
    }
    val openSecurityAlertsByUid = remember(securityAlerts) {
        securityAlerts
            .filter { it.status == SecurityAlertStatus.OPEN && it.uid.isNotBlank() }
            .groupingBy { it.uid }
            .eachCount()
    }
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
                                    value = "$totalCombinedQuestions",
                                    modifier = Modifier.weight(1f)
                                )
                                AdminSummaryMetric(
                                    label = "Directory",
                                    value = "${institutions.size}",
                                    modifier = Modifier.weight(1f)
                                )
                                AdminSummaryMetric(
                                    label = "Alerts",
                                    value = "$openSecurityAlertsCount",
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

                    // 6-Tab Horizontally Scrollable Navigation Bar (Users, Exams, Directory, Rewards, Security, Audit)
                    val tabItems = listOf(
                        Triple("Users", Icons.Filled.Group, 0),
                        Triple("Exams", Icons.Filled.EmojiEvents, 0),
                        Triple("Directory", Icons.Filled.AccountBalance, unverifiedInstitutionsCount),
                        Triple("Rewards", Icons.Filled.CardGiftcard, pendingClaimsCount),
                        Triple("Security", Icons.Filled.Security, openSecurityAlertsCount),
                        Triple("Audit", Icons.Filled.History, 0)
                    )
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_tab_switcher"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        itemsIndexed(tabItems) { idx, (label, icon, badgeCount) ->
                            val selected = selectedTab == idx
                            Surface(
                                color = if (selected) ArenaNavyDeep else MaterialTheme.colorScheme.surface,
                                contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ArenaNavyDeep else MaterialTheme.colorScheme.outlineVariant
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { selectedTab = idx }
                                    .testTag("admin_tab_${label.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    if (badgeCount > 0) {
                                        Surface(
                                            color = if (selected) ChampionshipGold else MaterialTheme.colorScheme.error,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = if (badgeCount > 99) "99+" else "$badgeCount",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (selected) ArenaNavyDeep else Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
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
                            institutions = institutions,
                            currentAdminUid = adminViewModel.currentAdminUid,
                            upcomingDateKey = upcomingDateKey,
                            tournamentSettings = tournamentSettings,
                            enrolledLobbyUids = enrolledLobbyUids,
                            busy = busy,
                            onRetry = { adminViewModel.refreshAll() },
                            onEditProfile = { uid, name, school, grade, district, institutionType, phone, address, reason, onDone ->
                                adminViewModel.editStudentProfile(
                                    targetUid = uid,
                                    displayName = name,
                                    schoolName = school,
                                    gradeLevel = grade,
                                    district = district,
                                    institutionType = institutionType,
                                    phoneNumber = phone,
                                    address = address,
                                    reason = reason,
                                    onSaved = onDone
                                )
                            },
                            onEditStreak = { uid, currentStreak, bestStreak, resetStreak, reason, onDone ->
                                adminViewModel.editStudentStreak(
                                    targetUid = uid,
                                    currentStreak = currentStreak,
                                    bestStreak = bestStreak,
                                    resetStreak = resetStreak,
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
                            streakSettings = streakSettings,
                            upcomingDateKey = upcomingDateKey,
                            todayDateKey = todayDateKey,
                            managedStudents = managedStudents,
                            questionsState = questionsState,
                            builtInQuestions = builtInQuestions,
                            lobbyState = lobbyState,
                            liveLeaderboardState = liveLeaderboardState,
                            paidTournamentsState = paidTournamentsState,
                            paidRegistrationsState = paidRegistrationsState,
                            busy = busy,
                            onRetry = { adminViewModel.refreshAll() },
                            onSaveAnnouncement = { title, message, priority ->
                                adminViewModel.saveAnnouncement(
                                    title = title,
                                    message = message,
                                    priority = priority
                                )
                            },
                            onSaveStreakSettings = { updatedStreak ->
                                adminViewModel.saveStreakSettings(updatedStreak)
                            },
                            onSaveSettings = { hour, min, window, resHour, resMin, totalQ, timeLimit, passMark, paused, note ->
                                adminViewModel.saveTournamentSettings(
                                    startHourIst = hour,
                                    startMinuteIst = min,
                                    entryWindowMinutes = window,
                                    resultHourIst = resHour,
                                    resultMinuteIst = resMin,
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
                            },
                            onEditLeaderboardEntry = { existing, rank, adminRankOverride, totalQs, correct, wrong, score, passed, durSec, pts, allocated, reason, onDone ->
                                adminViewModel.editTournamentSubmission(
                                    existing = existing,
                                    rank = rank,
                                    adminRankOverride = adminRankOverride,
                                    totalQuestions = totalQs,
                                    correctCount = correct,
                                    wrongCount = wrong,
                                    score = score,
                                    passed = passed,
                                    durationSeconds = durSec,
                                    pointsEarned = pts,
                                    pointsAllocated = allocated,
                                    reason = reason,
                                    onSaved = onDone
                                )
                            },
                            onSeedTodayDefaultPaidTournaments = { dateKey ->
                                adminViewModel.seedTodayDefaultPaidTournaments(dateKey)
                            },
                            onSavePaidTournament = { existing, title, subtitle, dateKey, slotType, sh, sm, win, rh, rm, fee, p1, p23, p410, pPass, totalQ, dur, passMark, hidden, onDone ->
                                adminViewModel.savePaidTournament(
                                    existing = existing,
                                    title = title,
                                    subtitle = subtitle,
                                    dateKey = dateKey,
                                    slotType = slotType,
                                    startHourIst = sh,
                                    startMinuteIst = sm,
                                    entryWindowMinutes = win,
                                    resultHourIst = rh,
                                    resultMinuteIst = rm,
                                    entryFeePoints = fee,
                                    firstPrizePoints = p1,
                                    secondThirdPrizePoints = p23,
                                    topTenPrizePoints = p410,
                                    passPrizePoints = pPass,
                                    totalQuestions = totalQ,
                                    timeLimitMinutes = dur,
                                    passMark = passMark,
                                    hidden = hidden,
                                    onSaved = onDone
                                )
                            },
                            onTogglePaidTournamentHidden = { tournament, hidden ->
                                adminViewModel.togglePaidTournamentHidden(tournament, hidden)
                            },
                            onCancelPaidTournamentAndRefund = { tournament, reason, onDone ->
                                adminViewModel.cancelPaidTournamentAndRefund(
                                    tournament = tournament,
                                    reason = reason,
                                    onCancelled = onDone
                                )
                            }
                        )

                        2 -> AdminDirectoryTab(
                            institutionsState = institutionsState,
                            busy = busy,
                            onRetry = { adminViewModel.refreshAll() },
                            onSaveInstitution = { existing, name, type, district, verified, onDone ->
                                adminViewModel.saveInstitution(
                                    existing = existing,
                                    name = name,
                                    type = type,
                                    district = district,
                                    verified = verified,
                                    onSaved = onDone
                                )
                            },
                            onSetVerified = { entry, verified ->
                                adminViewModel.setInstitutionVerified(entry, verified)
                            },
                            onDeleteInstitution = { entry, onDone ->
                                adminViewModel.deleteInstitution(entry, onDeleted = onDone)
                            },
                            onSeedToFirebase = { adminViewModel.seedInstitutionsToFirebase() }
                        )

                        3 -> AdminRewardsTab(
                            catalogState = rewardCatalogState,
                            claimsState = rewardClaimsState,
                            students = students,
                            openSecurityAlertCountByUid = openSecurityAlertsByUid,
                            busy = busy,
                            onRetry = { adminViewModel.refreshAll() },
                            onInspectLedger = { uid, name ->
                                adminViewModel.inspectStudentLedger(uid, name)
                            },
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

                        4 -> AdminSecurityTab(
                            alertsState = securityAlertsState,
                            students = students,
                            busy = busy,
                            onRetry = { adminViewModel.refreshAll() },
                            onInspectLedger = { uid, name ->
                                adminViewModel.inspectStudentLedger(uid, name)
                            },
                            onReviewAlert = { alert, note, onDone ->
                                adminViewModel.reviewSecurityAlert(alert, note, onDone)
                            },
                            onDismissAlert = { alert, note, onDone ->
                                adminViewModel.dismissSecurityAlert(alert, note, onDone)
                            },
                            onBanStudent = { uid, reason, onDone ->
                                adminViewModel.toggleStudentBan(
                                    targetUid = uid,
                                    banned = true,
                                    reason = reason,
                                    onSaved = onDone
                                )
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

    inspectedLedgerStudent?.let { (targetUid, targetName) ->
        StudentPointLedgerDialog(
            studentUid = targetUid,
            studentName = targetName,
            ledgerState = inspectedStudentLedgerState,
            onDismiss = { adminViewModel.clearInspectedStudentLedger() }
        )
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
