package com.example.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneOtpErrorMapperTest {

    @Test
    fun `maps OPERATION_NOT_ALLOWED region policy message specifically`() {
        val detail = PhoneOtpVerificationManager.classifyPhoneAuthError(
            errorCode = "ERROR_OPERATION_NOT_ALLOWED",
            rawMessage = "SMS unable to be sent until this region enabled by the app developer."
        )

        assertTrue(detail.userMessage.contains("SMS region policy"))
        assertTrue(detail.userMessage.contains("India (+91)"))
        assertTrue(detail.technicalDetail.orEmpty().contains("ERROR_OPERATION_NOT_ALLOWED"))
        assertTrue(detail.technicalDetail.orEmpty().contains("region enabled"))
    }

    @Test
    fun `maps OPERATION_NOT_ALLOWED billing message to Blaze and test numbers guidance`() {
        val detail = PhoneOtpVerificationManager.classifyPhoneAuthError(
            errorCode = "ERROR_OPERATION_NOT_ALLOWED",
            rawMessage = "This project must be on the Blaze plan / billing enabled to send SMS."
        )

        assertTrue(detail.userMessage.contains("Blaze Billing"))
        assertTrue(detail.userMessage.contains("Phone numbers for testing"))
        assertTrue(detail.technicalDetail.orEmpty().contains("ERROR_OPERATION_NOT_ALLOWED"))
    }

    @Test
    fun `maps OPERATION_NOT_ALLOWED app check or integrity message specifically`() {
        val detail = PhoneOtpVerificationManager.classifyPhoneAuthError(
            errorCode = "ERROR_OPERATION_NOT_ALLOWED",
            rawMessage = "App Check token or Play Integrity verification failed."
        )

        assertTrue(detail.userMessage.contains("App Check / Play Integrity / SHA-256"))
        assertTrue(detail.technicalDetail.orEmpty().contains("ERROR_OPERATION_NOT_ALLOWED"))
    }

    @Test
    fun `maps generic OPERATION_NOT_ALLOWED without region or disabled keywords to 3-step checklist`() {
        val detail = PhoneOtpVerificationManager.classifyPhoneAuthError(
            errorCode = "ERROR_OPERATION_NOT_ALLOWED",
            rawMessage = "OPERATION_NOT_ALLOWED"
        )

        assertTrue(detail.userMessage.contains("SMS region policy"))
        assertTrue(detail.userMessage.contains("Phone numbers for testing"))
        assertTrue(detail.userMessage.contains("SHA-1 & SHA-256"))
        assertFalse(detail.userMessage.contains("உள்நுழைவை இயக்கவும்"))
        assertTrue(detail.technicalDetail.orEmpty().contains("ERROR_OPERATION_NOT_ALLOWED"))
    }

    @Test
    fun `maps explicitly disabled provider message`() {
        val detail = PhoneOtpVerificationManager.classifyPhoneAuthError(
            errorCode = "ERROR_OPERATION_NOT_ALLOWED",
            rawMessage = "The given sign-in provider is disabled for this Firebase project."
        )

        assertTrue(detail.userMessage.contains("Sign-in method → Phone"))
        assertTrue(detail.technicalDetail.orEmpty().contains("provider is disabled"))
    }

    @Test
    fun `maps app authorization failure and keeps technical detail`() {
        val detail = PhoneOtpVerificationManager.classifyPhoneAuthError(
            errorCode = "ERROR_APP_NOT_AUTHORIZED",
            rawMessage = "This app is not authorized to use Firebase Authentication. Please verify package name and SHA-256."
        )

        assertTrue(detail.userMessage.contains("SHA-1 / SHA-256"))
        assertTrue(detail.technicalDetail.orEmpty().contains("ERROR_APP_NOT_AUTHORIZED"))
    }

    @Test
    fun `maps generic Exception preserving technical detail`() {
        val detail = PhoneOtpVerificationManager.mapPhoneAuthErrorDetail(
            IllegalStateException("Custom backend failure details")
        )

        assertTrue(detail.userMessage.contains("Custom backend failure details"))
        assertTrue(detail.technicalDetail.orEmpty().contains("Custom backend failure details"))
    }
}
