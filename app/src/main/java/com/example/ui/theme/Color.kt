package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Lavender, Sky Blue & Mint Dream Pastel Palette with Deep Indigo Accents
val BackgroundLight = Color(0xFFF6F3FF)
val SurfaceLight = Color(0xFFFFFFFF)
val DrawerSurfaceLight = Color(0xFFFAF8FF)
val SurfaceContainerLowLight = Color(0xFFF5F2FF)
val SurfaceContainerLight = Color(0xFFEDF5FF)
val SurfaceContainerHighLight = Color(0xFFE3F8F2)
val InkDark = Color(0xFF181A36)
val InkMutedLight = Color(0xFF565C7D)
val OutlineLight = Color(0xFFC4B5FD)
val OutlineVariantLight = Color(0xFFE0DAFA)

// Deep Indigo Primary (Buttons, Active Tabs, Selected Chips, Primary Badges)
val ElectricCobalt = Color(0xFF3730A3)
val OnElectricCobalt = Color(0xFFFFFFFF)
val ElectricCobaltContainer = Color(0xFFEDE9FE)
val OnElectricCobaltContainer = Color(0xFF2E1065)

// Sky Blue Secondary
val TrophyAmber = Color(0xFF0284C7)
val ChampionshipGold = Color(0xFFE09F1F)
val OnTrophyAmber = Color(0xFFFFFFFF)
val TrophyAmberContainer = Color(0xFFE0F2FE)
val OnTrophyAmberContainer = Color(0xFF0C4A6E)

// Fresh Mint Teal Tertiary (Practice Mode, Live Badges, Verified Accents)
val VerifiedEmerald = Color(0xFF0D9488)
val OnVerifiedEmerald = Color(0xFFFFFFFF)
val VerifiedEmeraldContainer = Color(0xFFCCFBF1)
val OnVerifiedEmeraldContainer = Color(0xFF134E4A)

// Semantic Error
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

// Authentic Metallic Podium Medals & Deep Indigo Hero Anchors
val PodiumGold = Color(0xFFC57B00)
val PodiumGoldDeep = Color(0xFFB45309)
val PodiumSilver = Color(0xFF64748B)
val PodiumBronze = Color(0xFFA85520)

val ArenaNavyDeep = Color(0xFF312E81)
val ArenaCobaltDeep = Color(0xFF4338CA)
val TimerUrgentCoral = Color(0xFFFCA5A5)

// Pastel Gradient Stops
val PastelLavenderMist = Color(0xFFF3EEFF)
val PastelSkyCloud = Color(0xFFEDF6FF)
val PastelMintWhisper = Color(0xFFEBFCF5)

val HeroIndigoStart = Color(0xFF312E81)
val HeroPeriwinkleMid = Color(0xFF4353C5)
val HeroMintTealEnd = Color(0xFF0F766E)

val SoftLavenderCardStop = Color(0xFFF3EEFF)
val SoftSkyCardStop = Color(0xFFE7F4FF)
val SoftMintCardStop = Color(0xFFE4FBF2)

object PastelGradients {
    /** Soft pastel vertical wash for screen backdrops (Lavender -> Sky -> Mint). */
    val ScreenBackdrop: Brush = Brush.verticalGradient(
        colors = listOf(
            PastelLavenderMist,
            PastelSkyCloud,
            PastelMintWhisper
        )
    )

    /** Luminous Indigo -> Periwinkle Sky -> Mint Teal gradient for hero & summary banners. */
    val HeroBanner: Brush = Brush.linearGradient(
        colors = listOf(
            HeroIndigoStart,
            HeroPeriwinkleMid,
            HeroMintTealEnd
        )
    )

    /** Translucent pastel-harmonized photo scrim preserving white headline contrast. */
    val HeroPhotoScrim: Brush = Brush.verticalGradient(
        colors = listOf(
            HeroIndigoStart.copy(alpha = 0.54f),
            HeroPeriwinkleMid.copy(alpha = 0.78f),
            HeroIndigoStart.copy(alpha = 0.93f)
        )
    )

    /** Delicate pastel tint wash for podium containers and spotlight cards. */
    val SoftCardWash: Brush = Brush.linearGradient(
        colors = listOf(
            SoftLavenderCardStop,
            SoftSkyCardStop,
            SoftMintCardStop
        )
    )

    /** Fresh sky-to-mint pastel wash for practice and bonus cards. */
    val MintAccentWash: Brush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFE6F8FF),
            Color(0xFFE2FBF0)
        )
    )

    /** Warm metallic gold gradient for #1 Championship podium cards. */
    val GoldChampionBrush: Brush = Brush.linearGradient(
        colors = listOf(
            PodiumGoldDeep,
            PodiumGold,
            ChampionshipGold
        )
    )
}
