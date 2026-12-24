package com.tubeforge.studio.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class StudioColors(
    val isDark: Boolean,
    val bg: Color,
    val chrome: Color,
    val surface: Color,
    val surfaceHover: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val textSecondary: Color,
    val muted: Color,
    val accent: Color,
    val accentSoft: Color,
    val indigo: Color,
    val indigoSoft: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val danger: Color,
    val dangerSoft: Color,
    val youtube: Color,
    val instagram: Color,
    val facebook: Color,
    val whatsapp: Color,
)

private val DarkStudioColors = StudioColors(
    isDark = true,
    bg = Color(0xFF111114),
    chrome = Color(0xFF0C0C0F),
    surface = Color(0xFF18181D),
    surfaceHover = Color(0xFF212128),
    border = Color(0xFF2A2A33),
    borderStrong = Color(0xFF3A3A46),
    text = Color(0xFFF4F4F6),
    textSecondary = Color(0xFFC0C0CE),
    muted = Color(0xFF8E8EA0),
    accent = Color(0xFFFF5A36),
    accentSoft = Color(0x26FF5A36),
    indigo = Color(0xFF5E6AD2),
    indigoSoft = Color(0x295E6AD2),
    success = Color(0xFF22C55E),
    successSoft = Color(0x2422C55E),
    warning = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444),
    dangerSoft = Color(0x24EF4444),
    youtube = Color(0xFFFF2E43),
    instagram = Color(0xFFE1306C),
    facebook = Color(0xFF1877F2),
    whatsapp = Color(0xFF22C55E),
)

private val LightStudioColors = StudioColors(
    isDark = false,
    bg = Color(0xFFF6F6F4),
    chrome = Color(0xFFEEEDE9),
    surface = Color(0xFFFFFFFF),
    surfaceHover = Color(0xFFF1F0EC),
    border = Color(0xFFE1DFD8),
    borderStrong = Color(0xFFCBC8BE),
    text = Color(0xFF141417),
    textSecondary = Color(0xFF43434E),
    muted = Color(0xFF6A6A76),
    accent = Color(0xFFE84A27),
    accentSoft = Color(0x1EE84A27),
    indigo = Color(0xFF4C57BD),
    indigoSoft = Color(0x1F4C57BD),
    success = Color(0xFF16A34A),
    successSoft = Color(0x1E16A34A),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0x1EDC2626),
    youtube = Color(0xFFE01E37),
    instagram = Color(0xFFC13584),
    facebook = Color(0xFF1877F2),
    whatsapp = Color(0xFF16A34A),
)

val LocalStudioColors = staticCompositionLocalOf { DarkStudioColors }

// Compatibility aliases (used inside theme-aware composables or defaults)
val StudioBg = DarkStudioColors.bg
val StudioElevated = DarkStudioColors.chrome
val StudioCard = DarkStudioColors.surface
val StudioInput = DarkStudioColors.chrome
val StudioBorder = DarkStudioColors.border
val StudioText = DarkStudioColors.text
val StudioTextSecondary = DarkStudioColors.textSecondary
val StudioMuted = DarkStudioColors.muted
val StudioAccent = DarkStudioColors.accent
val StudioIndigo = DarkStudioColors.indigo
val StudioSuccess = DarkStudioColors.success
val StudioWarning = DarkStudioColors.warning
val StudioDanger = DarkStudioColors.danger
val StudioYouTube = DarkStudioColors.youtube
val StudioInstagram = DarkStudioColors.instagram
val StudioFacebook = DarkStudioColors.facebook
val StudioWhatsApp = DarkStudioColors.whatsapp

private fun buildTypography(c: StudioColors) = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
        color = c.text,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
        color = c.text,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp,
        color = c.text,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        color = c.text,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = c.text,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = c.textSecondary,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        color = c.muted,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        color = c.text,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        color = c.textSecondary,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        lineHeight = 14.sp,
        color = c.textSecondary,
    ),
)

@Composable
fun studioTextFieldColors(): TextFieldColors {
    val c = LocalStudioColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.text,
        unfocusedTextColor = c.text,
        disabledTextColor = c.muted,
        focusedContainerColor = c.chrome,
        unfocusedContainerColor = c.chrome,
        disabledContainerColor = c.chrome.copy(alpha = 0.6f),
        focusedBorderColor = c.accent,
        unfocusedBorderColor = c.border,
        focusedLabelColor = c.accent,
        unfocusedLabelColor = c.muted,
        focusedPlaceholderColor = c.muted,
        unfocusedPlaceholderColor = c.muted,
        cursorColor = c.accent,
        focusedTrailingIconColor = c.accent,
        unfocusedTrailingIconColor = c.muted,
    )
}

@Composable
fun TubeForgeTheme(
    themeMode: String = "dark",
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    val colors = if (useDark) DarkStudioColors else LightStudioColors
    val scheme = if (useDark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = Color.White,
            primaryContainer = colors.accentSoft,
            onPrimaryContainer = colors.accent,
            secondary = colors.indigo,
            onSecondary = Color.White,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.surface,
            onSurface = colors.text,
            surfaceVariant = colors.surfaceHover,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            error = colors.danger,
            onError = Color.White,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = Color.White,
            primaryContainer = colors.accentSoft,
            onPrimaryContainer = colors.accent,
            secondary = colors.indigo,
            onSecondary = Color.White,
            background = colors.bg,
            onBackground = colors.text,
            surface = colors.surface,
            onSurface = colors.text,
            surfaceVariant = colors.surfaceHover,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.border,
            error = colors.danger,
            onError = Color.White,
        )
    }

    CompositionLocalProvider(LocalStudioColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = buildTypography(colors),
            content = content,
        )
    }
}
