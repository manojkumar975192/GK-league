package com.example

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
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
import com.example.data.AppColorPalette
import com.example.data.AppThemeSettings
import com.example.data.SecurityAlertRepository
import com.example.data.StreakSourceType
import com.example.data.ThemeMode
import com.example.data.ThemePreferencesViewModel
import com.example.data.TournamentSubmission
import com.example.data.TournamentWindowPhase
import com.example.data.signOutUser
import com.example.notifications.AdminSecurityNotifier
import com.example.notifications.ExamNotificationScheduler
import com.example.security.AppCheckSecurityBootstrap
import com.example.ui.components.AdminEditLeaderboardEntryDialog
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
import com.example.ui.screens.PaidTournamentsScreen
import com.example.ui.screens.QuizSprintScreen
import com.example.ui.screens.ReferAndEarnScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StreakTrackerScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.SupportChatScreen
import com.example.ui.screens.TournamentLobbyScreen
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GKLeagueTheme
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.resolveEffectiveDarkTheme
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.GKLeagueViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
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
    private val notificationOpenRequest = MutableStateFlow(0L)
    private val adminSecurityOpenRequest = MutableStateFlow(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 0: Ensure FirebaseApp & App Check are configured safely (passing launch intent debug token)
        if (ensureFirebaseInitialized(this)) {
            AppCheckSecurityBootstrap.configureAppCheck(this, intent)
        }

        // STEP 1: AdMob/WebView initialization is deferred until after authentication (see GKLeagueRoot)
        // so the Login screen avoids premature Chromium WebView startup overhead.

        // STEP 2: Initialize daily 8:00 PM IST exam & Admin security notification channels off the main thread
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                ExamNotificationScheduler.initialize(applicationContext)
                AdminSecurityNotifier.ensureChannel(applicationContext)
            } catch (e: Exception) {
                Log.e("MainActivity", "Notification channel initialization failed", e)
            }
        }
        consumeNotificationIntent(intent)

        // STEP 3: Full edge-to-edge display (single initial setup; re-applied only when dark mode toggles)
        val initialSystemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        enableEdgeToEdge(
            statusBarStyle = if (initialSystemDark) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            },
            navigationBarStyle = if (initialSystemDark) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            }
        )

        setContent {
            val openExamToken by notificationOpenRequest.collectAsStateWithLifecycle()
            val openAdminSecurityToken by adminSecurityOpenRequest.collectAsStateWithLifecycle()
            val themeViewModel: ThemePreferencesViewModel = viewModel(
                factory = ThemePreferencesViewModel.Factory(applicationContext)
            )
            val themeSettings by themeViewModel.themeSettings.collectAsStateWithLifecycle()
            val effectiveDark = resolveEffectiveDarkTheme(themeSettings.themeMode)
            var lastAppliedDark by remember { mutableStateOf(initialSystemDark) }

            DisposableEffect(effectiveDark) {
                if (lastAppliedDark != effectiveDark) {
                    lastAppliedDark = effectiveDark
                    enableEdgeToEdge(
                        statusBarStyle = if (effectiveDark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        },
                        navigationBarStyle = if (effectiveDark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        }
                    )
                }
                onDispose { }
            }

            GKLeagueTheme(themeSettings = themeSettings) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    GKLeagueRoot(
                        openExamNotificationToken = openExamToken,
                        onConsumeExamNotificationToken = { notificationOpenRequest.value = 0L },
                        openAdminSecurityToken = openAdminSecurityToken,
                        onConsumeAdminSecurityToken = { adminSecurityOpenRequest.value = 0L },
                        themeSettings = themeSettings,
                        onSelectThemeMode = { themeViewModel.setThemeMode(it) },
                        onToggleDynamicColor = { themeViewModel.setDynamicColorEnabled(it) },
                        onSelectPalette = { themeViewModel.setPalette(it) },
                        onResetThemeDefaults = { themeViewModel.resetToDefault() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (ensureFirebaseInitialized(this)) {
            AppCheckSecurityBootstrap.configureAppCheck(this, intent)
        }
        consumeNotificationIntent(intent)
    }

    private fun consumeNotificationIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(
                ExamNotificationScheduler.EXTRA_OPEN_EXAM_FROM_NOTIFICATION,
                false
            ) == true
        ) {
            intent.removeExtra(ExamNotificationScheduler.EXTRA_OPEN_EXAM_FROM_NOTIFICATION)
            notificationOpenRequest.value = System.currentTimeMillis()
        }
        if (intent?.getBooleanExtra(
                AdminSecurityNotifier.EXTRA_OPEN_ADMIN_SECURITY,
                false
            ) == true
        ) {
            intent.removeExtra(AdminSecurityNotifier.EXTRA_OPEN_ADMIN_SECURITY)
            adminSecurityOpenRequest.value = System.currentTimeMillis()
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
private fun GKLeagueRoot(
    openExamNotificationToken: Long = 0L,
    onConsumeExamNotificationToken: () -> Unit = {},
    openAdminSecurityToken: Long = 0L,
    onConsumeAdminSecurityToken: () -> Unit = {},
    themeSettings: AppThemeSettings = AppThemeSettings(),
    onSelectThemeMode: (ThemeMode) -> Unit = {},
    onToggleDynamicColor: (Boolean) -> Unit = {},
    onSelectPalette: (AppColorPalette) -> Unit = {},
    onResetThemeDefaults: () -> Unit = {}
) {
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

    LaunchedEffect(isSignedInAndVerified, appOpenAdController, interstitialAdController, rewardedAdController) {
        if (isSignedInAndVerified) {
            runCatching { AdMobInitializer.initialize(rootContext.applicationContext) }
                .onFailure { Log.e("MainActivity", "AdMob initialization failed", it) }
            appOpenAdController.showWhenReadyOnColdStart { rootContext.findHostActivity() }
            interstitialAdController.preload()
            rewardedAdController.preload()
        }
    }

    DisposableEffect(lifecycleOwner, appOpenAdController, isSignedInAndVerified) {
        var wentToBackground = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    wentToBackground = true
                }
                Lifecycle.Event.ON_START -> {
                    if (wentToBackground && isSignedInAndVerified) {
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
                interstitialAdController = interstitialAdController,
                rewardedAdController = rewardedAdController,
                openExamNotificationToken = openExamNotificationToken,
                onConsumeExamNotificationToken = onConsumeExamNotificationToken,
                openAdminSecurityToken = openAdminSecurityToken,
                onConsumeAdminSecurityToken = onConsumeAdminSecurityToken,
                themeSettings = themeSettings,
                onSelectThemeMode = onSelectThemeMode,
                onToggleDynamicColor = onToggleDynamicColor,
                onSelectPalette = onSelectPalette,
                onResetThemeDefaults = onResetThemeDefaults,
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
    interstitialAdController: InterstitialAdController,
    rewardedAdController: RewardedAdController,
    openExamNotificationToken: Long,
    onConsumeExamNotificationToken: () -> Unit,
    openAdminSecurityToken: Long,
    onConsumeAdminSecurityToken: () -> Unit,
    themeSettings: AppThemeSettings,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectPalette: (AppColorPalette) -> Unit,
    onResetThemeDefaults: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val adminRepository = remember(context) { AdminRepository(context.applicationContext) }
    val securityAlertRepository = remember(context) { SecurityAlertRepository(context.applicationContext) }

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
    val phoneOtpState by viewModel.phoneOtpState.collectAsStateWithLifecycle()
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
    val paidTournamentsState by viewModel.paidTournamentsState.collectAsStateWithLifecycle()
    val paidRegistrationsState by viewModel.paidRegistrationsState.collectAsStateWithLifecycle()
    val myPaidAttemptsState by viewModel.myPaidAttemptsState.collectAsStateWithLifecycle()
    val selectedPaidLeaderboardTournamentId by viewModel.selectedPaidLeaderboardTournamentId.collectAsStateWithLifecycle()
    val selectedPaidTournamentLeaderboardState by viewModel.selectedPaidTournamentLeaderboardState.collectAsStateWithLifecycle()
    val registeringPaidTournamentId by viewModel.registeringPaidTournamentId.collectAsStateWithLifecycle()
    val paidTournamentFeedback by viewModel.paidTournamentFeedback.collectAsStateWithLifecycle()
    val streakCheckInsState by viewModel.streakCheckInsState.collectAsStateWithLifecycle()
    val streakSettings by viewModel.streakSettings.collectAsStateWithLifecycle()
    val claimingStreakBonus by viewModel.claimingStreakBonus.collectAsStateWithLifecycle()
    val streakFeedback by viewModel.streakFeedback.collectAsStateWithLifecycle()
    val questionBankSummary by viewModel.questionBankSummary.collectAsStateWithLifecycle()
    val institutionDirectory by viewModel.institutionDirectory.collectAsStateWithLifecycle()
    val deviceIntegrityReport by viewModel.deviceIntegrityReport.collectAsStateWithLifecycle()

    // Real-time background Admin Security Alert listener so Admins get instant Android
    // notifications whenever any student attempts to exceed 500 pts/day or triggers anti-cheat.
    LaunchedEffect(isAdmin, uid) {
        if (isAdmin) {
            securityAlertRepository.observeSecurityAlerts().collect { alerts ->
                if (alerts.isNotEmpty()) {
                    AdminSecurityNotifier.notifyNewOpenAlerts(context, alerts)
                }
            }
        }
    }

    LaunchedEffect(rewardedAdController) {
        rewardedAdController.preload()
    }

    val isLiveQuizInProgress = quizSession.active &&
        !quizSession.reviewOnly &&
        quizSession.submittedSummary == null
    val isLiveQuizSubmitted = quizSession.active &&
        !quizSession.reviewOnly &&
        quizSession.submittedSummary != null

    var postSubmitAdHandled by rememberSaveable { mutableStateOf(false) }
    var awaitingPostSubmitAd by remember { mutableStateOf(false) }

    DisposableEffect(isLiveQuizInProgress) {
        FullScreenAdCoordinator.isQuizActive = isLiveQuizInProgress
        onDispose { FullScreenAdCoordinator.isQuizActive = false }
    }

    LaunchedEffect(quizSession.active, isLiveQuizInProgress) {
        if (!quizSession.active) {
            postSubmitAdHandled = false
            awaitingPostSubmitAd = false
        } else if (isLiveQuizInProgress) {
            postSubmitAdHandled = false
            awaitingPostSubmitAd = false
            interstitialAdController.preload()
        }
    }

    LaunchedEffect(isLiveQuizSubmitted, postSubmitAdHandled) {
        if (isLiveQuizSubmitted && !postSubmitAdHandled) {
            postSubmitAdHandled = true
            if (interstitialAdController.isAdReady()) {
                awaitingPostSubmitAd = true
                FullScreenAdCoordinator.isQuizActive = false
                interstitialAdController.showAfterTestCompletion(
                    activity = context.findHostActivity(),
                    onProceed = { awaitingPostSubmitAd = false }
                )
            } else {
                awaitingPostSubmitAd = false
                interstitialAdController.preload(force = false)
            }
        }
    }

    val holdResultsForPostSubmitAd = awaitingPostSubmitAd ||
        (isLiveQuizSubmitted && !postSubmitAdHandled && interstitialAdController.isAdReady())

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeDrawerOverlay by rememberSaveable { mutableStateOf<DrawerOverlayScreen?>(null) }
    var adminConsoleInitialTab by rememberSaveable { mutableIntStateOf(0) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    // Keep daily 8:00 PM IST alarm synchronized with live admin tournament settings
    LaunchedEffect(scheduleState.settings) {
        ExamNotificationScheduler.syncTournamentSettings(context, scheduleState.settings)
    }

    // Fire notification immediately if the app is open in foreground when UPCOMING_TODAY transitions to LIVE_OPEN
    var lastObservedPhase by remember { mutableStateOf(scheduleState.phase) }
    LaunchedEffect(scheduleState.phase, scheduleState.settings.paused) {
        val transitionedToLive =
            lastObservedPhase == TournamentWindowPhase.UPCOMING_TODAY &&
                scheduleState.phase == TournamentWindowPhase.LIVE_OPEN
        lastObservedPhase = scheduleState.phase
        if (transitionedToLive && !scheduleState.settings.paused) {
            ExamNotificationScheduler.showExamStartNotificationIfNotShownToday(context)
        }
    }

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

                LaunchedEffect(uid, deviceIntegrityReport.shouldLockSensitiveFeatures) {
                    if (deviceIntegrityReport.shouldLockSensitiveFeatures) {
                        viewModel.reportDeviceIntegrityIfCompromised(student)
                    }
                }

                // Deep-link from tapping an Admin Security Alert notification: open Admin Console -> Security tab
                LaunchedEffect(openAdminSecurityToken, isAdmin) {
                    if (openAdminSecurityToken > 0L) {
                        onConsumeAdminSecurityToken()
                        if (isAdmin) {
                            if (drawerState.isOpen) drawerState.close()
                            adminConsoleInitialTab = 4
                            activeDrawerOverlay = DrawerOverlayScreen.ADMIN_CONSOLE
                        }
                    }
                }

                // Deep-link from tapping the 8:00 PM exam start notification: open 8:00 PM Lobby or start live exam
                LaunchedEffect(openExamNotificationToken) {
                    if (openExamNotificationToken > 0L) {
                        onConsumeExamNotificationToken()
                        if (drawerState.isOpen) {
                            drawerState.close()
                        }
                        selectedTab = 0
                        val existingAttempt = (todayAttemptState as? UiState.Success)?.data
                        if (scheduleState.isOfficialEntryOpen &&
                            !scheduleState.settings.paused &&
                            existingAttempt == null
                        ) {
                            activeDrawerOverlay = null
                            viewModel.launchDailyTournament(reviewOnly = false)
                        } else {
                            activeDrawerOverlay = DrawerOverlayScreen.TOURNAMENT_LOBBY
                        }
                    }
                }
                var inlineEditingLeaderboardEntry by remember {
                    mutableStateOf<Pair<TournamentSubmission, Int>?>(null)
                }
                var inlineLeaderboardSaving by remember { mutableStateOf(false) }

                Box(modifier = Modifier.fillMaxSize()) {
                when {
                quizSession.active -> {
                    val dailyList = (dailyLeaderboardState as? UiState.Success)?.data.orEmpty()
                    QuizSprintScreen(
                        session = quizSession,
                        currentUid = uid,
                        scheduleState = scheduleState,
                        dailyLeaderboard = dailyList,
                        isAdmin = isAdmin,
                        awaitingPostSubmitAd = holdResultsForPostSubmitAd,
                        onAdminEditLeaderboardEntry = { entry, rank ->
                            inlineEditingLeaderboardEntry = entry to rank
                        },
                        onSelectAnswer = { qIdx, optIdx -> viewModel.selectAnswer(qIdx, optIdx) },
                        onClearAnswer = { qIdx -> viewModel.clearAnswer(qIdx) },
                        onNavigateQuestion = { idx -> viewModel.navigateQuestion(idx) },
                        onSubmit = { viewModel.submitCurrentQuiz() },
                        onQuitAndSubmit = { viewModel.quitAndSubmitOfficialQuiz() },
                        onAutoSubmitAppSwitchViolation = { count ->
                            viewModel.autoSubmitQuizForAppSwitchViolation(count)
                        },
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
                    val dailyList = (dailyLeaderboardState as? UiState.Success)?.data.orEmpty()
                    TournamentLobbyScreen(
                        currentUid = uid,
                        scheduleState = scheduleState,
                        todayAttempt = todayAttempt,
                        dailyLeaderboard = dailyList,
                        participantsState = lobbyParticipantsState,
                        joiningLobby = joiningLobby,
                        lobbyError = lobbyError,
                        isAdmin = isAdmin,
                        onAdminEditLeaderboardEntry = { entry, rank ->
                            inlineEditingLeaderboardEntry = entry to rank
                        },
                        onJoinLobby = { viewModel.joinUpcomingTournamentLobby() },
                        onStartLiveExam = {
                            activeDrawerOverlay = null
                            viewModel.launchDailyTournament(reviewOnly = false)
                        },
                        onOpenFullLeaderboard = {
                            activeDrawerOverlay = null
                            selectedTab = 1
                        },
                        onRetry = { viewModel.retryLobby() },
                        onDismissError = { viewModel.dismissLobbyError() },
                        onBack = { activeDrawerOverlay = null }
                    )
                }

                activeDrawerOverlay == DrawerOverlayScreen.PAID_TOURNAMENTS -> {
                    PaidTournamentsScreen(
                        currentUid = uid,
                        todayDateKey = scheduleState.todayDateKey,
                        nowMillis = scheduleState.nowMillis,
                        studentProfile = student,
                        paidTournamentsState = paidTournamentsState,
                        paidRegistrationsState = paidRegistrationsState,
                        myPaidAttemptsState = myPaidAttemptsState,
                        selectedLeaderboardTournamentId = selectedPaidLeaderboardTournamentId,
                        selectedLeaderboardState = selectedPaidTournamentLeaderboardState,
                        registeringTournamentId = registeringPaidTournamentId,
                        feedback = paidTournamentFeedback,
                        isAdminUser = isAdmin,
                        institutionDirectory = institutionDirectory,
                        deviceIntegrityReport = deviceIntegrityReport,
                        onDismissFeedback = { viewModel.dismissPaidTournamentFeedback() },
                        onRegisterTournament = { config ->
                            viewModel.registerForPaidTournament(config)
                        },
                        onStartOrReviewPaidTournament = { config, reviewOnly ->
                            viewModel.launchPaidTournament(config = config, reviewOnly = reviewOnly)
                        },
                        onSelectTournamentLeaderboard = { tournamentId ->
                            viewModel.selectPaidTournamentForLeaderboard(tournamentId)
                        },
                        onRefresh = { viewModel.retryPaidTournaments() },
                        onOpenAdminConsole = {
                            if (isAdmin) {
                                adminConsoleInitialTab = 0
                                activeDrawerOverlay = DrawerOverlayScreen.ADMIN_CONSOLE
                            }
                        },
                        onBack = { activeDrawerOverlay = null }
                    )
                }

                activeDrawerOverlay == DrawerOverlayScreen.EDIT_PROFILE -> {
                    EditProfileScreen(
                        existingProfile = student,
                        verifiedEmail = authEmail,
                        saveState = profileSaveState,
                        phoneOtpState = phoneOtpState,
                        institutionDirectory = institutionDirectory,
                        onAddUnlistedInstitution = { instName, instType, instDistrict, onDone, onError ->
                            viewModel.addUnlistedInstitution(
                                name = instName,
                                type = instType,
                                district = instDistrict,
                                onSuccess = onDone,
                                onError = onError
                            )
                        },
                        onSendPhoneOtp = { rawPhone ->
                            context.findHostActivity()?.let { hostActivity ->
                                viewModel.startPhoneOtpVerification(hostActivity, rawPhone)
                            }
                        },
                        onResendPhoneOtp = {
                            context.findHostActivity()?.let { hostActivity ->
                                viewModel.resendPhoneOtp(hostActivity)
                            }
                        },
                        onVerifyPhoneOtp = { smsCode ->
                            viewModel.submitPhoneOtpCode(smsCode)
                        },
                        onResetPhoneOtp = { viewModel.resetPhoneOtpState() },
                        onSaveProfile = { name, school, grade, district, instType, phone, addr, profilePic ->
                            viewModel.saveStudentProfile(
                                displayName = name,
                                schoolName = school,
                                gradeLevel = grade,
                                district = district,
                                institutionType = instType,
                                phoneNumber = phone,
                                address = addr,
                                profilePictureUrl = profilePic,
                                onSaved = { activeDrawerOverlay = null }
                            )
                        },
                        onBack = {
                            viewModel.resetProfileSaveState()
                            viewModel.resetPhoneOtpState()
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

                activeDrawerOverlay == DrawerOverlayScreen.STREAK_TRACKER -> {
                    val todayKey = scheduleState.todayDateKey
                    val hasDailyToday = (todayAttemptState as? UiState.Success)?.data?.dateKey == todayKey ||
                        student.lastPlayedDate == todayKey
                    val hasPaidToday = (myPaidAttemptsState as? UiState.Success)?.data?.any { it.dateKey == todayKey } == true
                    val hasPracticeToday = (practiceAttemptsHistoryState as? UiState.Success)?.data?.any { it.dateKey == todayKey } == true
                    val qualifyingSourceToday = when {
                        hasDailyToday -> StreakSourceType.DAILY_EXAM
                        hasPaidToday -> StreakSourceType.PAID_TOURNAMENT
                        hasPracticeToday -> StreakSourceType.PRACTICE_TEST
                        else -> null
                    }
                    StreakTrackerScreen(
                        student = student,
                        todayDateKey = todayKey,
                        checkInsState = streakCheckInsState,
                        qualifyingSourceToday = qualifyingSourceToday,
                        claimingBonus = claimingStreakBonus,
                        feedback = streakFeedback,
                        streakSettings = streakSettings,
                        onClaimTodayBonus = { source ->
                            viewModel.claimTodayStreakBonusIfEligible(source)
                        },
                        onDismissFeedback = { viewModel.dismissStreakFeedback() },
                        onStartPractice = {
                            activeDrawerOverlay = null
                            viewModel.launchPracticeTournamentMixed()
                        },
                        onOpenDailyLobby = {
                            activeDrawerOverlay = DrawerOverlayScreen.TOURNAMENT_LOBBY
                        },
                        onOpenPaidTournaments = {
                            activeDrawerOverlay = DrawerOverlayScreen.PAID_TOURNAMENTS
                        },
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

                activeDrawerOverlay == DrawerOverlayScreen.SETTINGS -> {
                    SettingsScreen(
                        themeSettings = themeSettings,
                        examStartTimeLabel = scheduleState.settings.formattedStartTimeIst(),
                        onSelectThemeMode = onSelectThemeMode,
                        onToggleDynamicColor = onToggleDynamicColor,
                        onSelectPalette = onSelectPalette,
                        onResetToDefault = onResetThemeDefaults,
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
                        initialTab = adminConsoleInitialTab,
                        onBack = {
                            adminConsoleInitialTab = 0
                            activeDrawerOverlay = null
                        }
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
                                        DrawerDestination.PAID_TOURNAMENTS -> {
                                            activeDrawerOverlay = DrawerOverlayScreen.PAID_TOURNAMENTS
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
                                        DrawerDestination.STREAK_TRACKER -> {
                                            activeDrawerOverlay = DrawerOverlayScreen.STREAK_TRACKER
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
                                        DrawerDestination.SETTINGS -> {
                                            activeDrawerOverlay = DrawerOverlayScreen.SETTINGS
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
                                            questionBankSummary = questionBankSummary,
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
                                            onOpenPaidTournaments = {
                                                activeDrawerOverlay = DrawerOverlayScreen.PAID_TOURNAMENTS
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
                                            scheduleState = scheduleState,
                                            isAdmin = isAdmin,
                                            onAdminEditLeaderboardEntry = { entry, rank ->
                                                inlineEditingLeaderboardEntry = entry to rank
                                            },
                                            top100CurrentMonthState = top100CurrentMonthState,
                                            dailyState = dailyLeaderboardState,
                                            monthlyState = selectedMonthlyLeaderboardState,
                                            institutionDirectory = institutionDirectory,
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
                                            deviceIntegrityReport = deviceIntegrityReport,
                                            phoneOtpState = phoneOtpState,
                                            onSendPhoneOtp = { rawPhone ->
                                                context.findHostActivity()?.let { hostActivity ->
                                                    viewModel.startPhoneOtpVerification(hostActivity, rawPhone)
                                                }
                                            },
                                            onResendPhoneOtp = {
                                                context.findHostActivity()?.let { hostActivity ->
                                                    viewModel.resendPhoneOtp(hostActivity)
                                                }
                                            },
                                            onVerifyPhoneOtp = { smsCode ->
                                                viewModel.submitPhoneOtpCode(smsCode)
                                            },
                                            onResetPhoneOtp = { viewModel.resetPhoneOtpState() },
                                            onClaimReward = { item -> viewModel.claimReward(item) },
                                            onClaimCashPayout = { pts, upi, onDone ->
                                                viewModel.claimCashPayout(pts, upi, onDone)
                                            },
                                            onOpenReferAndEarn = {
                                                activeDrawerOverlay = DrawerOverlayScreen.REFER_AND_EARN
                                            },
                                            onOpenEditProfile = {
                                                viewModel.resetProfileSaveState()
                                                activeDrawerOverlay = DrawerOverlayScreen.EDIT_PROFILE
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
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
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
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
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

                val activeStreakBanner = streakFeedback
                if (activeStreakBanner != null &&
                    !activeStreakBanner.isError &&
                    activeDrawerOverlay != DrawerOverlayScreen.STREAK_TRACKER &&
                    !holdResultsForPostSubmitAd
                ) {
                    LaunchedEffect(activeStreakBanner.message) {
                        kotlinx.coroutines.delay(7000L)
                        viewModel.dismissStreakFeedback()
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .testTag("streak_award_toast_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = activeStreakBanner.message,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (!quizSession.active) {
                                TextButton(
                                    onClick = {
                                        viewModel.dismissStreakFeedback()
                                        activeDrawerOverlay = DrawerOverlayScreen.STREAK_TRACKER
                                    },
                                    modifier = Modifier.testTag("streak_toast_open_tracker")
                                ) {
                                    Text(
                                        text = "காண்க",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            IconButton(
                                onClick = { viewModel.dismissStreakFeedback() },
                                modifier = Modifier.testTag("streak_toast_dismiss")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "மூடு"
                                )
                            }
                        }
                    }
                }
                }

                val editingTarget = inlineEditingLeaderboardEntry
                if (editingTarget != null && isAdmin) {
                    val (targetEntry, displayedRank) = editingTarget
                    val inlineAdminRepo = remember(context) { AdminRepository(context) }
                    AdminEditLeaderboardEntryDialog(
                        entry = targetEntry,
                        currentDisplayRank = displayedRank,
                        passMark = scheduleState.settings.passMark,
                        busy = inlineLeaderboardSaving,
                        onDismiss = {
                            if (!inlineLeaderboardSaving) {
                                inlineEditingLeaderboardEntry = null
                            }
                        },
                        onSave = { rank, pinRank, totalQuestions, correctCount, wrongCount, score, passed, durationSeconds, pointsEarned, pointsAllocated, reason ->
                            if (!inlineLeaderboardSaving) {
                                inlineLeaderboardSaving = true
                                scope.launch {
                                    inlineAdminRepo.editTournamentSubmissionAsAdmin(
                                        existing = targetEntry,
                                        rank = rank,
                                        adminRankOverride = pinRank,
                                        totalQuestions = totalQuestions,
                                        correctCount = correctCount,
                                        wrongCount = wrongCount,
                                        score = score,
                                        passed = passed,
                                        durationSeconds = durationSeconds,
                                        pointsEarned = pointsEarned,
                                        pointsAllocated = pointsAllocated,
                                        maxDurationMillis = scheduleState.settings.timeLimitMillis,
                                        reason = reason
                                    )
                                    inlineLeaderboardSaving = false
                                    inlineEditingLeaderboardEntry = null
                                }
                            }
                        }
                    )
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

