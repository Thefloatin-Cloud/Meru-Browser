package com.merubrowser.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.merubrowser.app.R
import com.merubrowser.app.model.AppearanceMode
import com.merubrowser.app.model.MeruAccentPalette

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold)
)

@Immutable
data class MeruExtraColors(
    val bgDeep: Color,
    val bgPanel: Color,
    val bgElevated: Color,
    val bgHover: Color,
    val stroke: Color,
    val muted: Color,
    val accent: Color,
    val accentStrong: Color,
    val onAccent: Color,
    val shieldOn: Color,
    val warning: Color,
    val danger: Color,
    val privateAccent: Color,
    val isDark: Boolean,
    val isPrivate: Boolean
)

val LocalMeruColors = staticCompositionLocalOf {
    MeruAmoledExtra
}

// Graphite Monochrome Dark: Deep Obsidian & Charcoal tonal elevation with crisp silver-white accents
private val MeruAmoledExtra = MeruExtraColors(
    bgDeep = Color(0xFF000000),
    bgPanel = Color(0xFF0E1012),
    bgElevated = Color(0xFF171A1E),
    bgHover = Color(0xFF22262C),
    stroke = Color(0xFF282D34),
    muted = Color(0xFF8D95A0),
    accent = Color(0xFFE4E7EC),
    accentStrong = Color(0xFFC7CDD6),
    onAccent = Color(0xFF0B0D0F),
    shieldOn = Color(0xFFA0A8B3),
    warning = Color(0xFFD99B3D),
    danger = Color(0xFFE05252),
    privateAccent = Color(0xFF9288C9),
    isDark = true,
    isPrivate = false
)

// Meru Private: Pure Obsidian Black + Muted Desaturated Indigo/Violet
private val MeruPrivateExtra = MeruExtraColors(
    bgDeep = Color(0xFF000000),
    bgPanel = Color(0xFF0B0A12),
    bgElevated = Color(0xFF151321),
    bgHover = Color(0xFF1F1C2E),
    stroke = Color(0xFF2B2740),
    muted = Color(0xFF918CA6),
    accent = Color(0xFF9288C9),
    accentStrong = Color(0xFF766BB3),
    onAccent = Color(0xFF0F0D1A),
    shieldOn = Color(0xFFA59EC4),
    warning = Color(0xFFD99B3D),
    danger = Color(0xFFE05252),
    privateAccent = Color(0xFF9288C9),
    isDark = true,
    isPrivate = true
)

// Graphite Monochrome Light: Clean off-white canvas, crisp white cards, deep charcoal accents
private val MeruLightExtra = MeruExtraColors(
    bgDeep = Color(0xFFF3F4F6),
    bgPanel = Color(0xFFFFFFFF),
    bgElevated = Color(0xFFEAECEF),
    bgHover = Color(0xFFDFE3E8),
    stroke = Color(0xFFD4D8DF),
    muted = Color(0xFF555D68),
    accent = Color(0xFF181B20),
    accentStrong = Color(0xFF0F1115),
    onAccent = Color(0xFFFFFFFF),
    shieldOn = Color(0xFF555D68),
    warning = Color(0xFFC2781A),
    danger = Color(0xFFDC2626),
    privateAccent = Color(0xFF62559E),
    isDark = false,
    isPrivate = false
)

private val MeruAmoledColorScheme = darkColorScheme(
    primary = Color(0xFFE4E7EC),
    onPrimary = Color(0xFF0B0D0F),
    primaryContainer = Color(0xFF252930),
    onPrimaryContainer = Color(0xFFF2F4F7),
    secondary = Color(0xFF9AA3AE),
    onSecondary = Color(0xFF0B0D0F),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F4F7),
    surface = Color(0xFF0E1012),
    onSurface = Color(0xFFF2F4F7),
    surfaceVariant = Color(0xFF171A1E),
    onSurfaceVariant = Color(0xFF8D95A0),
    outline = Color(0xFF282D34),
    error = Color(0xFFE05252),
    onError = Color(0xFFFFFFFF)
)

private val MeruPrivateColorScheme = darkColorScheme(
    primary = Color(0xFF9288C9),
    onPrimary = Color(0xFF0F0D1A),
    primaryContainer = Color(0xFF25213B),
    onPrimaryContainer = Color(0xFFE2DEF5),
    secondary = Color(0xFFA59EC4),
    onSecondary = Color(0xFF0F0D1A),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF1F0F6),
    surface = Color(0xFF0B0A12),
    onSurface = Color(0xFFF1F0F6),
    surfaceVariant = Color(0xFF151321),
    onSurfaceVariant = Color(0xFF918CA6),
    outline = Color(0xFF2B2740),
    error = Color(0xFFE05252),
    onError = Color(0xFFFFFFFF)
)

private val MeruLightColorScheme = lightColorScheme(
    primary = Color(0xFF181B20),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E7EC),
    onPrimaryContainer = Color(0xFF111317),
    secondary = Color(0xFF555D68),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF3F4F6),
    onBackground = Color(0xFF111317),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111317),
    surfaceVariant = Color(0xFFEAECEF),
    onSurfaceVariant = Color(0xFF555D68),
    outline = Color(0xFFD4D8DF),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF)
)

/**
 * Shared high-contrast Switch colors that adapt cleanly to both Obsidian Dark
 * (silver-white track + dark obsidian thumb) and Light (charcoal track + crisp white thumb).
 */
@Composable
fun meruSwitchColors(
    checkedTrackColor: Color = LocalMeruColors.current.accent,
    checkedThumbColor: Color = LocalMeruColors.current.onAccent
): SwitchColors {
    val meruColors = LocalMeruColors.current
    return SwitchDefaults.colors(
        checkedThumbColor = checkedThumbColor,
        checkedTrackColor = checkedTrackColor,
        checkedBorderColor = Color.Transparent,
        uncheckedThumbColor = if (meruColors.isDark) Color(0xFF9BA3AE) else Color(0xFF6B7280),
        uncheckedTrackColor = if (meruColors.isDark) meruColors.bgElevated else meruColors.bgElevated,
        uncheckedBorderColor = meruColors.stroke,
        disabledCheckedThumbColor = checkedThumbColor.copy(alpha = 0.55f),
        disabledCheckedTrackColor = checkedTrackColor.copy(alpha = 0.35f),
        disabledUncheckedThumbColor = meruColors.muted.copy(alpha = 0.45f),
        disabledUncheckedTrackColor = meruColors.bgElevated.copy(alpha = 0.5f),
        disabledUncheckedBorderColor = meruColors.stroke.copy(alpha = 0.5f)
    )
}

val MeruTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 48.sp,
        lineHeight = 54.sp,
        letterSpacing = (-1.2).sp
    ),
    displayMedium = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val MeruShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MeruBrowserTheme(
    appearanceMode: AppearanceMode,
    accentPalette: MeruAccentPalette = MeruAccentPalette.GRAPHITE,
    isPrivateMode: Boolean,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when {
        isPrivateMode -> true
        appearanceMode == AppearanceMode.DARK -> true
        appearanceMode == AppearanceMode.LIGHT -> false
        else -> systemDark
    }

    val darkAccent = Color(accentPalette.darkPrimaryHex)
    val darkStrong = Color(accentPalette.darkStrongHex)
    val lightAccent = Color(accentPalette.lightPrimaryHex)
    val lightStrong = Color(accentPalette.lightStrongHex)

    val colorScheme = when {
        isPrivateMode -> MeruPrivateColorScheme
        useDark -> MeruAmoledColorScheme.copy(
            primary = darkAccent,
            onPrimary = Color(0xFF0B0D0F),
            primaryContainer = darkAccent.copy(alpha = 0.16f),
            onPrimaryContainer = darkAccent
        )
        else -> MeruLightColorScheme.copy(
            primary = lightAccent,
            onPrimary = Color.White,
            primaryContainer = lightAccent.copy(alpha = 0.12f),
            onPrimaryContainer = lightStrong
        )
    }

    val extraColors = when {
        isPrivateMode -> MeruPrivateExtra
        useDark -> MeruAmoledExtra.copy(
            accent = darkAccent,
            accentStrong = darkStrong,
            onAccent = Color(0xFF0B0D0F)
        )
        else -> MeruLightExtra.copy(
            accent = lightAccent,
            accentStrong = lightStrong,
            onAccent = Color.White
        )
    }

    CompositionLocalProvider(LocalMeruColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MeruTypography,
            shapes = MeruShapes,
            content = content
        )
    }
}
