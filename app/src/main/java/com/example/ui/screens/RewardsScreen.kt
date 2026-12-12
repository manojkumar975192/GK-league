package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LeagueTimeUtils
import com.example.data.MonthlyRanking
import com.example.data.PrizeValuePolicy
import com.example.data.ReferralPolicy
import com.example.data.RewardCatalog
import com.example.data.RewardCatalogItem
import com.example.data.RewardCategory
import com.example.data.RewardClaim
import com.example.data.StudentProfile
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import com.example.security.DeviceIntegrityReport
import com.example.ui.components.DeviceIntegrityLockBanner
import com.example.ui.components.PhoneOtpVerificationDialog
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.PhoneOtpUiState
import com.example.viewmodel.RewardFeedback
import com.example.viewmodel.UiState

private sealed interface PendingOtpClaimAction {
    data object CashPayout : PendingOtpClaimAction
    data class CatalogItem(val item: RewardCatalogItem) : PendingOtpClaimAction
}

@Composable
fun RewardsScreen(
    student: StudentProfile,
    monthlyLeaderboard: List<MonthlyRanking>,
    claimsState: UiState<List<RewardClaim>>,
    claimingRewardId: String?,
    rewardFeedback: RewardFeedback?,
    catalogItems: List<RewardCatalogItem> = RewardCatalog.items,
    deviceIntegrityReport: DeviceIntegrityReport = DeviceIntegrityReport(),
    phoneOtpState: PhoneOtpUiState = PhoneOtpUiState.Idle,
    onSendPhoneOtp: (String) -> Unit = {},
    onResendPhoneOtp: () -> Unit = {},
    onVerifyPhoneOtp: (String) -> Unit = {},
    onResetPhoneOtp: () -> Unit = {},
    onClaimReward: (RewardCatalogItem) -> Unit,
    onClaimCashPayout: (pointsToRedeem: Long, upiId: String, onSuccess: () -> Unit) -> Unit = { _, _, _ -> },
    onOpenReferAndEarn: () -> Unit = {},
    onOpenEditProfile: () -> Unit = {},
    onDismissFeedback: () -> Unit
) {
    val isIntegrityLocked = deviceIntegrityReport.shouldLockSensitiveFeatures
    var selectedFilter by rememberSaveable { mutableStateOf("ALL") }
    var pendingConfirmItem by remember { mutableStateOf<RewardCatalogItem?>(null) }
    var showCashPayoutDialog by remember { mutableStateOf(false) }
    var showClaimsDialog by remember { mutableStateOf(false) }
    var showMissingContactRedirectDialog by remember { mutableStateOf(false) }
    var showPhoneOtpDialog by remember { mutableStateOf(false) }
    var pendingActionAfterOtp by remember { mutableStateOf<PendingOtpClaimAction?>(null) }
    var previewCertificateClaim by remember { mutableStateOf<RewardClaim?>(null) }

    val myMonthlyRank = monthlyLeaderboard.indexOfFirst { it.uid == student.uid }
        .takeIf { it >= 0 }
        ?.plus(1)
    val claims = (claimsState as? UiState.Success)?.data.orEmpty()

    val filteredCatalog = remember(selectedFilter, catalogItems) {
        if (selectedFilter == "ALL") catalogItems
        else catalogItems.filter { it.category.wireValue == selectedFilter }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PastelGradients.ScreenBackdrop),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // புள்ளிகள் கணக்கு அட்டை (Monochrome Black Hero)
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rewards_wallet_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(PastelGradients.HeroBanner)
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "லீக் புள்ளிகள் கணக்கு",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                OutlinedButton(
                                    onClick = { showClaimsDialog = true },
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("open_my_claims_button")
                                ) {
                                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("எனது பரிசுகள் (${claims.size})", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            val rupeeWorth = PrizeValuePolicy.formatRupeeWorth(student.rewardPoints)
                            val unlockProgress = (student.rewardPoints.toFloat() / PrizeValuePolicy.MIN_REDEEM_POINTS.toFloat())
                                .coerceIn(0f, 1f)
                            val pointsRemainingToUnlock = (PrizeValuePolicy.MIN_REDEEM_POINTS - student.rewardPoints)
                                .coerceAtLeast(0L)

                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "${student.rewardPoints} புள்ளிகள்",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = Color.White
                                )
                                Surface(
                                    color = ChampionshipGold.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.padding(bottom = 6.dp)
                                ) {
                                    Text(
                                        text = "≈ $rupeeWorth மதிப்பு",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "1,000 புள்ளிகள் = ₹50 மதிப்பு",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = ChampionshipGold
                                        )
                                        Text(
                                            text = if (pointsRemainingToUnlock == 0L) {
                                                "திறக்கப்பட்டது ✓"
                                            } else {
                                                "${student.rewardPoints} / 1,000"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { unlockProgress },
                                        color = if (pointsRemainingToUnlock == 0L) VerifiedEmerald else ChampionshipGold,
                                        trackColor = Color.White.copy(alpha = 0.22f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(50))
                                    )
                                    Text(
                                        text = if (pointsRemainingToUnlock == 0L) {
                                            "குறைந்தபட்சம் 1,000 புள்ளிகளை அடைந்துவிட்டீர்கள் — பரிசு அல்லது பணமாக (UPI) பெறலாம்!"
                                        } else {
                                            "பரிசு அல்லது பணம் பெற குறைந்தபட்சம் 1,000 புள்ளிகள் (₹50) தேவை • இன்னும் $pointsRemainingToUnlock புள்ளிகள்"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.86f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isIntegrityLocked) {
                item {
                    DeviceIntegrityLockBanner(
                        report = deviceIntegrityReport,
                        featureLabel = "பரிசு & UPI பணப் பரிசு"
                    )
                }
            }

            // அறிவிப்புப் பட்டை
            item {
                AnimatedVisibility(visible = rewardFeedback != null) {
                    val isError = rewardFeedback?.isError == true
                    val message = rewardFeedback?.message.orEmpty()
                    Surface(
                        color = if (isError) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = if (isError) null else BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isError) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    onDismissFeedback()
                                }
                            ) {
                                Text("சரி")
                            }
                        }
                    }
                }
            }

            // கைபேசி எண் (SMS OTP) & முகவரி கட்டாய அறிவிப்பு அட்டை (Mandatory Contact & OTP Readiness Banner)
            if (!student.hasVerifiedClaimContact) {
                item {
                    val needsOtpOnly = student.hasValidAddress && !student.hasVerifiedPhoneNumber
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rewards_contact_required_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (needsOtpOnly) Icons.Filled.Sms else Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (needsOtpOnly) {
                                            "கைபேசி எண் SMS OTP சரிபார்ப்பு நிலுவையில் உள்ளது"
                                        } else {
                                            "பரிசுகள் பெற SMS OTP எண் & முகவரி கட்டாயம்"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = if (needsOtpOnly) {
                                            "UPI பணப் பரிசு மற்றும் பரிசுகளைப் பெற உங்கள் கைபேசி எண்ணை ஒருமுறை SMS OTP மூலம் சரிபார்க்கவும். ஒரு எண் ஒரு கணக்கிற்கு மட்டுமே."
                                        } else {
                                            "SMS OTP-verified mobile number (one per account) & delivery address are mandatory to claim cash payouts or prizes."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                                    )
                                }
                            }
                            if (!student.hasVerifiedPhoneNumber) {
                                Button(
                                    onClick = {
                                        pendingActionAfterOtp = null
                                        onResetPhoneOtp()
                                        showPhoneOtpDialog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VerifiedEmerald,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("rewards_verify_phone_otp_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Sms,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "SMS OTP மூலம் கைபேசி சரிபார் (Verify Mobile)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (!student.hasValidAddress) {
                                Button(
                                    onClick = onOpenEditProfile,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ArenaNavyDeep,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("rewards_complete_contact_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "கைபேசி எண் & முகவரி சேர் (Edit Profile)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // பணப் பரிசு (Cash / UPI) அட்டை — குறைந்தபட்சம் 1,000 புள்ளிகள் = ₹50
            item {
                CashPayoutBannerCard(
                    currentPoints = student.rewardPoints,
                    isClaimingCash = claimingRewardId == "cash_payout",
                    claimingBusy = claimingRewardId != null || isIntegrityLocked,
                    onOpenCashDialog = {
                        if (isIntegrityLocked) return@CashPayoutBannerCard
                        when {
                            !student.hasValidAddress -> showMissingContactRedirectDialog = true
                            !student.hasVerifiedPhoneNumber -> {
                                pendingActionAfterOtp = PendingOtpClaimAction.CashPayout
                                onResetPhoneOtp()
                                showPhoneOtpDialog = true
                            }
                            else -> showCashPayoutDialog = true
                        }
                    }
                )
            }

            // நண்பரை அழை & +100 புள்ளிகள் வெல் அட்டை
            item {
                val myRefCode = student.referralCode
                    ?.takeIf { ReferralPolicy.isValidCodeFormat(it) }
                    ?: ReferralPolicy.codeForUid(student.uid)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rewards_refer_earn_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GroupAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "நண்பரை அழை • +100 புள்ளிகள் (₹5)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "உங்கள் குறியீடு: $myRefCode • முதல் தேர்வு முடிக்கும் ஒவ்வொரு நண்பருக்கும் +100 புள்ளிகள் (வரம்பற்றது)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onOpenReferAndEarn,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArenaNavyDeep,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("rewards_open_refer_button")
                        ) {
                            Text("பகிர்", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // மாதாந்திர வெற்றியாளர் நிலை அட்டை (Monochrome Laurel Crest)
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_winner_medal_bw),
                            contentDescription = "மாதாந்திர வெற்றியாளர் பதக்கம்",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${LeagueTimeUtils.prettyCurrentMonth()} வெற்றியாளர்கள்",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    myMonthlyRank != null && myMonthlyRank <= 3 ->
                                        "நீங்கள் தற்போது #$myMonthlyRank இடத்தில் உள்ளீர்கள் — உங்கள் மாதாந்திர வெற்றியாளர் சான்றிதழைக் கீழே பெறலாம்!"
                                    myMonthlyRank != null ->
                                        "உங்கள் தற்போதைய மாதாந்திர இடம் #$myMonthlyRank. முதல் 3 இடங்களுக்கு வந்து இலவச சான்றிதழ் பெறுங்கள்!"
                                    else ->
                                        "தினசரி போட்டிகளில் பங்கேற்று மாதாந்திர முதல் 3 இடங்களைப் பிடித்து வெற்றியாளர் சான்றிதழ் பெறுங்கள்!"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // பிரிவு வடிகட்டி சிப்புகள் (Monochrome B&W)
            item {
                val chipColors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ArenaNavyDeep,
                    selectedLabelColor = Color.White,
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurface
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedFilter == "ALL",
                            onClick = { selectedFilter = "ALL" },
                            colors = chipColors,
                            label = { Text("அனைத்தும்") },
                            modifier = Modifier.testTag("reward_filter_all")
                        )
                    }
                    val visibleCategories = RewardCategory.entries.filter { cat ->
                        cat != RewardCategory.CASH_PAYOUT || catalogItems.any { it.category == RewardCategory.CASH_PAYOUT }
                    }
                    items(visibleCategories) { cat ->
                        FilterChip(
                            selected = selectedFilter == cat.wireValue,
                            onClick = { selectedFilter = cat.wireValue },
                            colors = chipColors,
                            label = { Text(cat.label) },
                            modifier = Modifier.testTag("reward_filter_${cat.wireValue}")
                        )
                    }
                }
            }

            // பரிசுப் பட்டியல்
            items(filteredCatalog, key = { it.id }) { item ->
                val isClaiming = claimingRewardId == item.id
                val meetsRank = !item.requiresMonthlyTopRank || (myMonthlyRank != null && myMonthlyRank <= 3)
                val isFreeTopRankCert = item.requiresMonthlyTopRank && item.pointsCost == 0L
                val canAfford = PrizeValuePolicy.isEligibleForRedemption(
                    currentPoints = student.rewardPoints,
                    pointsCost = item.pointsCost,
                    requiresMonthlyTopRank = item.requiresMonthlyTopRank
                ) && meetsRank
                val itemRupeeLabel = PrizeValuePolicy.formatRupeeWorth(item.pointsCost)
                val icon = when (item.category) {
                    RewardCategory.CASH_PAYOUT -> Icons.Filled.AccountBalanceWallet
                    RewardCategory.GIFT_CARD -> Icons.Filled.CardGiftcard
                    RewardCategory.TECH_ACCESSORY -> Icons.Filled.Headphones
                    RewardCategory.WINNER_CERTIFICATE -> Icons.Filled.WorkspacePremium
                }

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reward_card_${item.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = item.badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = if (isFreeTopRankCert) {
                                        "மாதாந்திர முதல் 3"
                                    } else {
                                        "${item.pointsCost} புள்ளி • $itemRupeeLabel"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!isFreeTopRankCert && student.rewardPoints < PrizeValuePolicy.MIN_REDEEM_POINTS) {
                                Text(
                                    text = "குறைந்தபட்சம் 1,000 புள்ளிகள் (₹50) தேவை",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (isIntegrityLocked) return@Button
                                when {
                                    !student.hasValidAddress -> showMissingContactRedirectDialog = true
                                    !isFreeTopRankCert && !student.hasVerifiedPhoneNumber -> {
                                        pendingActionAfterOtp = PendingOtpClaimAction.CatalogItem(item)
                                        onResetPhoneOtp()
                                        showPhoneOtpDialog = true
                                    }
                                    !student.hasCompleteGiftClaimContact -> showMissingContactRedirectDialog = true
                                    else -> pendingConfirmItem = item
                                }
                            },
                            enabled = canAfford && claimingRewardId == null && !isIntegrityLocked,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArenaNavyDeep,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("claim_reward_button_${item.id}")
                        ) {
                            if (isClaiming) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = if (isFreeTopRankCert) "வழங்கு" else "பெறுக",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }

    // கைபேசி எண் அல்லது முகவரி இல்லாதபோது சுயவிவரத் திருத்தப் பக்கத்திற்கு அனுப்பும் சாளரம்
    if (showMissingContactRedirectDialog) {
        AlertDialog(
            onDismissRequest = { showMissingContactRedirectDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    text = "கைபேசி எண் & முகவரி அவசியம்",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "பரிசுகள் மற்றும் ரொக்கப் பரிசுகளை (Gifts & Cash Rewards) பெற உங்கள் 10 இலக்க கைபேசி எண்ணும் முழு முகவரியும் கட்டாயம் தேவை.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Phone,
                                    contentDescription = null,
                                    tint = if (student.hasValidPhoneNumber) VerifiedEmerald else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (student.hasValidPhoneNumber) {
                                        "கைபேசி எண்: ${student.phoneNumber} ✓"
                                    } else {
                                        "கைபேசி எண் சேர்க்கப்படவில்லை (Mandatory)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (student.hasVerifiedPhoneNumber) VerifiedEmerald else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (student.hasVerifiedPhoneNumber) {
                                        "SMS OTP சரிபார்க்கப்பட்டது ✓"
                                    } else {
                                        "கைபேசி SMS OTP சரிபார்ப்பு நிலுவையில் (Mandatory)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Home,
                                    contentDescription = null,
                                    tint = if (student.hasValidAddress) VerifiedEmerald else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (student.hasValidAddress) {
                                        "முகவரி சேர்க்கப்பட்டுள்ளது ✓"
                                    } else {
                                        "முழு முகவரி சேர்க்கப்படவில்லை (Mandatory)"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    Text(
                        text = "முதலில் சுயவிவரத் திருத்தப் பக்கத்தில் முகவரியைச் சேமித்து, கைபேசி எண்ணை SMS OTP மூலம் சரிபார்க்கவும்.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMissingContactRedirectDialog = false
                        onOpenEditProfile()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("redirect_to_edit_profile_button")
                ) {
                    Text("சுயவிவரத்தைத் திருத்து (Edit Profile)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMissingContactRedirectDialog = false }) {
                    Text("பிறகு")
                }
            }
        )
    }

    // பரிசு பெறுவதை உறுதிப்படுத்தும் சாளரம்
    pendingConfirmItem?.let { item ->
        val rupeeValue = PrizeValuePolicy.formatRupeeWorth(item.pointsCost)
        AlertDialog(
            onDismissRequest = { pendingConfirmItem = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("பரிசு பெறுவதை உறுதிசெய்க") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (item.pointsCost == 0L) {
                            "உங்களின் \"${item.title}\" சான்றிதழைப் பெறவா?"
                        } else {
                            "\"${item.title}\" பரிசிற்காக ${item.pointsCost} லீக் புள்ளிகள் ($rupeeValue மதிப்பு) பயன்படுத்தவா? தனித்துவமான பரிசுக் குறியீடு 'எனது பரிசுகள்' பகுதியில் சேமிக்கப்படும்."
                        }
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "பரிசு விநியோகத் தொடர்பு விவரம்:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "கைபேசி: +91 ${student.phoneNumber.orEmpty()}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (student.hasVerifiedPhoneNumber) {
                                    Text(
                                        text = "OTP சரிபார்க்கப்பட்டது ✓",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = VerifiedEmerald
                                    )
                                }
                            }
                            Text(
                                text = "முகவரி: ${student.address.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmItem = null
                        onClaimReward(item)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_claim_dialog_button")
                ) {
                    Text(stringResource(R.string.rewards_claim_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmItem = null }) {
                    Text("ரத்து")
                }
            }
        )
    }

    // கைபேசி எண் SMS OTP சரிபார்ப்பு சாளரம்
    if (showPhoneOtpDialog) {
        PhoneOtpVerificationDialog(
            initialPhone = student.phoneNumber.orEmpty(),
            isChangingVerifiedPhone = student.hasVerifiedPhoneNumber,
            otpState = phoneOtpState,
            onSendOtp = onSendPhoneOtp,
            onResendOtp = onResendPhoneOtp,
            onVerifyOtp = onVerifyPhoneOtp,
            onResetToPhoneStep = onResetPhoneOtp,
            onVerifiedSuccess = {
                showPhoneOtpDialog = false
                onResetPhoneOtp()
                val nextAction = pendingActionAfterOtp
                pendingActionAfterOtp = null
                when (nextAction) {
                    PendingOtpClaimAction.CashPayout -> showCashPayoutDialog = true
                    is PendingOtpClaimAction.CatalogItem -> pendingConfirmItem = nextAction.item
                    null -> Unit
                }
            },
            onDismiss = {
                showPhoneOtpDialog = false
                pendingActionAfterOtp = null
                onResetPhoneOtp()
            }
        )
    }

    // UPI பணப் பரிசு (Cash Payout) சாளரம்
    if (showCashPayoutDialog) {
        CashPayoutRedeemDialog(
            currentPoints = student.rewardPoints,
            isSubmitting = claimingRewardId == "cash_payout",
            onConfirmCashPayout = { pointsToRedeem, upiId ->
                onClaimCashPayout(pointsToRedeem, upiId) {
                    showCashPayoutDialog = false
                }
            },
            onDismiss = { showCashPayoutDialog = false }
        )
    }

    // எனது பரிசுகள் & சான்றிதழ்கள் சாளரம்
    if (showClaimsDialog) {
        AlertDialog(
            onDismissRequest = { showClaimsDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.rewards_my_claims)) },
            text = {
                if (claims.isEmpty()) {
                    Text(
                        text = "நீங்கள் இதுவரை எந்தப் பரிசையும் பெறவில்லை. 1,000 புள்ளிகள் (₹50) சேர்த்து பரிசு அல்லது பணப் பரிசு பெறுங்கள்!",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        claims.take(8).forEach { claim ->
                            val category = RewardCategory.fromWire(claim.rewardCategory)
                            val isCert = category == RewardCategory.WINNER_CERTIFICATE
                            val isCash = category == RewardCategory.CASH_PAYOUT
                            val worthText = PrizeValuePolicy.formatRupees(
                                claim.cashValueRupees ?: PrizeValuePolicy.pointsToRupees(claim.pointsCost)
                            )
                            val statusTamil = if (claim.status == "issued") {
                                if (isCash) "பணம் அனுப்பப்பட்டது" else "வழங்கப்பட்டது"
                            } else {
                                if (isCash) "UPI பரிமாற்றம் நிலுவையில்" else "உறுதிசெய்யப்பட்டது"
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(text = claim.rewardTitle, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${claim.pointsCost} புள்ளி ($worthText) • குறியீடு: ${claim.claimCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isCash && !claim.payoutDestination.isNullOrBlank()) {
                                        Text(
                                            text = "UPI: ${claim.payoutDestination} • $statusTamil",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = VerifiedEmerald
                                        )
                                    } else {
                                        Text(
                                            text = "நிலை: $statusTamil",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (!claim.phoneNumber.isNullOrBlank() || !claim.deliveryAddress.isNullOrBlank()) {
                                        Text(
                                            text = "தொடர்பு: ${claim.phoneNumber.orEmpty()} • ${claim.deliveryAddress.orEmpty()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isCert) {
                                        TextButton(
                                            onClick = {
                                                showClaimsDialog = false
                                                previewCertificateClaim = claim
                                            },
                                            contentPadding = PaddingValues(0.dp)
                                        ) {
                                            Text("அதிகாரப்பூர்வ சான்றிதழைப் பார் →")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showClaimsDialog = false }) {
                    Text("மூடு")
                }
            }
        )
    }

    // அதிகாரப்பூர்வ வெற்றியாளர் சான்றிதழ் முன்னோட்டம் (Monochrome B&W)
    val certClaim = previewCertificateClaim ?: rewardFeedback?.recentClaim?.takeIf {
        RewardCategory.fromWire(it.rewardCategory) == RewardCategory.WINNER_CERTIFICATE
    }
    if (certClaim != null) {
        AlertDialog(
            onDismissRequest = {
                previewCertificateClaim = null
                onDismissFeedback()
            },
            containerColor = ArenaNavyDeep,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_winner_medal_bw),
                        contentDescription = "Vinaval தமிழ் வெற்றியாளர் முத்திரை",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                    )
                    Text(
                        text = "அதிகாரப்பூர்வ சான்றிதழ்",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = certClaim.rewardTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "வழங்கப்படுபவர்",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Text(
                        text = student.displayName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${student.schoolName} • ${student.gradeLevel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "சரிபார்ப்பு எண்: ${certClaim.claimCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        previewCertificateClaim = null
                        onDismissFeedback()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = ArenaNavyDeep
                    )
                ) {
                    Text("முடிந்தது", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
