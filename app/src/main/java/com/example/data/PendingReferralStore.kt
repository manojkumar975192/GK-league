package com.example.data

import android.content.Context
import java.util.Locale

/**
 * Lightweight device-local staging store for an optional referral code entered during Sign Up
 * (before email verification completes or immediately after Google Sign-In) so it can be
 * automatically applied once the student's starter Firestore profile exists.
 */
object PendingReferralStore {
    private const val PREFS_NAME = "gk_league_pending_referral"
    private const val KEY_CODE = "pending_code"
    private const val KEY_EMAIL = "pending_email"
    private const val KEY_UID = "pending_uid"

    fun savePendingCode(
        context: Context,
        rawCode: String,
        emailHint: String? = null,
        uidHint: String? = null
    ) {
        val normalized = ReferralPolicy.normalizeCode(rawCode)
        if (!ReferralPolicy.isValidCodeFormat(normalized)) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_CODE, normalized)
            .putString(KEY_EMAIL, emailHint?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotBlank() })
            .putString(KEY_UID, uidHint?.trim()?.takeIf { it.isNotBlank() })
            .apply()
    }

    fun peekPendingCode(
        context: Context,
        uid: String? = null,
        email: String? = null
    ): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedCode = prefs.getString(KEY_CODE, null)?.takeIf { ReferralPolicy.isValidCodeFormat(it) }
            ?: return null
        val storedUid = prefs.getString(KEY_UID, null)?.takeIf { it.isNotBlank() }
        val storedEmail = prefs.getString(KEY_EMAIL, null)?.takeIf { it.isNotBlank() }

        val cleanUid = uid?.trim()?.takeIf { it.isNotBlank() }
        val cleanEmail = email?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }

        if (storedUid != null && cleanUid != null && storedUid != cleanUid) {
            return null
        }
        if (storedEmail != null && cleanEmail != null && storedEmail != cleanEmail) {
            return null
        }
        return storedCode
    }

    fun hasPendingCodeFor(
        context: Context,
        uid: String? = null,
        email: String? = null
    ): Boolean = peekPendingCode(context, uid, email) != null

    fun clearPendingCode(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }
}
