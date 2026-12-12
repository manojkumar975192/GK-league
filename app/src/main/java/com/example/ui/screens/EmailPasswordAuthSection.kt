package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.security.EmailDomainPolicy
import com.example.security.EmailValidationResult
import com.example.ui.theme.OnVerifiedEmeraldContainer
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldContainer

enum class EmailAuthMode {
    SIGN_IN,
    SIGN_UP
}

@Composable
fun EmailPasswordAuthCard(
    authMode: EmailAuthMode,
    displayName: String,
    email: String,
    password: String,
    confirmPassword: String,
    referralCode: String,
    errorMessage: String?,
    infoMessage: String?,
    isEmailLoading: Boolean,
    isGoogleLoading: Boolean,
    isCheckingAutoSignIn: Boolean,
    onModeChange: (EmailAuthMode) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onReferralCodeChange: (String) -> Unit,
    onSubmitEmailAuth: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    onGoogleSignInClick: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }

    val anyBusy = isEmailLoading || isGoogleLoading || isCheckingAutoSignIn

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("email_password_auth_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.auth_google_signin_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.auth_google_signin_card_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Segmented Sign In / Create Account pill switcher
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AuthModeTabPill(
                        label = stringResource(R.string.auth_tab_sign_in),
                        selected = authMode == EmailAuthMode.SIGN_IN,
                        enabled = !anyBusy,
                        onClick = { onModeChange(EmailAuthMode.SIGN_IN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auth_mode_sign_in_tab")
                    )
                    AuthModeTabPill(
                        label = stringResource(R.string.auth_tab_sign_up),
                        selected = authMode == EmailAuthMode.SIGN_UP,
                        enabled = !anyBusy,
                        onClick = { onModeChange(EmailAuthMode.SIGN_UP) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auth_mode_sign_up_tab")
                    )
                }
            }

            // Display Name (Sign Up only)
            AnimatedVisibility(visible = authMode == EmailAuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { if (it.length <= 80) onDisplayNameChange(it) },
                    label = { Text(stringResource(R.string.auth_display_name_label)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    enabled = !anyBusy,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_display_name_input")
                )
            }

            // Email input with strict @gmail.com / @outlook.com live guidance
            val trimmedInputEmail = email.trim()
            val showInlineEmailError = trimmedInputEmail.contains("@") &&
                trimmedInputEmail.substringAfter("@").isNotEmpty() &&
                !EmailDomainPolicy.isAllowed(trimmedInputEmail)
            val inlineEmailErrorText = if (showInlineEmailError) {
                EmailDomainPolicy.errorMessageOrNull(trimmedInputEmail)
            } else {
                null
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { if (it.length <= 254) onEmailChange(it) },
                    label = { Text(stringResource(R.string.auth_email_label)) },
                    placeholder = { Text("student@gmail.com / student@outlook.com") },
                    isError = showInlineEmailError,
                    supportingText = {
                        if (inlineEmailErrorText != null) {
                            Text(
                                text = inlineEmailErrorText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text(
                                text = "அனுமதிக்கப்படும் மின்னஞ்சல்கள்: @gmail.com, @outlook.com மட்டும் (Temp Mail தடைசெய்யப்பட்டது)",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Email,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    enabled = !anyBusy,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_email_input")
                )

                // Quick-fill helper chips for @gmail.com and @outlook.com
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("@gmail.com", "@outlook.com").forEach { suffix ->
                        Surface(
                            onClick = {
                                if (!anyBusy) {
                                    val local = email.trim().substringBefore("@").filter { !it.isWhitespace() }
                                    if (local.isNotEmpty()) {
                                        onEmailChange("$local$suffix")
                                    }
                                }
                            },
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("auth_email_domain_chip_${suffix.removePrefix("@")}")
                        ) {
                            Text(
                                text = suffix,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Password input
            OutlinedTextField(
                value = password,
                onValueChange = { if (it.length <= 128) onPasswordChange(it) },
                label = { Text(stringResource(R.string.auth_password_label)) },
                supportingText = if (authMode == EmailAuthMode.SIGN_UP) {
                    {
                        Text(
                            text = stringResource(R.string.auth_password_helper),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                } else {
                    null
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.testTag("auth_password_visibility_toggle")
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = stringResource(
                                if (passwordVisible) R.string.auth_hide_password_desc else R.string.auth_show_password_desc
                            )
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                enabled = !anyBusy,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = if (authMode == EmailAuthMode.SIGN_UP) ImeAction.Next else ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    onDone = {
                        focusManager.clearFocus()
                        if (!anyBusy) onSubmitEmailAuth()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_password_input")
            )

            // Confirm Password (Sign Up only)
            AnimatedVisibility(visible = authMode == EmailAuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { if (it.length <= 128) onConfirmPasswordChange(it) },
                    label = { Text(stringResource(R.string.auth_confirm_password_label)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { confirmPasswordVisible = !confirmPasswordVisible },
                            modifier = Modifier.testTag("auth_confirm_password_visibility_toggle")
                        ) {
                            Icon(
                                imageVector = if (confirmPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = stringResource(
                                    if (confirmPasswordVisible) R.string.auth_hide_password_desc else R.string.auth_show_password_desc
                                )
                            )
                        }
                    },
                    visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    enabled = !anyBusy,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_confirm_password_input")
                )
            }

            // Optional Friend Referral Code (Sign Up only)
            AnimatedVisibility(visible = authMode == EmailAuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = referralCode,
                    onValueChange = { raw ->
                        val cleaned = raw.uppercase().filter { it.isLetterOrDigit() }.take(16)
                        onReferralCodeChange(cleaned)
                    },
                    label = { Text(stringResource(R.string.auth_referral_code_label)) },
                    placeholder = { Text("எ.கா: GKL4K9M2P") },
                    supportingText = {
                        Text(
                            text = stringResource(R.string.auth_referral_code_helper),
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.CardGiftcard,
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    enabled = !anyBusy,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            if (!anyBusy) onSubmitEmailAuth()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_referral_code_input")
                )
            }

            // Forgot Password link (Sign In only)
            AnimatedVisibility(visible = authMode == EmailAuthMode.SIGN_IN) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onForgotPasswordClick,
                        enabled = !anyBusy,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("auth_forgot_password_button")
                    ) {
                        Text(
                            text = stringResource(R.string.auth_forgot_password_cta),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            AnimatedVisibility(visible = errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_error_banner")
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_info_banner")
                ) {
                    Text(
                        text = infoMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = OnVerifiedEmeraldContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Primary Email Submit CTA
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSubmitEmailAuth()
                },
                enabled = !anyBusy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("auth_email_submit_button")
            ) {
                if (isEmailLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (authMode == EmailAuthMode.SIGN_IN) {
                            "உள்நுழைகிறது…"
                        } else {
                            "கணக்கு உருவாக்கப்படுகிறது…"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Text(
                        text = stringResource(
                            if (authMode == EmailAuthMode.SIGN_IN) {
                                R.string.auth_sign_in_cta
                            } else {
                                R.string.auth_sign_up_cta
                            }
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Divider between Email/Password and Google Sign-In
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Text(
                    text = stringResource(R.string.auth_or_divider),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }

            // Google Sign-In Button via Jetpack Credential Manager
            OutlinedButton(
                onClick = onGoogleSignInClick,
                enabled = !anyBusy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isGoogleLoading || isCheckingAutoSignIn) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isCheckingAutoSignIn) {
                            "கணக்கு சரிபார்க்கப்படுகிறது…"
                        } else {
                            "Google உள்நுழைகிறது…"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.auth_google_button),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Surface(
                color = VerifiedEmeraldContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.MarkEmailRead,
                        contentDescription = null,
                        tint = VerifiedEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "புதிய கணக்கு உருவாக்கம் +50 வரவேற்பு புள்ளிகள் • உடனடி போட்டி நுழைவு",
                        style = MaterialTheme.typography.bodySmall,
                        color = OnVerifiedEmeraldContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthModeTabPill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
fun ForgotPasswordDialog(
    initialEmail: String,
    isSending: Boolean,
    errorMessage: String?,
    successMessage: String?,
    onSendResetLink: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var resetEmail by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Text(
                text = stringResource(R.string.auth_forgot_password_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.auth_forgot_password_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = resetEmail,
                    onValueChange = {
                        if (it.length <= 254) {
                            resetEmail = it
                            localError = null
                        }
                    },
                    label = { Text(stringResource(R.string.auth_email_label)) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Filled.Email, contentDescription = null)
                    },
                    singleLine = true,
                    enabled = !isSending,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("forgot_password_email_input")
                )

                val displayError = localError ?: errorMessage
                AnimatedVisibility(visible = displayError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = displayError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = successMessage != null) {
                    Surface(
                        color = VerifiedEmeraldContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = successMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = OnVerifiedEmeraldContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (val check = EmailDomainPolicy.validate(resetEmail)) {
                        is EmailValidationResult.Invalid -> {
                            localError = check.message
                        }
                        is EmailValidationResult.Valid -> {
                            localError = null
                            onSendResetLink(check.normalizedEmail)
                        }
                    }
                },
                enabled = !isSending,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("forgot_password_send_button")
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("அனுப்புகிறது…")
                } else {
                    Text(stringResource(R.string.auth_forgot_password_send))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSending,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("forgot_password_close_button")
            ) {
                Text("மூடு")
            }
        }
    )
}
