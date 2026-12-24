package com.tubeforge.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val StudioBg = Color(0xFF060916)
val StudioElevated = Color(0xEB0B1126)
val StudioCard = Color(0xEB101833)
val StudioCardStrong = Color(0xF50E152E)
val StudioInput = Color(0xF20A1024)
val StudioBorder = Color(0x528EA4FF)
val StudioBorderGlow = Color(0x9922D3EE)
val StudioText = Color(0xFFFFFFFF)
val StudioTextSecondary = Color(0xFFE2E8F5)
val StudioMuted = Color(0xFFBBC7E0)
val StudioAccent = Color(0xFF38E1F8)
val StudioIndigo = Color(0xFF939DFB)
val StudioViolet = Color(0xFFBC7BFF)
val StudioMagenta = Color(0xFFFF7DC4)
val StudioSuccess = Color(0xFF4ADE80)
val StudioWarning = Color(0xFFFCD34D)
val StudioDanger = Color(0xFFFF7A90)
val StudioYouTube = Color(0xFFFF5573)
val StudioInstagram = Color(0xFFF093FB)
val StudioFacebook = Color(0xFF60A5FA)
val StudioWhatsApp = Color(0xFF4ADE80)

private val TubeForgeColorScheme = darkColorScheme(
    primary = StudioAccent,
    onPrimary = Color(0xFF04101B),
    primaryContainer = Color(0xFF10324B),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = StudioViolet,
    onSecondary = Color(0xFF160728),
    secondaryContainer = Color(0xFF2E1B4D),
    onSecondaryContainer = Color(0xFFF3E8FF),
    tertiary = StudioMagenta,
    onTertiary = Color(0xFF240618),
    background = StudioBg,
    onBackground = StudioText,
    surface = StudioCard,
    onSurface = StudioText,
    surfaceVariant = Color(0xFF16203E),
    onSurfaceVariant = StudioTextSecondary,
    outline = StudioBorder,
    outlineVariant = Color(0x338EA4FF),
    error = StudioDanger,
    onError = Color(0xFF24060B),
)

private val DisplayFont = FontFamily.SansSerif

private val TubeForgeTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp,
        color = StudioText,
    ),
    titleLarge = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.3).sp,
        color = StudioText,
    ),
    titleMedium = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 17.5.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.15).sp,
        color = StudioText,
    ),
    titleSmall = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
        color = StudioText,
    ),
    bodyLarge = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.5.sp,
        lineHeight = 22.sp,
        color = StudioText,
    ),
    bodyMedium = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = StudioTextSecondary,
    ),
    bodySmall = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = StudioMuted,
    ),
    labelLarge = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
        color = StudioText,
    ),
    labelMedium = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.15.sp,
        color = StudioTextSecondary,
    ),
    labelSmall = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight.Bold,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp,
        color = StudioTextSecondary,
    ),
)

@Composable
fun studioTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = StudioText,
    unfocusedTextColor = StudioText,
    disabledTextColor = StudioMuted,
    focusedContainerColor = StudioInput,
    unfocusedContainerColor = StudioInput,
    disabledContainerColor = StudioInput.copy(alpha = 0.6f),
    focusedBorderColor = StudioAccent,
    unfocusedBorderColor = StudioBorder,
    focusedLabelColor = StudioAccent,
    unfocusedLabelColor = StudioTextSecondary,
    focusedPlaceholderColor = StudioMuted.copy(alpha = 0.85f),
    unfocusedPlaceholderColor = StudioMuted.copy(alpha = 0.78f),
    cursorColor = StudioAccent,
    focusedTrailingIconColor = StudioAccent,
    unfocusedTrailingIconColor = StudioTextSecondary,
)

@Composable
fun TubeForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TubeForgeColorScheme,
        typography = TubeForgeTypography,
        content = content,
    )
}
