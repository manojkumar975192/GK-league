package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.data.StudentContactPolicy
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.OnVerifiedEmeraldContainer
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldContainer
import com.example.viewmodel.PhoneOtpUiState

@Composable
fun PhoneOtpVerificationDialog(
    initialPhone: String,
    isChangingVerifiedPhone: Boolean,
    otpState: PhoneOtpUiState,
    onSendOtp: (String) -> Unit,
    onResendOtp: () -> Unit,
    onVerifyOtp: (String) -> Unit,
    onResetToPhoneStep: () -> Unit,
    onVerifiedSuccess: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var phoneInput by rememberSaveable(initialPhone) {
        mutableStateOf(StudentContactPolicy.normalizePhoneNumber(initialPhone).orEmpty())
    }
    var otpCode by rememberSaveable { mutableStateOf("") }

    val normalizedPhone = StudentContactPolicy.normalizePhoneNumber(phoneInput)
    val isPhoneValid = StudentContactPolicy.isValidPhoneNumber(phoneInput)

    val isCodeStep = when (otpState) {
        is PhoneOtpUiState.CodeSent,
        is PhoneOtpUiState.Verifying -> true
        is PhoneOtpUiState.Error -> !otpState.verificationId.isNullOrBlank()
        else -> false
    }

    val isBusy = otpState is PhoneOtpUiState.CheckingAvailability ||
        otpState is PhoneOtpUiState.SendingOtp ||
        otpState is PhoneOtpUiState.Verifying

    val activeTargetPhone = when (otpState) {
        is PhoneOtpUiState.CheckingAvailability -> otpState.phoneNumber
        is PhoneOtpUiState.SendingOtp -> otpState.phoneNumber
        is PhoneOtpUiState.CodeSent -> otpState.phoneNumber
        is PhoneOtpUiState.Verifying -> otpState.phoneNumber
        is PhoneOtpUiState.Verified -> otpState.phoneNumber
        is PhoneOtpUiState.Error -> otpState.phoneNumber ?: normalizedPhone.orEmpty()
        PhoneOtpUiState.Idle -> normalizedPhone.orEmpty()
    }

    LaunchedEffect(otpState) {
        if (otpState is PhoneOtpUiState.Verified) {
            onVerifiedSuccess(otpState.phoneNumber)
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!isBusy) onDismiss()
        },
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = if (isCodeStep) Icons.Filled.Sms else Icons.Filled.Phone,
                contentDescription = null,
                tint = if (isCodeStep) VerifiedEmerald else ArenaNavyDeep,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = when {
                    isCodeStep -> "SMS OTP குறியீட்டை உள்ளிடவும்"
                    isChangingVerifiedPhone -> "புதிய கைபேசி எண்ணை OTP மூலம் மாற்றவும்"
                    else -> "கைபேசி எண் SMS OTP சரிபார்ப்பு"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isCodeStep) {
                    Text(
                        text = if (isChangingVerifiedPhone) {
                            "உங்கள் கணக்கிற்குப் புதிய 10 இலக்க கைபேசி எண்ணை உள்ளிடவும். SMS OTP உறுதிப்படுத்தப்பட்ட பிறகு பழைய எண் விடுவிக்கப்பட்டு புதிய எண் இணைக்கப்படும்."
                        } else {
                            "பணப் பரிசு (UPI Cash) மற்றும் பரிசுகள் பெற உங்கள் கைபேசி எண்ணை ஒருமுறை SMS OTP மூலம் சரிபார்க்க வேண்டும்."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "ஒரு கைபேசி எண் ஒரு மாணவர் கணக்கிற்கு மட்டுமே அனுமதிக்கப்படும் (One mobile number per account).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }
                            phoneInput = when {
                                digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
                                digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
                                else -> digits.take(10)
                            }
                        },
                        label = { Text("10 இலக்க இந்திய கைபேசி எண்") },
                        placeholder = { Text("9876543210") },
                        prefix = {
                            Text(
                                text = "+91 ",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        singleLine = true,
                        enabled = !isBusy,
                        isError = phoneInput.isNotEmpty() && !isPhoneValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        supportingText = {
                            when {
                                phoneInput.isNotEmpty() && !isPhoneValid -> Text(
                                    text = "6–9 இல் தொடங்கும் 10 இலக்க எண்ணை உள்ளிடவும்.",
                                    color = MaterialTheme.colorScheme.error
                                )
                                otpState is PhoneOtpUiState.CheckingAvailability -> Text(
                                    text = "இந்த எண் வேறு கணக்கில் உள்ளதா என சரிபார்க்கிறது…"
                                )
                                otpState is PhoneOtpUiState.SendingOtp -> Text(
                                    text = "SMS OTP அனுப்புகிறது…"
                                )
                                else -> Text("SMS மூலம் 6 இலக்க சரிபார்ப்பு எண் அனுப்பப்படும்")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_phone_input")
                    )
                } else {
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
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = VerifiedEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = StudentContactPolicy.maskPhoneNumber(activeTargetPhone)
                                        .ifBlank { "+91 $activeTargetPhone" },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = OnVerifiedEmeraldContainer
                                )
                                Text(
                                    text = "இந்த எண்ணிற்கு அனுப்பப்பட்ட 6 இலக்க SMS OTP-ஐ உள்ளிடவும்.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnVerifiedEmeraldContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { raw ->
                            otpCode = raw.filter { it.isDigit() }.take(6)
                        },
                        label = { Text("6 இலக்க OTP குறியீடு (6-digit OTP)") },
                        placeholder = { Text("123456") },
                        singleLine = true,
                        enabled = !isBusy,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_code_input")
                    )

                    val resendCooldown = (otpState as? PhoneOtpUiState.CodeSent)?.resendCooldownSec ?: 0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                otpCode = ""
                                onResetToPhoneStep()
                            },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("otp_change_number_button")
                        ) {
                            Text("எண்ணை மாற்று")
                        }
                        TextButton(
                            onClick = onResendOtp,
                            enabled = !isBusy && resendCooldown == 0,
                            modifier = Modifier.testTag("otp_resend_button")
                        ) {
                            Text(
                                text = if (resendCooldown > 0) {
                                    "மீண்டும் (${resendCooldown}s)"
                                } else {
                                    "மீண்டும் OTP அனுப்பு"
                                }
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = otpState is PhoneOtpUiState.Error) {
                    val errorState = otpState as? PhoneOtpUiState.Error
                    val errorMsg = errorState?.message.orEmpty()
                    val technicalDetail = errorState?.technicalDetail?.takeIf { it.isNotBlank() }
                    val context = LocalContext.current
                    var copiedDiagnostic by remember(technicalDetail) { mutableStateOf(false) }

                    LaunchedEffect(copiedDiagnostic) {
                        if (copiedDiagnostic) {
                            delay(2000L)
                            copiedDiagnostic = false
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(18.dp)
                                )
                                Text(
                                    text = errorMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (technicalDetail != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("otp_error_technical_detail")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (copiedDiagnostic) "Copied ✓\n$technicalDetail" else technicalDetail,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                val clipboard = context.getSystemService(
                                                    Context.CLIPBOARD_SERVICE
                                                ) as? ClipboardManager
                                                clipboard?.setPrimaryClip(
                                                    ClipData.newPlainText(
                                                        "Firebase Phone Auth Error",
                                                        technicalDetail
                                                    )
                                                )
                                                copiedDiagnostic = true
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("otp_copy_error_button")
                                        ) {
                                            Icon(
                                                imageVector = if (copiedDiagnostic) {
                                                    Icons.Filled.Check
                                                } else {
                                                    Icons.Filled.ContentCopy
                                                },
                                                contentDescription = "Copy error detail",
                                                tint = if (copiedDiagnostic) {
                                                    VerifiedEmerald
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!isCodeStep) {
                Button(
                    onClick = {
                        otpCode = ""
                        onSendOtp(phoneInput)
                    },
                    enabled = isPhoneValid && !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("otp_send_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("அனுப்புகிறது…")
                    } else {
                        Text("OTP அனுப்பு (Send OTP)")
                    }
                }
            } else {
                Button(
                    onClick = { onVerifyOtp(otpCode) },
                    enabled = otpCode.length == 6 && !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VerifiedEmerald,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("otp_verify_button")
                ) {
                    if (otpState is PhoneOtpUiState.Verifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("சரிபார்க்கிறது…")
                    } else {
                        Text("சரிபார் & இணை (Verify)")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.testTag("otp_dismiss_button")
            ) {
                Text("ரத்து")
            }
        }
    )
}
