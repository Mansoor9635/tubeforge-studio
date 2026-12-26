package com.tubeforge.studio.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Adaptive frosted & liquid glass capability tiers:
 * - Full: Android 13+ (API 33+) with real backdrop blur, specular rim, and subtle refraction on small controls.
 * - Blur: Android 12 (API 31-32) with RenderEffect backdrop blur, adaptive tint, specular rim.
 * - Fallback: Android 8-11, low-RAM devices, or when the user enables "Reduce transparency".
 */
enum class GlassTier {
    FULL,
    BLUR,
    FALLBACK,
}

@Composable
fun rememberGlassTier(reduceTransparency: Boolean): GlassTier {
    val context = LocalContext.current
    return remember(reduceTransparency, context) {
        if (reduceTransparency) {
            GlassTier.FALLBACK
        } else {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val isLowRam = am?.isLowRamDevice == true
            when {
                isLowRam -> GlassTier.FALLBACK
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> GlassTier.FULL
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> GlassTier.BLUR
                else -> GlassTier.FALLBACK
            }
        }
    }
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

@Immutable
data class StudioColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentPressed: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val glassTint: Color,
    val glassTintStrong: Color,
    val glassEdgeTop: Color,
    val glassEdgeBottom: Color,
    val glassLens: Color,
    val scrim: Color,
    val shadowAmbient: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    // Strictly for source-platform recognition marks only
    val youtube: Color,
    val instagram: Color,
    val facebook: Color,
    val whatsapp: Color,
)

val LightStudioColors = StudioColors(
    isDark = false,
    canvas = Color(0xFFF5F6F8),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFAFBFD),
    surfaceSubtle = Color(0xFFECEEF2),
    border = Color(0xFFE5E7EB),
    borderStrong = Color(0xFFD1D5DB),
    textPrimary = Color(0xFF111318),
    textSecondary = Color(0xFF525866),
    textMuted = Color(0xFF747B89),
    accent = Color(0xFF0A66FF),
    accentPressed = Color(0xFF0052D6),
    accentSoft = Color(0xFFEBF3FF),
    onAccent = Color.White,
    glassTint = Color(0xB8FFFFFF),
    glassTintStrong = Color(0xF0FFFFFF),
    glassEdgeTop = Color(0xCCFFFFFF),
    glassEdgeBottom = Color(0x14000000),
    glassLens = Color(0x99EBF3FF),
    scrim = Color(0x660B0D12),
    shadowAmbient = Color(0x14000000),
    success = Color(0xFF15803D),
    successSoft = Color(0xFFE9F7EE),
    warning = Color(0xFFB45309),
    warningSoft = Color(0xFFFEF3E2),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0xFFFEECEB),
    youtube = Color(0xFFFF0033),
    instagram = Color(0xFFE1306C),
    facebook = Color(0xFF1877F2),
    whatsapp = Color(0xFF25D366),
)

val DarkStudioColors = StudioColors(
    isDark = true,
    canvas = Color(0xFF0E0F12),
    surface = Color(0xFF17191E),
    surfaceElevated = Color(0xFF1F2229),
    surfaceSubtle = Color(0xFF23262E),
    border = Color(0xFF262932),
    borderStrong = Color(0xFF353945),
    textPrimary = Color(0xFFF3F4F6),
    textSecondary = Color(0xFF9CA3AF),
    textMuted = Color(0xFF6E7685),
    accent = Color(0xFF3B82F6),
    accentPressed = Color(0xFF2563EB),
    accentSoft = Color(0xFF16233B),
    onAccent = Color.White,
    glassTint = Color(0xAD181B22),
    glassTintStrong = Color(0xF0171A21),
    glassEdgeTop = Color(0x28FFFFFF),
    glassEdgeBottom = Color(0x0DFFFFFF),
    glassLens = Color(0x52FFFFFF),
    scrim = Color(0x99050608),
    shadowAmbient = Color(0x52000000),
    success = Color(0xFF22C55E),
    successSoft = Color(0x2422C55E),
    warning = Color(0xFFF59E0B),
    warningSoft = Color(0x24F59E0B),
    danger = Color(0xFFEF4444),
    dangerSoft = Color(0x24EF4444),
    youtube = Color(0xFFFF2E43),
    instagram = Color(0xFFE1306C),
    facebook = Color(0xFF2F8BFF),
    whatsapp = Color(0xFF25D366),
)

/** 8dp spacing grid tokens */
object StudioSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val base = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val touchMin = 48.dp
    val topBarHeight = 56.dp
    val tabBarHeight = 64.dp
    val tabBarInset = 12.dp
}

/** Continuous rounded corner radii */
object StudioRadius {
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val sheet = 24.dp
    val pill = 28.dp
}

/** Shared spring motion tokens (interruptible, natural damping) */
object StudioMotion {
    fun <T> sheetSpring() = spring<T>(
        dampingRatio = 0.84f,
        stiffness = 400f,
    )

    fun <T> controlSpring() = spring<T>(
        dampingRatio = 0.78f,
        stiffness = 440f,
    )

    fun <T> tabLensSpring() = spring<T>(
        dampingRatio = 0.74f,
        stiffness = 380f,
    )

    fun <T> morphSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = 360f,
    )
}
