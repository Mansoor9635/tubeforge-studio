package com.tubeforge.studio.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.ui.theme.LocalReducedMotion
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace

@Composable
private fun rememberSkeletonAlpha(): Float {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) return 0.7f
    val transition = rememberInfiniteTransition(label = "skel")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skelAlpha",
    )
    return alpha
}

@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(StudioRadius.sm),
) {
    val c = LocalStudioColors.current
    val alpha = rememberSkeletonAlpha()
    Box(
        modifier = modifier
            .clip(shape)
            .background(c.surfaceSubtle.copy(alpha = alpha)),
    )
}

/** Matches PreviewSheet layout precisely so zero layout jump occurs when metadata arrives. */
@Composable
fun PreviewSheetSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
    ) {
        SkeletonBlock(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            shape = RoundedCornerShape(StudioRadius.md),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBlock(modifier = Modifier.fillMaxWidth(0.86f).height(20.dp))
            SkeletonBlock(modifier = Modifier.fillMaxWidth(0.45f).height(14.dp))
        }
        SkeletonBlock(
            modifier = Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(StudioRadius.md),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) {
                SkeletonBlock(modifier = Modifier.width(64.dp).height(40.dp))
            }
        }
        SkeletonBlock(
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(StudioRadius.md),
        )
    }
}

@Composable
fun MediaListSkeleton(count: Int = 3, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
    ) {
        repeat(count) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBlock(modifier = Modifier.size(width = 72.dp, height = 52.dp))
                Spacer(Modifier.width(StudioSpace.md))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkeletonBlock(modifier = Modifier.fillMaxWidth(0.76f).height(14.dp))
                    SkeletonBlock(modifier = Modifier.fillMaxWidth(0.45f).height(12.dp))
                }
            }
        }
    }
}

@Composable
fun StatusGridSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
    ) {
        repeat(2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
            ) {
                SkeletonBlock(
                    modifier = Modifier.weight(1f).aspectRatio(0.82f),
                    shape = RoundedCornerShape(StudioRadius.md),
                )
                SkeletonBlock(
                    modifier = Modifier.weight(1f).aspectRatio(0.82f),
                    shape = RoundedCornerShape(StudioRadius.md),
                )
            }
        }
    }
}
