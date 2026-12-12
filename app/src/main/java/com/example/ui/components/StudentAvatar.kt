package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StudentContactPolicy
import com.example.ui.theme.ArenaNavyDeep
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.VerifiedEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

data class PresetAvatarStyle(
    val key: String,
    val labelTaEn: String,
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color
)

val PRESET_AVATAR_STYLES: List<PresetAvatarStyle> = listOf(
    PresetAvatarStyle(
        key = "preset:scholar",
        labelTaEn = "அறிஞர் (Scholar)",
        icon = Icons.Default.School,
        containerColor = Color(0xFF0A2463),
        contentColor = Color(0xFFF59E0B)
    ),
    PresetAvatarStyle(
        key = "preset:trophy",
        labelTaEn = "வெற்றியாளர் (Champion)",
        icon = Icons.Default.EmojiEvents,
        containerColor = Color(0xFFB45309),
        contentColor = Color(0xFFFFFBEB)
    ),
    PresetAvatarStyle(
        key = "preset:science",
        labelTaEn = "அறிவியல் (Science)",
        icon = Icons.Default.Science,
        containerColor = Color(0xFF0D9488),
        contentColor = Color(0xFFF0FDFA)
    ),
    PresetAvatarStyle(
        key = "preset:tamil_book",
        labelTaEn = "தமிழ் நூல் (Tamil Book)",
        icon = Icons.Default.AutoStories,
        containerColor = Color(0xFF7C2D12),
        contentColor = Color(0xFFFDE68A)
    ),
    PresetAvatarStyle(
        key = "preset:rocket",
        labelTaEn = "விண்வெளி (Rocket)",
        icon = Icons.Default.RocketLaunch,
        containerColor = Color(0xFF312E81),
        contentColor = Color(0xFFE0E7FF)
    ),
    PresetAvatarStyle(
        key = "preset:medal",
        labelTaEn = "பதக்கம் (Medal)",
        icon = Icons.Default.MilitaryTech,
        containerColor = Color(0xFF065F46),
        contentColor = Color(0xFFA7F3D0)
    )
)

fun decodeAvatarDataUrl(dataUrl: String?): ImageBitmap? {
    val clean = dataUrl?.trim().orEmpty()
    if (!clean.startsWith("data:image/", ignoreCase = true)) return null
    val commaIndex = clean.indexOf(',')
    if (commaIndex < 0 || commaIndex + 1 >= clean.length) return null
    return try {
        val base64Part = clean.substring(commaIndex + 1)
        val bytes = Base64.decode(base64Part, Base64.DEFAULT)
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        bitmap?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

suspend fun encodeUriToAvatarDataUrl(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("தேர்ந்தெடுத்த படத்தை படிக்க முடியவில்லை (Unable to read selected image).")
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: throw IllegalStateException("பட வடிவம் ஆதரிக்கப்படவில்லை (Unsupported image format).")

        val squareEdge = min(decoded.width, decoded.height).coerceAtLeast(1)
        val cropX = (decoded.width - squareEdge) / 2
        val cropY = (decoded.height - squareEdge) / 2
        val cropped = Bitmap.createBitmap(decoded, cropX, cropY, squareEdge, squareEdge)
        val targetSize = 152
        val scaled = if (squareEdge != targetSize) {
            Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
        } else {
            cropped
        }

        val output = ByteArrayOutputStream()
        var quality = 78
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
        while (output.size() > 28_000 && quality > 42) {
            output.reset()
            quality -= 10
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
        }

        val base64 = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        val dataUrl = "data:image/jpeg;base64,$base64"
        if (!StudentContactPolicy.isValidProfilePictureUrl(dataUrl)) {
            throw IllegalStateException("படம் மிகவும் பெரியதாக உள்ளது. வேறு சிறிய படத்தைத் தேர்ந்தெடுக்கவும்.")
        }
        dataUrl
    }
}

@Composable
fun StudentAvatar(
    profilePictureUrl: String?,
    displayName: String,
    modifier: Modifier = Modifier,
    size: Dp = 54.dp,
    fontSize: TextUnit = 22.sp,
    borderColor: Color = ChampionshipGold.copy(alpha = 0.7f),
    borderWidth: Dp = 1.5.dp
) {
    val cleanUrl = remember(profilePictureUrl) {
        StudentContactPolicy.normalizeProfilePictureUrl(profilePictureUrl)
    }
    val decodedBitmap = remember(cleanUrl) {
        decodeAvatarDataUrl(cleanUrl)
    }
    val presetStyle = remember(cleanUrl) {
        PRESET_AVATAR_STYLES.firstOrNull { it.key == cleanUrl }
    }
    val initialChar = remember(displayName) {
        displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                when {
                    presetStyle != null -> Brush.linearGradient(
                        listOf(presetStyle.containerColor, presetStyle.containerColor.copy(alpha = 0.85f))
                    )
                    else -> Brush.linearGradient(listOf(ChampionshipGold, VerifiedEmerald))
                }
            )
            .border(borderWidth, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            decodedBitmap != null -> {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = "$displayName சுயவிவரப் படம் (Profile Picture)",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            presetStyle != null -> {
                Icon(
                    imageVector = presetStyle.icon,
                    contentDescription = presetStyle.labelTaEn,
                    tint = presetStyle.contentColor,
                    modifier = Modifier.size(size * 0.56f)
                )
            }
            else -> {
                Text(
                    text = initialChar,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = fontSize),
                    fontWeight = FontWeight.ExtraBold,
                    color = ArenaNavyDeep
                )
            }
        }
    }
}

@Composable
fun ProfilePictureSelectorCard(
    profilePictureUrl: String?,
    displayName: String,
    onProfilePictureChange: (String?) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var photoError by remember { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessingPhoto = true
            photoError = null
            coroutineScope.launch {
                val result = encodeUriToAvatarDataUrl(context, uri)
                isProcessingPhoto = false
                result.fold(
                    onSuccess = { dataUrl ->
                        onProfilePictureChange(dataUrl)
                    },
                    onFailure = { err ->
                        photoError = err.message ?: "படத்தை ஏற்ற முடியவில்லை (Could not load image)."
                    }
                )
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_picture_selector_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StudentAvatar(
                    profilePictureUrl = profilePictureUrl,
                    displayName = displayName,
                    size = 68.dp,
                    fontSize = 26.sp,
                    borderWidth = 2.dp,
                    modifier = Modifier.testTag("edit_profile_avatar_preview")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "சுயவிவரப் படம் (விருப்பத்தேர்வு)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Profile Picture (Optional) — கேலரியில் இருந்து படம் எடுக்கலாம் அல்லது கீழுள்ள சின்னத்தைத் தேர்வு செய்யலாம்.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = {
                        photoError = null
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = enabled && !isProcessingPhoto,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_gallery_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = "Choose photo from gallery",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isProcessingPhoto) "படம் தயாராகிறது..." else "கேலரி படம் (Gallery)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!profilePictureUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            photoError = null
                            onProfilePictureChange(null)
                        },
                        enabled = enabled && !isProcessingPhoto,
                        modifier = Modifier.testTag("remove_profile_picture_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove profile picture",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "நீக்கு",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Text(
                text = "அல்லது மாணவர் அவதார் சின்னத்தைத் தேர்ந்தெடுக்கவும் (Preset Avatars):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PRESET_AVATAR_STYLES.forEach { preset ->
                    val isSelected = profilePictureUrl == preset.key
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            photoError = null
                            onProfilePictureChange(if (isSelected) null else preset.key)
                        },
                        enabled = enabled && !isProcessingPhoto,
                        label = {
                            Text(
                                text = preset.labelTaEn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(preset.containerColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = preset.icon,
                                    contentDescription = preset.labelTaEn,
                                    tint = preset.contentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("preset_avatar_chip_${preset.key.removePrefix("preset:")}")
                    )
                }
            }

            if (photoError != null) {
                Text(
                    text = photoError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
