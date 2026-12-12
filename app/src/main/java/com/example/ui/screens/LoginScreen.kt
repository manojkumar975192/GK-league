package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.PendingReferralStore
import com.example.data.ReferralPolicy
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.data.reloadCurrentUserEmailVerification
import com.example.data.sendPasswordResetForEmail
import com.example.data.sendVerificationEmailToCurrentUser
import com.example.data.signInWithEmailAccount
import com.example.data.signOutUser
import com.example.data.signUpWithEmailAccount
import com.example.security.EmailDomainPolicy
import com.example.security.EmailValidationResult
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.OnTrophyAmberContainer
import com.example.ui.theme.OnVerifiedEmeraldContainer
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.TrophyAmber
import com.example.ui.theme.TrophyAmberContainer
import com.example.ui.theme.VerifiedEmeraldContainer
import kotlinx.coroutines.delay

@Composable
fun LoginScreen(
    requiresEmailVerification: Boolean,
    signedInDisplayName: String?,
    signedInEmail: String?,
    onAuthStateUpdated: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authMode by rememberSaveable { mutableStateOf(EmailAuthMode.SIGN_IN) }
    var displayName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var referralCode by rememberSaveable { mutableStateOf("") }

    var isCheckingAutoSignIn by remember { mutableStateOf(!requiresEmailVerification && signedInEmail == null) }
    var isEmailLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var isSendingVerification by remember { mutableStateOf(false) }
    var isRefreshingVerification by remember { mutableStateOf(false) }
    var resendCooldownSec by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var showRulesDialog by remember { mutableStateOf(false) }

    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var isSendingPasswordReset by remember { mutableStateOf(false) }
    var resetErrorMessage by remember { mutableStateOf<String?>(null) }
    var resetSuccessMessage by remember { mutableStateOf<String?>(null) }

    // Silent auto-sign-in for previously authorized returning users
    LaunchedEffect(Unit) {
        if (!requiresEmailVerification && signedInEmail == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isCheckingAutoSignIn = false
                    onAuthStateUpdated()
                },
                onUnauthenticated = {
                    isCheckingAutoSignIn = false
                },
                scope = scope
            )
        } else {
            isCheckingAutoSignIn = false
        }
    }

    // Resend email verification cooldown timer
    LaunchedEffect(resendCooldownSec) {
        if (resendCooldownSec > 0) {
            delay(1000L)
            resendCooldownSec -= 1
        }
    }

    val anyBusy =
        isCheckingAutoSignIn || isEmailLoading || isGoogleLoading || isSendingVerification || isRefreshingVerification

    fun handleEmailAuthSubmit() {
        errorMessage = null
        infoMessage = null
        val emailCheck = EmailDomainPolicy.validate(email)
        if (authMode == EmailAuthMode.SIGN_UP) {
            val trimmedName = displayName.trim()
            when {
                trimmedName.length < 2 -> {
                    errorMessage = "மாணவர் பெயர் குறைந்தது 2 எழுத்துகள் கொண்டதாக இருக்க வேண்டும்."
                    return
                }
                emailCheck is EmailValidationResult.Invalid -> {
                    errorMessage = emailCheck.message
                    return
                }
                password.length < 6 -> {
                    errorMessage = "கடவுச்சொல் குறைந்தது 6 எழுத்துகள் கொண்டதாக இருக்க வேண்டும்."
                    return
                }
                password != confirmPassword -> {
                    errorMessage = "கடவுச்சொற்கள் பொருந்தவில்லை. இரண்டையும் ஒரே மாதிரி உள்ளிடவும்."
                    return
                }
                referralCode.isNotBlank() && !ReferralPolicy.isValidCodeFormat(referralCode) -> {
                    errorMessage = "பரிந்துரை குறியீடு 6–16 ஆங்கில எழுத்துகள்/எண்களாக இருக்க வேண்டும் (அல்லது காலியாக விடலாம்)."
                    return
                }
            }
            val normalizedEmail = (emailCheck as EmailValidationResult.Valid).normalizedEmail
            val normalizedReferralCode = referralCode.takeIf { it.isNotBlank() }
                ?.let { ReferralPolicy.normalizeCode(it) }
            isEmailLoading = true
            signUpWithEmailAccount(
                displayName = trimmedName,
                email = normalizedEmail,
                password = password,
                onSuccess = { registeredEmail, verificationSent ->
                    isEmailLoading = false
                    password = ""
                    confirmPassword = ""
                    referralCode = ""
                    if (normalizedReferralCode != null) {
                        PendingReferralStore.savePendingCode(
                            context = context,
                            rawCode = normalizedReferralCode,
                            emailHint = registeredEmail
                        )
                    }
                    val referralNote = if (normalizedReferralCode != null) {
                        " பரிந்துரை குறியீடு ($normalizedReferralCode) சேமிக்கப்பட்டது."
                    } else {
                        ""
                    }
                    if (verificationSent) {
                        resendCooldownSec = 60
                        infoMessage =
                            "கணக்கு உருவாக்கப்பட்டது!$referralNote சரிபார்ப்பு இணைப்பு $registeredEmail முகவரிக்கு அனுப்பப்பட்டுள்ளது. இன்பாக்ஸில் இணைப்பைத் திறந்துவிட்டு கீழே 'சரிபார்ப்பை உறுதிசெய்' அழுத்தவும்."
                    } else {
                        infoMessage =
                            "கணக்கு உருவாக்கப்பட்டது!$referralNote கீழே உள்ள 'சரிபார்ப்பு மின்னஞ்சல் அனுப்புக' பொத்தானை அழுத்தி உங்கள் மின்னஞ்சலைச் சரிபார்க்கவும்."
                    }
                    onAuthStateUpdated()
                },
                onError = { msg ->
                    isEmailLoading = false
                    errorMessage = msg
                },
                scope = scope
            )
        } else {
            when {
                emailCheck is EmailValidationResult.Invalid -> {
                    errorMessage = emailCheck.message
                    return
                }
                password.isEmpty() -> {
                    errorMessage = "உங்கள் கடவுச்சொல்லை உள்ளிடவும்."
                    return
                }
            }
            val normalizedEmail = (emailCheck as EmailValidationResult.Valid).normalizedEmail
            isEmailLoading = true
            signInWithEmailAccount(
                email = normalizedEmail,
                password = password,
                onSuccess = { verified ->
                    isEmailLoading = false
                    password = ""
                    if (!verified) {
                        infoMessage =
                            "உங்கள் மின்னஞ்சல் இன்னும் சரிபார்க்கப்படவில்லை. சரிபார்ப்பு இணைப்பைப் பெற்று உறுதிப்படுத்திய பிறகு உள்ளே செல்லலாம்."
                    }
                    onAuthStateUpdated()
                },
                onError = { msg ->
                    isEmailLoading = false
                    errorMessage = msg
                },
                scope = scope
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PastelGradients.ScreenBackdrop)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Pastel-Indigo Masthead Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ArenaNavyDeep)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_arena_hero_bw),
                    contentDescription = "தமிழ் Vinaval உள்நுழைவு",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PastelGradients.HeroPhotoScrim)
                )
                Surface(
                    onClick = { showRulesDialog = true },
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                        .testTag("login_rules_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = "போட்டி விதிமுறைகள்",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "விதிமுறைகள்",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Color.Black,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_vinaval_icon_fg),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(50),
                            contentColor = ArenaNavyDeep
                        ) {
                            Text(
                                text = "${stringResource(R.string.app_name)} தமிழ்",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.login_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.login_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
            }

            if (requiresEmailVerification) {
                // Dedicated Firebase Email Verification Gate Card
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, TrophyAmber),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_verification_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(TrophyAmberContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MarkEmailUnread,
                                    contentDescription = "மின்னஞ்சல் சரிபார்ப்பு நிலுவையில்",
                                    tint = OnTrophyAmberContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.email_verify_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = signedInEmail.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (!signedInDisplayName.isNullOrBlank()) {
                            Text(
                                text = "வணக்கம், $signedInDisplayName!",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = stringResource(R.string.email_verify_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        AnimatedVisibility(visible = errorMessage != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = infoMessage != null) {
                            Surface(
                                color = VerifiedEmeraldContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = infoMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnVerifiedEmeraldContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                errorMessage = null
                                infoMessage = null
                                isSendingVerification = true
                                sendVerificationEmailToCurrentUser(
                                    onSent = { email ->
                                        isSendingVerification = false
                                        resendCooldownSec = 60
                                        infoMessage =
                                            "சரிபார்ப்பு இணைப்பு $email முகவரிக்கு அனுப்பப்பட்டது. உங்கள் மின்னஞ்சல் இன்பாக்ஸில் இணைப்பைத் திறந்துவிட்டு கீழே உள்ள 'சரிபார்ப்பை உறுதிசெய்' பொத்தானை அழுத்தவும்."
                                        onAuthStateUpdated()
                                    },
                                    onError = { msg ->
                                        isSendingVerification = false
                                        errorMessage = msg
                                    },
                                    scope = scope
                                )
                            },
                            enabled = !anyBusy && resendCooldownSec == 0,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("send_email_verification_button")
                        ) {
                            if (isSendingVerification) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("அனுப்புகிறது…", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (resendCooldownSec > 0) {
                                        "மீண்டும் அனுப்ப ${resendCooldownSec}வி"
                                    } else {
                                        stringResource(R.string.email_verify_send_button)
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                errorMessage = null
                                infoMessage = null
                                isRefreshingVerification = true
                                reloadCurrentUserEmailVerification(
                                    onResult = { verified, email ->
                                        isRefreshingVerification = false
                                        if (verified) {
                                            onAuthStateUpdated()
                                        } else {
                                            infoMessage =
                                                "${email ?: "உங்கள் மின்னஞ்சல்"} இன்னும் சரிபார்க்கப்படவில்லை. இன்பாக்ஸ் / Spam கோப்புறையில் உள்ள இணைப்பைத் திறந்துவிட்டு மீண்டும் முயற்சிக்கவும்."
                                        }
                                    },
                                    onError = { msg ->
                                        isRefreshingVerification = false
                                        errorMessage = msg
                                    },
                                    scope = scope
                                )
                            },
                            enabled = !anyBusy,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("refresh_email_verification_button")
                        ) {
                            if (isRefreshingVerification) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("சரிபார்க்கிறது…", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.email_verify_refresh_button),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                errorMessage = null
                                infoMessage = null
                                password = ""
                                confirmPassword = ""
                                resendCooldownSec = 0
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = onSignedOut
                                )
                            },
                            enabled = !anyBusy,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .heightIn(min = 48.dp)
                                .testTag("verification_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwitchAccount,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.email_verify_switch_account),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            } else {
                EmailPasswordAuthCard(
                    authMode = authMode,
                    displayName = displayName,
                    email = email,
                    password = password,
                    confirmPassword = confirmPassword,
                    referralCode = referralCode,
                    errorMessage = errorMessage,
                    infoMessage = infoMessage,
                    isEmailLoading = isEmailLoading,
                    isGoogleLoading = isGoogleLoading,
                    isCheckingAutoSignIn = isCheckingAutoSignIn,
                    onModeChange = { nextMode ->
                        authMode = nextMode
                        errorMessage = null
                        infoMessage = null
                        confirmPassword = ""
                    },
                    onDisplayNameChange = {
                        displayName = it
                        errorMessage = null
                    },
                    onEmailChange = {
                        email = it
                        errorMessage = null
                    },
                    onPasswordChange = {
                        password = it
                        errorMessage = null
                    },
                    onConfirmPasswordChange = {
                        confirmPassword = it
                        errorMessage = null
                    },
                    onReferralCodeChange = {
                        referralCode = it
                        errorMessage = null
                    },
                    onSubmitEmailAuth = { handleEmailAuthSubmit() },
                    onForgotPasswordClick = {
                        resetErrorMessage = null
                        resetSuccessMessage = null
                        showForgotPasswordDialog = true
                    },
                    onGoogleSignInClick = {
                        errorMessage = null
                        infoMessage = null
                        isGoogleLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isGoogleLoading = false
                                onAuthStateUpdated()
                            },
                            onAuthError = { msg ->
                                isGoogleLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isGoogleLoading = false
                            }
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (showForgotPasswordDialog) {
        ForgotPasswordDialog(
            initialEmail = email.trim(),
            isSending = isSendingPasswordReset,
            errorMessage = resetErrorMessage,
            successMessage = resetSuccessMessage,
            onSendResetLink = { targetEmail ->
                resetErrorMessage = null
                resetSuccessMessage = null
                isSendingPasswordReset = true
                sendPasswordResetForEmail(
                    email = targetEmail,
                    onSuccess = { msg ->
                        isSendingPasswordReset = false
                        resetSuccessMessage = msg
                    },
                    onError = { msg ->
                        isSendingPasswordReset = false
                        resetErrorMessage = msg
                    },
                    scope = scope
                )
            },
            onDismiss = {
                showForgotPasswordDialog = false
                resetErrorMessage = null
                resetSuccessMessage = null
            }
        )
    }

    if (showRulesDialog) {
        TournamentRulesDialog(onDismiss = { showRulesDialog = false })
    }
}

@Composable
private fun TournamentRulesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = "Vinaval போட்டி விதிமுறைகள்",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RulesBulletRow(
                    icon = Icons.Filled.MenuBook,
                    title = "20 வினாக்கள் • 10 நிமிடம் • தேர்ச்சி: 12",
                    detail = "சரி: +1, தவறு: -0.25, தவிர்த்தல்: 0. ஒரு நாளைக்கு ஒரு தேர்வு; பாதியில் வெளியேறினால் தேர்வு முடிவடையும்."
                )
                RulesBulletRow(
                    icon = Icons.Filled.Bolt,
                    title = "முதலில் சமர்ப்பிப்பவருக்கே முன்னுரிமை",
                    detail = "சம மதிப்பெண்களில் விரைவாக முடித்து சமர்ப்பிப்பவருக்கு #1 முன்னுரிமை."
                )
                RulesBulletRow(
                    icon = Icons.Filled.CardGiftcard,
                    title = "தரவரிசைப் பரிசுப் புள்ளிகள்",
                    detail = "1–10: 50 புள்ளி • 11–20: 20 • 21–30: 10 • பிற தேர்ச்சி: 5 • தோல்வி (<12): 0."
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("rules_dialog_ok_button")
            ) {
                Text("OK")
            }
        }
    )
}

@Composable
private fun RulesBulletRow(
    icon: ImageVector,
    title: String,
    detail: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
