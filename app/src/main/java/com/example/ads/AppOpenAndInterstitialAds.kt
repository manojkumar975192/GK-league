package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

private const val FULL_SCREEN_AD_TAG = "GKLeagueFullScreenAds"

/**
 * Coordinates all full-screen AdMob formats (App Open, Post-Login Interstitial, and Practice
 * Rewarded Ads) so they never overlap, never double-stack after sign-in, and never interrupt
 * an active timed quiz.
 */
object FullScreenAdCoordinator {
    @Volatile
    var isShowingAd: Boolean = false
        private set

    @Volatile
    var isQuizActive: Boolean = false

    @Volatile
    var isInAuthScreen: Boolean = false

    @Volatile
    var lastDismissedAtMs: Long = 0L
        private set

    fun markAdShowing() {
        isShowingAd = true
    }

    fun markAdDismissed() {
        isShowingAd = false
        lastDismissedAtMs = SystemClock.elapsedRealtime()
    }

    fun canShowAppOpenOnResume(cooldownMs: Long = 30_000L): Boolean {
        if (isShowingAd || isQuizActive || isInAuthScreen) return false
        val last = lastDismissedAtMs
        return last == 0L || (SystemClock.elapsedRealtime() - last) >= cooldownMs
    }

    fun canShowAppOpenOnColdStart(): Boolean {
        return !isShowingAd && !isQuizActive
    }

    fun canShowPostLoginInterstitial(): Boolean {
        return !isShowingAd && !isQuizActive
    }

    fun canShowPostTestInterstitial(): Boolean {
        return !isShowingAd && !isQuizActive
    }
}

/**
 * Manages Google AdMob App Open Ads shown on cold launch and when returning from background,
 * respecting Google's 4-hour ad expiration limit, foreground cooldown, and quiz protection.
 */
class AppOpenAdController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var appOpenAd: AppOpenAd? = null
    private var loadedAtMs: Long = 0L
    private var isLoading: Boolean = false

    private var coldStartPending: Boolean = false
    private var coldStartRequestedAtMs: Long = 0L
    private var coldStartActivityProvider: (() -> Activity?)? = null

    private fun isAdFresh(): Boolean {
        return appOpenAd != null && (SystemClock.elapsedRealtime() - loadedAtMs) < AD_EXPIRY_MS
    }

    fun preload() {
        if (isAdFresh() || isLoading) return
        if (appOpenAd != null && !isAdFresh()) {
            appOpenAd = null
        }
        isLoading = true

        AdMobInitializer.runWhenInitialized(context) {
            if (isAdFresh()) {
                isLoading = false
                tryFulfillColdStartShow()
                return@runWhenInitialized
            }
            try {
                val loadContext = context.findHostActivity()
                    ?.takeUnless { it.isFinishing || it.isDestroyed }
                    ?: context.applicationContext
                AppOpenAd.load(
                    loadContext,
                    AdUnitIds.APP_OPEN,
                    AdRequest.Builder().build(),
                    object : AppOpenAd.AppOpenAdLoadCallback() {
                        override fun onAdLoaded(ad: AppOpenAd) {
                            isLoading = false
                            appOpenAd = ad
                            loadedAtMs = SystemClock.elapsedRealtime()
                            Log.d(FULL_SCREEN_AD_TAG, "App Open ad loaded (${AdUnitIds.APP_OPEN}).")
                            tryFulfillColdStartShow()
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            isLoading = false
                            appOpenAd = null
                            Log.w(
                                FULL_SCREEN_AD_TAG,
                                "App Open ad failed to load (${error.code}): ${error.message}"
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                isLoading = false
                appOpenAd = null
                Log.e(FULL_SCREEN_AD_TAG, "Error preloading App Open ad", e)
            }
        }
    }

    /**
     * Triggers an App Open Ad on cold app launch. If the ad is already loaded it displays
     * immediately; otherwise it displays once loaded within the startup grace window so the
     * user is never blocked or surprised much later.
     */
    fun showWhenReadyOnColdStart(activityProvider: () -> Activity?) {
        coldStartPending = true
        coldStartRequestedAtMs = SystemClock.elapsedRealtime()
        coldStartActivityProvider = activityProvider

        if (isAdFresh()) {
            tryFulfillColdStartShow()
        } else {
            preload()
        }
    }

    /**
     * Shows a preloaded App Open Ad when returning to the app from background, automatically
     * skipped during active quizzes, during auth screens, or within cooldown.
     */
    fun showOnForegroundResume(activity: Activity?) {
        coldStartPending = false
        if (!FullScreenAdCoordinator.canShowAppOpenOnResume()) return
        if (!isAdFresh()) {
            preload()
            return
        }
        showInternal(activity)
    }

    private fun tryFulfillColdStartShow() {
        if (!coldStartPending) return
        val elapsed = SystemClock.elapsedRealtime() - coldStartRequestedAtMs
        if (elapsed > COLD_START_GRACE_WINDOW_MS) {
            coldStartPending = false
            coldStartActivityProvider = null
            return
        }
        if (!isAdFresh() || !FullScreenAdCoordinator.canShowAppOpenOnColdStart()) return

        val activity = coldStartActivityProvider?.invoke()
        coldStartPending = false
        coldStartActivityProvider = null
        mainHandler.post {
            showInternal(activity)
        }
    }

    private fun showInternal(activity: Activity?) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) return
        val ad = appOpenAd ?: return
        if (FullScreenAdCoordinator.isShowingAd || FullScreenAdCoordinator.isQuizActive) return

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                appOpenAd = null
                FullScreenAdCoordinator.markAdShowing()
            }

            override fun onAdDismissedFullScreenContent() {
                appOpenAd = null
                FullScreenAdCoordinator.markAdDismissed()
                preload()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                appOpenAd = null
                FullScreenAdCoordinator.markAdDismissed()
                Log.w(
                    FULL_SCREEN_AD_TAG,
                    "App Open ad failed to show (${adError.code}): ${adError.message}"
                )
                preload()
            }
        }

        try {
            ad.show(activity)
        } catch (e: Exception) {
            appOpenAd = null
            FullScreenAdCoordinator.markAdDismissed()
            Log.e(FULL_SCREEN_AD_TAG, "Exception showing App Open ad", e)
            preload()
        }
    }

    private companion object {
        const val AD_EXPIRY_MS = 4L * 3_600_000L // Google AdMob 4-hour App Open cache limit
        const val COLD_START_GRACE_WINDOW_MS = 8_000L
    }
}

/**
 * Manages Google AdMob Interstitial Ads displayed right after a fresh login / verification
 * completes as the student enters Home.
 */
class InterstitialAdController(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var interstitialAd: InterstitialAd? = null
    private var isLoading: Boolean = false

    private var pendingPostLoginShow: Boolean = false
    private var postLoginRequestedAtMs: Long = 0L
    private var postLoginActivityProvider: (() -> Activity?)? = null

    fun preload(force: Boolean = false) {
        if (interstitialAd != null) return
        if (isLoading && !force) return
        isLoading = true

        AdMobInitializer.runWhenInitialized(context) {
            if (interstitialAd != null) {
                isLoading = false
                tryFulfillPendingPostLoginShow()
                return@runWhenInitialized
            }
            try {
                val loadContext = context.findHostActivity()
                    ?.takeUnless { it.isFinishing || it.isDestroyed }
                    ?: context.applicationContext
                InterstitialAd.load(
                    loadContext,
                    AdUnitIds.INTERSTITIAL,
                    AdRequest.Builder().build(),
                    object : InterstitialAdLoadCallback() {
                        override fun onAdLoaded(ad: InterstitialAd) {
                            isLoading = false
                            interstitialAd = ad
                            Log.d(
                                FULL_SCREEN_AD_TAG,
                                "Post-login Interstitial ad loaded (${AdUnitIds.INTERSTITIAL})."
                            )
                            tryFulfillPendingPostLoginShow()
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            isLoading = false
                            interstitialAd = null
                            Log.w(
                                FULL_SCREEN_AD_TAG,
                                "Interstitial ad failed to load (${error.code}): ${error.message}"
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                isLoading = false
                interstitialAd = null
                Log.e(FULL_SCREEN_AD_TAG, "Error preloading Interstitial ad", e)
            }
        }
    }

    /**
     * Returns true if a loaded interstitial ad is immediately ready to display.
     */
    fun isAdReady(): Boolean = interstitialAd != null

    /**
     * Shows the post-login interstitial once right after login completes. If still loading,
     * displays automatically if it arrives within a short 5-second window; never blocks Home.
     */
    fun showAfterLogin(activityProvider: () -> Activity?) {
        pendingPostLoginShow = true
        postLoginRequestedAtMs = SystemClock.elapsedRealtime()
        postLoginActivityProvider = activityProvider

        if (interstitialAd != null) {
            tryFulfillPendingPostLoginShow()
        } else {
            preload(force = false)
        }
    }

    /**
     * Shows a preloaded full-screen interstitial right after any test or tournament is submitted,
     * before revealing the Results screen.
     *
     * If no ad is loaded yet, another full-screen ad is already showing, or the host Activity
     * cannot display dialogs, this skips gracefully with zero delay, invokes [onProceed] right
     * away, and starts preloading in the background for the next test.
     */
    fun showAfterTestCompletion(activity: Activity?, onProceed: () -> Unit) {
        var proceeded = false
        val proceedOnce = {
            if (!proceeded) {
                proceeded = true
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    onProceed()
                } else {
                    mainHandler.post { onProceed() }
                }
            }
        }

        val ad = interstitialAd
        if (
            ad == null ||
            activity == null ||
            activity.isFinishing ||
            activity.isDestroyed ||
            FullScreenAdCoordinator.isShowingAd
        ) {
            if (ad == null) {
                preload(force = false)
            }
            proceedOnce()
            return
        }

        pendingPostLoginShow = false
        postLoginActivityProvider = null
        interstitialAd = null

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                FullScreenAdCoordinator.markAdShowing()
            }

            override fun onAdDismissedFullScreenContent() {
                FullScreenAdCoordinator.markAdDismissed()
                proceedOnce()
                preload(force = true)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                FullScreenAdCoordinator.markAdDismissed()
                Log.w(
                    FULL_SCREEN_AD_TAG,
                    "Post-test Interstitial ad failed to show (${adError.code}): ${adError.message}"
                )
                proceedOnce()
                preload(force = true)
            }
        }

        try {
            FullScreenAdCoordinator.markAdShowing()
            ad.show(activity)
        } catch (e: Exception) {
            FullScreenAdCoordinator.markAdDismissed()
            Log.e(FULL_SCREEN_AD_TAG, "Exception showing Post-test Interstitial ad", e)
            proceedOnce()
            preload(force = true)
        }
    }

    private fun tryFulfillPendingPostLoginShow() {
        if (!pendingPostLoginShow) return
        val elapsed = SystemClock.elapsedRealtime() - postLoginRequestedAtMs
        if (elapsed > POST_LOGIN_GRACE_WINDOW_MS) {
            pendingPostLoginShow = false
            postLoginActivityProvider = null
            return
        }
        val ad = interstitialAd ?: return
        if (!FullScreenAdCoordinator.canShowPostLoginInterstitial()) {
            // If an App Open ad is currently closing, retry briefly so we never collide.
            mainHandler.postDelayed({ tryFulfillPendingPostLoginShow() }, 600L)
            return
        }
        val activity = postLoginActivityProvider?.invoke()
        pendingPostLoginShow = false
        postLoginActivityProvider = null

        if (activity == null || activity.isFinishing || activity.isDestroyed) return

        mainHandler.post {
            showInternal(activity, ad)
        }
    }

    private fun showInternal(activity: Activity, ad: InterstitialAd) {
        if (FullScreenAdCoordinator.isShowingAd || FullScreenAdCoordinator.isQuizActive) return

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                interstitialAd = null
                FullScreenAdCoordinator.markAdShowing()
            }

            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                FullScreenAdCoordinator.markAdDismissed()
                preload(force = true)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                interstitialAd = null
                FullScreenAdCoordinator.markAdDismissed()
                Log.w(
                    FULL_SCREEN_AD_TAG,
                    "Interstitial ad failed to show (${adError.code}): ${adError.message}"
                )
                preload(force = true)
            }
        }

        try {
            ad.show(activity)
        } catch (e: Exception) {
            interstitialAd = null
            FullScreenAdCoordinator.markAdDismissed()
            Log.e(FULL_SCREEN_AD_TAG, "Exception showing Interstitial ad", e)
            preload(force = true)
        }
    }

    private companion object {
        const val POST_LOGIN_GRACE_WINDOW_MS = 5_000L
    }
}
