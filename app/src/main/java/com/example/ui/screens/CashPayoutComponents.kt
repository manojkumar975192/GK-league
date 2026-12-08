package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.PrizeValuePolicy
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.OnVerifiedEmeraldContainer
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldContainer

@Composable
fun CashPayoutBannerCard(
    currentPoints: Long,
    isClaimingCash: Boolean,
    claimingBusy: Boolean,
    onOpenCashDialog: () -> Unit
) {
    val unlocked = currentPoints >= PrizeValuePolicy.MIN_REDEEM_POINTS
    val remaining = (PrizeValuePolicy.MIN_REDEEM_POINTS - currentPoints).coerceAtLeast(0L)
    val worthLabel = PrizeValuePolicy.formatRupeeWorth(currentPoints)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (unlocked) 1.5.dp else 1.dp,
            color = if (unlocked) VerifiedEmerald else MaterialTheme.colorScheme.outlineVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cash_payout_banner_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (unlocked) VerifiedEmerald else MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = "UPI பணப் பரிசு",
                        tint = if (unlocked) Color.White else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "பணமாகப் பெறுக (Cash / UPI)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            color = VerifiedEmeraldContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "1,000 புள்ளி = ₹50",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = OnVerifiedEmeraldContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = if (unlocked) {
                            "நீங்கள் இப்போது $worthLabel வரை பணமாக (UPI) அல்லது கீழே உள்ள பரிசாகப் பெறலாம்."
                        } else {
                            "பரிசு அல்லது பணப் பரிசு பெற குறைந்தபட்சம் 1,000 புள்ளிகள் (₹50) தேவை • இன்னும் $remaining புள்ளிகள் தேவை."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onOpenCashDialog,
                enabled = unlocked && !claimingBusy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VerifiedEmerald,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_cash_payout_button")
            ) {
                if (isClaimingCash) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("சமர்ப்பிக்கிறது…", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(
                        imageVector = Icons.Filled.CurrencyRupee,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (unlocked) {
                            "பணமாகப் பெறுக (குறைந்தபட்சம் ₹50)"
                        } else {
                            "1,000 புள்ளிகளில் திறக்கும் (இன்னும் $remaining புள்ளி)"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
fun CashPayoutRedeemDialog(
    currentPoints: Long,
    isSubmitting: Boolean,
    onConfirmCashPayout: (pointsToRedeem: Long, upiId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val maxRedeemablePoints = (currentPoints / PrizeValuePolicy.POINTS_PER_RUPEE) * PrizeValuePolicy.POINTS_PER_RUPEE
    var pointsInput by rememberSaveable {
        mutableStateOf(
            PrizeValuePolicy.MIN_REDEEM_POINTS.coerceAtMost(maxRedeemablePoints.coerceAtLeast(PrizeValuePolicy.MIN_REDEEM_POINTS))
                .toString()
        )
    }
    var upiInput by rememberSaveable { mutableStateOf("") }
    var localError by rememberSaveable { mutableStateOf<String?>(null) }

    val parsedPoints = pointsInput.trim().toLongOrNull() ?: 0L
    val rupeePreview = PrizeValuePolicy.formatRupeeWorth(parsedPoints)

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "UPI பணப் பரிசு (Cash Payout)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "உங்கள் இருப்பு: $currentPoints புள்ளிகள் (${PrizeValuePolicy.formatRupeeWorth(currentPoints)} மதிப்பு)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = VerifiedEmeraldContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "மாற்று விகிதம்: 1,000 புள்ளிகள் = ₹50 (20 புள்ளி = ₹1) • குறைந்தபட்சம் 1,000 புள்ளிகள்",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = OnVerifiedEmeraldContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text(
                    text = "விரைவுத் தேர்வு (Slabs)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PrizeValuePolicy.CASH_PAYOUT_SLABS) { slab ->
                        val affordable = currentPoints >= slab
                        FilterChip(
                            selected = parsedPoints == slab,
                            enabled = affordable && !isSubmitting,
                            onClick = {
                                pointsInput = slab.toString()
                                localError = null
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArenaNavyDeep,
                                selectedLabelColor = Color.White
                            ),
                            label = {
                                Text("${PrizeValuePolicy.formatRupeeWorth(slab)} ($slab)")
                            },
                            modifier = Modifier.testTag("cash_slab_chip_$slab")
                        )
                    }
                }

                OutlinedTextField(
                    value = pointsInput,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(7)
                        pointsInput = digits
                        localError = null
                    },
                    label = { Text("பயன்படுத்தும் புள்ளிகள் (குறைந்தபட்சம் 1,000)") },
                    supportingText = {
                        Text(
                            text = if (parsedPoints >= PrizeValuePolicy.MIN_REDEEM_POINTS) {
                                "பெறும் தொகை: $rupeePreview (20 புள்ளிகளின் மடங்கில்)"
                            } else {
                                "குறைந்தபட்சம் 1,000 புள்ளிகள் = ₹50"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    singleLine = true,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cash_points_input")
                )

                OutlinedTextField(
                    value = upiInput,
                    onValueChange = { raw ->
                        if (raw.length <= 120) {
                            upiInput = raw
                            localError = null
                        }
                    },
                    label = { Text("உங்கள் UPI ID (எ.கா: name@okaxis)") },
                    supportingText = {
                        Text(
                            text = "உங்கள் UPI ID பாதுகாப்பாக உங்கள் கணக்கில் மட்டுமே சேமிக்கப்படும்.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    singleLine = true,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cash_upi_input")
                )

                AnimatedVisibility(visible = localError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = localError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (parsedPoints >= PrizeValuePolicy.MIN_REDEEM_POINTS && parsedPoints <= currentPoints) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "பணப் பரிசு சுருக்கம்: $parsedPoints புள்ளி → $rupeePreview",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = VerifiedEmerald
                            )
                            Text(
                                text = "நிர்வாகி சரிபார்த்த பிறகு உங்கள் UPI கணக்கிற்கு $rupeePreview அனுப்பப்படும்.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pts = pointsInput.trim().toLongOrNull() ?: 0L
                    val upi = upiInput.trim()
                    when {
                        pts < PrizeValuePolicy.MIN_REDEEM_POINTS -> {
                            localError = "குறைந்தபட்சம் 1,000 புள்ளிகள் (₹50) உள்ளிடவும்."
                        }
                        pts > currentPoints -> {
                            localError = "உங்களிடம் $currentPoints புள்ளிகள் மட்டுமே உள்ளன."
                        }
                        pts % PrizeValuePolicy.POINTS_PER_RUPEE != 0L -> {
                            localError = "20 புள்ளிகளின் மடங்கில் (₹1 வீதம்) உள்ளிடவும். எ.கா: 1000, 1020, 2000."
                        }
                        !PrizeValuePolicy.isValidUpiId(upi) -> {
                            localError = "சரியான UPI ID-ஐ உள்ளிடவும் (எ.கா: student@okaxis)."
                        }
                        else -> {
                            localError = null
                            onConfirmCashPayout(pts, upi)
                        }
                    }
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VerifiedEmerald,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_cash_payout_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("சமர்ப்பிக்கிறது…")
                } else {
                    Text("பணக் கோரிக்கை சமர்ப்பி")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("ரத்து")
            }
        }
    )
}
