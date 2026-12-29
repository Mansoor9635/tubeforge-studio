package com.tubeforge.studio.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tubeforge.studio.ui.theme.LocalReducedMotion
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioMotion
import com.tubeforge.studio.ui.theme.StudioRadius
import kotlin.math.roundToInt

enum class DownloadButtonPhase {
    IDLE,
    PROGRESS,
    DONE,
}

/**
 * Primary Download button that fluidly morphs:
 * Full-width pill ("Download · 1080p") -> Circular progress ring -> Checkmark.
 */
@Composable
fun MorphDownloadButton(
    label: String,
    phase: DownloadButtonPhase,
    progress: Float,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current

    LaunchedEffect(phase) {
        if (phase == DownloadButtonPhase.DONE) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val containerColor by animateColorAsState(
        targetValue = when {
            phase == DownloadButtonPhase.DONE -> c.success
            phase == DownloadButtonPhase.PROGRESS -> c.accentSoft
            !enabled -> c.surfaceSubtle
            else -> c.accent
        },
        animationSpec = tween(220),
        label = "morphColor",
    )
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = StudioMotion.controlSpring(),
        label = "morphProg",
    )

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val targetWidth = if (phase == DownloadButtonPhase.IDLE) maxWidth else 54.dp
        val width by animateDpAsState(
            targetValue = targetWidth,
            animationSpec = if (reducedMotion) tween(0) else StudioMotion.morphSpring(),
            label = "morphWidth",
        )
        val corner by animateDpAsState(
            targetValue = if (phase == DownloadButtonPhase.IDLE) StudioRadius.md else 27.dp,
            animationSpec = if (reducedMotion) tween(0) else StudioMotion.morphSpring(),
            label = "morphCorner",
        )

        Box(
            modifier = Modifier
                .width(width)
                .height(52.dp)
                .clip(RoundedCornerShape(corner))
                .background(containerColor)
                .clickable(enabled = enabled && phase == DownloadButtonPhase.IDLE) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
                .semantics {
                    role = Role.Button
                    contentDescription = when (phase) {
                        DownloadButtonPhase.IDLE -> label
                        DownloadButtonPhase.PROGRESS -> "Downloading ${(smoothProgress * 100).roundToInt()} percent"
                        DownloadButtonPhase.DONE -> "Download complete"
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = phase,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(120)) togetherWith fadeOut(tween(100))
                    } else {
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.78f))
                            .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.78f))
                    }
                },
                label = "morphContent",
            ) { p ->
                when (p) {
                    DownloadButtonPhase.IDLE -> Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (enabled) c.onAccent else c.textMuted,
                        maxLines = 1,
                    )

                    DownloadButtonPhase.PROGRESS -> Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { smoothProgress.coerceAtLeast(0.05f) },
                            color = c.accent,
                            trackColor = c.accent.copy(alpha = 0.2f),
                            strokeWidth = 3.5.dp,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "${(smoothProgress * 100).roundToInt()}%",
                            color = c.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    DownloadButtonPhase.DONE -> Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Download complete",
                        tint = c.onAccent,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}
