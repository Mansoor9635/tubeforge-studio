package com.tubeforge.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val StudioBg = Color(0xFF0B0F19)
val StudioElevated = Color(0xFF111827)
val StudioCard = Color(0xFF161F30)
val StudioInput = Color(0xFF0E1525)
val StudioBorder = Color(0xFF263248)
val StudioText = Color(0xFFF1F5F9)
val StudioMuted = Color(0xFF94A3B8)
val StudioAccent = Color(0xFF38BDF8)
val StudioIndigo = Color(0xFF818CF8)
val StudioSuccess = Color(0xFF34D399)
val StudioWarning = Color(0xFFFBBF24)
val StudioDanger = Color(0xFFF87171)
val StudioInstagram = Color(0xFFE879F9)

private val TubeForgeColorScheme = darkColorScheme(
    primary = StudioAccent,
    onPrimary = Color(0xFF080D1A),
    secondary = StudioIndigo,
    onSecondary = Color(0xFF080D1A),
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
