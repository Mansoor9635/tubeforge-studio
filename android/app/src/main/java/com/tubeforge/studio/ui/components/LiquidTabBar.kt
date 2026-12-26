package com.tubeforge.studio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tubeforge.studio.ui.AppTab
import com.tubeforge.studio.ui.theme.LocalReducedMotion
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioMotion
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import kotlinx.coroutines.delay

data class NavTabSpec(
    val tab: AppTab,
    val icon: ImageVector,
    val label: String,
)

/**
 * Floating frosted liquid-glass bottom pill tab bar with an organic sliding & stretching lens indicator.
 */
@Composable
fun LiquidTabBar(
    tabs: List<NavTabSpec>,
    selectedTab: AppTab,
    activeJobsCount: Int,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val selectedIndex = tabs.indexOfFirst { it.tab == selectedTab }.coerceAtLeast(0)

    // Brief horizontal stretch impulse when moving between tabs
    var stretchTarget by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(selectedIndex, reducedMotion) {
        if (!reducedMotion) {
            stretchTarget = 1.14f
            delay(110)
            stretchTarget = 1f
        }
    }
    val lensScaleX by animateFloatAsState(
        targetValue = stretchTarget,
        animationSpec = StudioMotion.tabLensSpring(),
        label = "lensStretch",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = StudioSpace.tabBarInset, vertical = StudioSpace.sm),
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(StudioSpace.tabBarHeight),
            shape = RoundedCornerShape(StudioRadius.pill),
            blurRadius = 28.dp,
            shadowElevation = 14.dp,
            refractionRim = true,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(horizontal = 5.dp, vertical = 5.dp),
            ) {
                val tabWidth = maxWidth / tabs.size.coerceAtLeast(1)
                val lensOffset by animateDpAsState(
                    targetValue = tabWidth * selectedIndex,
                    animationSpec = if (reducedMotion) tween(0) else StudioMotion.tabLensSpring(),
                    label = "lensOffset",
                )

                // Softly tinted liquid-glass indicator pill (no stacked blur — solid translucent lens)
                Box(
                    modifier = Modifier
                        .offset(x = lensOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .graphicsLayer { scaleX = lensScaleX }
                        .clip(RoundedCornerShape(23.dp))
                        .background(if (c.isDark) Color(0x28FFFFFF) else c.accentSoft),
                )

                Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    tabs.forEach { spec ->
                        val isSelected = spec.tab == selectedTab
                        val iconTint by animateColorAsState(
                            targetValue = if (isSelected) (if (c.isDark) c.textPrimary else c.accent) else c.textSecondary,
                            animationSpec = tween(160),
                            label = "tabIconTint",
                        )
                        val labelColor by animateColorAsState(
                            targetValue = if (isSelected) (if (c.isDark) c.textPrimary else c.accent) else c.textSecondary,
                            animationSpec = tween(160),
                            label = "tabLabelTint",
                        )
                        val interaction = remember { MutableInteractionSource() }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(23.dp))
                                .clickable(interactionSource = interaction, indication = null) {
                                    if (!isSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelect(spec.tab)
                                }
                                .semantics {
                                    selected = isSelected
                                    role = Role.Tab
                                    contentDescription = if (spec.tab == AppTab.DOWNLOADS && activeJobsCount > 0) {
                                        "${spec.label}, $activeJobsCount active"
                                    } else {
                                        spec.label
                                    }
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp),
                                )
                                if (spec.tab == AppTab.DOWNLOADS && activeJobsCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 7.dp, y = (-3).dp)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(c.accent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = activeJobsCount.coerceAtMost(9).toString(),
                                            color = Color.White,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = spec.label,
                                color = labelColor,
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
