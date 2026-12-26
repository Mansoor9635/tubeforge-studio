package com.tubeforge.studio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tubeforge.studio.ui.theme.GlassTier
import com.tubeforge.studio.ui.theme.LocalGlassTier
import com.tubeforge.studio.ui.theme.LocalHazeState
import com.tubeforge.studio.ui.theme.LocalReducedMotion
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioMotion
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Floating frosted & liquid glass container.
 * Strictly for floating layers (top bar, bottom tab bar, sheets, menus, mini progress).
 * Never stack glass on glass; use StudioCard inside floating sheets.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(StudioRadius.pill),
    blurRadius: Dp = 24.dp,
    strong: Boolean = false,
    shadowElevation: Dp = 12.dp,
    refractionRim: Boolean = false,
    content: @Composable () -> Unit,
) {
    val c = LocalStudioColors.current
    val tier = LocalGlassTier.current
    val hazeState = LocalHazeState.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val perf = remember(context) { com.tubeforge.studio.engine.DevicePerformanceProfile.get(context) }
    val useRealBlur = hazeState != null && (tier == GlassTier.FULL || tier == GlassTier.BLUR) && perf.glassBlurDp > 0f
    val adaptiveBlur = if (perf.glassBlurDp > 0f) minOf(blurRadius, perf.glassBlurDp.dp) else 0.dp

    val rimBrush = remember(c.glassEdgeTop, c.glassEdgeBottom, refractionRim, tier) {
        if (refractionRim && tier == GlassTier.FULL) {
            Brush.linearGradient(
                listOf(
                    c.glassEdgeTop,
                    c.accent.copy(alpha = 0.22f),
                    c.glassEdgeBottom,
                    c.glassEdgeTop.copy(alpha = 0.55f),
                )
            )
        } else {
            Brush.verticalGradient(listOf(c.glassEdgeTop, c.glassEdgeBottom))
        }
    }

    val baseFill = if (useRealBlur) {
        if (strong) c.glassTintStrong.copy(alpha = if (c.isDark) 0.84f else 0.88f) else c.glassTint
    } else if (strong) {
        c.surface
    } else {
        c.glassTintStrong
    }

    val blurredModifier = if (useRealBlur) {
        Modifier.hazeEffect(state = hazeState!!) {
            this.blurRadius = adaptiveBlur
            this.backgroundColor = c.canvas
            this.tints = listOf(HazeTint(baseFill))
        }
    } else {
        Modifier.background(baseFill)
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = c.shadowAmbient,
                spotColor = c.shadowAmbient,
            )
            .clip(shape)
            .then(blurredModifier)
            .border(width = 1.dp, brush = rimBrush, shape = shape),
    ) {
        content()
    }
}

/** Solid non-glass surface card for lists, groups, and content inside floating sheets. */
@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(StudioRadius.md),
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val c = LocalStudioColors.current
    val fill = if (elevated) c.surfaceElevated else c.surface
    if (onClick != null) {
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val reducedMotion = LocalReducedMotion.current
        val scale by animateFloatAsState(
            targetValue = if (pressed && !reducedMotion) 0.985f else 1f,
            animationSpec = StudioMotion.controlSpring(),
            label = "cardPress",
        )
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
            shape = shape,
            color = if (pressed) c.surfaceElevated else fill,
            border = BorderStroke(1.dp, c.border),
        ) { content() }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = fill,
            border = BorderStroke(1.dp, c.border),
        ) { content() }
    }
}

/** Compact restrained status/source pill. */
@Composable
fun StatusBadge(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier,
    softFill: Color = tint.copy(alpha = 0.14f),
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(StudioRadius.xs))
            .background(softFill)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Clean floating frosted top bar sitting over scrollable content. */
@Composable
fun StudioTopBar(
    title: String,
    modifier: Modifier = Modifier,
    showEmblem: Boolean = false,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = LocalStudioColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to c.canvas,
                    0.5f to c.canvas,
                    0.82f to c.canvas.copy(alpha = 0.72f),
                    1f to Color.Transparent,
                )
            ),
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = StudioSpace.base, vertical = StudioSpace.sm),
            shape = RoundedCornerShape(StudioRadius.lg),
            blurRadius = 22.dp,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(StudioSpace.topBarHeight)
                    .padding(horizontal = StudioSpace.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (navigationIcon != null) {
                    navigationIcon()
                } else {
                    Spacer(Modifier.width(StudioSpace.sm))
                }
                if (showEmblem) {
                    AppEmblemMark(size = 28.dp)
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                actions()
            }
        }
    }
}

@Composable
fun AppEmblemMark(
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(c.accent),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.65f),
        )
    }
}

/** Crisp custom single-hue or subtle brand chip for platform identification only. */
@Composable
fun PlatformTag(
    platform: String,
    modifier: Modifier = Modifier,
    darkOverlay: Boolean = false,
) {
    val c = LocalStudioColors.current
    val (label, dotColor) = when (platform.lowercase()) {
        "youtube" -> "YouTube" to c.youtube
        "instagram" -> "Instagram" to c.instagram
        "facebook" -> "Facebook" to c.facebook
        "whatsapp" -> "WhatsApp" to c.whatsapp
        else -> platform.replaceFirstChar { it.uppercase() }.ifBlank { "Web" } to c.accent
    }
    val bg = if (darkOverlay) Color(0xB80B0D12) else c.surfaceSubtle
    val fg = if (darkOverlay) Color.White else c.textPrimary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(StudioRadius.xs))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (platform.lowercase() in setOf("youtube", "instagram", "facebook", "whatsapp")) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = label,
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** Brand-consistent selection chip (replaces mauve default Material FilterChip). */
@Composable
fun StudioChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = LocalStudioColors.current
    val haptic = LocalHapticFeedback.current
    val bg by animateColorAsState(
        targetValue = if (selected) c.accentSoft else c.surface,
        animationSpec = tween(160),
        label = "chipBg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) c.accent else c.border,
        animationSpec = tween(160),
        label = "chipBorder",
    )
    val fg by animateColorAsState(
        targetValue = when {
            !enabled -> c.textMuted
            selected -> c.accent
            else -> c.textSecondary
        },
        animationSpec = tween(160),
        label = "chipFg",
    )

    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(StudioRadius.sm))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(StudioRadius.sm))
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .semantics {
                this.selected = selected
                this.role = Role.RadioButton
            }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** Animated sliding segmented control (e.g., Video | Audio, Light | Dark | System). */
@Composable
fun StudioSegmentedControl(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabledKeys: Set<String> = options.map { it.first }.toSet(),
) {
    val c = LocalStudioColors.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val selectedIndex = options.indexOfFirst { it.first == selectedKey }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(StudioRadius.md))
            .background(c.surfaceSubtle)
            .padding(4.dp),
    ) {
        val segWidth = maxWidth / options.size.coerceAtLeast(1)
        val thumbOffset by animateDpAsState(
            targetValue = segWidth * selectedIndex,
            animationSpec = if (reducedMotion) tween(0) else StudioMotion.tabLensSpring(),
            label = "segOffset",
        )
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segWidth)
                .fillMaxHeight()
                .shadow(2.dp, RoundedCornerShape(StudioRadius.sm), ambientColor = c.shadowAmbient, spotColor = c.shadowAmbient)
                .clip(RoundedCornerShape(StudioRadius.sm))
                .background(c.surface),
        )
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            options.forEach { (key, label) ->
                val isSelected = key == selectedKey
                val isEnabled = key in enabledKeys
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(StudioRadius.sm))
                        .clickable(enabled = isEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(key)
                        }
                        .semantics {
                            selected = isSelected
                            role = Role.Tab
                            contentDescription = label
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = when {
                            !isEnabled -> c.textMuted.copy(alpha = 0.55f)
                            isSelected -> c.textPrimary
                            else -> c.textSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Tactile 48dp minimum icon button with subtle feedback. */
@Composable
fun StudioIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalStudioColors.current.textSecondary,
    enabled: Boolean = true,
) {
    val c = LocalStudioColors.current
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .size(StudioSpace.touchMin)
            .clip(CircleShape)
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else c.textMuted.copy(alpha = 0.4f),
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Section header inside scrollable screens. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = LocalStudioColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = c.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        if (actionLabel != null && onAction != null) {
            Box(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(StudioRadius.xs))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = c.accent,
                )
            }
        }
    }
}

/** Subtle thin progress bar with NO Material 3 stop-indicator dot. */
@Composable
fun SlimProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = LocalStudioColors.current.accent,
    trackColor: Color = LocalStudioColors.current.surfaceSubtle,
    height: Dp = 4.dp,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
