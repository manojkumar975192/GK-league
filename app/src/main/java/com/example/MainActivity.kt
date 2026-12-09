package com.example

import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.ads.AdMobInitializer
import com.example.ads.AppOpenAdController
import com.example.ads.BannerAdSlot
import com.example.ads.FullScreenAdCoordinator
import com.example.ads.InterstitialAdController
import com.example.ads.RewardedAdController
import com.example.ads.findHostActivity
import com.example.data.AdminRepository
import com.example.data.signOutUser
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.ArenaScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DrawerDestination
import com.example.ui.screens.DrawerOverlayScreen
import com.example.ui.screens.EditProfileScreen
import com.example.ui.screens.GKLeagueDrawerSheet
import com.example.ui.screens.GKLeagueTopBar
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.QuizSprintScreen
import com.example.ui.screens.ReferAndEarnScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.SupportChatScreen
import com.example.ui.screens.TournamentLobbyScreen
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.DrawerSurfaceLight
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GKLeagueTheme
import com.example.ui.theme.PastelGradients
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.GKLeagueViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private fun ensureFirebaseInitialized(context: Context): Boolean {
    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context) != null
        } else {
            true
        }
    } catch (e: Exception) {
        Log.e("MainActivity", "FirebaseApp initialization failed", e)
        false
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 0: Ensure FirebaseApp is initialized safely without crashing if google-services.json was omitted
        ensureFirebaseInitialized(this)

        // STEP 1: Initialize student-safe Google Mobile Ads SDK
        try {
            AdMobInitializer.initialize(this)
        } catch (e: Exception) {
            Log.e("MainActivity", "AdMob initialization failed", e)
        }

        // STEP 2: Full edge-to-edge display
        enableEdgeToEdge()

        setContent {
            GKLeagueTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    GKLeagueRoot()
                }
            }
        }
    }
}

private data class NavDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(R.string.nav_arena, Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports, "nav_tab_arena"),
    NavDestination(R.string.nav_ranks, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_tab_ranks"),
    NavDestination(R.string.nav_stats, Icons.Filled.Insights, Icons.Outlined.Insights, "nav_tab_stats"),
    NavDestination(R.string.nav_rewards, Icons.Filled.CardGiftcard, Icons.Outlined.CardGiftcard, "nav_tab_rewards")
)

@Composable
private fun GKLeagueRoot() {
    val rootContext = LocalContext.current
    val firebaseAuth = remember(rootContext) {
        if (ensureFirebaseInitialized(rootContext)) {
            runCatching { Firebase.auth }.onFailure {
                Log.e("MainActivity", "Failed to obtain FirebaseAuth instance", it)
            }.getOrNull()
        } else {
            null
        }
    }

    if (firebaseAuth == null) {
        FirebaseConfigMissingScreen()
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val appOpenAdController = remember(rootContext) { AppOpenAdController(rootContext) }
    val interstitialAdController = remember(rootContext) { InterstitialAdController(rootContext) }
    val rewardedAdController = remember(rootContext) { RewardedAdController(rootContext) }

    LaunchedEffect(appOpenAdController, interstitialAdController, rewardedAdController) {
        appOpenAdController.showWhenReadyOnColdStart { rootContext.findHostActivity() }
        interstitialAdController.preload()
        rewardedAdController.preload()
    }

    DisposableEffect(lifecycleOwner, appOpenAdController) {
        var wentToBackground = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    wentToBackground = true
                }
                Lifecycle.Event.ON_START -> {
                    if (wentToBackground) {
                        wentToBackground = false
                        appOpenAdController.showOnForegroundResume(rootContext.findHostActivity())
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var currentUser by remember { mutableStateOf(firebaseAuth.currentUser) }
    var isEmailVerified by remember { mutableStateOf(firebaseAuth.currentUser?.isEmailVerified == true) }
    var signedInDisplayName by remember { mutableStateOf(firebaseAuth.currentUser?.displayName) }
    var signedInEmail by remember { mutableStateOf(firebaseAuth.currentUser?.email) }
    var sawAuthScreenThisSession by rememberSaveable {
        mutableStateOf(
            firebaseAuth.currentUser == null || firebaseAuth.currentUser?.isEmailVerified != true
        )
    }

    DisposableEffect(firebaseAuth) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val updated = auth.currentUser
            currentUser = updated
            isEmailVerified = updated?.isEmailVerified == true
            signedInDisplayName = updated?.displayName
            signedInEmail = updated?.email
            if (updated == null || !updated.isEmailVerified) {
                sawAuthScreenThisSession = true
            }
        }
        firebaseAuth.addAuthStateListener(listener)
        onDispose { firebaseAuth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val isSignedInAndVerified = user != null && isEmailVerified

    DisposableEffect(isSignedInAndVerified) {
        FullScreenAdCoordinator.isInAuthScreen = !isSignedInAndVerified
        onDispose { }
    }

    if (!isSignedInAndVerified) {
        AuthScreen(
            requiresEmailVerification = user != null && !isEmailVerified,
            signedInDisplayName = signedInDisplayName,
            signedInEmail = signedInEmail,
            onAuthStateUpdated = {
                val refreshed = firebaseAuth.currentUser
                currentUser = refreshed
                isEmailVerified = refreshed?.isEmailVerified == true
                signedInDisplayName = refreshed?.displayName
                signedInEmail = refreshed?.email
            },
            onSignedOut = {
                currentUser = null
                isEmailVerified = false
                signedInDisplayName = null
                signedInEmail = null
                sawAuthScreenThisSession = true
            }
        )
    } else {
        val uid = user.uid
        LaunchedEffect(uid) {
            if (sawAuthScreenThisSession) {
                sawAuthScreenThisSession = false
                interstitialAdController.showAfterLogin { rootContext.findHostActivity() }
            }
        }
        key(uid) {
            AuthenticatedGKLeagueApp(
                uid = uid,
                authDisplayName = signedInDisplayName,
                authEmail = signedInEmail,
                rewardedAdController = rewardedAdController,
                onSignedOut = {
                    currentUser = null
                    isEmailVerified = false
                    signedInDisplayName = null
                    signedInEmail = null
                    sawAuthScreenThisSession = true
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedGKLeagueApp(
    uid: String,
    authDisplayName: String?,
    authEmail: String?,
    rewardedAdController: RewardedAdController,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val adminRepository = remember(context) { AdminRepository(context.applicationContext) }

    val viewModel: GKLeagueViewModel = viewModel(
        key = uid,
        factory = GKLeagueViewModel.Factory(context, uid)
    )

    val isAdmin by remember(uid, authEmail) {
        adminRepository.observeIsAdmin(uid, authEmail)
    }.collectAsStateWithLifecycle(initialValue = false)

    val profileState by viewModel.studentProfileState.collectAsStateWithLifecycle()
    val starterProfileError by viewModel.starterProfileError.collectAsStateWithLifecycle()
    val dailyLeaderboardState by viewModel.dailyLeaderboardState.collectAsStateWithLifecycle()
    val monthlyLeaderboardState by viewModel.monthlyLeaderboardState.collectAsStateWithLifecycle()
    val top100CurrentMonthState by viewModel.top100CurrentMonthState.collectAsStateWithLifecycle()
    val selectedMonthKey by viewModel.selectedLeaderboardMonthKey.collectAsStateWithLifecycle()
    val selectedMonthOffset by viewModel.selectedMonthOffset.collectAsStateWithLifecycle()
    val selectedMonthlyLeaderboardState by viewModel.selectedMonthlyLeaderboardState.collectAsStateWithLifecycle()
    val todayAttemptState by viewModel.todayAttemptState.collectAsStateWithLifecycle()
    val rewardClaimsState by viewModel.rewardClaimsState.collectAsStateWithLifecycle()
    val liveRewardCatalog by viewModel.liveRewardCatalog.collectAsStateWithLifecycle()
    val dailyAttemptsHistoryState by viewModel.dailyAttemptsHistoryState.collectAsStateWithLifecycle()
    val practiceAttemptsHistoryState by viewModel.practiceAttemptsHistoryState.collectAsStateWithLifecycle()
    val supportMessagesState by viewModel.supportMessagesState.collectAsStateWithLifecycle()
    val sendingSupportMessage by viewModel.sendingSupportMessage.collectAsStateWithLifecycle()
    val supportChatError by viewModel.supportChatError.collectAsStateWithLifecycle()
    val profileSaveState by viewModel.profileSaveState.collectAsStateWithLifecycle()
    val quizSession by viewModel.quizSession.collectAsStateWithLifecycle()
    val coachState by viewModel.coachState.collectAsStateWithLifecycle()
    val rewardFeedback by viewModel.rewardFeedback.collectAsStateWithLifecycle()
    val claimingRewardId by viewModel.claimingRewardId.collectAsStateWithLifecycle()
    val abandonedExamNotice by viewModel.abandonedExamNotice.collectAsStateWithLifecycle()
    val scheduleNotice by viewModel.scheduleNotice.collectAsStateWithLifecycle()
    val recoveringAbandonedExam by viewModel.recoveringAbandonedExam.collectAsStateWithLifecycle()
    val scheduleState by viewModel.scheduleState.collectAsStateWithLifecycle()
    val lobbyParticipantsState by viewModel.lobbyParticipantsState.collectAsStateWithLifecycle()
    val joiningLobby by viewModel.joiningLobby.collectAsStateWithLifecycle()
    val lobbyError by viewModel.lobbyError.collectAsStateWithLifecycle()
    val myReferralsState by viewModel.myReferralsState.collectAsStateWithLifecycle()
    val incomingReferralState by viewModel.incomingReferralState.collectAsStateWithLifecycle()
    val referralActionBusy by viewModel.referralActionBusy.collectAsStateWithLifecycle()
    val referralFeedback by viewModel.referralFeedback.collectAsStateWithLifecycle()

    LaunchedEffect(rewardedAdController) {
        rewardedAdController.preload()
    }

    DisposableEffect(quizSession.active) {
        FullScreenAdCoordinator.isQuizActive = quizSession.active
        onDispose { FullScreenAdCoordinator.isQuizActive = false }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeDrawerOverlay by rememberSaveable { mutableStateOf<DrawerOverlayScreen?>(null) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val triggerSignOut: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = onSignedOut
        )
    }

    when (val state = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PastelGradients.ScreenBackdrop),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "உங்கள் மாணவர் சுயவிவரம் ஏற்றப்படுகிறது…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PastelGradients.ScreenBackdrop)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "மாணவர் சுயவிவரத்தை ஏற்ற முடியவில்லை",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(onClick = triggerSignOut) {
                        Text("வெளியேறி மீண்டும் முயற்சி")
                    }
                }
            }
        }

        is UiState.Success -> {
            val student = state.data

            if (student == null) {
                androidx.compose.runtime.LaunchedEffect(uid) {
                    viewModel.ensureStarterProfileIfNeeded(
                        displayNameHint = authDisplayName,
                        emailHint = authEmail
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PastelGradients.ScreenBackdrop)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (starterProfileError != null) {
                            Text(
                                text = starterProfileError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Button(
                                onClick = {
                                    viewModel.ensureStarterProfileIfNeeded(
                                        displayNameHint = authDisplayName,
                                        emailHint = authEmail
                                    )
                                }
                            ) {
                                Text("மீண்டும் முயற்சி")
                            }
                        } else {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "முகப்புப் பக்கம் தயாராகிறது…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (student.banned && !isAdmin) {
                BannedStudentLockScreen(
                    studentName = student.displayName,
                    banReason = student.banReason,
                    onSignOut = triggerSignOut
                )
            } else {
                androidx.compose.runtime.LaunchedEffect(uid) {
                    viewModel.prewarmFirebaseQuestionBank()
                    viewModel.recoverAbandonedDailyExamIfNeeded(student)
                    viewModel.syncReferralStateOnStartup(student = student, emailHint = authEmail)
                }
                when {
                quizSession.active -> {
                    QuizSprintScreen(
                        session = quizSession,
                        onSelectAnswer = { qIdx, optIdx -> viewModel.selectAnswer(qIdx, optIdx) },
                        onClearAnswer = { qIdx -> viewModel.clearAnswer(qIdx) },
                        onNavigateQuestion = { idx -> viewModel.navigateQuestion(idx) },
                        onSubmit = { viewModel.submitCurrentQuiz() },
                        onQuitAndSubmit = { viewModel.quitAndSubmitOfficialQuiz() },
                        onRetryPracticeReward = { viewModel.retryPracticeRewardCredit() },
                        onRetryLoad = {
                            if (quizSession.practiceMode) {
                                viewModel.retryLastPractice()
                            } else {
                                viewModel.launchDailyTournament(reviewOnly = false)
                            }
                        },
                        onClose = { viewModel.closeQuizSession() },
                        onOpenLeaderboard = { selectedTab = 1 }
                    )
                }

                activeDrawerOverlay == DrawerOverlayScreen.TOURNAMENT_LOBBY -> {
                    val todayAttempt = (todayAttemptState as? UiState.Success)?.data
                    TournamentLobbyScreen(
                        currentUid = uid,
                        scheduleState = scheduleState,
                        todayAttempt = todayAttempt,
                        participantsState = lobbyParticipantsState,
                        joiningLobby = joiningLobby,
                        lobbyError = lobbyError,
                        onJoinLobby = { viewModel.joinUpcomingTournamentLobby() },
                        onStartLiveExam = {
                            activeDrawerOverlay = null
                            viewModel.launchDailyTournament(reviewOnly = false)
                        },
                        onRetry = { viewModel.retryLobby() },
                        onDismissError = { viewModel.dismissLobbyError() },
                        onBack = { activeDrawerOverlay = null }
                    )
                }

                activeDrawerOverlay == DrawerOverlayScreen.EDIT_PROFILE -> {
                    EditProfileScreen(
                        existingProfile = student,
                        verifiedEmail = authEmail,
                        saveState = profileSaveState,
                        onSaveProfile = { name, school, grade ->
                            viewModel.saveStudentProfile(
                                displayName = name,
                                schoolName = school,
                                gradeLevel = grade,
                                onSaved = { activeDrawerOverlay = null }
                            )
                        },
                        onBack = {
                            viewModel.resetProfileSaveState()
                            activeDrawerOverlay = null
                        },
                        onSignOut = triggerSignOut
                    )
                }

                activeDrawerOverlay == DrawerOverlayScreen.HISTORY -> {
                    HistoryScreen(
                        dailyAttemptsState = dailyAttemptsHistoryState,
                        practiceAttemptsState = practiceAttemptsHistoryState,
                        rewardClaimsState = rewardClaimsState,
                        onBack = { activeDrawerOverlay = null }
                    )
                }

                activeDrawerOverlay == DrawerOverlayScreen.REFER_AND_EARN -> {
                    ReferAndEarnScreen(
                        student = student,
                        myReferralsState = myReferralsState,
                        incomingReferralState = incomingReferralState,
                        actionBusy = referralActionBusy,
                        feedback = referralFeedback,
                        onApplyReferralCode = { code, onDone ->
                            viewModel.applyReferralCode(rawCode = code, onSuccess = onDone)
                        },
                        onClaimQualifiedReferral = { friendUid ->
                            viewModel.claimQualifiedReferral(friendUid)
                        },
                        onDismissFeedback = { viewModel.dismissReferralFeedback() },
                        onBack = { activeDrawerOverlay = null }
                    )
                }

                activeDrawerOverlay == DrawerOverlayScreen.RULES -> {
                    RulesScreen(
                        scheduleState = scheduleState,
                        onBack = { activeDrawerOverlay = null }
                    )
                }

                activeDrawerOverlay == DrawerOverlayScreen.CHAT_US -> {
                    SupportChatScreen(
                        messagesState = supportMessagesState,
                        sending = sendingSupportMessage,
                        errorMessage = supportChatError,
                        onSendMessage = { topic, body, onSent ->
                            viewModel.sendSupportMessage(topic = topic, body = body, onSent = onSent)
                        },
                        onDismissError = { viewModel.dismissSupportChatError() },
                        onBack = { activeDrawerOverlay = null }
                    )
                }

                activeDrawerOverlay == DrawerOverlayScreen.HELP -> {
                    HelpScreen(
                        onOpenChatUs = { activeDrawerOverlay = DrawerOverlayScreen.CHAT_US },
                        onBack = { activeDrawerOverlay = null }
                    )
                }

                activeDrawerOverlay == DrawerOverlayScreen.ADMIN_CONSOLE && isAdmin -> {
                    val adminViewModel: AdminViewModel = viewModel(
                        key = "admin_$uid",
                        factory = AdminViewModel.Factory(context, uid)
                    )
                    AdminConsoleScreen(
                        adminViewModel = adminViewModel,
                        onBack = { activeDrawerOverlay = null }
                    )
                }

                else -> {
                    val dailyList = (dailyLeaderboardState as? UiState.Success)?.data.orEmpty()
                    val monthlyList = (monthlyLeaderboardState as? UiState.Success)?.data.orEmpty()
                    val todayAttempt = (todayAttemptState as? UiState.Success)?.data

                    val activeDrawerDest = when (selectedTab) {
                        0 -> DrawerDestination.DASHBOARD
                        3 -> DrawerDestination.REWARD_STORE
                        else -> null
                    }
                    val topBarTitle = when (selectedTab) {
                        0 -> stringResource(R.string.app_name)
                        1 -> stringResource(R.string.nav_ranks)
                        2 -> stringResource(R.string.nav_stats)
                        else -> stringResource(R.string.drawer_reward_store)
                    }

                    BackHandler(enabled = drawerState.isOpen) {
                        scope.launch { drawerState.close() }
                    }

                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            GKLeagueDrawerSheet(
                                student = student,
                                activeDestination = activeDrawerDest,
                                isAdmin = isAdmin,
                                onSelectDestination = { destination ->
                                    scope.launch { drawerState.close() }
                                    when (destination) {
                                        DrawerDestination.DASHBOARD -> {
                                            activeDrawerOverlay = null
                                            selectedTab = 0
                                        }
                                        DrawerDestination.TOURNAMENT_LOBBY -> {
                                            activeDrawerOverlay = DrawerOverlayScreen.TOURNAMENT_LOBBY
                                        }
                                        DrawerDestination.EDIT_PROFILE -> {
                                            viewModel.resetProfileSaveState()
                                            activeDrawerOverlay = DrawerOverlayScreen.EDIT_PROFILE
                                        }
                                        DrawerDestination.HISTORY -> {
                                            activeDrawerOverlay = DrawerOverlayScreen.HISTORY
                                        }
                                        DrawerDestination.REWARD_STORE -> {
                                            activeDrawerOverlay = null
                                            selectedTab = 3
                                        }
                                        DrawerDestination.REFER_AND_EARN -> {
                                            activeDrawerOverlay = DrawerOverlayScreen.REFER_AND_EARN
                                        }
                                        DrawerDestination.RULES -> {
                                            activeDrawerOverlay = DrawerOverlayScreen.RULES
                                        }
                                        DrawerDestination.CHAT_US -> {
                                            activeDrawerOverlay = DrawerOverlayScreen.CHAT_US
                                        }
                                        DrawerDestination.HELP -> {
                                            activeDrawerOverlay = DrawerOverlayScreen.HELP
                                        }
                                        DrawerDestination.ADMIN_CONSOLE -> {
                                            if (isAdmin) {
                                                activeDrawerOverlay = DrawerOverlayScreen.ADMIN_CONSOLE
                                            }
                                        }
                                    }
                                },
                                onSignOut = {
                                    scope.launch { drawerState.close() }
                                    triggerSignOut()
                                }
                            )
                        }
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val useRail = maxWidth >= 600.dp

                            val tabContent: @Composable (Modifier) -> Unit = { contentModifier ->
                                Box(modifier = contentModifier) {
                                    when (selectedTab) {
                                        0 -> ArenaScreen(
                                            student = student,
                                            todayDateKey = scheduleState.todayDateKey,
                                            scheduleState = scheduleState,
                                            todayAttempt = todayAttempt,
                                            dailyLeaderboard = dailyList,
                                            lobbyParticipantCount = (lobbyParticipantsState as? UiState.Success)?.data?.size ?: 0,
                                            rewardedAdController = rewardedAdController,
                                            abandonedExamNotice = abandonedExamNotice,
                                            scheduleNotice = scheduleNotice,
                                            recoveringAbandonedExam = recoveringAbandonedExam,
                                            onDismissAbandonedNotice = { viewModel.dismissAbandonedExamNotice() },
                                            onDismissScheduleNotice = { viewModel.dismissScheduleNotice() },
                                            onStartDailyTournament = { viewModel.launchDailyTournament(reviewOnly = false) },
                                            onReviewDailyResults = { viewModel.launchDailyTournament(reviewOnly = true) },
                                            onOpenTournamentLobby = {
                                                activeDrawerOverlay = DrawerOverlayScreen.TOURNAMENT_LOBBY
                                            },
                                            onStartPracticeMixed = { viewModel.launchPracticeTournamentMixed() },
                                            onStartPracticeStandard = { std -> viewModel.launchPracticeByStandard(std) },
                                            onStartPracticeSubject = { subj -> viewModel.launchPracticeBySubject(subj) },
                                            onOpenLeaderboard = { selectedTab = 1 }
                                        )
                                        1 -> LeaderboardScreen(
                                            currentUid = uid,
                                            todayDateKey = scheduleState.todayDateKey,
                                            currentMonthKey = scheduleState.currentMonthKey,
                                            selectedMonthKey = selectedMonthKey,
                                            selectedMonthOffset = selectedMonthOffset,
                                            top100CurrentMonthState = top100CurrentMonthState,
                                            dailyState = dailyLeaderboardState,
                                            monthlyState = selectedMonthlyLeaderboardState,
                                            onStepMonth = { delta -> viewModel.stepLeaderboardMonth(delta) },
                                            onRetryMonthly = { viewModel.retryLeaderboardMonth() },
                                            onRetryTop100 = { viewModel.retryTop100CurrentMonth() }
                                        )
                                        2 -> StatsScreen(
                                            student = student,
                                            coachState = coachState,
                                            onRequestStudyGuide = { viewModel.generateStudyGuide() },
                                            onEditProfile = {
                                                viewModel.resetProfileSaveState()
                                                activeDrawerOverlay = DrawerOverlayScreen.EDIT_PROFILE
                                            },
                                            onSignOut = triggerSignOut
                                        )
                                        3 -> RewardsScreen(
                                            student = student,
                                            monthlyLeaderboard = monthlyList,
                                            claimsState = rewardClaimsState,
                                            claimingRewardId = claimingRewardId,
                                            rewardFeedback = rewardFeedback,
                                            catalogItems = liveRewardCatalog,
                                            onClaimReward = { item -> viewModel.claimReward(item) },
                                            onClaimCashPayout = { pts, upi, onDone ->
                                                viewModel.claimCashPayout(pts, upi, onDone)
                                            },
                                            onOpenReferAndEarn = {
                                                activeDrawerOverlay = DrawerOverlayScreen.REFER_AND_EARN
                                            },
                                            onDismissFeedback = { viewModel.dismissRewardFeedback() }
                                        )
                                    }
                                }
                            }

                            if (useRail) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding()
                                ) {
                                    NavigationRail(
                                        modifier = Modifier.fillMaxHeight(),
                                        containerColor = DrawerSurfaceLight
                                    ) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        NAV_DESTINATIONS.forEachIndexed { idx, dest ->
                                            NavigationRailItem(
                                                selected = selectedTab == idx,
                                                onClick = { selectedTab = idx },
                                                colors = NavigationRailItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selectedTab == idx) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = stringResource(dest.labelRes)
                                                    )
                                                },
                                                label = { Text(stringResource(dest.labelRes)) },
                                                modifier = Modifier.testTag(dest.testTag)
                                            )
                                        }
                                    }
                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    ) {
                                        GKLeagueTopBar(
                                            title = topBarTitle,
                                            rewardPoints = student.rewardPoints,
                                            isAdmin = isAdmin,
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            onPointsClick = { selectedTab = 3 },
                                            onOpenAdminConsole = {
                                                if (isAdmin) activeDrawerOverlay = DrawerOverlayScreen.ADMIN_CONSOLE
                                            }
                                        )
                                        tabContent(Modifier.weight(1f).fillMaxSize())
                                        BannerAdSlot(pinned = true)
                                    }
                                }
                            } else {
                                Scaffold(
                                    contentWindowInsets = WindowInsets.safeDrawing,
                                    topBar = {
                                        GKLeagueTopBar(
                                            title = topBarTitle,
                                            rewardPoints = student.rewardPoints,
                                            isAdmin = isAdmin,
                                            onOpenDrawer = { scope.launch { drawerState.open() } },
                                            onPointsClick = { selectedTab = 3 },
                                            onOpenAdminConsole = {
                                                if (isAdmin) activeDrawerOverlay = DrawerOverlayScreen.ADMIN_CONSOLE
                                            }
                                        )
                                    },
                                    bottomBar = {
                                        Column {
                                            BannerAdSlot(pinned = true)
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            NavigationBar(
                                                containerColor = DrawerSurfaceLight,
                                                tonalElevation = 0.dp
                                            ) {
                                                NAV_DESTINATIONS.forEachIndexed { idx, dest ->
                                                    NavigationBarItem(
                                                        selected = selectedTab == idx,
                                                        onClick = { selectedTab = idx },
                                                        colors = NavigationBarItemDefaults.colors(
                                                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                                            indicatorColor = MaterialTheme.colorScheme.primary,
                                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                        ),
                                                        icon = {
                                                            Icon(
                                                                imageVector = if (selectedTab == idx) dest.selectedIcon else dest.unselectedIcon,
                                                                contentDescription = stringResource(dest.labelRes)
                                                            )
                                                        },
                                                        label = { Text(stringResource(dest.labelRes)) },
                                                        modifier = Modifier.testTag(dest.testTag)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                ) { innerPadding ->
                                    tabContent(
                                        Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding)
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
}

@Composable
private fun BannedStudentLockScreen(
    studentName: String,
    banReason: String?,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PastelGradients.ScreenBackdrop)
            .padding(24.dp)
            .testTag("banned_account_screen"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, ErrorCrimson),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Block,
                    contentDescription = stringResource(R.string.account_banned_title),
                    tint = ErrorCrimson,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = stringResource(R.string.account_banned_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                if (studentName.isNotBlank()) {
                    Text(
                        text = studentName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                Text(
                    text = stringResource(R.string.account_banned_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (!banReason.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Reason / காரணம்: $banReason",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("banned_sign_out_button")
                ) {
                    Text(stringResource(R.string.drawer_sign_out), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun FirebaseConfigMissingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PastelGradients.ScreenBackdrop)
            .padding(24.dp)
            .testTag("firebase_config_missing_screen"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = "Firebase configuration missing",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Firebase கட்டமைப்பு இல்லை",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "இந்த APK உருவாக்கப்பட்டபோது app/google-services.json கோப்பு சேர்க்கப்படவில்லை. அதனால் Firebase உள்நுழைவு மற்றும் தரவுத்தளம் தொடங்கப்படவில்லை.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "சரி செய்யும் முறை:\n1. GitHub repo → Settings → Secrets and variables → Actions செல்லவும்.\n2. GOOGLE_SERVICES_JSON என்ற புதிய secret உருவாக்கி, உங்கள் google-services.json உள்ளடக்கத்தை ஒட்டவும்.\n3. GitHub Actions-ல் 'Build Android APK'-ஐ மீண்டும் ரன் செய்து புதிய APK-ஐ install செய்யவும்.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }
}

