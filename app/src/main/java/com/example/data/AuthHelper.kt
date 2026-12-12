package com.example.data

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.ads.findHostActivity
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import java.security.MessageDigest
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

import com.example.security.EmailDomainPolicy
import com.example.security.EmailValidationResult

fun isValidEmailAddress(email: String): Boolean {
    return EmailDomainPolicy.isAllowed(email)
}

fun validateAllowedEmailAddress(email: String): EmailValidationResult {
    return EmailDomainPolicy.validate(email)
}

private fun mapFirebaseAuthError(error: Exception, isEmailSignIn: Boolean = false): String {
    val code = (error as? FirebaseAuthException)?.errorCode.orEmpty()
    val rawMessage = error.message.orEmpty()
    if (code == "ERROR_OPERATION_NOT_ALLOWED" || rawMessage.contains("OPERATION_NOT_ALLOWED", ignoreCase = true)) {
        return "Firebase Console (gen-lang-client-0712811063 → Authentication → Sign-in method) இல் Email/Password உள்நுழைவை இயக்கவும். அதுவரை Google மூலம் உள்நுழையலாம்."
    }
    return when (code) {
        "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" ->
            if (isEmailSignIn) {
                "மின்னஞ்சல் அல்லது கடவுச்சொல் தவறானது. மீண்டும் சரிபார்க்கவும்."
            } else {
                "கணக்குத் தகவல் செல்லுபடியாகவில்லை. மீண்டும் முயற்சிக்கவும்."
            }

        "ERROR_INVALID_EMAIL" ->
            "சரியான மின்னஞ்சல் முகவரியை உள்ளிடவும்."

        "ERROR_EMAIL_ALREADY_IN_USE" ->
            "இந்த மின்னஞ்சல் ஏற்கனவே பதிவு செய்யப்பட்டுள்ளது. 'உள்நுழை' வழியாக முயற்சிக்கவும்."

        "ERROR_WEAK_PASSWORD" ->
            "கடவுச்சொல் குறைந்தது 6 எழுத்துகள் கொண்டதாக இருக்க வேண்டும்."

        "ERROR_USER_DISABLED" ->
            "இந்த மாணவர் கணக்கு தற்காலிகமாக முடக்கப்பட்டுள்ளது."

        "ERROR_TOO_MANY_REQUESTS" ->
            "அதிக முயற்சிகள் செய்யப்பட்டுள்ளன. சற்று நேரம் கழித்து மீண்டும் முயற்சிக்கவும்."

        "ERROR_NETWORK_REQUEST_FAILED" ->
            "இணைய இணைப்பைச் சரிபார்த்து மீண்டும் முயற்சிக்கவும்."

        "ERROR_USER_TOKEN_EXPIRED", "ERROR_INVALID_USER_TOKEN" ->
            "உங்கள் அமர்வு காலாவதியானது. மீண்டும் உள்நுழையவும்."

        else -> error.localizedMessage ?: "அங்கீகாரப் பிழை ஏற்பட்டது. மீண்டும் முயற்சிக்கவும்."
    }
}

private fun resolveDefaultWebClientId(context: Context): String? {
    return try {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) return null
        context.getString(resId)
            .trim()
            .takeIf { it.isNotEmpty() && !it.contains("placeholder", ignoreCase = true) }
    } catch (_: Exception) {
        null
    }
}

@Suppress("DEPRECATION")
private fun getInstalledAppSha1(context: Context): String? {
    return try {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
        } else {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNATURES
            )
        }
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                ?: pkgInfo.signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
        } else {
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        } ?: return null

        MessageDigest.getInstance("SHA-1")
            .digest(certBytes)
            .joinToString(":") { "%02X".format(it) }
    } catch (_: Exception) {
        null
    }
}

private fun isGoogleConfigErrorMessage(rawMessage: String): Boolean {
    val msg = rawMessage.lowercase()
    return msg.contains("28444") ||
        msg.contains("developer console") ||
        msg.contains("not set up") ||
        msg.contains("reauth failed") ||
        msg.contains("10:") ||
        msg.contains("16:") ||
        msg.contains("sha-1") ||
        msg.contains("client_id")
}

private fun mapGoogleCredentialError(context: Context, error: Exception): String {
    val rawMessage = error.message.orEmpty()
    val sha1 = getInstalledAppSha1(context)
    val sha1Hint = sha1?.let { "\nAPK SHA-1: $it" }.orEmpty()

    if (error is NoCredentialException) {
        return "இந்தச் சாதனத்தில் Google கணக்கு கிடைக்கவில்லை அல்லது APK SHA-1 Firebase-ல் பதிவு செய்யப்படவில்லை.$sha1Hint"
    }
    if (isGoogleConfigErrorMessage(rawMessage)) {
        return "Google உள்நுழைவு SHA-1 பொருந்தவில்லை. GitHub-ல் debug.keystore.base64 (அல்லது DEBUG_KEYSTORE_BASE64) சேர்த்து APK உருவாக்கவும், அல்லது கீழே உள்ள SHA-1-ஐ Firebase Console-ல் சேர்க்கவும்.$sha1Hint"
    }
    if (error is GetCredentialException) {
        return "Google உள்நுழைவு தோல்வியடைந்தது: ${rawMessage.ifBlank { error.type }}$sha1Hint"
    }
    return mapFirebaseAuthError(error)
}

/**
 * Silently signs in returning users who previously authorized this app with Google.
 * Never prompts new users — silently invokes [onUnauthenticated] when no authorized account exists.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = resolveDefaultWebClientId(context)
    if (clientId == null) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val activity = context.findHostActivity()
            val cred = credentialManager.getCredential(activity ?: context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In flow triggered by the user tapping the Sign in with Google button.
 * Uses strictly one [GetSignInWithGoogleOption] per [GetCredentialRequest].
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = resolveDefaultWebClientId(context)
    if (clientId == null) {
        onAuthError("Google உள்நுழைவு கட்டமைப்பு (google-services.json) கிடைக்கவில்லை.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activity = context.findHostActivity()
                ?: throw IllegalStateException("Google உள்நுழைவிற்கு Activity சூழல் தேவை.")
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onAuthError("எதிர்பாராத கணக்குத் தகவல் பெறப்பட்டது. மீண்டும் முயற்சிக்கவும்.")
            }
        } catch (e: GetCredentialCancellationException) {
            val rawMsg = e.message.orEmpty()
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: $rawMsg", e)
            if (isGoogleConfigErrorMessage(rawMsg)) {
                onAuthError(mapGoogleCredentialError(context, e))
            } else {
                onAuthCancelled()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(mapGoogleCredentialError(context, e))
        }
    }
}

/**
 * Signs in an existing student using Firebase Email/Password authentication.
 * Never logs passwords; returns unified non-enumerating errors for invalid credentials.
 */
fun signInWithEmailAccount(
    email: String,
    password: String,
    onSuccess: (isEmailVerified: Boolean) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val emailCheck = EmailDomainPolicy.validate(email)
    if (emailCheck is EmailValidationResult.Invalid) {
        onError(emailCheck.message)
        return
    }
    val trimmedEmail = (emailCheck as EmailValidationResult.Valid).normalizedEmail
    if (password.isEmpty()) {
        onError("உங்கள் கடவுச்சொல்லை உள்ளிடவும்.")
        return
    }

    scope.launch {
        try {
            val result = Firebase.auth.signInWithEmailAndPassword(trimmedEmail, password).await()
            val user = result.user
            if (user != null) {
                try {
                    user.reload().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Use current token state if reload fails transiently
                }
                onSuccess(Firebase.auth.currentUser?.isEmailVerified == true)
            } else {
                onError("கணக்கு உள்நுழைவு தோல்வியடைந்தது. மீண்டும் முயற்சிக்கவும்.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Email sign-in failed (${(e as? FirebaseAuthException)?.errorCode})")
            onError(mapFirebaseAuthError(e, isEmailSignIn = true))
        }
    }
}

/**
 * Creates a new Firebase Email/Password account, saves the student's display name,
 * and dispatches the mandatory verification email before handing off to the verification gate.
 */
fun signUpWithEmailAccount(
    displayName: String,
    email: String,
    password: String,
    onSuccess: (email: String, verificationEmailSent: Boolean) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val trimmedName = displayName.trim()
    if (trimmedName.length < 2 || trimmedName.length > 80) {
        onError("மாணவர் பெயர் குறைந்தது 2 எழுத்துகள் கொண்டதாக இருக்க வேண்டும்.")
        return
    }
    val emailCheck = EmailDomainPolicy.validate(email)
    if (emailCheck is EmailValidationResult.Invalid) {
        onError(emailCheck.message)
        return
    }
    val trimmedEmail = (emailCheck as EmailValidationResult.Valid).normalizedEmail
    if (password.length < 6) {
        onError("கடவுச்சொல் குறைந்தது 6 எழுத்துகள் கொண்டதாக இருக்க வேண்டும்.")
        return
    }

    scope.launch {
        try {
            val result = Firebase.auth.createUserWithEmailAndPassword(trimmedEmail, password).await()
            val user = result.user
            if (user == null) {
                onError("புதிய கணக்கு உருவாக்கம் தோல்வியடைந்தது. மீண்டும் முயற்சிக்கவும்.")
                return@launch
            }
            try {
                user.updateProfile(
                    userProfileChangeRequest {
                        this.displayName = trimmedName
                    }
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Auth", "Display name update after sign-up failed: ${e.message}")
            }

            val verificationSent = try {
                user.sendEmailVerification().await()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Auth", "Initial verification email send failed: ${e.message}")
                false
            }
            onSuccess(trimmedEmail, verificationSent)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Email sign-up failed (${(e as? FirebaseAuthException)?.errorCode})")
            onError(mapFirebaseAuthError(e, isEmailSignIn = false))
        }
    }
}

/**
 * Sends a Firebase password reset email. Returns a neutral confirmation even if the email
 * is not registered so account existence cannot be enumerated.
 */
fun sendPasswordResetForEmail(
    email: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val emailCheck = EmailDomainPolicy.validate(email)
    if (emailCheck is EmailValidationResult.Invalid) {
        onError(emailCheck.message)
        return
    }
    val trimmedEmail = (emailCheck as EmailValidationResult.Valid).normalizedEmail

    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(trimmedEmail).await()
            onSuccess(
                "இந்த மின்னஞ்சல் பதிவு செய்யப்பட்டிருந்தால், கடவுச்சொல் மீட்டமைப்பு இணைப்பு $trimmedEmail முகவரிக்கு அனுப்பப்பட்டுள்ளது. Inbox / Spam கோப்புறையைச் சரிபார்க்கவும்."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
            if (code == "ERROR_USER_NOT_FOUND") {
                onSuccess(
                    "இந்த மின்னஞ்சல் பதிவு செய்யப்பட்டிருந்தால், கடவுச்சொல் மீட்டமைப்பு இணைப்பு $trimmedEmail முகவரிக்கு அனுப்பப்பட்டுள்ளது. Inbox / Spam கோப்புறையைச் சரிபார்க்கவும்."
                )
            } else {
                Log.w("Auth", "Password reset request failed ($code)")
                onError(mapFirebaseAuthError(e, isEmailSignIn = false))
            }
        }
    }
}

/**
 * Sends a Firebase email verification link to the currently signed-in user's email address.
 */
fun sendVerificationEmailToCurrentUser(
    onSent: (email: String) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        onError("முதலில் உங்கள் கணக்கில் உள்நுழையவும்.")
        return
    }
    val email = user.email.orEmpty()
    if (email.isBlank()) {
        onError("இந்த கணக்கில் மின்னஞ்சல் முகவரி கிடைக்கவில்லை. வேறு கணக்கைத் தேர்ந்தெடுக்கவும்.")
        return
    }
    if (user.isEmailVerified) {
        onSent(email)
        return
    }

    scope.launch {
        try {
            user.sendEmailVerification().await()
            onSent(email)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Failed to send verification email", e)
            onError(mapFirebaseAuthError(e))
        }
    }
}

/**
 * Reloads the current Firebase user profile from the server to check the latest
 * [com.google.firebase.auth.FirebaseUser.isEmailVerified] status.
 */
fun reloadCurrentUserEmailVerification(
    onResult: (isVerified: Boolean, email: String?) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        onError("முதலில் உங்கள் கணக்கில் உள்நுழையவும்.")
        return
    }

    scope.launch {
        try {
            user.reload().await()
            val refreshed = Firebase.auth.currentUser
            onResult(refreshed?.isEmailVerified == true, refreshed?.email)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Failed to reload Firebase user verification status", e)
            onError(mapFirebaseAuthError(e))
        }
    }
}

/**
 * Clears Credential Manager state and signs out from Firebase Auth.
 */
fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
