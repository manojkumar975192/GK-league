package com.example.security

import java.util.Locale

sealed interface EmailValidationResult {
    data class Valid(val normalizedEmail: String) : EmailValidationResult
    data class Invalid(val message: String, val reason: Reason) : EmailValidationResult

    enum class Reason {
        EMPTY_OR_MALFORMED,
        PLUS_ALIAS_NOT_ALLOWED,
        TEMP_MAIL_BLOCKED,
        DOMAIN_NOT_ALLOWED
    }
}

/**
 * Enforces strict email allowlisting for Email Sign-Up, Sign-In, and Password Reset:
 * - Strictly permits ONLY @gmail.com and @outlook.com addresses.
 * - Blocks all disposable/temporary mail providers, third-party domains, and +alias sub-addressing.
 */
object EmailDomainPolicy {
    val ALLOWED_DOMAINS: Set<String> = setOf("gmail.com", "outlook.com")

    // Well-known disposable/temporary mail domains for clear user feedback
    private val KNOWN_TEMP_MAIL_DOMAINS: Set<String> = setOf(
        "tempmail.com", "temp-mail.org", "temp-mail.io", "tmpmail.org", "tmpmail.net",
        "10minutemail.com", "10minutemail.net", "guerrillamail.com", "guerrillamail.org",
        "guerrillamail.net", "sharklasers.com", "grr.la", "mailinator.com", "yopmail.com",
        "yopmail.fr", "yopmail.net", "dispostable.com", "maildrop.cc", "getnada.com",
        "nada.email", "trashmail.com", "trashmail.net", "fakeinbox.com", "throwawaymail.com",
        "mohmal.com", "emailondeck.com", "mintemail.com", "getairmail.com", "burnermail.io",
        "mailnesia.com", "mytemp.email", "tempail.com", "tempr.email", "discard.email",
        "inboxkitten.com", "moakt.com", "spamgourmet.com", "harakirimail.com"
    )

    private val LOCAL_PART_REGEX = Regex("^[a-z0-9._-]{1,64}$")

    fun normalize(rawEmail: String): String = rawEmail.trim().lowercase(Locale.US)

    fun validate(rawEmail: String): EmailValidationResult {
        val normalized = normalize(rawEmail)
        if (normalized.isEmpty() || normalized.length > 254) {
            return EmailValidationResult.Invalid(
                message = "சரியான @gmail.com அல்லது @outlook.com மின்னஞ்சல் முகவரியை உள்ளிடவும்.",
                reason = EmailValidationResult.Reason.EMPTY_OR_MALFORMED
            )
        }
        if (normalized.any { it.isWhitespace() }) {
            return EmailValidationResult.Invalid(
                message = "மின்னஞ்சல் முகவரியில் இடைவெளி (space) இருக்கக் கூடாது.",
                reason = EmailValidationResult.Reason.EMPTY_OR_MALFORMED
            )
        }

        val parts = normalized.split("@")
        if (parts.size != 2) {
            return EmailValidationResult.Invalid(
                message = "சரியான @gmail.com அல்லது @outlook.com மின்னஞ்சல் முகவரியை உள்ளிடவும்.",
                reason = EmailValidationResult.Reason.EMPTY_OR_MALFORMED
            )
        }

        val localPart = parts[0]
        val domainPart = parts[1]

        if (localPart.isEmpty() || domainPart.isEmpty()) {
            return EmailValidationResult.Invalid(
                message = "சரியான @gmail.com அல்லது @outlook.com மின்னஞ்சல் முகவரியை உள்ளிடவும்.",
                reason = EmailValidationResult.Reason.EMPTY_OR_MALFORMED
            )
        }

        if (localPart.contains('+')) {
            return EmailValidationResult.Invalid(
                message = "பாதுகாப்புக் காரணங்களுக்காக '+' குறியீடு கொண்ட துணை மின்னஞ்சல்கள் அனுமதிக்கப்படாது. உங்கள் நேரடி @gmail.com அல்லது @outlook.com முகவரியைப் பயன்படுத்தவும்.",
                reason = EmailValidationResult.Reason.PLUS_ALIAS_NOT_ALLOWED
            )
        }

        if (!LOCAL_PART_REGEX.matches(localPart) ||
            localPart.startsWith('.') ||
            localPart.endsWith('.') ||
            localPart.contains("..")
        ) {
            return EmailValidationResult.Invalid(
                message = "மின்னஞ்சல் முகவரி சரியான வடிவத்தில் இல்லை. சரியான @gmail.com அல்லது @outlook.com முகவரியை உள்ளிடவும்.",
                reason = EmailValidationResult.Reason.EMPTY_OR_MALFORMED
            )
        }

        if (domainPart in KNOWN_TEMP_MAIL_DOMAINS ||
            domainPart.contains("tempmail") ||
            domainPart.contains("temp-mail") ||
            domainPart.contains("10minute") ||
            domainPart.contains("guerrilla") ||
            domainPart.contains("mailinator") ||
            domainPart.contains("yopmail") ||
            domainPart.contains("trashmail") ||
            domainPart.contains("throwaway")
        ) {
            return EmailValidationResult.Invalid(
                message = "தற்காலிக மின்னஞ்சல் (Temp Mail) அனுமதிக்கப்படாது. உங்கள் சொந்த @gmail.com அல்லது @outlook.com மின்னஞ்சலை மட்டும் பயன்படுத்தவும்.",
                reason = EmailValidationResult.Reason.TEMP_MAIL_BLOCKED
            )
        }

        if (domainPart !in ALLOWED_DOMAINS) {
            return EmailValidationResult.Invalid(
                message = "மின்னஞ்சல் உள்நுழைவு மற்றும் பதிவுக்கு @gmail.com மற்றும் @outlook.com முகவரிகள் மட்டுமே அனுமதிக்கப்படும் (Temp Mail / பிற டொமைன்கள் தடை செய்யப்பட்டுள்ளன).",
                reason = EmailValidationResult.Reason.DOMAIN_NOT_ALLOWED
            )
        }

        return EmailValidationResult.Valid(normalizedEmail = normalized)
    }

    fun isAllowed(rawEmail: String): Boolean = validate(rawEmail) is EmailValidationResult.Valid

    fun errorMessageOrNull(rawEmail: String): String? =
        (validate(rawEmail) as? EmailValidationResult.Invalid)?.message
}
