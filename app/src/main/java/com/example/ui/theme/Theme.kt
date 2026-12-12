package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.AppColorPalette
import com.example.data.AppThemeSettings
import com.example.data.ThemeMode

private val IndigoLightColorScheme = lightColorScheme(
    primary = ElectricCobalt,
    onPrimary = OnElectricCobalt,
    primaryContainer = ElectricCobaltContainer,
    onPrimaryContainer = OnElectricCobaltContainer,
    secondary = TrophyAmber,
    onSecondary = OnTrophyAmber,
    secondaryContainer = TrophyAmberContainer,
    onSecondaryContainer = OnTrophyAmberContainer,
    tertiary = VerifiedEmerald,
    onTertiary = OnVerifiedEmerald,
    tertiaryContainer = VerifiedEmeraldContainer,
    onTertiaryContainer = OnVerifiedEmeraldContainer,
    background = BackgroundLight,
    onBackground = InkDark,
    surface = SurfaceLight,
    onSurface = InkDark,
    surfaceVariant = SurfaceContainerLight,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorCrimson,
    onError = OnElectricCobalt,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val IndigoDarkColorScheme = darkColorScheme(
    primary = CobaltLight,
    onPrimary = OnCobaltLight,
    primaryContainer = CobaltContainerDark,
    onPrimaryContainer = OnCobaltContainerDark,
    secondary = GoldLight,
    onSecondary = OnGoldLight,
    secondaryContainer = GoldContainerDark,
    onSecondaryContainer = OnGoldContainerDark,
    tertiary = EmeraldLight,
    onTertiary = OnEmeraldLight,
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = OnEmeraldContainerDark,
    background = BackgroundDark,
    onBackground = InkLight,
    surface = SurfaceDark,
    onSurface = InkLight,
    surfaceVariant = SurfaceContainerDark,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = BackgroundDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorLight,
    onError = ArenaNavyDeep,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val EmeraldLightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = EmeraldOnPrimaryLight,
    primaryContainer = EmeraldPrimaryContainerLight,
    onPrimaryContainer = EmeraldOnPrimaryContainerLight,
    secondary = EmeraldSecondaryLight,
    onSecondary = EmeraldOnPrimaryLight,
    secondaryContainer = EmeraldSecondaryContainerLight,
    onSecondaryContainer = EmeraldOnSecondaryContainerLight,
    tertiary = EmeraldTertiaryLight,
    onTertiary = EmeraldOnPrimaryLight,
    tertiaryContainer = EmeraldTertiaryContainerLight,
    onTertiaryContainer = EmeraldOnTertiaryContainerLight,
    background = EmeraldBgLight,
    onBackground = EmeraldInkLight,
    surface = SurfaceLight,
    onSurface = EmeraldInkLight,
    surfaceVariant = EmeraldSurfaceContainerLight,
    onSurfaceVariant = EmeraldInkMutedLight,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = EmeraldSurfaceLowLight,
    surfaceContainer = EmeraldSurfaceContainerLight,
    surfaceContainerHigh = EmeraldSurfaceHighLight,
    outline = EmeraldOutlineLight,
    outlineVariant = EmeraldOutlineVarLight,
    error = ErrorCrimson,
    onError = EmeraldOnPrimaryLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val EmeraldDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldPrimaryContainerDark,
    onPrimaryContainer = EmeraldOnPrimaryContainerDark,
    secondary = EmeraldSecondaryDark,
    onSecondary = EmeraldOnSecondaryDark,
    secondaryContainer = EmeraldSecondaryContainerDark,
    onSecondaryContainer = EmeraldOnSecondaryContainerDark,
    tertiary = EmeraldTertiaryDark,
    onTertiary = EmeraldOnTertiaryDark,
    tertiaryContainer = EmeraldTertiaryContainerDark,
    onTertiaryContainer = EmeraldOnTertiaryContainerDark,
    background = EmeraldBgDark,
    onBackground = EmeraldInkDark,
    surface = EmeraldSurfaceDark,
    onSurface = EmeraldInkDark,
    surfaceVariant = EmeraldSurfaceContainerDark,
    onSurfaceVariant = EmeraldInkMutedDark,
    surfaceContainerLowest = EmeraldBgDark,
    surfaceContainerLow = EmeraldSurfaceLowDark,
    surfaceContainer = EmeraldSurfaceContainerDark,
    surfaceContainerHigh = EmeraldSurfaceHighDark,
    outline = EmeraldOutlineDark,
    outlineVariant = EmeraldOutlineVarDark,
    error = ErrorLight,
    onError = EmeraldOnPrimaryDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val SaffronLightColorScheme = lightColorScheme(
    primary = SaffronPrimaryLight,
    onPrimary = SaffronOnPrimaryLight,
    primaryContainer = SaffronPrimaryContainerLight,
    onPrimaryContainer = SaffronOnPrimaryContainerLight,
    secondary = SaffronSecondaryLight,
    onSecondary = SaffronOnPrimaryLight,
    secondaryContainer = SaffronSecondaryContainerLight,
    onSecondaryContainer = SaffronOnSecondaryContainerLight,
    tertiary = SaffronTertiaryLight,
    onTertiary = SaffronOnPrimaryLight,
    tertiaryContainer = SaffronTertiaryContainerLight,
    onTertiaryContainer = SaffronOnTertiaryContainerLight,
    background = SaffronBgLight,
    onBackground = SaffronInkLight,
    surface = SurfaceLight,
    onSurface = SaffronInkLight,
    surfaceVariant = SaffronSurfaceContainerLight,
    onSurfaceVariant = SaffronInkMutedLight,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = SaffronSurfaceLowLight,
    surfaceContainer = SaffronSurfaceContainerLight,
    surfaceContainerHigh = SaffronSurfaceHighLight,
    outline = SaffronOutlineLight,
    outlineVariant = SaffronOutlineVarLight,
    error = ErrorCrimson,
    onError = SaffronOnPrimaryLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val SaffronDarkColorScheme = darkColorScheme(
    primary = SaffronPrimaryDark,
    onPrimary = SaffronOnPrimaryDark,
    primaryContainer = SaffronPrimaryContainerDark,
    onPrimaryContainer = SaffronOnPrimaryContainerDark,
    secondary = SaffronSecondaryDark,
    onSecondary = SaffronOnSecondaryDark,
    secondaryContainer = SaffronSecondaryContainerDark,
    onSecondaryContainer = SaffronOnSecondaryContainerDark,
    tertiary = SaffronTertiaryDark,
    onTertiary = SaffronOnTertiaryDark,
    tertiaryContainer = SaffronTertiaryContainerDark,
    onTertiaryContainer = SaffronOnTertiaryContainerDark,
    background = SaffronBgDark,
    onBackground = SaffronInkDark,
    surface = SaffronSurfaceDark,
    onSurface = SaffronInkDark,
    surfaceVariant = SaffronSurfaceContainerDark,
    onSurfaceVariant = SaffronInkMutedDark,
    surfaceContainerLowest = SaffronBgDark,
    surfaceContainerLow = SaffronSurfaceLowDark,
    surfaceContainer = SaffronSurfaceContainerDark,
    surfaceContainerHigh = SaffronSurfaceHighDark,
    outline = SaffronOutlineDark,
    outlineVariant = SaffronOutlineVarDark,
    error = ErrorLight,
    onError = SaffronOnPrimaryDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val OceanLightColorScheme = lightColorScheme(
    primary = OceanPrimaryLight,
    onPrimary = OceanOnPrimaryLight,
    primaryContainer = OceanPrimaryContainerLight,
    onPrimaryContainer = OceanOnPrimaryContainerLight,
    secondary = OceanSecondaryLight,
    onSecondary = OceanOnPrimaryLight,
    secondaryContainer = OceanSecondaryContainerLight,
    onSecondaryContainer = OceanOnSecondaryContainerLight,
    tertiary = OceanTertiaryLight,
    onTertiary = OceanOnPrimaryLight,
    tertiaryContainer = OceanTertiaryContainerLight,
    onTertiaryContainer = OceanOnTertiaryContainerLight,
    background = OceanBgLight,
    onBackground = OceanInkLight,
    surface = SurfaceLight,
    onSurface = OceanInkLight,
    surfaceVariant = OceanSurfaceContainerLight,
    onSurfaceVariant = OceanInkMutedLight,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = OceanSurfaceLowLight,
    surfaceContainer = OceanSurfaceContainerLight,
    surfaceContainerHigh = OceanSurfaceHighLight,
    outline = OceanOutlineLight,
    outlineVariant = OceanOutlineVarLight,
    error = ErrorCrimson,
    onError = OceanOnPrimaryLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val OceanDarkColorScheme = darkColorScheme(
    primary = OceanPrimaryDark,
    onPrimary = OceanOnPrimaryDark,
    primaryContainer = OceanPrimaryContainerDark,
    onPrimaryContainer = OceanOnPrimaryContainerDark,
    secondary = OceanSecondaryDark,
    onSecondary = OceanOnSecondaryDark,
    secondaryContainer = OceanSecondaryContainerDark,
    onSecondaryContainer = OceanOnSecondaryContainerDark,
    tertiary = OceanTertiaryDark,
    onTertiary = OceanOnTertiaryDark,
    tertiaryContainer = OceanTertiaryContainerDark,
    onTertiaryContainer = OceanOnTertiaryContainerDark,
    background = OceanBgDark,
    onBackground = OceanInkDark,
    surface = OceanSurfaceDark,
    onSurface = OceanInkDark,
    surfaceVariant = OceanSurfaceContainerDark,
    onSurfaceVariant = OceanInkMutedDark,
    surfaceContainerLowest = OceanBgDark,
    surfaceContainerLow = OceanSurfaceLowDark,
    surfaceContainer = OceanSurfaceContainerDark,
    surfaceContainerHigh = OceanSurfaceHighDark,
    outline = OceanOutlineDark,
    outlineVariant = OceanOutlineVarDark,
    error = ErrorLight,
    onError = OceanOnPrimaryDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val BerryLightColorScheme = lightColorScheme(
    primary = BerryPrimaryLight,
    onPrimary = BerryOnPrimaryLight,
    primaryContainer = BerryPrimaryContainerLight,
    onPrimaryContainer = BerryOnPrimaryContainerLight,
    secondary = BerrySecondaryLight,
    onSecondary = BerryOnPrimaryLight,
    secondaryContainer = BerrySecondaryContainerLight,
    onSecondaryContainer = BerryOnSecondaryContainerLight,
    tertiary = BerryTertiaryLight,
    onTertiary = BerryOnPrimaryLight,
    tertiaryContainer = BerryTertiaryContainerLight,
    onTertiaryContainer = BerryOnTertiaryContainerLight,
    background = BerryBgLight,
    onBackground = BerryInkLight,
    surface = SurfaceLight,
    onSurface = BerryInkLight,
    surfaceVariant = BerrySurfaceContainerLight,
    onSurfaceVariant = BerryInkMutedLight,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = BerrySurfaceLowLight,
    surfaceContainer = BerrySurfaceContainerLight,
    surfaceContainerHigh = BerrySurfaceHighLight,
    outline = BerryOutlineLight,
    outlineVariant = BerryOutlineVarLight,
    error = ErrorCrimson,
    onError = BerryOnPrimaryLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val BerryDarkColorScheme = darkColorScheme(
    primary = BerryPrimaryDark,
    onPrimary = BerryOnPrimaryDark,
    primaryContainer = BerryPrimaryContainerDark,
    onPrimaryContainer = BerryOnPrimaryContainerDark,
    secondary = BerrySecondaryDark,
    onSecondary = BerryOnSecondaryDark,
    secondaryContainer = BerrySecondaryContainerDark,
    onSecondaryContainer = BerryOnSecondaryContainerDark,
    tertiary = BerryTertiaryDark,
    onTertiary = BerryOnTertiaryDark,
    tertiaryContainer = BerryTertiaryContainerDark,
    onTertiaryContainer = BerryOnTertiaryContainerDark,
    background = BerryBgDark,
    onBackground = BerryInkDark,
    surface = BerrySurfaceDark,
    onSurface = BerryInkDark,
    surfaceVariant = BerrySurfaceContainerDark,
    onSurfaceVariant = BerryInkMutedDark,
    surfaceContainerLowest = BerryBgDark,
    surfaceContainerLow = BerrySurfaceLowDark,
    surfaceContainer = BerrySurfaceContainerDark,
    surfaceContainerHigh = BerrySurfaceHighDark,
    outline = BerryOutlineDark,
    outlineVariant = BerryOutlineVarDark,
    error = ErrorLight,
    onError = BerryOnPrimaryDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

val GKLeagueShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalIsDarkTheme = staticCompositionLocalOf { false }

fun curatedColorSchemeFor(palette: AppColorPalette, darkTheme: Boolean): ColorScheme {
    return when (palette) {
        AppColorPalette.INDIGO_LAVENDER -> if (darkTheme) IndigoDarkColorScheme else IndigoLightColorScheme
        AppColorPalette.EMERALD_SCHOLAR -> if (darkTheme) EmeraldDarkColorScheme else EmeraldLightColorScheme
        AppColorPalette.ROYAL_SAFFRON -> if (darkTheme) SaffronDarkColorScheme else SaffronLightColorScheme
        AppColorPalette.OCEANIC_TEAL -> if (darkTheme) OceanDarkColorScheme else OceanLightColorScheme
        AppColorPalette.BERRY_VIOLET -> if (darkTheme) BerryDarkColorScheme else BerryLightColorScheme
    }
}

@Composable
fun resolveEffectiveDarkTheme(themeMode: ThemeMode): Boolean {
    return when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
}

@Composable
fun GKLeagueTheme(
    themeSettings: AppThemeSettings = AppThemeSettings(),
    darkTheme: Boolean? = null,
    content: @Composable () -> Unit
) {
    val effectiveDark = darkTheme ?: resolveEffectiveDarkTheme(themeSettings.themeMode)
    val context = LocalContext.current
    val useDynamic = themeSettings.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = when {
        useDynamic && effectiveDark -> dynamicDarkColorScheme(context)
        useDynamic && !effectiveDark -> dynamicLightColorScheme(context)
        else -> curatedColorSchemeFor(themeSettings.palette, effectiveDark)
    }

    val adaptiveBrushes = remember(colorScheme, effectiveDark, themeSettings.palette, useDynamic) {
        buildAdaptiveBrushes(
            colorScheme = colorScheme,
            darkTheme = effectiveDark,
            palette = themeSettings.palette,
            useDynamicColor = useDynamic
        )
    }

    CompositionLocalProvider(
        LocalGKLeagueBrushes provides adaptiveBrushes,
        LocalIsDarkTheme provides effectiveDark
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = GKLeagueTypography,
            shapes = GKLeagueShapes,
            content = content
        )
    }
}
