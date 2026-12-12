package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.LaunchedEffect
import com.example.R
import com.example.data.InstitutionDirectoryEntry
import com.example.data.InstitutionType
import com.example.data.StudentContactPolicy
import com.example.data.StudentProfile
import com.example.data.TamilNaduDistricts
import com.example.ui.components.AddUnlistedInstitutionDialog
import com.example.ui.components.DistrictPickerDialog
import com.example.ui.components.InstitutionPickerDialog
import com.example.ui.components.PhoneOtpVerificationDialog
import com.example.ui.components.ProfilePictureSelectorCard
import com.example.ui.theme.OnVerifiedEmeraldContainer
import com.example.ui.theme.PastelGradients
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.VerifiedEmeraldContainer
import com.example.viewmodel.PhoneOtpUiState
import com.example.viewmodel.ProfileSaveUiState

private val GRADE_LEVELS_TAMIL = listOf(
    "தொடக்கப் பள்ளி",
    "நடுநிலைப் பள்ளி",
    "உயர்நிலைப் பள்ளி",
    "கல்லூரி",
    InstitutionType.GOVT_EXAM_ASPIRANT_GRADE,
    "அனைத்து வயது"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditProfileScreen(
    existingProfile: StudentProfile,
    verifiedEmail: String?,
    saveState: ProfileSaveUiState,
    phoneOtpState: PhoneOtpUiState = PhoneOtpUiState.Idle,
    institutionDirectory: List<InstitutionDirectoryEntry> = emptyList(),
    onAddUnlistedInstitution: (
        name: String,
        type: String,
        district: String,
        onDone: (InstitutionDirectoryEntry) -> Unit,
        onError: (String) -> Unit
    ) -> Unit = { _, _, _, _, onError -> onError("இப்போது சேர்க்க முடியவில்லை.") },
    onSendPhoneOtp: (String) -> Unit = {},
    onResendPhoneOtp: () -> Unit = {},
    onVerifyPhoneOtp: (String) -> Unit = {},
    onResetPhoneOtp: () -> Unit = {},
    onSaveProfile: (
        displayName: String,
        schoolName: String,
        gradeLevel: String,
        district: String?,
        institutionType: String?,
        phoneNumber: String?,
        address: String?,
        profilePictureUrl: String?
    ) -> Unit,
    onBack: () -> Unit,
    onSignOut: () -> Unit
) {
    BackHandler { onBack() }

    var fullName by rememberSaveable(existingProfile.uid) {
        mutableStateOf(existingProfile.displayName)
    }
    var schoolName by rememberSaveable(existingProfile.uid) {
        mutableStateOf(
            existingProfile.schoolName
                .takeUnless { it == "சரிபார்ப்பு நிலுவையில்" || it == "தமிழ்நாடு மாணவர்" }
                .orEmpty()
        )
    }
    var selectedDistrict by rememberSaveable(existingProfile.uid) {
        mutableStateOf(
            TamilNaduDistricts.findByName(existingProfile.district)?.englishName
        )
    }
    var institutionType by rememberSaveable(existingProfile.uid) {
        mutableStateOf(
            existingProfile.institutionType
                ?: if (InstitutionType.isGovtAspirant(null, existingProfile.schoolName)) {
                    InstitutionType.GOVT_ASPIRANT
                } else {
                    null
                }
        )
    }
    var selectedGrade by rememberSaveable(existingProfile.uid) {
        mutableStateOf(existingProfile.gradeLevel.ifBlank { "உயர்நிலைப் பள்ளி" })
    }
    var phoneNumber by rememberSaveable(existingProfile.uid) {
        mutableStateOf(existingProfile.phoneNumber.orEmpty())
    }
    var address by rememberSaveable(existingProfile.uid) {
        mutableStateOf(existingProfile.address.orEmpty())
    }
    var profilePictureUrl by rememberSaveable(existingProfile.uid) {
        mutableStateOf(existingProfile.profilePictureUrl)
    }

    var showDistrictPicker by remember { mutableStateOf(false) }
    var showInstitutionPicker by remember { mutableStateOf(false) }
    var addUnlistedInitialName by remember { mutableStateOf<String?>(null) }
    var showPhoneOtpDialog by remember { mutableStateOf(false) }

    LaunchedEffect(existingProfile.phoneNumber, existingProfile.phoneVerified) {
        if (existingProfile.hasVerifiedPhoneNumber) {
            phoneNumber = existingProfile.phoneNumber.orEmpty()
        }
    }

    val isPhoneVerified = existingProfile.hasVerifiedPhoneNumber
    val isGovtAspirant = InstitutionType.isGovtAspirant(institutionType, schoolName)
    val isSaving = saveState is ProfileSaveUiState.Saving
    val isPhoneValidOrBlank =
        isPhoneVerified || phoneNumber.isBlank() || StudentContactPolicy.isValidPhoneNumber(phoneNumber)
    val isAddressValidOrBlank =
        address.isBlank() || StudentContactPolicy.isValidAddress(address)
    val isGiftContactReady =
        isPhoneVerified && StudentContactPolicy.isValidAddress(address)
    val canSave = !isSaving &&
        fullName.trim().length >= 2 &&
        schoolName.trim().length >= 2 &&
        isPhoneValidOrBlank &&
        isAddressValidOrBlank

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
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("edit_profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "பின்செல்"
                        )
                    }
                    Text(
                        text = stringResource(R.string.edit_profile_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("edit_profile_sign_out_button")
                ) {
                    Text(stringResource(R.string.drawer_sign_out))
                }
            }

            if (!verifiedEmail.isNullOrBlank()) {
                Surface(
                    color = VerifiedEmeraldContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
                            text = verifiedEmail,
                            style = MaterialTheme.typography.labelMedium,
                            color = OnVerifiedEmeraldContainer
                        )
                    }
                }
            }

            ProfilePictureSelectorCard(
                profilePictureUrl = profilePictureUrl,
                displayName = fullName.ifBlank { existingProfile.displayName },
                onProfilePictureChange = { updatedUrl -> profilePictureUrl = updatedUrl },
                enabled = !isSaving
            )

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.edit_profile_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("மாணவர் முழுப் பெயர்") },
                        placeholder = { Text("எ.கா: கவின் குமார்") },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        singleLine = true,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_name_input")
                    )

                    // 1. Tamil Nadu District Dropdown Field
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "மாவட்டம் (Tamil Nadu District)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clickable(enabled = !isSaving) { showDistrictPicker = true }
                                .testTag("edit_profile_district_dropdown")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (!selectedDistrict.isNullOrBlank()) {
                                            TamilNaduDistricts.bilingualLabelFor(selectedDistrict)
                                        } else {
                                            "மாவட்டம் தேர்ந்தெடுக்கவும் (All 38 TN Districts)"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (!selectedDistrict.isNullOrBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (!selectedDistrict.isNullOrBlank()) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "மாவட்டம் தேர்ந்தெடு",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 2. Searchable School / College / Government Exam Aspirant Dropdown Field
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "பள்ளி / கல்லூரி / அரசுத் தேர்வு",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            color = if (isGovtAspirant) {
                                VerifiedEmeraldContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isGovtAspirant) VerifiedEmerald else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 58.dp)
                                .clickable(enabled = !isSaving) { showInstitutionPicker = true }
                                .testTag("edit_profile_school_dropdown")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isGovtAspirant -> Icons.Filled.WorkOutline
                                            institutionType == InstitutionType.COLLEGE -> Icons.Filled.AccountBalance
                                            else -> Icons.Filled.School
                                        },
                                        contentDescription = null,
                                        tint = if (isGovtAspirant) VerifiedEmerald else MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = schoolName.ifBlank {
                                                "பள்ளி, கல்லூரி அல்லது அரசுத் தேர்வு தேர்ந்தெடுக்கவும்"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (schoolName.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (schoolName.isNotBlank()) {
                                                if (isGovtAspirant) OnVerifiedEmeraldContainer else MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (schoolName.isNotBlank()) {
                                            val typeBadge = when {
                                                isGovtAspirant -> "அரசுத் தேர்வு பயிற்சியாளர் • TNPSC / UPSC / SSC / TET"
                                                institutionType == InstitutionType.COLLEGE -> "கல்லூரி • தமிழ்நாடு பட்டியல்"
                                                institutionType == InstitutionType.SCHOOL -> "பள்ளி • தமிழ்நாடு பட்டியல்"
                                                else -> "மாற்றத் தட்டவும் அல்லது பட்டியலில் தேடவும்"
                                            }
                                            Text(
                                                text = typeBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isGovtAspirant) {
                                                    OnVerifiedEmeraldContainer.copy(alpha = 0.85f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "பள்ளி அல்லது கல்லூரி தேர்ந்தெடு",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "பட்டியலில் உங்கள் பள்ளி/கல்லூரி இல்லையெனில் உள்ளே '+ என் பள்ளி / கல்லூரியைச் சேர்' மூலம் சேர்க்கலாம்.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "வகுப்பு / கல்வி நிலை",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GRADE_LEVELS_TAMIL.forEach { level ->
                                val selected = selectedGrade == level
                                FilterChip(
                                    selected = selected,
                                    onClick = { if (!isSaving) selectedGrade = level },
                                    label = { Text(level) },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("edit_profile_grade_$level")
                                )
                            }
                        }
                    }

                    Surface(
                        color = if (isGiftContactReady) {
                            VerifiedEmeraldContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_gift_contact_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isGiftContactReady) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Filled.CardGiftcard
                                },
                                contentDescription = null,
                                tint = if (isGiftContactReady) {
                                    VerifiedEmerald
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isGiftContactReady) {
                                        "பரிசுகள் & UPI பணப் பரிசு பெற தகுதி தயார் ✓"
                                    } else {
                                        "பரிசு & UPI பணப் பரிசு பெற SMS OTP சரிபார்க்கப்பட்ட எண் & முகவரி கட்டாயம்"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isGiftContactReady) {
                                        OnVerifiedEmeraldContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                                Text(
                                    text = "ஒரு கைபேசி எண் ஒரு கணக்கிற்கு மட்டுமே அனுமதிக்கப்படும். SMS OTP சரிபார்ப்பு மற்றும் முழு முகவரி முடிந்ததும் பரிசுகளைப் பெறலாம்.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isGiftContactReady) {
                                        OnVerifiedEmeraldContainer.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    }
                                )
                            }
                        }
                    }

                    if (isPhoneVerified) {
                        Surface(
                            color = VerifiedEmeraldContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, VerifiedEmerald),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_verified_phone_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.VerifiedUser,
                                            contentDescription = null,
                                            tint = VerifiedEmerald,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "+91 ${existingProfile.phoneNumber.orEmpty()}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = OnVerifiedEmeraldContainer
                                            )
                                            Text(
                                                text = "OTP சரிபார்க்கப்பட்டது ✓ • கணக்கில் பூட்டப்பட்டது",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnVerifiedEmeraldContainer.copy(alpha = 0.88f)
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "பூட்டப்பட்ட கைபேசி எண்",
                                        tint = VerifiedEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        onResetPhoneOtp()
                                        showPhoneOtpDialog = true
                                    },
                                    enabled = !isSaving,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, VerifiedEmerald),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("edit_profile_change_phone_otp_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Sms,
                                        contentDescription = null,
                                        tint = VerifiedEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "எண்ணை மாற்று (புதிய எண் OTP மூலம்)",
                                        color = OnVerifiedEmeraldContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = phoneNumber,
                                onValueChange = {
                                    phoneNumber = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' }.take(16)
                                },
                                label = { Text("கைபேசி எண் (Phone Number - பரிசு பெற கட்டாயம்)") },
                                placeholder = { Text("எ.கா: 9876543210") },
                                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                                singleLine = true,
                                enabled = !isSaving,
                                isError = !isPhoneValidOrBlank,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                supportingText = {
                                    if (!isPhoneValidOrBlank) {
                                        Text(
                                            text = "சரியான 10 இலக்க இந்திய கைபேசி எண்ணை உள்ளிடவும் (6–9 இல் தொடங்க வேண்டும்).",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    } else {
                                        Text("ஒரு எண் ஒரு கணக்கிற்கு மட்டுமே • பரிசு பெற கீழே SMS OTP சரிபார்க்கவும்")
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edit_profile_phone_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    onResetPhoneOtp()
                                    showPhoneOtpDialog = true
                                },
                                enabled = !isSaving,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("edit_profile_verify_phone_otp_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Sms,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "SMS OTP மூலம் கைபேசி எண்ணை சரிபார் (Verify Mobile)",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it.take(StudentContactPolicy.MAX_ADDRESS_LENGTH) },
                        label = { Text("முழு முகவரி (Delivery Address - பரிசு பெற கட்டாயம்)") },
                        placeholder = { Text("வீட்டு எண், தெரு, ஊர், மாவட்டம், பின்கோடு (Pincode)") },
                        leadingIcon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        minLines = 2,
                        maxLines = 4,
                        enabled = !isSaving,
                        isError = !isAddressValidOrBlank,
                        supportingText = {
                            if (!isAddressValidOrBlank) {
                                Text(
                                    text = "முழு முகவரியை உள்ளிடவும் (குறைந்தது ${StudentContactPolicy.MIN_ADDRESS_LENGTH} எழுத்துகள்).",
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                Text("வீட்டு முகவரி மற்றும் அஞ்சல் குறியீடு (Pincode)")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_address_input")
                    )

                    AnimatedVisibility(visible = saveState is ProfileSaveUiState.Error) {
                        val errMsg = (saveState as? ProfileSaveUiState.Error)?.message.orEmpty()
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = errMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onSaveProfile(
                                fullName.trim(),
                                schoolName.trim(),
                                selectedGrade,
                                selectedDistrict,
                                institutionType,
                                if (isPhoneVerified) existingProfile.phoneNumber else phoneNumber.trim().ifBlank { null },
                                address.trim().ifBlank { null },
                                profilePictureUrl
                            )
                        },
                        enabled = canSave,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("edit_profile_save_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("சேமிக்கிறது…", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Text(
                                text = stringResource(R.string.edit_profile_save_button),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showDistrictPicker) {
        DistrictPickerDialog(
            selectedDistrict = selectedDistrict,
            allowClear = false,
            onSelectDistrict = { picked ->
                selectedDistrict = picked
            },
            onDismiss = { showDistrictPicker = false }
        )
    }

    if (showInstitutionPicker) {
        InstitutionPickerDialog(
            directory = institutionDirectory,
            selectedDistrict = selectedDistrict,
            selectedInstitutionName = schoolName,
            isGovtAspirantSelected = isGovtAspirant,
            includeGovtAspirant = true,
            allowClear = false,
            allowAddUnlisted = true,
            onSelectInstitution = { entry ->
                schoolName = entry.name
                institutionType = entry.type
                if (entry.district.isNotBlank()) {
                    selectedDistrict = TamilNaduDistricts.findByName(entry.district)?.englishName ?: entry.district
                }
                if (entry.type == InstitutionType.COLLEGE && selectedGrade == InstitutionType.GOVT_EXAM_ASPIRANT_GRADE) {
                    selectedGrade = "கல்லூரி"
                } else if (entry.type == InstitutionType.COLLEGE && selectedGrade == "அனைத்து வயது") {
                    selectedGrade = "கல்லூரி"
                } else if (entry.type == InstitutionType.SCHOOL && selectedGrade == InstitutionType.GOVT_EXAM_ASPIRANT_GRADE) {
                    selectedGrade = "உயர்நிலைப் பள்ளி"
                }
            },
            onSelectGovtAspirant = {
                schoolName = InstitutionType.GOVT_EXAM_ASPIRANT_NAME
                institutionType = InstitutionType.GOVT_ASPIRANT
                selectedGrade = InstitutionType.GOVT_EXAM_ASPIRANT_GRADE
            },
            onRequestAddUnlisted = { initialQuery ->
                showInstitutionPicker = false
                addUnlistedInitialName = initialQuery
            },
            onDismiss = { showInstitutionPicker = false }
        )
    }

    if (addUnlistedInitialName != null) {
        AddUnlistedInstitutionDialog(
            initialName = addUnlistedInitialName.orEmpty(),
            initialDistrict = selectedDistrict,
            onSubmit = onAddUnlistedInstitution,
            onAdded = { entry ->
                schoolName = entry.name
                institutionType = entry.type
                if (entry.district.isNotBlank()) {
                    selectedDistrict = TamilNaduDistricts.findByName(entry.district)?.englishName ?: entry.district
                }
                if (entry.type == InstitutionType.COLLEGE) {
                    selectedGrade = "கல்லூரி"
                }
                addUnlistedInitialName = null
            },
            onDismiss = { addUnlistedInitialName = null }
        )
    }

    if (showPhoneOtpDialog) {
        PhoneOtpVerificationDialog(
            initialPhone = if (isPhoneVerified) "" else phoneNumber,
            isChangingVerifiedPhone = isPhoneVerified,
            otpState = phoneOtpState,
            onSendOtp = onSendPhoneOtp,
            onResendOtp = onResendPhoneOtp,
            onVerifyOtp = onVerifyPhoneOtp,
            onResetToPhoneStep = onResetPhoneOtp,
            onVerifiedSuccess = { verifiedDigits ->
                phoneNumber = verifiedDigits
                showPhoneOtpDialog = false
                onResetPhoneOtp()
            },
            onDismiss = {
                showPhoneOtpDialog = false
                onResetPhoneOtp()
            }
        )
    }
}
