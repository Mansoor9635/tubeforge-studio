package com.tubeforge.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val StudioBg = Color(0xFF050713)
val StudioElevated = Color(0xCC0D132B)
val StudioCard = Color(0xB8101834)
val StudioCardStrong = Color(0xD60C1229)
val StudioInput = Color(0xC2080D1F)
val StudioBorder = Color(0x3894A3FF)
val StudioBorderGlow = Color(0x6622D3EE)
val StudioText = Color(0xFFF8FAFC)
val StudioMuted = Color(0xFFA5B4CF)
val StudioAccent = Color(0xFF22D3EE)
val StudioIndigo = Color(0xFF818CF8)
val StudioViolet = Color(0xFFA855F7)
val StudioMagenta = Color(0xFFF472B6)
val StudioSuccess = Color(0xFF34D399)
val StudioWarning = Color(0xFFFBBF24)
val StudioDanger = Color(0xFFFB7185)
val StudioYouTube = Color(0xFFFF3B5C)
val StudioInstagram = Color(0xFFE879F9)
val StudioFacebook = Color(0xFF3B82F6)
val StudioWhatsApp = Color(0xFF22C55E)

private val TubeForgeColorScheme = darkColorScheme(
    primary = StudioAccent,
    onPrimary = Color(0xFF050713),
    secondary = StudioViolet,
    onSecondary = Color(0xFFF8FAFC),
    tertiary = StudioMagenta,
    onTertiary = Color(0xFF050713),
    background = StudioBg,
    onBackground = StudioText,
    surface = StudioCard,
    onSurface = StudioText,
    surfaceVariant = StudioElevated,
    onSurfaceVariant = StudioMuted,
    outline = StudioBorder,
    error = StudioDanger,
    onError = Color(0xFF1F0A0A),
)

@Composable
fun TubeForgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TubeForgeColorScheme,
        content = content,
    )
}
