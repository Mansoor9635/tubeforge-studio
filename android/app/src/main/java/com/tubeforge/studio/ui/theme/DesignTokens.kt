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
 * Single source of truth for TubeForge's A2Z Studio-inspired visual language.
 * Neutral charcoal surfaces, soft periwinkle-blue accent, muted semantic icon tints.
 */
@Immutable
data class StudioColors(
    val isDark: Boolean,
    val canvas: Color,
    val backgroundElevated: Color,
    val surface: Color,
    val surfaceSecondary: Color,
    val inputBg: Color,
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
    // Muted category icon containers (A2Z Studio style)
    val catDownload: Color,
    val catDownloadBg: Color,
    val catConvert: Color,
    val catConvertBg: Color,
    val catStatus: Color,
    val catStatusBg: Color,
    val catLibrary: Color,
    val catLibraryBg: Color,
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
    canvas = Color(0xFF101114),
    backgroundElevated = Color(0xFF15171C),
    surface = Color(0xFF15171C),
    surfaceSecondary = Color(0xFF1A1E26),
    inputBg = Color(0xFF202532),
    surfaceElevated = Color(0xFF1C2029),
    surfaceSubtle = Color(0xFF1A1E26),
    border = Color(0xFF292D36),
    borderStrong = Color(0xFF353B48),
    textPrimary = Color(0xFFF3F4F8),
    textSecondary = Color(0xFFA1A5B2),
    textMuted = Color(0xFF828896),
    accent = Color(0xFFB1C5FF),
    accentPressed = Color(0xFF9DB5F4),
    accentSoft = Color(0xFF303C55),
    info = Color(0xFFAABEFF),
    onAccent = Color(0xFF14264A),
    catDownload = Color(0xFFB1C5FF),
    catDownloadBg = Color(0xFF1E2A42),
    catConvert = Color(0xFFC5B6F5),
    catConvertBg = Color(0xFF28223C),
    catStatus = Color(0xFF6DD5B8),
    catStatusBg = Color(0xFF18302B),
    catLibrary = Color(0xFFD0D987),
    catLibraryBg = Color(0xFF2B2F1D),
    glassTint = Color(0xEB15171C),
    glassTintStrong = Color(0xFA15171C),
    glassEdgeTop = Color(0x1CFFFFFF),
    glassEdgeBottom = Color(0x0AFFFFFF),
    glassLens = Color(0xFF303C55),
    navContainer = Color(0xFF191D26),
    scrim = Color(0xB808090C),
    shadowAmbient = Color(0x47000000),
    mediaCanvas = Color(0xFF07080A),
    mediaScrimTop = Color(0xD807080A),
    mediaScrimBottom = Color(0xCC0B0D12),
    mediaChipBg = Color(0xBA0B0D12),
    mediaSelectBg = Color(0x940B0D12),
    switchThumbOff = Color(0xFFD1D5DB),
    switchTrackOff = Color(0xFF292D36),
    success = Color(0xFF6DD5B8),
    successSoft = Color(0x216DD5B8),
    warning = Color(0xFFD9D987),
    warningSoft = Color(0x21D9D987),
    danger = Color(0xFFF18496),
    dangerSoft = Color(0x21F18496),
    youtube = Color(0xFFF18496),
    instagram = Color(0xFFE5A1BF),
    facebook = Color(0xFFAABEFF),
    whatsapp = Color(0xFF6DD5B8),
)

val LightStudioColors = StudioColors(
    isDark = false,
    canvas = Color(0xFFF4F5F9),
    backgroundElevated = Color(0xFFFAFBFD),
    surface = Color(0xFFFFFFFF),
    surfaceSecondary = Color(0xFFECEFF6),
    inputBg = Color(0xFFE8ECF5),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFECEFF6),
    border = Color(0xFFDFE3EC),
    borderStrong = Color(0xFFC8CEDC),
    textPrimary = Color(0xFF141720),
    textSecondary = Color(0xFF525868),
    textMuted = Color(0xFF687082),
    accent = Color(0xFF3E5BA9),
    accentPressed = Color(0xFF324A8B),
    accentSoft = Color(0xFFE4EAFE),
    info = Color(0xFF4763AD),
    onAccent = Color.White,
    catDownload = Color(0xFF3E5BA9),
    catDownloadBg = Color(0xFFE4EAFE),
    catConvert = Color(0xFF5E479E),
    catConvertBg = Color(0xFFECE7FC),
    catStatus = Color(0xFF1D7B61),
    catStatusBg = Color(0xFFDFF4ED),
    catLibrary = Color(0xFF5D6C1E),
    catLibraryBg = Color(0xFFEDF2DA),
    glassTint = Color(0xECFFFFFF),
    glassTintStrong = Color(0xFAFFFFFF),
    glassEdgeTop = Color(0xCCFFFFFF),
    glassEdgeBottom = Color(0x14000000),
    glassLens = Color(0xFFE4EAFE),
    navContainer = Color(0xFFFFFFFF),
    scrim = Color(0x700B0D12),
    shadowAmbient = Color(0x14000000),
    mediaCanvas = Color(0xFF07080A),
    mediaScrimTop = Color(0xD807080A),
    mediaScrimBottom = Color(0xCC0B0D12),
    mediaChipBg = Color(0xBA0B0D12),
    mediaSelectBg = Color(0x940B0D12),
    switchThumbOff = Color.White,
    switchTrackOff = Color(0xFFD0D5E0),
    success = Color(0xFF1D7B61),
    successSoft = Color(0xFFDFF4ED),
    warning = Color(0xFF7B6D16),
    warningSoft = Color(0xFFF6F2D6),
    danger = Color(0xFFB93A52),
    dangerSoft = Color(0xFFFBE6EA),
    youtube = Color(0xFFB93A52),
    instagram = Color(0xFF9E3B6E),
    facebook = Color(0xFF3E5BA9),
    whatsapp = Color(0xFF1D7B61),
)

/** Generous spacing scale matching the calm A2Z Studio layout rhythm */
object StudioSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val base = 16.dp
    val screen = 20.dp
    val lg = 20.dp
    val xl = 28.dp
    val xxl = 36.dp
    val touchMin = 48.dp
    val topBarHeight = 58.dp
    val tabBarHeight = 68.dp
    val tabBarInset = 14.dp
    val navClearance = 128.dp
    val maxContentWidth = 680.dp
}

/** Rounded rectangular shape language inspired by A2Z Studio */
object StudioRadius {
    val xs = 8.dp
    val sm = 12.dp
    val iconBox = 14.dp
    val button = 18.dp
    val input = 20.dp
    val md = 22.dp
    val lg = 26.dp
    val sheet = 26.dp
    val pill = 34.dp
}

/** Calm, restrained motion timings */
object StudioMotion {
    const val pressMs = 120
    const val fastMs = 160
    const val standardMs = 200
    const val sheetMs = 250
    const val successMs = 320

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
        stiffness = 440f,
    )

    fun <T> morphSpring() = tween<T>(
        durationMillis = standardMs,
        easing = FastOutSlowInEasing,
    )
}
