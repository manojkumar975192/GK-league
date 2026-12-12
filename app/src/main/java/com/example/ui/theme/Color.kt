package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.data.AppColorPalette

// =============================================================================
// 1. INDIGO LAVENDER (DEFAULT) — Lavender, Sky Blue & Mint with Deep Indigo
// =============================================================================
val BackgroundLight = Color(0xFFF6F3FF)
val SurfaceLight = Color(0xFFFFFFFF)
val DrawerSurfaceLight: Color
    @Composable get() = MaterialTheme.colorScheme.surfaceContainerLow
val SurfaceContainerLowLight = Color(0xFFF5F2FF)
val SurfaceContainerLight = Color(0xFFEDF5FF)
val SurfaceContainerHighLight = Color(0xFFE3F8F2)
val InkDark = Color(0xFF181A36)
val InkMutedLight = Color(0xFF565C7D)
val OutlineLight = Color(0xFFC4B5FD)
val OutlineVariantLight = Color(0xFFE0DAFA)

val ElectricCobalt = Color(0xFF3730A3)
val OnElectricCobalt = Color(0xFFFFFFFF)
val ElectricCobaltContainer = Color(0xFFEDE9FE)
val OnElectricCobaltContainer = Color(0xFF2E1065)

val TrophyAmber = Color(0xFF0284C7)
val ChampionshipGold = Color(0xFFE09F1F)
val OnTrophyAmber = Color(0xFFFFFFFF)
val TrophyAmberContainer = Color(0xFFE0F2FE)
val OnTrophyAmberContainer = Color(0xFF0C4A6E)

val VerifiedEmerald = Color(0xFF0D9488)
val OnVerifiedEmerald = Color(0xFFFFFFFF)
val VerifiedEmeraldContainer = Color(0xFFCCFBF1)
val OnVerifiedEmeraldContainer = Color(0xFF134E4A)

val ErrorCrimson = Color(0xFFDC2626)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF7F1D1D)

// Harmonious Midnight Indigo Dark Palette
val BackgroundDark = Color(0xFF101226)
val SurfaceDark = Color(0xFF181B34)
val SurfaceContainerLowDark = Color(0xFF1F2342)
val SurfaceContainerDark = Color(0xFF262B4E)
val SurfaceContainerHighDark = Color(0xFF303660)
val InkLight = Color(0xFFF4F3FF)
val InkMutedDark = Color(0xFFB3B8D8)
val OutlineDark = Color(0xFF6366A8)
val OutlineVariantDark = Color(0xFF343A64)

val CobaltLight = Color(0xFFC4B5FD)
val OnCobaltLight = Color(0xFF1E1B4B)
val CobaltContainerDark = Color(0xFF312E81)
val OnCobaltContainerDark = Color(0xFFEDE9FE)

val GoldLight = Color(0xFF7DD3FC)
val OnGoldLight = Color(0xFF082F49)
val GoldContainerDark = Color(0xFF0C4A6E)
val OnGoldContainerDark = Color(0xFFE0F2FE)

val EmeraldLight = Color(0xFF5EEAD4)
val OnEmeraldLight = Color(0xFF042F2E)
val EmeraldContainerDark = Color(0xFF134E4A)
val OnEmeraldContainerDark = Color(0xFFCCFBF1)

val ErrorLight = Color(0xFFF87171)
val ErrorContainerDark = Color(0xFF7F1D1D)
val OnErrorContainerDark = Color(0xFFFEE2E2)

// =============================================================================
// 2. EMERALD SCHOLAR — Forest Emerald, Warm Gold & Soft Sage
// =============================================================================
val EmeraldPrimaryLight = Color(0xFF0F766E)
val EmeraldOnPrimaryLight = Color(0xFFFFFFFF)
val EmeraldPrimaryContainerLight = Color(0xFFCCFBF1)
val EmeraldOnPrimaryContainerLight = Color(0xFF064E3B)
val EmeraldSecondaryLight = Color(0xFFB45309)
val EmeraldSecondaryContainerLight = Color(0xFFFEF3C7)
val EmeraldOnSecondaryContainerLight = Color(0xFF78350F)
val EmeraldTertiaryLight = Color(0xFF15803D)
val EmeraldTertiaryContainerLight = Color(0xFFDCFCE7)
val EmeraldOnTertiaryContainerLight = Color(0xFF14532D)
val EmeraldBgLight = Color(0xFFF2FBF7)
val EmeraldSurfaceLowLight = Color(0xFFEBF7F2)
val EmeraldSurfaceContainerLight = Color(0xFFE2F3EC)
val EmeraldSurfaceHighLight = Color(0xFFD5ECE2)
val EmeraldInkLight = Color(0xFF102A24)
val EmeraldInkMutedLight = Color(0xFF49665E)
val EmeraldOutlineLight = Color(0xFF86C5B6)
val EmeraldOutlineVarLight = Color(0xFFCDE7DF)

val EmeraldPrimaryDark = Color(0xFF5EEAD4)
val EmeraldOnPrimaryDark = Color(0xFF042F2E)
val EmeraldPrimaryContainerDark = Color(0xFF115E59)
val EmeraldOnPrimaryContainerDark = Color(0xFFCCFBF1)
val EmeraldSecondaryDark = Color(0xFFFCD34D)
val EmeraldOnSecondaryDark = Color(0xFF451A03)
val EmeraldSecondaryContainerDark = Color(0xFF78350F)
val EmeraldOnSecondaryContainerDark = Color(0xFFFEF3C7)
val EmeraldTertiaryDark = Color(0xFF86EFAC)
val EmeraldOnTertiaryDark = Color(0xFF052E16)
val EmeraldTertiaryContainerDark = Color(0xFF14532D)
val EmeraldOnTertiaryContainerDark = Color(0xFFDCFCE7)
val EmeraldBgDark = Color(0xFF0B1917)
val EmeraldSurfaceDark = Color(0xFF122421)
val EmeraldSurfaceLowDark = Color(0xFF182E2A)
val EmeraldSurfaceContainerDark = Color(0xFF1E3833)
val EmeraldSurfaceHighDark = Color(0xFF274741)
val EmeraldInkDark = Color(0xFFECFDF5)
val EmeraldInkMutedDark = Color(0xFFA3C7BE)
val EmeraldOutlineDark = Color(0xFF4D8A7E)
val EmeraldOutlineVarDark = Color(0xFF26443E)

// =============================================================================
// 3. ROYAL SAFFRON — Temple Saffron-Orange, Burgundy & Warm Cream/Espresso
// =============================================================================
val SaffronPrimaryLight = Color(0xFFC2410C)
val SaffronOnPrimaryLight = Color(0xFFFFFFFF)
val SaffronPrimaryContainerLight = Color(0xFFFFEDD5)
val SaffronOnPrimaryContainerLight = Color(0xFF7C2D12)
val SaffronSecondaryLight = Color(0xFF9F1239)
val SaffronSecondaryContainerLight = Color(0xFFFFE4E6)
val SaffronOnSecondaryContainerLight = Color(0xFF881337)
val SaffronTertiaryLight = Color(0xFFA16207)
val SaffronTertiaryContainerLight = Color(0xFFFEF9C3)
val SaffronOnTertiaryContainerLight = Color(0xFF713F12)
val SaffronBgLight = Color(0xFFFFF8F2)
val SaffronSurfaceLowLight = Color(0xFFFFF3E8)
val SaffronSurfaceContainerLight = Color(0xFFFFEBD9)
val SaffronSurfaceHighLight = Color(0xFFFCE1CA)
val SaffronInkLight = Color(0xFF2B170E)
val SaffronInkMutedLight = Color(0xFF755547)
val SaffronOutlineLight = Color(0xFFE6A984)
val SaffronOutlineVarLight = Color(0xFFF3D5C1)

val SaffronPrimaryDark = Color(0xFFFDBA74)
val SaffronOnPrimaryDark = Color(0xFF431407)
val SaffronPrimaryContainerDark = Color(0xFF9A3412)
val SaffronOnPrimaryContainerDark = Color(0xFFFFEDD5)
val SaffronSecondaryDark = Color(0xFFFDA4AF)
val SaffronOnSecondaryDark = Color(0xFF4C0519)
val SaffronSecondaryContainerDark = Color(0xFF881337)
val SaffronOnSecondaryContainerDark = Color(0xFFFFE4E6)
val SaffronTertiaryDark = Color(0xFFFDE047)
val SaffronOnTertiaryDark = Color(0xFF422006)
val SaffronTertiaryContainerDark = Color(0xFF713F12)
val SaffronOnTertiaryContainerDark = Color(0xFFFEF9C3)
val SaffronBgDark = Color(0xFF1A110D)
val SaffronSurfaceDark = Color(0xFF251913)
val SaffronSurfaceLowDark = Color(0xFF2E2019)
val SaffronSurfaceContainerDark = Color(0xFF392820)
val SaffronSurfaceHighDark = Color(0xFF473329)
val SaffronInkDark = Color(0xFFFFF7ED)
val SaffronInkMutedDark = Color(0xFFD6B5A4)
val SaffronOutlineDark = Color(0xFF9C684E)
val SaffronOutlineVarDark = Color(0xFF4D3428)

// =============================================================================
// 4. OCEANIC TEAL — Lagoon Blue-Teal, Warm Coral & Cool Mist/Abyssal Slate
// =============================================================================
val OceanPrimaryLight = Color(0xFF0369A1)
val OceanOnPrimaryLight = Color(0xFFFFFFFF)
val OceanPrimaryContainerLight = Color(0xFFE0F2FE)
val OceanOnPrimaryContainerLight = Color(0xFF0C4A6E)
val OceanSecondaryLight = Color(0xFFE11D48)
val OceanSecondaryContainerLight = Color(0xFFFFE4E6)
val OceanOnSecondaryContainerLight = Color(0xFF881337)
val OceanTertiaryLight = Color(0xFF0E7490)
val OceanTertiaryContainerLight = Color(0xFFCFFAFE)
val OceanOnTertiaryContainerLight = Color(0xFF164E63)
val OceanBgLight = Color(0xFFF0F9FF)
val OceanSurfaceLowLight = Color(0xFFE9F5FE)
val OceanSurfaceContainerLight = Color(0xFFDFEFFC)
val OceanSurfaceHighLight = Color(0xFFD2E8F8)
val OceanInkLight = Color(0xFF0F2133)
val OceanInkMutedLight = Color(0xFF4B647A)
val OceanOutlineLight = Color(0xFF88BEDB)
val OceanOutlineVarLight = Color(0xFFC6E2F2)

val OceanPrimaryDark = Color(0xFF7DD3FC)
val OceanOnPrimaryDark = Color(0xFF082F49)
val OceanPrimaryContainerDark = Color(0xFF075985)
val OceanOnPrimaryContainerDark = Color(0xFFE0F2FE)
val OceanSecondaryDark = Color(0xFFFDA4AF)
val OceanOnSecondaryDark = Color(0xFF4C0519)
val OceanSecondaryContainerDark = Color(0xFF9F1239)
val OceanOnSecondaryContainerDark = Color(0xFFFFE4E6)
val OceanTertiaryDark = Color(0xFF67E8F9)
val OceanOnTertiaryDark = Color(0xFF083344)
val OceanTertiaryContainerDark = Color(0xFF155E75)
val OceanOnTertiaryContainerDark = Color(0xFFCFFAFE)
val OceanBgDark = Color(0xFF0B1520)
val OceanSurfaceDark = Color(0xFF12202F)
val OceanSurfaceLowDark = Color(0xFF182A3D)
val OceanSurfaceContainerDark = Color(0xFF1E344B)
val OceanSurfaceHighDark = Color(0xFF28435E)
val OceanInkDark = Color(0xFFF0F9FF)
val OceanInkMutedDark = Color(0xFFA6C3DA)
val OceanOutlineDark = Color(0xFF4C7C9E)
val OceanOutlineVarDark = Color(0xFF244059)

// =============================================================================
// 5. BERRY VIOLET — Plum Violet, Rose Gold & Soft Lilac/Midnight Berry
// =============================================================================
val BerryPrimaryLight = Color(0xFF7E22CE)
val BerryOnPrimaryLight = Color(0xFFFFFFFF)
val BerryPrimaryContainerLight = Color(0xFFF3E8FF)
val BerryOnPrimaryContainerLight = Color(0xFF4C1D95)
val BerrySecondaryLight = Color(0xFFBE185D)
val BerrySecondaryContainerLight = Color(0xFFFCE7F3)
val BerryOnSecondaryContainerLight = Color(0xFF831843)
val BerryTertiaryLight = Color(0xFF4338CA)
val BerryTertiaryContainerLight = Color(0xFFE0E7FF)
val BerryOnTertiaryContainerLight = Color(0xFF312E81)
val BerryBgLight = Color(0xFFFAF5FF)
val BerrySurfaceLowLight = Color(0xFFF6EEFE)
val BerrySurfaceContainerLight = Color(0xFFEFE4FC)
val BerrySurfaceHighLight = Color(0xFFE7D7FA)
val BerryInkLight = Color(0xFF231136)
val BerryInkMutedLight = Color(0xFF675080)
val BerryOutlineLight = Color(0xFFC7A4EC)
val BerryOutlineVarLight = Color(0xFFE2CCF9)

val BerryPrimaryDark = Color(0xFFD8B4FE)
val BerryOnPrimaryDark = Color(0xFF3B0764)
val BerryPrimaryContainerDark = Color(0xFF6B21A8)
val BerryOnPrimaryContainerDark = Color(0xFFF3E8FF)
val BerrySecondaryDark = Color(0xFFF9A8D4)
val BerryOnSecondaryDark = Color(0xFF500724)
val BerrySecondaryContainerDark = Color(0xFF9D174D)
val BerryOnSecondaryContainerDark = Color(0xFFFCE7F3)
val BerryTertiaryDark = Color(0xFFA5B4FC)
val BerryOnTertiaryDark = Color(0xFF1E1B4B)
val BerryTertiaryContainerDark = Color(0xFF3730A3)
val BerryOnTertiaryContainerDark = Color(0xFFE0E7FF)
val BerryBgDark = Color(0xFF160D21)
val BerrySurfaceDark = Color(0xFF201430)
val BerrySurfaceLowDark = Color(0xFF291A3D)
val BerrySurfaceContainerDark = Color(0xFF33214C)
val BerrySurfaceHighDark = Color(0xFF402B5E)
val BerryInkDark = Color(0xFFFAF5FF)
val BerryInkMutedDark = Color(0xFFC7B3DC)
val BerryOutlineDark = Color(0xFF8663AB)
val BerryOutlineVarDark = Color(0xFF432E5E)

// Authentic Metallic Podium Medals & Deep Indigo Hero Anchors
val PodiumGold = Color(0xFFC57B00)
val PodiumGoldDeep = Color(0xFFB45309)
val PodiumSilver = Color(0xFF64748B)
val PodiumBronze = Color(0xFFA85520)

val ArenaNavyDeep = Color(0xFF312E81)
val ArenaCobaltDeep = Color(0xFF4338CA)
val TimerUrgentCoral = Color(0xFFFCA5A5)

// Default Indigo-Lavender Pastel Gradient Stops
val PastelLavenderMist = Color(0xFFF3EEFF)
val PastelSkyCloud = Color(0xFFEDF6FF)
val PastelMintWhisper = Color(0xFFEBFCF5)

val HeroIndigoStart = Color(0xFF312E81)
val HeroPeriwinkleMid = Color(0xFF4353C5)
val HeroMintTealEnd = Color(0xFF0F766E)

val SoftLavenderCardStop = Color(0xFFF3EEFF)
val SoftSkyCardStop = Color(0xFFE7F4FF)
val SoftMintCardStop = Color(0xFFE4FBF2)

@Immutable
data class GKLeagueBrushes(
    val screenBackdrop: Brush,
    val heroBanner: Brush,
    val heroPhotoScrim: Brush,
    val softCardWash: Brush,
    val mintAccentWash: Brush,
    val goldChampionBrush: Brush
)

fun defaultLightBrushes(): GKLeagueBrushes = GKLeagueBrushes(
    screenBackdrop = Brush.verticalGradient(
        colors = listOf(PastelLavenderMist, PastelSkyCloud, PastelMintWhisper)
    ),
    heroBanner = Brush.linearGradient(
        colors = listOf(HeroIndigoStart, HeroPeriwinkleMid, HeroMintTealEnd)
    ),
    heroPhotoScrim = Brush.verticalGradient(
        colors = listOf(
            HeroIndigoStart.copy(alpha = 0.54f),
            HeroPeriwinkleMid.copy(alpha = 0.78f),
            HeroIndigoStart.copy(alpha = 0.93f)
        )
    ),
    softCardWash = Brush.linearGradient(
        colors = listOf(SoftLavenderCardStop, SoftSkyCardStop, SoftMintCardStop)
    ),
    mintAccentWash = Brush.linearGradient(
        colors = listOf(Color(0xFFE6F8FF), Color(0xFFE2FBF0))
    ),
    goldChampionBrush = Brush.linearGradient(
        colors = listOf(PodiumGoldDeep, PodiumGold, ChampionshipGold)
    )
)

/**
 * Generates adaptive, high-contrast gradients harmonized to any active Material 3 [ColorScheme]
 * (whether Light, Dark, Curated Palette, or Android 12+ Material You Dynamic Color).
 */
fun buildAdaptiveBrushes(
    colorScheme: ColorScheme,
    darkTheme: Boolean,
    palette: AppColorPalette,
    useDynamicColor: Boolean
): GKLeagueBrushes {
    if (!darkTheme && !useDynamicColor && palette == AppColorPalette.INDIGO_LAVENDER) {
        return defaultLightBrushes()
    }

    val goldBrush = Brush.linearGradient(
        colors = listOf(PodiumGoldDeep, PodiumGold, ChampionshipGold)
    )

    return if (darkTheme) {
        val heroStart = lerp(colorScheme.primaryContainer, Color.Black, 0.22f)
        val heroMid = lerp(colorScheme.secondaryContainer, colorScheme.primaryContainer, 0.45f)
        val heroEnd = lerp(colorScheme.tertiaryContainer, Color.Black, 0.18f)

        GKLeagueBrushes(
            screenBackdrop = Brush.verticalGradient(
                colors = listOf(
                    colorScheme.background,
                    lerp(colorScheme.background, colorScheme.surfaceContainerLow, 0.65f),
                    lerp(colorScheme.background, colorScheme.surfaceContainer, 0.45f)
                )
            ),
            heroBanner = Brush.linearGradient(
                colors = listOf(heroStart, heroMid, heroEnd)
            ),
            heroPhotoScrim = Brush.verticalGradient(
                colors = listOf(
                    heroStart.copy(alpha = 0.58f),
                    heroMid.copy(alpha = 0.80f),
                    colorScheme.background.copy(alpha = 0.95f)
                )
            ),
            softCardWash = Brush.linearGradient(
                colors = listOf(
                    colorScheme.surfaceContainerLow,
                    colorScheme.surfaceContainer,
                    lerp(colorScheme.surfaceContainer, colorScheme.primaryContainer, 0.25f)
                )
            ),
            mintAccentWash = Brush.linearGradient(
                colors = listOf(
                    lerp(colorScheme.surfaceContainer, colorScheme.tertiaryContainer, 0.45f),
                    lerp(colorScheme.surfaceContainerHigh, colorScheme.tertiaryContainer, 0.35f)
                )
            ),
            goldChampionBrush = goldBrush
        )
    } else {
        val heroStart = lerp(colorScheme.primary, Color.Black, 0.14f)
        val heroMid = lerp(colorScheme.primary, colorScheme.secondary, 0.38f)
        val heroEnd = lerp(colorScheme.tertiary, Color.Black, 0.08f)

        GKLeagueBrushes(
            screenBackdrop = Brush.verticalGradient(
                colors = listOf(
                    colorScheme.background,
                    lerp(colorScheme.background, colorScheme.primaryContainer, 0.32f),
                    lerp(colorScheme.background, colorScheme.tertiaryContainer, 0.28f)
                )
            ),
            heroBanner = Brush.linearGradient(
                colors = listOf(heroStart, heroMid, heroEnd)
            ),
            heroPhotoScrim = Brush.verticalGradient(
                colors = listOf(
                    heroStart.copy(alpha = 0.54f),
                    heroMid.copy(alpha = 0.78f),
                    heroStart.copy(alpha = 0.93f)
                )
            ),
            softCardWash = Brush.linearGradient(
                colors = listOf(
                    lerp(colorScheme.surface, colorScheme.primaryContainer, 0.48f),
                    lerp(colorScheme.surface, colorScheme.secondaryContainer, 0.35f),
                    lerp(colorScheme.surface, colorScheme.tertiaryContainer, 0.42f)
                )
            ),
            mintAccentWash = Brush.linearGradient(
                colors = listOf(
                    lerp(colorScheme.surface, colorScheme.secondaryContainer, 0.45f),
                    lerp(colorScheme.surface, colorScheme.tertiaryContainer, 0.52f)
                )
            ),
            goldChampionBrush = goldBrush
        )
    }
}

val LocalGKLeagueBrushes = staticCompositionLocalOf { defaultLightBrushes() }

object PastelGradients {
    /** Adaptive vertical wash for screen backdrops. */
    val ScreenBackdrop: Brush
        @Composable get() = LocalGKLeagueBrushes.current.screenBackdrop

    /** Adaptive high-contrast gradient for hero & summary banners. */
    val HeroBanner: Brush
        @Composable get() = LocalGKLeagueBrushes.current.heroBanner

    /** Translucent theme-harmonized photo scrim preserving white headline contrast. */
    val HeroPhotoScrim: Brush
        @Composable get() = LocalGKLeagueBrushes.current.heroPhotoScrim

    /** Delicate theme-tinted wash for podium containers and spotlight cards. */
    val SoftCardWash: Brush
        @Composable get() = LocalGKLeagueBrushes.current.softCardWash

    /** Theme-harmonized accent wash for practice and bonus cards. */
    val MintAccentWash: Brush
        @Composable get() = LocalGKLeagueBrushes.current.mintAccentWash

    /** Warm metallic gold gradient for #1 Championship podium cards. */
    val GoldChampionBrush: Brush
        @Composable get() = LocalGKLeagueBrushes.current.goldChampionBrush
}

fun palettePreviewSwatches(palette: AppColorPalette, darkTheme: Boolean): Triple<Color, Color, Color> {
    return when (palette) {
        AppColorPalette.INDIGO_LAVENDER -> if (darkTheme) {
            Triple(CobaltLight, GoldLight, EmeraldLight)
        } else {
            Triple(ElectricCobalt, TrophyAmber, VerifiedEmerald)
        }
        AppColorPalette.EMERALD_SCHOLAR -> if (darkTheme) {
            Triple(EmeraldPrimaryDark, EmeraldSecondaryDark, EmeraldTertiaryDark)
        } else {
            Triple(EmeraldPrimaryLight, EmeraldSecondaryLight, EmeraldTertiaryLight)
        }
        AppColorPalette.ROYAL_SAFFRON -> if (darkTheme) {
            Triple(SaffronPrimaryDark, SaffronSecondaryDark, SaffronTertiaryDark)
        } else {
            Triple(SaffronPrimaryLight, SaffronSecondaryLight, SaffronTertiaryLight)
        }
        AppColorPalette.OCEANIC_TEAL -> if (darkTheme) {
            Triple(OceanPrimaryDark, OceanSecondaryDark, OceanTertiaryDark)
        } else {
            Triple(OceanPrimaryLight, OceanSecondaryLight, OceanTertiaryLight)
        }
        AppColorPalette.BERRY_VIOLET -> if (darkTheme) {
            Triple(BerryPrimaryDark, BerrySecondaryDark, BerryTertiaryDark)
        } else {
            Triple(BerryPrimaryLight, BerrySecondaryLight, BerryTertiaryLight)
        }
    }
}
