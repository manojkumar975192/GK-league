package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.LeagueTimeUtils
import com.example.data.PrizeValuePolicy
import com.example.data.ReferralPolicy
import com.example.data.ReferralRecord
import com.example.data.StudentProfile
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.DrawerSurfaceLight
import com.example.ui.theme.OnTrophyAmberContainer
import com.example.ui.theme.OnVerifiedEmeraldContainer
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.TrophyAmber
import com.example.ui.theme.TrophyAmberContainer
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldContainer
import com.example.viewmodel.RewardFeedback
import com.example.viewmodel.UiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReferAndEarnScreen(
    student: StudentProfile,
    myReferralsState: UiState<List<ReferralRecord>>,
    incomingReferralState: UiState<ReferralRecord?>,
    actionBusy: Boolean,
    feedback: RewardFeedback?,
    onApplyReferralCode: (String, () -> Unit) -> Unit,
    onClaimQualifiedReferral: (String) -> Unit,
    onDismissFeedback: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val myCode = student.referralCode
        ?.takeIf { ReferralPolicy.isValidCodeFormat(it) }
        ?: ReferralPolicy.codeForUid(student.uid)

    var codeInput by rememberSaveable { mutableStateOf("") }
    var copiedNoticeVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(copiedNoticeVisible) {
        if (copiedNoticeVisible) {
            delay(2500L)
            copiedNoticeVisible = false
        }
    }

    val referralsList = (myReferralsState as? UiState.Success)?.data.orEmpty()
    val incomingReferral = (incomingReferralState as? UiState.Success)?.data
    val canApplyReferralCode = incomingReferral == null &&
        incomingReferralState is UiState.Success &&
        student.tournamentsCompleted == 0L &&
        student.practiceTournamentsCompleted == 0L

    val creditedCount = maxOf(
        student.referralCount,
        referralsList.count { it.isCredited }.toLong()
    )
    val earnedPoints = maxOf(
        student.referralPointsEarned,
        creditedCount * ReferralPolicy.BONUS_POINTS
    )
    val earnedRupees = PrizeValuePolicy.formatRupeeWorth(earnedPoints)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.refer_screen_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.refer_screen_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("refer_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "பின்செல்"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DrawerSurfaceLight,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(PastelGradients.ScreenBackdrop),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("refer_and_earn_list"),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Card with Unique Referral Code + Copy/Share + Live Stats
                item(key = "refer_hero") {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refer_hero_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PastelGradients.HeroBanner)
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(ChampionshipGold.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.GroupAdd,
                                        contentDescription = null,
                                        tint = ChampionshipGold,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "நண்பரை அழைத்து +100 புள்ளிகள் வெல்லுங்கள்!",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "100 புள்ளிகள் = ₹5 மதிப்பு • வரம்பற்ற பரிந்துரைகள்",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.86f)
                                    )
                                }
                            }

                            // Unique Referral Code Plate
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.2.dp, ChampionshipGold.copy(alpha = 0.72f)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "உங்கள் தனித்துவமான பரிந்துரை குறியீடு",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.82f)
                                    )
                                    Text(
                                        text = myCode,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                            letterSpacing = 3.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = ChampionshipGold,
                                        modifier = Modifier.testTag("my_referral_code_text")
                                    )
                                    AnimatedVisibility(visible = copiedNoticeVisible) {
                                        Text(
                                            text = "குறியீடு நகலெடுக்கப்பட்டது ✓",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            // Copy & Share Actions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("GK League Referral Code", myCode))
                                        copiedNoticeVisible = true
                                    },
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("copy_referral_code_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.refer_copy_code_cta),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Button(
                                    onClick = {
                                        val shareText = ReferralPolicy.buildShareMessage(
                                            code = myCode,
                                            studentName = student.displayName
                                        )
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "GK League பரிந்துரை அழைப்பு ($myCode)")
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(intent, "நண்பர்களுக்குப் பகிர்")
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = ArenaNavyDeep
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("share_referral_code_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.refer_share_invite_cta),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // 3-Metric Summary Strip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReferralMetricPill(
                                    label = "அழைத்தவர்கள்",
                                    value = referralsList.size.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                ReferralMetricPill(
                                    label = "முடிந்தவை",
                                    value = creditedCount.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                ReferralMetricPill(
                                    label = "வருவாய்",
                                    value = "+$earnedPoints ($earnedRupees)",
                                    modifier = Modifier.weight(1.25f)
                                )
                            }
                        }
                    }
                }

                // Feedback Banner
                item(key = "refer_feedback") {
                    AnimatedVisibility(visible = feedback != null) {
                        val isErr = feedback?.isError == true
                        Surface(
                            color = if (isErr) MaterialTheme.colorScheme.errorContainer else VerifiedEmeraldContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("referral_feedback_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = feedback?.message.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isErr) MaterialTheme.colorScheme.onErrorContainer else OnVerifiedEmeraldContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onDismissFeedback) {
                                    Text("சரி")
                                }
                            }
                        }
                    }
                }

                // How It Works (3 crisp steps)
                item(key = "refer_steps") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "எப்படி +100 புள்ளிகள் பெறுவது?",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            ReferralStepRow(
                                step = "1",
                                title = "உங்கள் குறியீட்டைப் பகிருங்கள்",
                                detail = "உங்கள் தனித்துவமான $myCode குறியீட்டை WhatsApp அல்லது SMS மூலம் நண்பர்களுக்கு அனுப்புங்கள்."
                            )
                            ReferralStepRow(
                                step = "2",
                                title = "நண்பர் Sign Up-இல் உள்ளிட்டு முதல் தேர்வு எழுதுகிறார்",
                                detail = "நண்பர் புதிய கணக்கு தொடங்கும்போது குறியீட்டை உள்ளிட்டு (விருப்பம்) தினசரி அல்லது பயிற்சிப் போட்டியை முடிக்க வேண்டும்."
                            )
                            ReferralStepRow(
                                step = "3",
                                title = "உங்களுக்கு +100 புள்ளிகள் (₹5) தானாகக் கிடைக்கும்",
                                detail = "எத்தனை நண்பர்களை வேண்டுமானாலும் அழைக்கலாம் — 10 நண்பர்கள் = 1,000 புள்ளிகள் = ₹50!"
                            )
                        }
                    }
                }

                // Incoming Referral Status OR Pre-First-Quiz Fallback Entry Card
                if (incomingReferral != null) {
                    item(key = "incoming_referral_card") {
                        val isWaiting = incomingReferral.isPending
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isWaiting) TrophyAmberContainer else VerifiedEmeraldContainer
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (isWaiting) TrophyAmber else VerifiedEmerald
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("incoming_referral_status_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (isWaiting) Icons.Filled.HourglassTop else Icons.Filled.Verified,
                                    contentDescription = null,
                                    tint = if (isWaiting) OnTrophyAmberContainer else VerifiedEmerald,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "இணைக்கப்பட்ட பரிந்துரை: ${incomingReferral.referrerName} (${incomingReferral.referralCode})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isWaiting) OnTrophyAmberContainer else OnVerifiedEmeraldContainer
                                    )
                                    Text(
                                        text = if (isWaiting) {
                                            "உங்கள் முதல் வினாடி வினாவை (தினசரி அல்லது பயிற்சி) முடித்தவுடன் ${incomingReferral.referrerName} அவர்களுக்கு +100 புள்ளிகள் கிடைக்கும்."
                                        } else {
                                            "முதல் வினாடி வினா முடிந்தது! உங்கள் நண்பருக்கு +100 பரிசுப் புள்ளிகள் தகுதி உறுதிசெய்யப்பட்டது ✓"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isWaiting) OnTrophyAmberContainer else OnVerifiedEmeraldContainer
                                    )
                                }
                            }
                        }
                    }
                } else if (canApplyReferralCode) {
                    item(key = "apply_referral_card") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("apply_referral_code_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CardGiftcard,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "நண்பர் பரிந்துரை குறியீடு உள்ளதா? (விருப்பம்)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "Sign Up-இல் உள்ளிடத் தவறியிருந்தால், உங்கள் முதல் வினாடி வினாவிற்கு முன்பு இங்கே உள்ளிடலாம்.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = codeInput,
                                    onValueChange = { raw ->
                                        codeInput = raw.uppercase().filter { it.isLetterOrDigit() }.take(16)
                                    },
                                    label = { Text("நண்பர் குறியீடு (எ.கா: GKL4K9M2P)") },
                                    singleLine = true,
                                    enabled = !actionBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Characters,
                                        autoCorrectEnabled = false,
                                        imeAction = ImeAction.Done
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("refer_screen_code_input")
                                )
                                Button(
                                    onClick = {
                                        onApplyReferralCode(codeInput) { codeInput = "" }
                                    },
                                    enabled = !actionBusy && ReferralPolicy.isValidCodeFormat(codeInput),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ArenaNavyDeep,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("refer_screen_apply_button")
                                ) {
                                    if (actionBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("சரிபார்க்கிறது…")
                                    } else {
                                        Text(
                                            text = stringResource(R.string.refer_apply_code_cta),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Invited Friends List Header
                item(key = "invited_header") {
                    Text(
                        text = "நீங்கள் அழைத்த நண்பர்கள் (${referralsList.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                when (myReferralsState) {
                    is UiState.Loading -> {
                        item(key = "referrals_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item(key = "referrals_error") {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = myReferralsState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    is UiState.Success -> {
                        if (referralsList.isEmpty()) {
                            item(key = "referrals_empty") {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.EmojiEvents,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Text(
                                            text = "இன்னும் நண்பர்கள் இணையவில்லை",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "உங்கள் $myCode குறியீட்டைப் பகிருங்கள். முதல் வினாடி வினாவை முடிக்கும் ஒவ்வொரு நண்பருக்கும் +100 புள்ளிகள் (₹5) கிடைக்கும்!",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(referralsList, key = { it.docId.ifBlank { it.referredUid } }) { item ->
                                ReferralFriendRowCard(
                                    record = item,
                                    actionBusy = actionBusy,
                                    onClaimClick = { onClaimQualifiedReferral(item.referredUid) }
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun ReferralMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReferralStepRow(
    step: String,
    title: String,
    detail: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(ArenaNavyDeep),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = step,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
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

@Composable
private fun ReferralFriendRowCard(
    record: ReferralRecord,
    actionBusy: Boolean,
    onClaimClick: () -> Unit
) {
    val (badgeBg, badgeFg, badgeText) = when {
        record.isCredited -> Triple(VerifiedEmeraldContainer, OnVerifiedEmeraldContainer, "+${record.rewardPoints} புள்ளி சேர்க்கப்பட்டது")
        record.isQualified -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, "+${record.rewardPoints} புள்ளி தயார்")
        else -> Triple(TrophyAmberContainer, OnTrophyAmberContainer, "முதல் தேர்வு காத்திருக்கிறது")
    }
    val initial = record.referredName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "ந"

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("referral_item_${record.referredUid}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ArenaNavyDeep
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = record.referredName.ifBlank { "GK League மாணவர்" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = LeagueTimeUtils.formatAuditDateTime(record.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (record.isCredited) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = VerifiedEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg
                        )
                    }
                }
            }

            if (record.isQualified) {
                Button(
                    onClick = onClaimClick,
                    enabled = !actionBusy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArenaNavyDeep,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("claim_referral_button_${record.referredUid}")
                ) {
                    Text("+100 பெறு", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
