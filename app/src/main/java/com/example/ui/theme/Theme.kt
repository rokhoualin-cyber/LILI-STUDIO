package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class LiliPalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primary: Color,
    val primarySoft: Color,
    val primaryMuted: Color,
    val secondary: Color,
    val secondaryLight: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val surfaceGlass: Color,
    val surfaceGlassElevated: Color,
    val surfaceCard: Color,
    val liveBadge: Color = LiveCrimson,
    val successBadge: Color = EmeraldSuccess
)

// Aurora Glass Android TV Palette (symbol names preserved for tests)
val TvPalette = LiliPalette(
    background = MidnightSapphire,
    surface = DeepNavy,
    surfaceVariant = RoyalSapphire,
    primary = ChampagneGold,
    primarySoft = SoftGold,
    primaryMuted = BurnishedGold,
    secondary = SapphireAccent,
    secondaryLight = LuminousBlue,
    borderSubtle = GoldBorderSubtle,
    textPrimary = PureIvory,
    textSecondary = SilverMist,
    surfaceGlass = SurfaceGlass,
    surfaceGlassElevated = SurfaceGlassElevated,
    surfaceCard = SurfaceCardDark
)

fun phonePaletteFor(preset: PhoneColorPreset): LiliPalette = when (preset) {
    PhoneColorPreset.OBSIDIAN_ROSE_GOLD -> LiliPalette(
        background = PhoneObsidian,
        surface = PhonePlumSlate,
        surfaceVariant = PhoneAmethyst,
        primary = PhoneRoseGold,
        primarySoft = PhoneRoseSoft,
        primaryMuted = PhoneCopperMuted,
        secondary = PhoneAccentViolet,
        secondaryLight = PhoneLavenderMist,
        borderSubtle = PhoneRoseBorder,
        textPrimary = PhonePearl,
        textSecondary = PhoneLavenderMist,
        surfaceGlass = PhoneSurfaceGlass,
        surfaceGlassElevated = PhoneSurfaceGlassElevated,
        surfaceCard = PhoneSurfaceCard
    )
    PhoneColorPreset.EMERALD_PLATINUM -> LiliPalette(
        background = PhoneEmeraldNight,
        surface = PhoneEmeraldSlate,
        surfaceVariant = PhoneEmeraldContainer,
        primary = PhonePlatinum,
        primarySoft = PhonePlatinumSoft,
        primaryMuted = Color(0xFF5FE8D2),
        secondary = Color(0xFF38D9E8),
        secondaryLight = PhonePlatinumSoft,
        borderSubtle = PhonePlatinumBorder,
        textPrimary = PureIvory,
        textSecondary = Color(0xFFC8F7EE),
        surfaceGlass = PhoneEmeraldGlass,
        surfaceGlassElevated = PhoneEmeraldGlassElevated,
        surfaceCard = PhoneEmeraldCard
    )
    PhoneColorPreset.CRIMSON_BRONZE -> LiliPalette(
        background = PhoneCrimsonNight,
        surface = PhoneCrimsonSlate,
        surfaceVariant = PhoneCrimsonContainer,
        primary = PhoneBronze,
        primarySoft = PhoneBronzeSoft,
        primaryMuted = Color(0xFFC27848),
        secondary = LiveCrimson,
        secondaryLight = PhoneBronzeSoft,
        borderSubtle = PhoneBronzeBorder,
        textPrimary = PhonePearl,
        textSecondary = Color(0xFFE5C9D2),
        surfaceGlass = PhoneCrimsonGlass,
        surfaceGlassElevated = PhoneCrimsonGlassElevated,
        surfaceCard = PhoneCrimsonCard
    )
}

val LocalLiliPalette = staticCompositionLocalOf { TvPalette }

object LiliTheme {
    val colors: LiliPalette
        @Composable
        get() = LocalLiliPalette.current
}

private val Lili8kDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = MidnightSapphire,
    primaryContainer = RoyalSapphire,
    onPrimaryContainer = SoftGold,
    secondary = SapphireAccent,
    onSecondary = PureIvory,
    secondaryContainer = DeepNavy,
    onSecondaryContainer = LuminousBlue,
    tertiary = LuminousBlue,
    onTertiary = MidnightSapphire,
    background = MidnightSapphire,
    onBackground = PureIvory,
    surface = DeepNavy,
    onSurface = PureIvory,
    surfaceVariant = RoyalSapphire,
    onSurfaceVariant = SilverMist,
    outline = GoldBorderSubtle,
    outlineVariant = ColorTokens.SubtleDivider,
    error = LiveCrimson,
    onError = PureIvory
)

private fun phoneColorScheme(palette: LiliPalette): ColorScheme = darkColorScheme(
    primary = palette.primary,
    onPrimary = palette.background,
    primaryContainer = palette.surfaceVariant,
    onPrimaryContainer = palette.primarySoft,
    secondary = palette.secondary,
    onSecondary = palette.textPrimary,
    secondaryContainer = palette.surface,
    onSecondaryContainer = palette.secondaryLight,
    tertiary = palette.secondaryLight,
    onTertiary = palette.background,
    background = palette.background,
    onBackground = palette.textPrimary,
    surface = palette.surface,
    onSurface = palette.textPrimary,
    surfaceVariant = palette.surfaceVariant,
    onSurfaceVariant = palette.textSecondary,
    outline = palette.borderSubtle,
    outlineVariant = ColorTokens.SubtleDivider,
    error = LiveCrimson,
    onError = PureIvory
)

object ColorTokens {
    val SubtleDivider = Color(0x269FF3E4)
}

val Lili8kShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun Lili8kTheme(
    deviceType: LiliDeviceType = LiliDeviceType.ANDROID_TV,
    phoneColorPreset: PhoneColorPreset = PhoneColorPreset.OBSIDIAN_ROSE_GOLD,
    content: @Composable () -> Unit
) {
    val palette = if (deviceType == LiliDeviceType.PHONE) {
        phonePaletteFor(phoneColorPreset)
    } else {
        TvPalette
    }

    val colorScheme = if (deviceType == LiliDeviceType.PHONE) {
        phoneColorScheme(palette)
    } else {
        Lili8kDarkColorScheme
    }

    CompositionLocalProvider(
        LocalLiliDeviceType provides deviceType,
        LocalLiliPalette provides palette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Lili8kShapes,
            content = content
        )
    }
}
