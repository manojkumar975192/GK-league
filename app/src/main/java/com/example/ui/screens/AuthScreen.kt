package com.example.ui.screens

import androidx.compose.runtime.Composable

@Composable
fun AuthScreen(
    requiresEmailVerification: Boolean,
    signedInDisplayName: String?,
    signedInEmail: String?,
    onAuthStateUpdated: () -> Unit,
    onSignedOut: () -> Unit
) {
    LoginScreen(
        requiresEmailVerification = requiresEmailVerification,
        signedInDisplayName = signedInDisplayName,
        signedInEmail = signedInEmail,
        onAuthStateUpdated = onAuthStateUpdated,
        onSignedOut = onSignedOut
    )
}
