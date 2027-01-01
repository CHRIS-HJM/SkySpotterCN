package com.skyspotter.cn.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.skyspotter.cn.model.RarityTier
import com.skyspotter.cn.model.ThemeMode

data class ApplePalette(
    val isDark: Boolean,
    val background: Color,
    val groupedBackground: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceTranslucent: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val switchOn: Color,
    val switchOff: Color,
    val mythic: Color,
    val legendary: Color,
    val epic: Color,
    val rare: Color,
    val common: Color,
    val destructive: Color
) {
    fun colorFor(tier: RarityTier): Color = when (tier) {
        RarityTier.MYTHIC -> mythic
        RarityTier.LEGENDARY -> legendary
        RarityTier.EPIC -> epic
        RarityTier.RARE -> rare
        RarityTier.COMMON -> common
    }
}

val LightApplePalette = ApplePalette(
    isDark = false,
    background = Color(0xFFFFFFFF),
    groupedBackground = Color(0xFFF2F2F7),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceTranslucent = Color(0xEBFFFFFF),
    hairline = Color(0xFFE5E5EA),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0xFF6C6C70),
    textTertiary = Color(0xFFAEAEB2),
    accent = Color(0xFF007AFF),
    switchOn = Color(0xFF34C759),
    switchOff = Color(0xFFE9E9EA),
    mythic = Color(0xFFD70015),
    legendary = Color(0xFFC98A00),
    epic = Color(0xFFAF52DE),
    rare = Color(0xFF007AFF),
    common = Color(0xFFAEAEB2),
    destructive = Color(0xFFFF3B30)
)

val TrueBlackApplePalette = ApplePalette(
    isDark = true,
    background = Color(0xFF000000),
    groupedBackground = Color(0xFF000000),
    surface = Color(0xFF1C1C1E),
    surfaceElevated = Color(0xFF2C2C2E),
    surfaceTranslucent = Color(0xE8141416),
    hairline = Color(0xFF2C2C2E),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF8E8E93),
    textTertiary = Color(0xFF636366),
    accent = Color(0xFF0A84FF),
    switchOn = Color(0xFF30D158),
    switchOff = Color(0xFF39393D),
    mythic = Color(0xFFFF3B30),
    legendary = Color(0xFFFFD60A),
    epic = Color(0xFFBF5AF2),
    rare = Color(0xFF0A84FF),
    common = Color(0xFF636366),
    destructive = Color(0xFFFF453A)
)

val LocalApplePalette = staticCompositionLocalOf { TrueBlackApplePalette }

private val AppleTypography = Typography(
    titleLarge = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun SkySpotterTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (isDark) TrueBlackApplePalette else LightApplePalette
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            background = palette.background,
            surface = palette.surface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            outline = palette.hairline
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.background,
            surface = palette.surface,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            outline = palette.hairline
        )
    }

    CompositionLocalProvider(LocalApplePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppleTypography,
            content = content
        )
    }
}
