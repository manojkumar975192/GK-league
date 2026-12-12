package com.example.security

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.util.Log
import com.example.BuildConfig
import com.example.data.StudentContactPolicy
import com.example.data.StudentProfile
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.security.MessageDigest

private const val TAG = "DeviceIntegrityGuard"

/**
 * Result of Play-Policy-compliant runtime integrity inspection.
 * Never requests QUERY_ALL_PACKAGES or restricted permissions.
 */
data class DeviceIntegrityReport(
    val isCompromised: Boolean = false,
    val isDebugBuild: Boolean = BuildConfig.DEBUG,
    val reasons: List<String> = emptyList(),
    val signingCertSha256: String = "",
    val shouldLockSensitiveFeatures: Boolean = false
) {
    val summary: String
        get() = when {
            reasons.isEmpty() -> "Device and app integrity verified"
            else -> reasons.joinToString("; ")
        }
}

/**
 * Runtime anti-tamper & integrity evaluator.
 * In release builds, flags rooted environments, active debuggers, Frida/Xposed hooking frameworks,
 * and repackaged APKs so Paid Tournaments and Reward/UPI redemptions are automatically locked and
 * reported to Admins. In debug builds, diagnostics still run without falsely blocking development.
 */
object DeviceIntegrityGuard {

    private val ROOT_BINARY_PATHS = listOf(
        "/system/app/Superuser.apk",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su",
        "/su/bin/su",
        "/sbin/.magisk",
        "/data/adb/magisk"
    )

    @Volatile
    private var cachedReport: DeviceIntegrityReport? = null

    fun evaluate(context: Context, forceRefresh: Boolean = false): DeviceIntegrityReport {
        if (!forceRefresh) {
            cachedReport?.let { return it }
        }
        val appContext = context.applicationContext
        val isDebug = BuildConfig.DEBUG
        val findings = mutableListOf<String>()

        if (hasRootArtifacts()) {
            findings += "Root or superuser environment detected"
        }
        if (isDebuggerOrDebuggableTampered(appContext, isDebug)) {
            findings += "Active debugger or unauthorized debuggable flag detected"
        }
        if (hasHookingFrameworkArtifacts()) {
            findings += "Runtime hooking framework (Frida/Xposed) indicator detected"
        }
        if (appContext.packageName != BuildConfig.APPLICATION_ID) {
            findings += "Repackaged application ID mismatch (${appContext.packageName})"
        }
        val certHash = readSigningCertificateSha256(appContext)
        if (!isDebug && certHash.isBlank()) {
            findings += "Unable to verify APK signing certificate"
        }

        val compromised = findings.isNotEmpty()
        // Lock Paid Tournaments & Cash/Reward Redemptions on compromised release environments.
        // Debug builds (e.g. dev emulators) do not falsely lock developer workflows.
        val lockSensitive = compromised && !isDebug

        val report = DeviceIntegrityReport(
            isCompromised = compromised,
            isDebugBuild = isDebug,
            reasons = findings,
            signingCertSha256 = certHash,
            shouldLockSensitiveFeatures = lockSensitive
        )
        cachedReport = report
        if (compromised) {
            Log.w(TAG, "Integrity findings (debug=$isDebug, lock=$lockSensitive): ${report.summary}")
        }
        return report
    }

    private fun hasRootArtifacts(): Boolean {
        val tags = Build.TAGS
        if (!tags.isNullOrBlank() && tags.contains("test-keys", ignoreCase = true)) {
            return true
        }
        return ROOT_BINARY_PATHS.any { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
    }

    private fun isDebuggerOrDebuggableTampered(context: Context, isDebugBuild: Boolean): Boolean {
        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
            return true
        }
        if (!isDebugBuild) {
            val debuggableFlag = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            if (debuggableFlag) return true
        }
        return false
    }

    private fun hasHookingFrameworkArtifacts(): Boolean {
        val knownHookClasses = listOf(
            "de.robv.android.xposed.XposedBridge",
            "de.robv.android.xposed.XposedHelpers",
            "com.saurik.substrate.MS"
        )
        for (className in knownHookClasses) {
            val loaded = runCatching {
                Class.forName(className)
                true
            }.getOrDefault(false)
            if (loaded) return true
        }
        // Inspect process memory maps for Frida / Xposed injection libraries
        return runCatching {
            val mapsFile = File("/proc/self/maps")
            if (!mapsFile.canRead()) return@runCatching false
            BufferedReader(FileReader(mapsFile)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    val lower = line.lowercase()
                    if (lower.contains("frida") || lower.contains("xposed") || lower.contains("lsposed")) {
                        return@use true
                    }
                    line = reader.readLine()
                }
                false
            }
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun readSigningCertificateSha256(context: Context): String {
        return runCatching {
            val pm = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signingInfo = info.signingInfo
                if (signingInfo == null) {
                    emptyArray()
                } else if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
            } else {
                pm.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNATURES
                ).signatures ?: emptyArray()
            }
            val firstBytes = signatures.firstOrNull()?.toByteArray() ?: return@runCatching ""
            val digest = MessageDigest.getInstance("SHA-256").digest(firstBytes)
            digest.joinToString(":") { "%02X".format(it) }
        }.getOrDefault("")
    }
}

/**
 * Safe Firebase App Check bootstrapper.
 * Persists FIREBASE_APPCHECK_DEBUG_TOKEN synchronously from launch Intent extras in debug builds
 * before activating DebugAppCheckProviderFactory, and configures RecaptchaAppCheckProviderFactory
 * in release builds when recaptcha_site_key is defined.
 */
object AppCheckSecurityBootstrap {
    private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
    private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
    private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
    private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

    fun configureAppCheck(context: Context, intent: Intent?) {
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            if (BuildConfig.DEBUG) {
                val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
                if (!debugToken.isNullOrEmpty()) {
                    val persistenceKey = FirebaseApp.getInstance().persistenceKey
                    val prefs = context.getSharedPreferences(
                        "$DEBUG_STORE_PREFIX$persistenceKey",
                        Context.MODE_PRIVATE
                    )
                    // Synchronous commit() avoids racing DebugAppCheckProviderFactory initialization.
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
                        .commit()
                    Log.d(TAG, "App Check debug secret configured from launch intent.")
                }
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
            } else {
                val resId = context.resources.getIdentifier(
                    RECAPTCHA_SITE_KEY_RES,
                    "string",
                    context.packageName
                )
                val siteKey = if (resId != 0) context.getString(resId).trim() else ""
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                } else {
                    Log.w(TAG, "recaptcha_site_key resource missing or blank; App Check skipped.")
                }
            }
        }.onFailure { e ->
            Log.w(TAG, "App Check bootstrap skipped: ${e.message}")
        }
    }

    fun initialize(context: Context? = null, intent: Intent? = null) {
        if (context != null) {
            configureAppCheck(context, intent)
        } else {
            runCatching {
                if (BuildConfig.DEBUG) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                }
            }.onFailure { e ->
                Log.w(TAG, "App Check bootstrap skipped: ${e.message}")
            }
        }
    }
}

/**
 * Central points-security & anti-farming constants matching firestore.rules.
 */
object PointSecurityPolicy {
    const val DAILY_POINTS_HARD_CAP: Long = 500L
    const val MAX_EXAM_APP_SWITCH_WARNINGS: Int = 2

    /** Returns how many points the student has already earned on [todayDateKey]. */
    fun dailyEarnedToday(student: StudentProfile, todayDateKey: String): Long {
        return if (student.dailyPointsDate == todayDateKey) {
            student.dailyPointsEarned.coerceAtLeast(0L)
        } else {
            0L
        }
    }

    fun remainingDailyAllowance(student: StudentProfile, todayDateKey: String): Long {
        return (DAILY_POINTS_HARD_CAP - dailyEarnedToday(student, todayDateKey)).coerceAtLeast(0L)
    }

    fun wouldExceedDailyCap(student: StudentProfile, todayDateKey: String, delta: Long): Boolean {
        if (delta <= 0L) return false
        return dailyEarnedToday(student, todayDateKey) + delta > DAILY_POINTS_HARD_CAP
    }

    /**
     * Computes updated daily earned counter for an atomic Firestore write.
     */
    fun nextDailyEarned(prevDate: String?, prevEarned: Long, todayDateKey: String, delta: Long): Long {
        val base = if (prevDate == todayDateKey) prevEarned.coerceAtLeast(0L) else 0L
        return (base + delta.coerceAtLeast(0L)).coerceAtMost(DAILY_POINTS_HARD_CAP)
    }

    /**
     * Flags statistically implausible human reading speed combined with high accuracy
     * (e.g., >= 85% correct across >= 10 questions at < 1.5 seconds per question).
     */
    fun isSuspiciousExamSpeed(
        totalQuestions: Int,
        correctCount: Int,
        durationMillis: Long
    ): Boolean {
        if (totalQuestions < 10) return false
        val accuracy = correctCount.toDouble() / totalQuestions.toDouble()
        val minHumanMillis = totalQuestions.toLong() * 1_500L
        return accuracy >= 0.85 && durationMillis in 1_000L until minHumanMillis
    }
}
