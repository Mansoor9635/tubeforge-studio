package com.tubeforge.studio.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.engine.DevicePerformanceProfile
import com.tubeforge.studio.engine.PerformanceTier

/**
 * Restrained floating-chrome surface tiers.
 * Keeps scrolling crisp at 60/120Hz on budget phones by avoiding heavy blur everywhere.
 */
enum class GlassTier {
    FULL,
    BLUR,
    FALLBACK,
}

@Composable
fun rememberGlassTier(reduceTransparency: Boolean): GlassTier {
    val context = LocalContext.current
    val profile = DevicePerformanceProfile.get(context)
    return remember(reduceTransparency, profile.tier, profile.isPowerSave) {
        if (reduceTransparency || profile.isPowerSave) {
            GlassTier.FALLBACK
        } else {
            when (profile.tier) {
                PerformanceTier.ENTRY_LEVEL -> GlassTier.FALLBACK
                PerformanceTier.MID_RANGE -> GlassTier.BLUR
                PerformanceTier.HIGH_END -> GlassTier.FULL
            }
        }
    }
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

@Immutable
data class StudioColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceSecondary: Color,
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
    val navContainer: Color,
    val scrim: Color,
    val shadowAmbient: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    // Strictly for source recognition only
    val youtube: Color,
    val instagram: Color,
    val facebook: Color,
    val whatsapp: Color,
)

val DarkStudioColors = StudioColors(
    isDark = true,
    canvas = Color(0xFF101114),
    surface = Color(0xFF17191E),
    surfaceSecondary = Color(0xFF20242C),
    surfaceElevated = Color(0xFF262A33),
    surfaceSubtle = Color(0xFF20242C),
    border = Color(0xFF2B2F37),
    borderStrong = Color(0xFF393E49),
    textPrimary = Color(0xFFF4F6FA),
    textSecondary = Color(0xFFA0A5B1),
    textMuted = Color(0xFF747B89),
    accent = Color(0xFF4388F5),
    accentPressed = Color(0xFF3475E5),
    accentSoft = Color(0xFF19263D),
    onAccent = Color.White,
    glassTint = Color(0xEB17191E),
    glassTintStrong = Color(0xFA17191E),
    glassEdgeTop = Color(0x1EFFFFFF),
    glassEdgeBottom = Color(0x0AFFFFFF),
    glassLens = Color(0xFF262A33),
    navContainer = Color(0xFF15171C),
    scrim = Color(0xA608090C),
    shadowAmbient = Color(0x47000000),
    success = Color(0xFF39C77D),
    successSoft = Color(0x1F39C77D),
    warning = Color(0xFFE6B35C),
    warningSoft = Color(0x1FE6B35C),
    danger = Color(0xFFEE6A73),
    dangerSoft = Color(0x1FEE6A73),
    youtube = Color(0xFFFF3B4E),
    instagram = Color(0xFFE1306C),
    facebook = Color(0xFF4388F5),
    whatsapp = Color(0xFF39C77D),
)

val LightStudioColors = StudioColors(
    isDark = false,
    canvas = Color(0xFFF4F6FA),
    surface = Color(0xFFFFFFFF),
    surfaceSecondary = Color(0xFFEEF1F6),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFEBEEF4),
    border = Color(0xFFE0E4EC),
    borderStrong = Color(0xFFCBD2DF),
    textPrimary = Color(0xFF12151C),
    textSecondary = Color(0xFF525A68),
    textMuted = Color(0xFF6F7786),
    accent = Color(0xFF2563EB),
    accentPressed = Color(0xFF1D4ED8),
    accentSoft = Color(0xFFE8F0FE),
    onAccent = Color.White,
    glassTint = Color(0xECFFFFFF),
    glassTintStrong = Color(0xFAFFFFFF),
    glassEdgeTop = Color(0xCCFFFFFF),
    glassEdgeBottom = Color(0x12000000),
    glassLens = Color(0xFFE8F0FE),
    navContainer = Color(0xFFFFFFFF),
    scrim = Color(0x6B0B0D12),
    shadowAmbient = Color(0x14000000),
    success = Color(0xFF15803D),
    successSoft = Color(0xFFE7F6EC),
    warning = Color(0xFFB45309),
    warningSoft = Color(0xFFFEF3DE),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0xFFFDECEC),
    youtube = Color(0xFFE60023),
    instagram = Color(0xFFC13584),
    facebook = Color(0xFF1877F2),
    whatsapp = Color(0xFF16A34A),
)

/** Consistent layout spacing tokens (20dp outer margins, 48dp min touch targets) */
object StudioSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val base = 16.dp
    val screen = 20.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val touchMin = 48.dp
    val topBarHeight = 56.dp
    val tabBarHeight = 68.dp
    val tabBarInset = 0.dp
}

/** Restrained corner radii (16-24dp cards/inputs, crisp nested chips) */
object StudioRadius {
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val sheet = 24.dp
    val pill = 24.dp
}

/** Restrained 150-250ms motion system honoring reduced motion */
object StudioMotion {
    const val fastMs = 150
    const val standardMs = 200
    const val sheetMs = 240

    fun <T> sheetSpring() = tween<T>(
        durationMillis = sheetMs,
        easing = FastOutSlowInEasing,
    )

    fun <T> controlSpring() = tween<T>(
        durationMillis = standardMs,
        easing = FastOutSlowInEasing,
    )

    fun <T> tabLensSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 460f,
    )

    fun <T> morphSpring() = tween<T>(
        durationMillis = standardMs,
        easing = FastOutSlowInEasing,
    )
}
