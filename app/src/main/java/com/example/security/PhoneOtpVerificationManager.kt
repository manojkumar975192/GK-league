package com.example.security

import android.app.Activity
import android.util.Log
import com.example.data.StudentContactPolicy
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthMissingActivityForRecaptchaException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class PhoneAuthErrorDetail(
    val userMessage: String,
    val technicalDetail: String? = null
)

class PhoneOtpFailureException(
    val detail: PhoneAuthErrorDetail
) : IllegalStateException(detail.userMessage)

/**
 * Coordinates Firebase SMS OTP verification (`PhoneAuthProvider`) without requiring
 * `READ_SMS` or `RECEIVE_SMS` permissions (Google Play Policy compliant).
 *
 * Links or updates the verified phone credential on the currently signed-in student's
 * Firebase Auth user and force-refreshes the ID token so Firestore Security Rules can
 * verify `request.auth.token.phone_number == "+91XXXXXXXXXX"`.
 */
object PhoneOtpVerificationManager {
    private const val TAG = "PhoneOtpManager"
    const val OTP_TIMEOUT_SECONDS = 60L

    fun startSmsOtpVerification(
        activity: Activity,
        rawPhoneNumber: String,
        forceResendingToken: PhoneAuthProvider.ForceResendingToken? = null,
        onCodeSent: (verificationId: String, resendingToken: PhoneAuthProvider.ForceResendingToken) -> Unit,
        onAutoVerified: (credential: PhoneAuthCredential, normalizedTenDigits: String) -> Unit,
        onError: (detail: PhoneAuthErrorDetail) -> Unit
    ) {
        val normalized = StudentContactPolicy.normalizePhoneNumber(rawPhoneNumber)
        val e164Phone = StudentContactPolicy.toE164IndianPhone(normalized)
        if (normalized == null || e164Phone == null) {
            onError(
                PhoneAuthErrorDetail(
                    userMessage = "சரியான 10 இலக்க இந்திய கைபேசி எண்ணை உள்ளிடவும் (6–9 இல் தொடங்க வேண்டும்)."
                )
            )
            return
        }

        val auth = Firebase.auth
        if (auth.currentUser == null) {
            onError(
                PhoneAuthErrorDetail(
                    userMessage = "கைபேசி சரிபார்ப்புக்கு முதலில் கணக்கில் உள்நுழையவும்."
                )
            )
            return
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                onAutoVerified(credential, normalized)
            }

            override fun onVerificationFailed(e: FirebaseException) {
                val detail = mapPhoneAuthErrorDetail(e)
                Log.w(TAG, "SMS OTP verification failed [${detail.technicalDetail}]", e)
                onError(detail)
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onCodeSent(verificationId, token)
            }
        }

        try {
            val builder = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(e164Phone)
                .setTimeout(OTP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)
            if (forceResendingToken != null) {
                builder.setForceResendingToken(forceResendingToken)
            }
            PhoneAuthProvider.verifyPhoneNumber(builder.build())
        } catch (e: Exception) {
            val detail = mapPhoneAuthErrorDetail(e)
            Log.e(TAG, "Failed to initiate PhoneAuthProvider.verifyPhoneNumber [${detail.technicalDetail}]", e)
            onError(detail)
        }
    }

    suspend fun verifySmsCodeAndLinkToCurrentUser(
        verificationId: String,
        smsCode: String,
        expectedTenDigitPhone: String
    ): Result<String> {
        val cleanCode = smsCode.trim().filter { it.isDigit() }
        if (cleanCode.length != 6) {
            return Result.failure(
                PhoneOtpFailureException(
                    PhoneAuthErrorDetail(
                        userMessage = "SMS இல் வந்த 6 இலக்க OTP குறியீட்டை முழுமையாக உள்ளிடவும்."
                    )
                )
            )
        }
        val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
        return linkCredentialToCurrentUser(
            credential = credential,
            expectedTenDigitPhone = expectedTenDigitPhone
        )
    }

    suspend fun linkCredentialToCurrentUser(
        credential: PhoneAuthCredential,
        expectedTenDigitPhone: String
    ): Result<String> {
        val normalized = StudentContactPolicy.normalizePhoneNumber(expectedTenDigitPhone)
        val e164Expected = StudentContactPolicy.toE164IndianPhone(normalized)
        if (normalized == null || e164Expected == null) {
            return Result.failure(
                PhoneOtpFailureException(
                    PhoneAuthErrorDetail("சரியான 10 இலக்க இந்திய கைபேசி எண்ணை உள்ளிடவும்.")
                )
            )
        }
        val user = Firebase.auth.currentUser
            ?: return Result.failure(
                PhoneOtpFailureException(
                    PhoneAuthErrorDetail("முதலில் கணக்கில் உள்நுழையவும்.")
                )
            )

        return try {
            val alreadyHasPhone = !user.phoneNumber.isNullOrBlank()
            if (alreadyHasPhone) {
                user.updatePhoneNumber(credential).await()
            } else {
                try {
                    user.linkWithCredential(credential).await()
                } catch (e: FirebaseAuthException) {
                    if (e.errorCode == "ERROR_PROVIDER_ALREADY_LINKED") {
                        user.updatePhoneNumber(credential).await()
                    } else {
                        throw e
                    }
                }
            }

            // Reload user metadata first, then force-refresh ID token so Firestore Security Rules
            // immediately receive request.auth.token.phone_number == "+91XXXXXXXXXX".
            user.reload().await()
            user.getIdToken(true).await()

            val linkedPhone = Firebase.auth.currentUser?.phoneNumber
            if (linkedPhone != null && linkedPhone != e164Expected) {
                Log.w(TAG, "Linked phone mismatch after token refresh")
            }
            Result.success(normalized)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val detail = mapPhoneAuthErrorDetail(e)
            Log.w(TAG, "Phone OTP link/update failed [${detail.technicalDetail}]", e)
            Result.failure(PhoneOtpFailureException(detail))
        }
    }

    fun mapPhoneAuthError(error: Exception): String = mapPhoneAuthErrorDetail(error).userMessage

    fun mapPhoneAuthErrorDetail(error: Exception): PhoneAuthErrorDetail {
        if (error is PhoneOtpFailureException) return error.detail

        val code = (error as? FirebaseAuthException)?.errorCode?.trim().orEmpty()
        val raw = error.message?.trim().orEmpty()
        return classifyPhoneAuthError(
            errorCode = code,
            rawMessage = raw,
            fallbackClassName = error.javaClass.simpleName,
            isUserCollision = error is FirebaseAuthUserCollisionException,
            isTooManyRequests = error is FirebaseTooManyRequestsException,
            isMissingActivityForRecaptcha = error is FirebaseAuthMissingActivityForRecaptchaException,
            isInvalidCredentials = error is FirebaseAuthInvalidCredentialsException
        )
    }

    internal fun classifyPhoneAuthError(
        errorCode: String,
        rawMessage: String,
        fallbackClassName: String = "Exception",
        isUserCollision: Boolean = false,
        isTooManyRequests: Boolean = false,
        isMissingActivityForRecaptcha: Boolean = false,
        isInvalidCredentials: Boolean = false
    ): PhoneAuthErrorDetail {
        val code = errorCode.trim()
        val raw = rawMessage.trim()
        val lower = raw.lowercase()
        val technicalDetail = listOfNotNull(
            code.takeIf { it.isNotBlank() },
            raw.takeIf { it.isNotBlank() }
        ).joinToString(": ").ifBlank { fallbackClassName }

        // Firebase Identity Platform reuses OPERATION_NOT_ALLOWED across region policy,
        // billing/Blaze requirements, App Check / Play Integrity blocks, and disabled provider.
        if (code == "ERROR_OPERATION_NOT_ALLOWED" || raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true)) {
            val specificMessage = when {
                lower.contains("region") || lower.contains("sms unable") || lower.contains("country") ->
                    "உங்கள் Firebase Console → Authentication → Settings → SMS region policy இல் India (+91) இன்னும் அனுமதிக்கப்படவில்லை. India (+91) பகுதியைச் சேர்த்து சேமிக்கவும்."

                lower.contains("billing") || lower.contains("blaze") || lower.contains("spark") ->
                    "நேரடி SMS OTP அனுப்ப Firebase Blaze Billing தேவை. சோதனைக்கு Authentication → Sign-in method → Phone → 'Phone numbers for testing' இல் இந்த எண்ணைச் சேர்க்கவும்."

                lower.contains("app check") || lower.contains("appcheck") ||
                    lower.contains("recaptcha") || lower.contains("integrity") ||
                    lower.contains("authorized") || lower.contains("sha") || lower.contains("certificate") ->
                    "App Check / Play Integrity / SHA-256 சரிபார்ப்பு தோல்வியடைந்தது. Firebase Console → Project Settings இல் Android SHA-1 & SHA-256 உள்ளதா எனச் சரிபார்க்கவும்."

                lower.contains("provider is disabled") || lower.contains("sign-in provider is disabled") ->
                    "Firebase Console (Authentication → Sign-in method → Phone) இல் SMS OTP உள்நுழைவை இயக்கவும்."

                else ->
                    "Firebase SMS OTP கோரிக்கை நிராகரிக்கப்பட்டது. கீழ்க்கண்டவற்றைச் சரிபார்க்கவும்:\n" +
                        "1) Authentication → Settings → SMS region policy இல் India (+91) அனுமதி.\n" +
                        "2) Blaze Billing இல்லையெனில் Phone → 'Phone numbers for testing' இல் சோதனை எண் (+919751925892) சேர்க்கவும்.\n" +
                        "3) Project Settings இல் Debug/Release SHA-1 & SHA-256 உள்ளதா எனப் பார்க்கவும்."
            }
            return PhoneAuthErrorDetail(userMessage = specificMessage, technicalDetail = technicalDetail)
        }

        if (code == "ERROR_APP_NOT_AUTHORIZED" ||
            code == "ERROR_INVALID_APP_CREDENTIAL" ||
            code == "ERROR_CAPTCHA_CHECK_FAILED" ||
            code == "ERROR_MISSING_CLIENT_IDENTIFIER" ||
            lower.contains("app_not_authorized") ||
            lower.contains("invalid_app_credential") ||
            lower.contains("play integrity") ||
            lower.contains("app check")
        ) {
            return PhoneAuthErrorDetail(
                userMessage = "இந்த Android App-க்கான SHA-1 / SHA-256 அல்லது Play Integrity / App Check சரிபார்ப்பு தோல்வியடைந்தது. Firebase Console → Project Settings இல் SHA-1 & SHA-256 விசைகளைச் சரிபார்க்கவும்.",
                technicalDetail = technicalDetail
            )
        }

        if (isUserCollision ||
            code == "ERROR_CREDENTIAL_ALREADY_IN_USE" ||
            code == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL"
        ) {
            return PhoneAuthErrorDetail(
                userMessage = "இந்த கைபேசி எண் ஏற்கனவே வேறொரு மாணவர் கணக்குடன் இணைக்கப்பட்டுள்ளது. ஒரு கைபேசி எண்ணை ஒரு கணக்கில் மட்டுமே பயன்படுத்த முடியும்.",
                technicalDetail = technicalDetail
            )
        }

        if (isTooManyRequests || code == "ERROR_TOO_MANY_REQUESTS" || code == "ERROR_QUOTA_EXCEEDED") {
            return PhoneAuthErrorDetail(
                userMessage = "அதிக OTP முயற்சிகள் அல்லது தினசரி SMS வரம்பு முடிந்துள்ளது. சிறிது நேரம் கழித்து மீண்டும் முயற்சிக்கவும் அல்லது 'Phone numbers for testing' பயன்படுத்தவும்.",
                technicalDetail = technicalDetail
            )
        }

        if (isMissingActivityForRecaptcha) {
            return PhoneAuthErrorDetail(
                userMessage = "பாதுகாப்பு (reCAPTCHA) சரிபார்ப்பு தொடங்க முடியவில்லை. திரையை மூடி மீண்டும் முயற்சிக்கவும்.",
                technicalDetail = technicalDetail
            )
        }

        if (isInvalidCredentials ||
            code == "ERROR_INVALID_VERIFICATION_CODE" ||
            code == "ERROR_INVALID_VERIFICATION_ID"
        ) {
            return PhoneAuthErrorDetail(
                userMessage = "நீங்கள் உள்ளிட்ட 6 இலக்க OTP குறியீடு தவறானது அல்லது காலாவதியானது. மீண்டும் சரிபார்த்து உள்ளிடவும்.",
                technicalDetail = technicalDetail
            )
        }

        if (code == "ERROR_SESSION_EXPIRED") {
            return PhoneAuthErrorDetail(
                userMessage = "OTP நேரம் முடிந்துவிட்டது. 'மீண்டும் OTP அனுப்பு' பொத்தானை அழுத்தவும்.",
                technicalDetail = technicalDetail
            )
        }

        if (code == "ERROR_INVALID_PHONE_NUMBER") {
            return PhoneAuthErrorDetail(
                userMessage = "சரியான 10 இலக்க இந்திய கைபேசி எண்ணை உள்ளிடவும் (எ.கா: 9876543210).",
                technicalDetail = technicalDetail
            )
        }

        if (code == "ERROR_REQUIRES_RECENT_LOGIN") {
            return PhoneAuthErrorDetail(
                userMessage = "பாதுகாப்புக்காக கணக்கிலிருந்து வெளியேறி மீண்டும் உள்நுழைந்த பிறகு கைபேசி எண்ணை மாற்றவும்.",
                technicalDetail = technicalDetail
            )
        }

        if (code == "ERROR_NETWORK_REQUEST_FAILED" || lower.contains("network")) {
            return PhoneAuthErrorDetail(
                userMessage = "இணைய இணைப்பைச் சரிபார்த்து மீண்டும் முயற்சிக்கவும்.",
                technicalDetail = technicalDetail
            )
        }

        val fallback = raw.takeIf { it.isNotBlank() }
            ?: "கைபேசி OTP சரிபார்ப்பு தோல்வியடைந்தது. மீண்டும் முயற்சிக்கவும்."
        return PhoneAuthErrorDetail(userMessage = fallback, technicalDetail = technicalDetail)
    }
}
