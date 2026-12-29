package com.tubeforge.studio.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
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
 * Adaptive surface fidelity tiers so scrolling stays smooth on all Android devices.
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

/**
 * Single source of truth for all TubeForge colors.
 * Individual screens must never hardcode hex Color(0x...) values.
 */
@Immutable
data class StudioColors(
    val isDark: Boolean,
    val canvas: Color,
    val backgroundElevated: Color,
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
    val info: Color,
    val onAccent: Color,
    val glassTint: Color,
    val glassTintStrong: Color,
    val glassEdgeTop: Color,
    val glassEdgeBottom: Color,
    val glassLens: Color,
    val navContainer: Color,
    val scrim: Color,
    val shadowAmbient: Color,
    // Semantic overlay & media viewer tokens
    val mediaCanvas: Color,
    val mediaScrimTop: Color,
    val mediaScrimBottom: Color,
    val mediaChipBg: Color,
    val mediaSelectBg: Color,
    val switchThumbOff: Color,
    val switchTrackOff: Color,
    // Status colors
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    // Platform recognition only
    val youtube: Color,
    val instagram: Color,
    val facebook: Color,
    val whatsapp: Color,
)

val DarkStudioColors = StudioColors(
    isDark = true,
    canvas = Color(0xFF101216),
    backgroundElevated = Color(0xFF15181E),
    surface = Color(0xFF191D24),
    surfaceSecondary = Color(0xFF20252D),
    surfaceElevated = Color(0xFF242B35),
    surfaceSubtle = Color(0xFF20252D),
    border = Color(0xFF2B3039),
    borderStrong = Color(0xFF3A4350),
    textPrimary = Color(0xFFF5F7FC),
    textSecondary = Color(0xFFA1A7B3),
    textMuted = Color(0xFF858D9B),
    accent = Color(0xFF4385EF),
    accentPressed = Color(0xFF3474DC),
    accentSoft = Color(0xFF182C4D),
    info = Color(0xFF65A2F5),
    onAccent = Color.White,
    glassTint = Color(0xEB191D24),
    glassTintStrong = Color(0xFA191D24),
    glassEdgeTop = Color(0x1EFFFFFF),
    glassEdgeBottom = Color(0x0AFFFFFF),
    glassLens = Color(0xFF242B35),
    navContainer = Color(0xFF15181E),
    scrim = Color(0xB308090C),
    shadowAmbient = Color(0x47000000),
    mediaCanvas = Color(0xFF07080A),
    mediaScrimTop = Color(0xD807080A),
    mediaScrimBottom = Color(0xCC0B0D12),
    mediaChipBg = Color(0xBA0B0D12),
    mediaSelectBg = Color(0x940B0D12),
    switchThumbOff = Color(0xFFD1D5DB),
    switchTrackOff = Color(0xFF2B3039),
    success = Color(0xFF35C58A),
    successSoft = Color(0x2135C58A),
    warning = Color(0xFFF5B642),
    warningSoft = Color(0x21F5B642),
    danger = Color(0xFFF26B75),
    dangerSoft = Color(0x21F26B75),
    youtube = Color(0xFFFF4557),
    instagram = Color(0xFFE4407A),
    facebook = Color(0xFF4C8DF6),
    whatsapp = Color(0xFF35C58A),
)

val LightStudioColors = StudioColors(
    isDark = false,
    canvas = Color(0xFFF3F5F9),
    backgroundElevated = Color(0xFFFAFBFD),
    surface = Color(0xFFFFFFFF),
    surfaceSecondary = Color(0xFFECEFF5),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFE8ECF3),
    border = Color(0xFFDDE2EB),
    borderStrong = Color(0xFFC5CCD9),
    textPrimary = Color(0xFF12161E),
    textSecondary = Color(0xFF4E5665),
    textMuted = Color(0xFF646D7E),
    accent = Color(0xFF2563EB),
    accentPressed = Color(0xFF1D4ED8),
    accentSoft = Color(0xFFE7EFFD),
    info = Color(0xFF2563EB),
    onAccent = Color.White,
    glassTint = Color(0xECFFFFFF),
    glassTintStrong = Color(0xFAFFFFFF),
    glassEdgeTop = Color(0xCCFFFFFF),
    glassEdgeBottom = Color(0x14000000),
    glassLens = Color(0xFFE7EFFD),
    navContainer = Color(0xFFFFFFFF),
    scrim = Color(0x700B0D12),
    shadowAmbient = Color(0x14000000),
    mediaCanvas = Color(0xFF07080A),
    mediaScrimTop = Color(0xD807080A),
    mediaScrimBottom = Color(0xCC0B0D12),
    mediaChipBg = Color(0xBA0B0D12),
    mediaSelectBg = Color(0x940B0D12),
    switchThumbOff = Color.White,
    switchTrackOff = Color(0xFFD2D8E2),
    success = Color(0xFF15803D),
    successSoft = Color(0xFFE6F6EC),
    warning = Color(0xFFB45309),
    warningSoft = Color(0xFFFEF3DC),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0xFFFDECEC),
    youtube = Color(0xFFE60023),
    instagram = Color(0xFFC13584),
    facebook = Color(0xFF1877F2),
    whatsapp = Color(0xFF15803D),
)

/** Consistent 4dp-grid spacing scale with responsive max content width */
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
    val maxContentWidth = 680.dp
}

/** Semantic shape hierarchy communicating component function */
object StudioRadius {
    val xs = 8.dp
    val sm = 12.dp
    val input = 16.dp
    val md = 18.dp
    val lg = 22.dp
    val sheet = 26.dp
    val pill = 26.dp
}

/** Restrained, physically plausible motion timings */
object StudioMotion {
    const val pressMs = 110
    const val fastMs = 150
    const val standardMs = 210
    const val sheetMs = 260
    const val successMs = 360

    fun <T> sheetSpring() = tween<T>(
        durationMillis = sheetMs,
        easing = FastOutSlowInEasing,
    )

    fun <T> controlSpring() = tween<T>(
        durationMillis = standardMs,
        easing = FastOutSlowInEasing,
    )

    fun <T> pressSpring() = tween<T>(
        durationMillis = pressMs,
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
