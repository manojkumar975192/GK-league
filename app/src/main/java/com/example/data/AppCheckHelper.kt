package com.example.data

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val APP_CHECK_TAG = "GKLeagueAppCheck"

/**
 * Configures Firebase App Check before any Firebase AI Logic or Firestore SDK calls.
 * Must be called as the very first statement in MainActivity.onCreate() after super.onCreate().
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        FirebaseApp.initializeApp(context)
    }
    val appCheck = FirebaseAppCheck.getInstance()

    if (BuildConfig.DEBUG) {
        val secret = intent?.getStringExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")
        if (!secret.isNullOrBlank()) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefsName = "com.google.firebase.appcheck.debug.store.$persistenceKey"
            val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            // Synchronous .commit() is required so DebugAppCheckProviderFactory reads the token immediately.
            prefs.edit()
                .putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", secret)
                .commit()
        }
        appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    } else {
        val siteKeyResId = context.resources.getIdentifier(
            "recaptcha_site_key",
            "string",
            context.packageName
        )
        val siteKey = if (siteKeyResId != 0) context.getString(siteKeyResId) else ""
        if (siteKey.isNotBlank()) {
            appCheck.installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
        } else {
            Log.e(APP_CHECK_TAG, "Missing recaptcha_site_key in release build — App Check not installed")
        }
    }
}
