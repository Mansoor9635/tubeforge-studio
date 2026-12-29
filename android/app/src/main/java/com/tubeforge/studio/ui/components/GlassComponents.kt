package com.tubeforge.studio.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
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
 * Restrained translucent surface for floating layers (bottom sheets, action bars, overlays).
 * Uses solid elevated surface on fallback/entry-level/reduced-transparency devices
 * so scrolling stays crisp at 60/120Hz without unnecessary blur cost.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(StudioRadius.lg),
    blurRadius: Dp = 18.dp,
    strong: Boolean = false,
    shadowElevation: Dp = 8.dp,
    refractionRim: Boolean = false,
    content: @Composable () -> Unit,
) {
    val c = LocalStudioColors.current
    val tier = LocalGlassTier.current
    val hazeState = LocalHazeState.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val perf = remember(context) { com.tubeforge.studio.engine.DevicePerformanceProfile.get(context) }
    val useRealBlur = hazeState != null && (tier == GlassTier.FULL || tier == GlassTier.BLUR) && perf.glassBlurDp > 0f && !strong
    val adaptiveBlur = if (perf.glassBlurDp > 0f) minOf(blurRadius, perf.glassBlurDp.dp, 18.dp) else 0.dp

    val borderBrush = remember(c.border, c.glassEdgeTop, c.isDark) {
        Brush.verticalGradient(
            listOf(
                if (c.isDark) c.glassEdgeTop else c.borderStrong,
                c.border,
            )
        )
    }

    val baseFill = when {
        useRealBlur -> c.glassTint
        strong -> c.surface
        else -> c.navContainer
    }

    val surfaceModifier = if (useRealBlur) {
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
                elevation = if (c.isDark) shadowElevation.coerceAtMost(8.dp) else shadowElevation.coerceAtMost(4.dp),
                shape = shape,
                ambientColor = c.shadowAmbient,
                spotColor = c.shadowAmbient,
            )
            .clip(shape)
            .then(surfaceModifier)
            .border(width = 1.dp, brush = borderBrush, shape = shape),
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

/** Seamless app top bar aligned with the 20dp grid (no hard bottom divider). */
@Composable
fun StudioTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    showEmblem: Boolean = false,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = LocalStudioColors.current
    val hasSubtitle = !subtitle.isNullOrBlank()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(c.canvas)
            .statusBarsPadding()
            .heightIn(min = StudioSpace.topBarHeight)
            .padding(
                start = if (navigationIcon != null) StudioSpace.sm else StudioSpace.screen,
                end = StudioSpace.sm,
                top = if (hasSubtitle) StudioSpace.md else StudioSpace.sm,
                bottom = StudioSpace.sm,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (navigationIcon != null) {
            navigationIcon()
        }
        if (showEmblem) {
            AppEmblemMark(size = 38.dp)
            Spacer(Modifier.width(StudioSpace.md))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = if (hasSubtitle) Arrangement.spacedBy(3.dp) else Arrangement.Center,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    lineHeight = if (hasSubtitle) 24.sp else 26.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        lineHeight = 16.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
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
            tint = c.onAccent,
            modifier = Modifier.size(size * 0.62f),
        )
    }
}

/** Reusable 44-52dp tinted rounded-square icon badge (A2Z Studio signature motif). */
@Composable
fun TintedIconBox(
    icon: ImageVector,
    tint: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    boxSize: Dp = 46.dp,
    iconSize: Dp = 22.dp,
) {
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(RoundedCornerShape(StudioRadius.iconBox))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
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
    val bg = if (darkOverlay) c.mediaChipBg else c.surfaceSubtle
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
            .padding(horizontal = 12.dp, vertical = 9.dp),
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

/**
 * Shared modal bottom sheet used across Preview, Convert media, Download Details, and Media Details.
 * Handles scrim, swipe-to-dismiss, drag handle, safe areas, keyboard insets, and tablet max width.
 */
@Composable
fun StudioBottomSheetOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    closeContentDescription: String = "Close sheet",
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalStudioColors.current
    val reducedMotion = LocalReducedMotion.current
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(StudioMotion.fastMs)),
            exit = fadeOut(tween(StudioMotion.fastMs)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (reducedMotion) fadeIn(tween(150)) else slideInVertically(StudioMotion.sheetSpring()) { it / 2 } + fadeIn(tween(160)),
            exit = if (reducedMotion) fadeOut(tween(120)) else slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(140)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = StudioSpace.maxContentWidth)
                        .padding(horizontal = StudioSpace.sm, vertical = StudioSpace.sm)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (dragAccum > 140f) onDismiss()
                                    dragAccum = 0f
                                },
                                onDragCancel = { dragAccum = 0f },
                            ) { _, dy -> if (dy > 0) dragAccum += dy }
                        },
                    shape = RoundedCornerShape(StudioRadius.sheet),
                    color = c.surface,
                    border = BorderStroke(1.dp, c.border),
                    shadowElevation = if (c.isDark) 12.dp else 6.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = StudioSpace.screen, vertical = StudioSpace.md),
                        verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                    ) {
                        // Centered drag handle on top, then optional title + close row
                        if (!title.isNullOrBlank()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(StudioSpace.xs),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 36.dp, height = 4.dp)
                                        .clip(CircleShape)
                                        .background(c.borderStrong),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = c.textPrimary,
                                        modifier = Modifier
                                            .weight(1f)
                                            .semantics { heading() },
                                    )
                                    StudioIconButton(
                                        icon = Icons.Rounded.Close,
                                        contentDescription = closeContentDescription,
                                        tint = c.textMuted,
                                        onClick = onDismiss,
                                    )
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(width = 36.dp, height = 4.dp)
                                        .clip(CircleShape)
                                        .background(c.borderStrong),
                                )
                                StudioIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = closeContentDescription,
                                    tint = c.textMuted,
                                    onClick = onDismiss,
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                )
                            }
                        }
                        content()
                    }
                }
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
