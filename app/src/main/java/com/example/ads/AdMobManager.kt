package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.abs
import com.example.BuildConfig
import com.example.R
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "GKLeagueAds"

tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

object AdUnitIds {
    // Official Google AdMob Test IDs — used automatically in Debug builds (preview/emulators)
    // and as safe fallbacks when live IDs are not configured in the AI Studio Secrets panel.
    // Release builds automatically use your live Secrets IDs.
    private const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
    private const val TEST_BANNER = "ca-app-pub-3940256099942544/6300978111"
    private const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"
    const val TEST_REWARDED_INTERSTITIAL = "ca-app-pub-3940256099942544/5354046379"
    private const val TEST_APP_OPEN = "ca-app-pub-3940256099942544/9257395921"
    private const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"

    private val APP_ID_REGEX = Regex("^ca-app-pub-\\d{16}~\\d{10}$")
    private val AD_UNIT_ID_REGEX = Regex("^ca-app-pub-\\d{16}/\\d{10}$")

    private fun resolveAdUnitId(rawValue: String, fallback: String): String {
        val trimmed = rawValue.trim()
        return if (AD_UNIT_ID_REGEX.matches(trimmed)) trimmed else fallback
    }

    val hasLiveIdsConfigured: Boolean
        get() {
            val appId = BuildConfig.ADMOB_APP_ID.trim()
            val bannerId = BuildConfig.ADMOB_BANNER_AD_UNIT_ID.trim()
            val rewardedId = BuildConfig.ADMOB_REWARDED_AD_UNIT_ID.trim()
            return APP_ID_REGEX.matches(appId) && appId != TEST_APP_ID &&
                AD_UNIT_ID_REGEX.matches(bannerId) && bannerId != TEST_BANNER &&
                AD_UNIT_ID_REGEX.matches(rewardedId) && rewardedId != TEST_REWARDED
        }

    // Google AdMob policy requires test ads during debug/emulator testing; live IDs often
    // return NO_FILL on unpublished apps and emulators. Release builds serve live ads.
    val BANNER: String
        get() = if (BuildConfig.DEBUG) {
            TEST_BANNER
        } else {
            resolveAdUnitId(BuildConfig.ADMOB_BANNER_AD_UNIT_ID, TEST_BANNER)
        }

    val REWARDED: String
        get() = if (BuildConfig.DEBUG) {
            TEST_REWARDED
        } else {
            resolveAdUnitId(BuildConfig.ADMOB_REWARDED_AD_UNIT_ID, TEST_REWARDED)
        }

    val APP_OPEN: String
        get() = if (BuildConfig.DEBUG) {
            TEST_APP_OPEN
        } else {
            resolveAdUnitId(BuildConfig.ADMOB_APP_OPEN_AD_UNIT_ID, TEST_APP_OPEN)
        }

    val INTERSTITIAL: String
        get() = if (BuildConfig.DEBUG) {
            TEST_INTERSTITIAL
        } else {
            resolveAdUnitId(BuildConfig.ADMOB_INTERSTITIAL_AD_UNIT_ID, TEST_INTERSTITIAL)
        }

    val isUsingTestIds: Boolean
        get() = BuildConfig.DEBUG ||
            BuildConfig.ADMOB_APP_ID.trim() == TEST_APP_ID ||
            BANNER == TEST_BANNER ||
            REWARDED == TEST_REWARDED ||
            APP_OPEN == TEST_APP_OPEN ||
            INTERSTITIAL == TEST_INTERSTITIAL
}

object AdMobInitializer {
    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingActions = mutableListOf<() -> Unit>()

    @Volatile
    private var initStarted = false

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    fun initialize(context: Context) {
        synchronized(lock) {
            if (initStarted) return
            initStarted = true
        }
        // Safety fallback: if MobileAds.initialize callback stalls on an emulator,
        // flush queued ad requests after 3s so RewardedAd.load() still executes.
        mainHandler.postDelayed({
            if (!_isInitialized.value) {
                Log.w(TAG, "MobileAds.initialize callback delayed; proceeding with ad requests.")
                markInitializedAndFlush()
            }
        }, 3_000L)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val requestConfigBuilder = RequestConfiguration.Builder()
                if (BuildConfig.DEBUG) {
                    // Register emulator as a test device and avoid restrictive content-rating
                    // filters that can cause NO_FILL on Google's test rewarded video inventory.
                    requestConfigBuilder.setTestDeviceIds(listOf(AdRequest.DEVICE_ID_EMULATOR))
                } else {
                    requestConfigBuilder.setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                }
                MobileAds.setRequestConfiguration(requestConfigBuilder.build())
                MobileAds.initialize(appContext) {
                    val mode = if (AdUnitIds.isUsingTestIds) "test" else "live"
                    Log.d(
                        TAG,
                        "Google Mobile Ads SDK initialized ($mode ads active; liveSecretsConfigured=${AdUnitIds.hasLiveIdsConfigured})."
                    )
                    markInitializedAndFlush()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize MobileAds SDK", e)
                markInitializedAndFlush()
            }
        }
    }

    fun runWhenInitialized(context: Context, action: () -> Unit) {
        initialize(context)
        val shouldRunNow = synchronized(lock) {
            if (_isInitialized.value) {
                true
            } else {
                pendingActions.add(action)
                false
            }
        }
        if (shouldRunNow) {
            runOnMainThread(action)
        }
    }

    private fun markInitializedAndFlush() {
        val actionsToRun = synchronized(lock) {
            _isInitialized.value = true
            val copy = pendingActions.toList()
            pendingActions.clear()
            copy
        }
        if (actionsToRun.isNotEmpty()) {
            runOnMainThread {
                actionsToRun.forEach { it() }
            }
        }
    }

    private fun runOnMainThread(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
        }
    }
}

sealed interface RewardedAdStatus {
    data object Loading : RewardedAdStatus
    data object Ready : RewardedAdStatus
    data class Unavailable(val reason: String) : RewardedAdStatus
}

class RewardedAdController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var rewardedAd: RewardedAd? = null
    private var rewardedInterstitialAd: RewardedInterstitialAd? = null
    private var isLoading: Boolean = false
    private var loadGeneration: Int = 0
    private var autoRetryCount: Int = 0
    private var timeoutRunnable: Runnable? = null
    private var retryRunnable: Runnable? = null

    private val _status = MutableStateFlow<RewardedAdStatus>(RewardedAdStatus.Loading)
    val status: StateFlow<RewardedAdStatus> = _status.asStateFlow()

    private fun hasLoadedAd(): Boolean = rewardedAd != null || rewardedInterstitialAd != null

    fun preload(force: Boolean = false) {
        if (hasLoadedAd()) {
            _status.value = RewardedAdStatus.Ready
            return
        }
        if (isLoading && !force) return

        cancelPendingTimers()
        if (force) {
            autoRetryCount = 0
        }
        val currentGen = ++loadGeneration
        isLoading = true
        _status.value = RewardedAdStatus.Loading

        val timeout = Runnable {
            if (currentGen == loadGeneration && isLoading && !hasLoadedAd()) {
                isLoading = false
                _status.value = RewardedAdStatus.Unavailable(
                    "விளம்பரம் ஏற்ற நேரம் முடிந்தது. மீண்டும் முயற்சிக்கவும்."
                )
                Log.w(TAG, "Rewarded ad load timed out after ${LOAD_TIMEOUT_MS}ms.")
            }
        }
        timeoutRunnable = timeout
        mainHandler.postDelayed(timeout, LOAD_TIMEOUT_MS)

        AdMobInitializer.runWhenInitialized(context) {
            if (currentGen != loadGeneration) return@runWhenInitialized
            if (hasLoadedAd()) {
                cancelPendingTimers()
                isLoading = false
                _status.value = RewardedAdStatus.Ready
                return@runWhenInitialized
            }
            val loadContext: Context = context.findHostActivity()
                ?.takeUnless { it.isFinishing || it.isDestroyed }
                ?: context.applicationContext

            requestStandardRewardedAd(loadContext, currentGen)
        }
    }

    private fun requestStandardRewardedAd(loadContext: Context, currentGen: Int) {
        try {
            RewardedAd.load(
                loadContext,
                AdUnitIds.REWARDED,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        // Accept even a slightly late load if no ad is currently cached.
                        if (hasLoadedAd()) return
                        cancelPendingTimers()
                        isLoading = false
                        autoRetryCount = 0
                        rewardedAd = ad
                        _status.value = RewardedAdStatus.Ready
                        Log.d(TAG, "Rewarded ad preloaded and ready (${AdUnitIds.REWARDED}).")
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        if (currentGen != loadGeneration || hasLoadedAd()) return
                        Log.w(TAG, "Rewarded ad failed to load (${error.code}): ${error.message}")
                        if (BuildConfig.DEBUG) {
                            // Try Google's official Test Rewarded Interstitial ad unit as a second real AdMob format.
                            requestDebugRewardedInterstitialFallback(loadContext, currentGen, error)
                        } else {
                            handleFinalLoadFailure(currentGen, error)
                        }
                    }
                }
            )
        } catch (e: Exception) {
            if (currentGen != loadGeneration || hasLoadedAd()) return
            cancelPendingTimers()
            isLoading = false
            rewardedAd = null
            rewardedInterstitialAd = null
            _status.value = RewardedAdStatus.Unavailable("இந்தச் சாதனத்தில் விளம்பரத்தை ஏற்ற முடியவில்லை.")
            Log.e(TAG, "Error preloading rewarded ad", e)
        }
    }

    private fun requestDebugRewardedInterstitialFallback(
        loadContext: Context,
        currentGen: Int,
        primaryError: LoadAdError
    ) {
        try {
            RewardedInterstitialAd.load(
                loadContext,
                AdUnitIds.TEST_REWARDED_INTERSTITIAL,
                AdRequest.Builder().build(),
                object : RewardedInterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedInterstitialAd) {
                        if (hasLoadedAd()) return
                        cancelPendingTimers()
                        isLoading = false
                        autoRetryCount = 0
                        rewardedInterstitialAd = ad
                        _status.value = RewardedAdStatus.Ready
                        Log.d(TAG, "Debug RewardedInterstitialAd loaded (${AdUnitIds.TEST_REWARDED_INTERSTITIAL}).")
                    }

                    override fun onAdFailedToLoad(fallbackError: LoadAdError) {
                        if (currentGen != loadGeneration || hasLoadedAd()) return
                        Log.w(
                            TAG,
                            "Debug RewardedInterstitialAd also failed (${fallbackError.code}): ${fallbackError.message}"
                        )
                        handleFinalLoadFailure(currentGen, primaryError)
                    }
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error loading debug RewardedInterstitialAd fallback", e)
            handleFinalLoadFailure(currentGen, primaryError)
        }
    }

    private fun handleFinalLoadFailure(currentGen: Int, error: LoadAdError) {
        cancelPendingTimers()
        isLoading = false
        rewardedAd = null
        rewardedInterstitialAd = null

        if (autoRetryCount < MAX_AUTO_RETRIES) {
            autoRetryCount++
            _status.value = RewardedAdStatus.Loading
            val retry = Runnable {
                if (currentGen == loadGeneration && !hasLoadedAd()) {
                    preload(force = false)
                }
            }
            retryRunnable = retry
            mainHandler.postDelayed(retry, AUTO_RETRY_DELAY_MS)
        } else {
            val detail = if (BuildConfig.DEBUG && error.message.isNotBlank()) {
                "Code ${error.code}: ${error.message}"
            } else {
                "Code ${error.code}"
            }
            _status.value = RewardedAdStatus.Unavailable(
                "விளம்பரம் இப்போது கிடைக்கவில்லை ($detail). மீண்டும் முயற்சிக்கவும்."
            )
        }
    }

    fun show(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onError: (String) -> Unit,
        onDismissedWithoutReward: () -> Unit = {}
    ) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onError("இப்போது விளம்பரத்தைக் காட்ட முடியவில்லை.")
            return
        }
        val standardAd = rewardedAd
        val interstitialAd = rewardedInterstitialAd
        if (standardAd == null && interstitialAd == null) {
            onError("விளம்பரம் இன்னும் ஏற்றப்படுகிறது. சிறிது நேரம் கழித்து மீண்டும் முயற்சிக்கவும்.")
            preload(force = true)
            return
        }

        var earnedReward = false
        var adDismissed = false
        var rewardDelivered = false
        fun deliverRewardOnce() {
            if (!rewardDelivered) {
                rewardDelivered = true
                mainHandler.post { onRewardEarned() }
            }
        }

        val callback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                rewardedAd = null
                rewardedInterstitialAd = null
                FullScreenAdCoordinator.markAdShowing()
                _status.value = RewardedAdStatus.Loading
            }

            override fun onAdDismissedFullScreenContent() {
                adDismissed = true
                rewardedAd = null
                rewardedInterstitialAd = null
                FullScreenAdCoordinator.markAdDismissed()
                preload(force = true)
                if (earnedReward) {
                    deliverRewardOnce()
                } else {
                    mainHandler.post { onDismissedWithoutReward() }
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewardedAd = null
                rewardedInterstitialAd = null
                FullScreenAdCoordinator.markAdDismissed()
                preload(force = true)
                mainHandler.post {
                    onError("விளம்பரத்தைக் காட்ட முடியவில்லை (Code ${adError.code}): ${adError.message}")
                }
            }
        }

        try {
            if (standardAd != null) {
                standardAd.fullScreenContentCallback = callback
                standardAd.show(activity) { rewardItem ->
                    earnedReward = true
                    Log.d(TAG, "User earned rewarded ad credit: ${rewardItem.amount} ${rewardItem.type}")
                    if (adDismissed) deliverRewardOnce()
                }
            } else if (interstitialAd != null) {
                interstitialAd.fullScreenContentCallback = callback
                interstitialAd.show(activity) { rewardItem ->
                    earnedReward = true
                    Log.d(TAG, "User earned rewarded interstitial credit: ${rewardItem.amount} ${rewardItem.type}")
                    if (adDismissed) deliverRewardOnce()
                }
            }
        } catch (e: Exception) {
            rewardedAd = null
            rewardedInterstitialAd = null
            preload(force = true)
            onError("விளம்பரத்தைத் திறக்க முடியவில்லை.")
            Log.e(TAG, "Failed to invoke rewarded ad show()", e)
        }
    }

    private fun cancelPendingTimers() {
        timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        timeoutRunnable = null
        retryRunnable?.let { mainHandler.removeCallbacks(it) }
        retryRunnable = null
    }

    private companion object {
        const val LOAD_TIMEOUT_MS = 25_000L
        const val AUTO_RETRY_DELAY_MS = 3_000L
        const val MAX_AUTO_RETRIES = 1
    }
}

/**
 * Debug-only fallback rewarded ad preview so developers can test the full 5-second watch-to-unlock
 * flow on emulators where Google AdMob test rewarded video servers fail or lack Play Services.
 * Never shown in Release builds.
 */
@Composable
fun DebugTestRewardedAdDialog(
    onRewardEarned: () -> Unit,
    onDismissedWithoutReward: () -> Unit
) {
    if (!BuildConfig.DEBUG) return

    var remainingSeconds by remember { mutableIntStateOf(5) }
    LaunchedEffect(Unit) {
        while (remainingSeconds > 0) {
            delay(1_000L)
            remainingSeconds--
        }
    }

    val completed = remainingSeconds == 0
    val progress = (5 - remainingSeconds) / 5f

    AlertDialog(
        onDismissRequest = {
            if (completed) onRewardEarned() else onDismissedWithoutReward()
        },
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "DEBUG TEST REWARDED AD",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = if (completed) "விளம்பரம் முடிந்தது!" else "சோதனை விளம்பரம் இயங்குகிறது…",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (completed) {
                        "வெகுமதி தயார்! இப்போது சிறிய பயிற்சிப் போட்டியைத் தொடங்கலாம்."
                    } else {
                        "போட்டியைத் திறக்க $remainingSeconds வினாடி காத்திருக்கவும். (Release பதிப்பில் நேரடி Google AdMob விளம்பரம் காட்டப்படும்.)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onRewardEarned,
                enabled = completed,
                modifier = Modifier.testTag("debug_test_ad_claim_button")
            ) {
                Text(if (completed) "போட்டியைத் திற" else "காத்திருக்கவும் (${remainingSeconds}s)")
            }
        },
        dismissButton = {
            if (!completed) {
                TextButton(
                    onClick = onDismissedWithoutReward,
                    modifier = Modifier.testTag("debug_test_ad_skip_button")
                ) {
                    Text("தவிர் (திறக்காது)")
                }
            }
        }
    )
}

/**
 * Non-scrolling container for anchored AdMob [AdView] banners.
 *
 * Keeps standard taps (`ACTION_DOWN` -> `ACTION_UP`) intact while blocking `ACTION_MOVE`
 * scroll/drag gestures from reaching the internal AdMob WebView, preventing Chromium's
 * passive `touchmove` `preventDefault()` console errors and accidental clicks while scrolling.
 */
private class BannerAdContainerLayout(context: Context) : FrameLayout(context) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var dragCancelled = false

    init {
        isNestedScrollingEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        return when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                dragCancelled = false
                super.dispatchTouchEvent(ev)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!dragCancelled &&
                    (abs(ev.x - downX) > touchSlop || abs(ev.y - downY) > touchSlop)
                ) {
                    dragCancelled = true
                    val cancelEvent = MotionEvent.obtain(ev).apply {
                        action = MotionEvent.ACTION_CANCEL
                    }
                    try {
                        super.dispatchTouchEvent(cancelEvent)
                    } finally {
                        cancelEvent.recycle()
                    }
                }
                !dragCancelled
            }
            MotionEvent.ACTION_UP -> {
                if (dragCancelled) {
                    dragCancelled = false
                    false
                } else {
                    super.dispatchTouchEvent(ev)
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                dragCancelled = false
                super.dispatchTouchEvent(ev)
            }
            else -> super.dispatchTouchEvent(ev)
        }
    }
}

@Composable
fun BannerAdSlot(
    modifier: Modifier = Modifier,
    pinned: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isSdkReady by AdMobInitializer.isInitialized.collectAsStateWithLifecycle()

    LaunchedEffect(context) {
        AdMobInitializer.initialize(context)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_ad_slot"),
        color = MaterialTheme.colorScheme.surface,
        shape = if (pinned) RectangleShape else RoundedCornerShape(14.dp),
        border = if (pinned) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (pinned) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (pinned) 4.dp else 8.dp, vertical = if (pinned) 4.dp else 6.dp)
            ) {
                val measuredWidthDp = maxWidth.value.toInt()
                if (measuredWidthDp > 0) {
                    val adWidthDp = measuredWidthDp.coerceAtLeast(280)
                    if (!isSdkReady) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (!pinned) {
                                Text(
                                    text = stringResource(R.string.ad_label_sponsored),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "விளம்பரம் ஏற்றப்படுகிறது...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        val adSize = remember(context, adWidthDp) {
                            AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, adWidthDp)
                        }
                        val minHeightDp = adSize.height.coerceAtLeast(50).dp

                        var adLoaded by remember(adSize) { mutableStateOf(false) }
                        var adLoadFailed by remember(adSize) { mutableStateOf(false) }
                        var lastErrorCode by remember(adSize) { mutableStateOf<Int?>(null) }
                        var retryNonce by remember(adSize) { mutableIntStateOf(0) }

                        val adView = remember(context, adSize) {
                            AdView(context).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    Gravity.CENTER
                                )
                                isNestedScrollingEnabled = false
                                overScrollMode = View.OVER_SCROLL_NEVER
                                setAdSize(adSize)
                                adUnitId = AdUnitIds.BANNER
                                adListener = object : AdListener() {
                                    override fun onAdFailedToLoad(error: LoadAdError) {
                                        adLoaded = false
                                        adLoadFailed = true
                                        lastErrorCode = error.code
                                        Log.w(TAG, "Banner ad failed to load (${error.code}): ${error.message}")
                                    }

                                    override fun onAdLoaded() {
                                        adLoaded = true
                                        adLoadFailed = false
                                        lastErrorCode = null
                                        Log.d(TAG, "Banner ad loaded (${adSize.width}x${adSize.height}dp).")
                                    }
                                }
                            }
                        }

                        LaunchedEffect(adView, retryNonce) {
                            adLoadFailed = false
                            try {
                                adView.loadAd(AdRequest.Builder().build())
                            } catch (e: Exception) {
                                adLoadFailed = true
                                Log.e(TAG, "Failed to request banner ad", e)
                            }
                        }

                        DisposableEffect(lifecycleOwner, adView) {
                            val observer = LifecycleEventObserver { _, event ->
                                when (event) {
                                    Lifecycle.Event.ON_PAUSE -> adView.pause()
                                    Lifecycle.Event.ON_RESUME -> adView.resume()
                                    else -> Unit
                                }
                            }
                            lifecycleOwner.lifecycle.addObserver(observer)
                            onDispose {
                                lifecycleOwner.lifecycle.removeObserver(observer)
                                (adView.parent as? ViewGroup)?.removeView(adView)
                                adView.destroy()
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                        if (!pinned) {
                            Text(
                                text = stringResource(R.string.ad_label_sponsored),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (adLoadFailed) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = minHeightDp)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainerLow,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val errorSuffix = lastErrorCode?.let { " (Code $it)" }.orEmpty()
                                Text(
                                    text = "விளம்பரம் இப்போது கிடைக்கவில்லை$errorSuffix",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        adLoadFailed = false
                                        retryNonce++
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("banner_ad_retry_button")
                                ) {
                                    Text(
                                        text = "மீண்டும் ஏற்று",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = minHeightDp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!adLoaded) {
                                    Text(
                                        text = "விளம்பரம் ஏற்றப்படுகிறது...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AndroidView(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = minHeightDp),
                                    factory = { viewContext ->
                                        BannerAdContainerLayout(viewContext).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.WRAP_CONTENT
                                            )
                                            (adView.parent as? ViewGroup)?.removeView(adView)
                                            addView(adView)
                                        }
                                    },
                                    update = { container ->
                                        if (adView.parent !== container) {
                                            (adView.parent as? ViewGroup)?.removeView(adView)
                                            container.removeAllViews()
                                            container.addView(adView)
                                        }
                                    }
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
