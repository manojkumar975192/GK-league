package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.security.DeviceIntegrityReport
import com.example.security.PointSecurityPolicy
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.PodiumGold

/**
 * Dialog properties that apply Android's FLAG_SECURE to AlertDialogs opened during a test
 * or answer review so pop-up windows cannot be screenshotted or recorded.
 */
val SecureExamDialogProperties = DialogProperties(
    securePolicy = SecureFlagPolicy.SecureOn
)

/**
 * No-op TextToolbar that suppresses system Copy / Cut / Share floating toolbars inside the
 * secured exam and answer review UI subtree.
 */
private object NoOpExamTextToolbar : TextToolbar {
    override val status: TextToolbarStatus = TextToolbarStatus.Hidden

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        // Suppressed during live tests, tournaments, and answer review
    }

    override fun hide() = Unit
}

private tailrec fun Context.findActivityWindow(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityWindow()
    else -> null
}

/**
 * Dynamically enables Android's [WindowManager.LayoutParams.FLAG_SECURE] on the host Activity
 * window while [enabled] is true, blocking screenshots, screen recording, casting, and Recent
 * Apps previews. Restores normal screenshot behavior automatically on dispose.
 */
@Composable
fun ExamScreenCaptureGuard(enabled: Boolean) {
    val context = LocalContext.current
    DisposableEffect(context, enabled) {
        val window = context.findActivityWindow()?.window
        if (enabled && window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (enabled && window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}

/**
 * Lifecycle-aware Live Exam App-Switch Anti-Cheat Monitor.
 * Detects when a student leaves the app (ON_STOP) during an active exam:
 * - Strikes 1 & 2 invoke [onAppSwitchViolation] with the strike count (shows warning dialog).
 * - Strike 3 invokes [onAppSwitchViolation] with strike 3 so the exam auto-submits immediately.
 */
@Composable
fun ExamAppSwitchMonitor(
    enabled: Boolean,
    currentStrikes: Int,
    onAppSwitchViolation: (newStrikeCount: Int) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestEnabled by rememberUpdatedState(enabled)
    val latestStrikes by rememberUpdatedState(currentStrikes)
    val latestCallback by rememberUpdatedState(onAppSwitchViolation)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && latestEnabled) {
                latestCallback(latestStrikes + 1)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}

/**
 * Wraps exam and answer review content so text cannot be highlighted, selected, or copied
 * through system selection handles or floating copy toolbars.
 */
@Composable
fun ExamCopyProtectionBox(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalTextToolbar provides NoOpExamTextToolbar) {
        DisableSelection {
            content()
        }
    }
}

/**
 * Compact warning pill displayed inside the active exam header when a student has 1 or 2
 * app-switch anti-cheat warnings.
 */
@Composable
fun ExamAntiCheatWarningBadge(
    warnings: Int,
    maxWarnings: Int = PointSecurityPolicy.MAX_EXAM_APP_SWITCH_WARNINGS,
    modifier: Modifier = Modifier
) {
    if (warnings <= 0) return
    val isFinal = warnings >= maxWarnings
    val accent = if (isFinal) ErrorCrimson else PodiumGold
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
            .testTag("exam_anticheat_warning_badge")
            .semantics {
                contentDescription = "Anti-cheat warning $warnings of $maxWarnings"
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "எச்சரிக்கை $warnings/$maxWarnings",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

/**
 * Secured warning dialog shown upon returning to an active exam after strike 1 or 2.
 */
@Composable
fun ExamAntiCheatWarningDialog(
    warningCount: Int,
    maxWarnings: Int = PointSecurityPolicy.MAX_EXAM_APP_SWITCH_WARNINGS,
    onDismiss: () -> Unit
) {
    val isFinalWarning = warningCount >= maxWarnings
    val accent = if (isFinalWarning) ErrorCrimson else PodiumGold
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = SecureExamDialogProperties,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = if (isFinalWarning) {
                    "இறுதி எச்சரிக்கை ($warningCount/$maxWarnings)"
                } else {
                    "தேர்வு எச்சரிக்கை ($warningCount/$maxWarnings)"
                },
                fontWeight = FontWeight.Bold,
                color = accent
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isFinalWarning) {
                        "நீங்கள் தேர்வின் போது மீண்டும் செயலியை விட்டு வெளியேறினீர்கள். இன்னும் ஒரு முறை வெளியேறினால் உங்கள் தேர்வு உடனடியாக தானாகவே சமர்ப்பிக்கப்பட்டு நிர்வாகிக்கு எச்சரிக்கை அனுப்பப்படும்."
                    } else {
                        "நேரடித் தேர்வின் போது வேறு செயலிக்கு மாறுவது அல்லது திரையை விட்டு வெளியேறுவது அனுமதிக்கப்படாது."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Final warning policy: ${maxWarnings} warnings allowed; leaving a ${maxWarnings + 1}rd time automatically submits your exam and alerts admins.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("exam_anticheat_warning_ok_button")
            ) {
                Text("தேர்வைத் தொடரவும்")
            }
        }
    )
}

/**
 * Protective banner shown on Paid Tournaments and Rewards/UPI screens when runtime device
 * integrity verification detects a rooted, debugger-attached, or tampered release APK.
 */
@Composable
fun DeviceIntegrityLockBanner(
    report: DeviceIntegrityReport,
    featureLabel: String,
    modifier: Modifier = Modifier
) {
    if (!report.shouldLockSensitiveFeatures) return
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ErrorCrimson.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("device_integrity_lock_banner")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.GppBad,
                contentDescription = "Device Integrity Lock",
                tint = ErrorCrimson,
                modifier = Modifier.size(24.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "பாதுகாப்பு பூட்டு • $featureLabel முடக்கப்பட்டது",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ErrorCrimson
                )
                Text(
                    text = "உங்கள் சாதனத்தில் Root / Debugger அல்லது மாற்றப்பட்ட செயலி கண்டறியப்பட்டதால் $featureLabel தற்காலிகமாக நிறுத்தப்பட்டுள்ளது. பாதுகாப்பான அதிகாரப்பூர்வ செயலியைப் பயன்படுத்தவும்.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Security check: ${report.summary}. Free practice remains available and admins have been notified.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Compact Material 3 Fair-Play shield indicator informing students that screenshots and question
 * copying are disabled during live tests, tournaments, and answer review.
 */
@Composable
fun FairPlayShieldBadge(
    compact: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = if (compact) "பாதுகாப்பு" else "பாதுகாப்பு • ஸ்கிரீன்ஷாட் & நகல் தடை"
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics {
                contentDescription = "நேர்மையான தேர்வுப் பாதுகாப்பு: ஸ்கிரீன்ஷாட் மற்றும் வினா நகலெடுப்பு தடை செய்யப்பட்டுள்ளது"
            }
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 10.dp else 12.dp,
                vertical = 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

/**
 * Secured informational dialog shown when a student taps the Fair-Play shield badge.
 */
@Composable
fun FairPlaySecurityInfoDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = SecureExamDialogProperties,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "நேர்மையான தேர்வுப் பாதுகாப்பு",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "போட்டி மற்றும் பயிற்சித் தேர்வுகளின் நேர்மையைக் காக்க இந்தத் திரையில் பின்வரும் பாதுகாப்புகள் இயக்கப்பட்டுள்ளன:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "• ஸ்கிரீன்ஷாட் (Screenshot) மற்றும் திரைப் பதிவு (Screen Recording) தடை செய்யப்பட்டுள்ளது.\n" +
                        "• வினாக்கள், விருப்பத் தேர்வுகள் மற்றும் விடை விளக்கங்களை நகலெடுக்க (Copy) முடியாது.\n" +
                        "• தேர்வின் போது செயலியை விட்டு வெளியேறினால் 2 எச்சரிக்கைகள் வழங்கப்படும்; 3-வது முறை தானாகவே தேர்வு சமர்ப்பிக்கப்படும்.\n" +
                        "• நேரக் கணக்கீடு சாதனக் கடிகார மாற்றங்களால் பாதிக்கப்படாத பாதுகாப்பான கடிகாரத்தைப் பயன்படுத்துகிறது.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "தேர்வு மற்றும் விடை ஆய்வுப் பக்கத்திலிருந்து வெளியேறியதும் சாதாரண அமைப்பு மீண்டும் இயங்கும்.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("fair_play_dialog_ok_button")
            ) {
                Text("புரிந்தது")
            }
        }
    )
}
