package com.tubeforge.studio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

data class NavTabSpec(
    val tab: AppTab,
    val icon: ImageVector,
    val label: String,
)

/**
 * Floating pill-shaped bottom navigation bar inspired by A2Z Studio:
 * inset from screen edges, elevated dark surface, subtle 1dp border, soft periwinkle-grey active pill.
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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = StudioSpace.base, vertical = StudioSpace.tabBarInset),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = StudioSpace.maxContentWidth)
                .height(StudioSpace.tabBarHeight),
            shape = RoundedCornerShape(StudioRadius.pill),
            color = c.navContainer,
            border = BorderStroke(1.dp, c.border),
            shadowElevation = if (c.isDark) 6.dp else 4.dp,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                val tabWidth = maxWidth / tabs.size.coerceAtLeast(1)
                val pillWidth = (tabWidth - 6.dp).coerceAtLeast(48.dp)
                val targetOffset by animateDpAsState(
                    targetValue = tabWidth * selectedIndex + (tabWidth - pillWidth) / 2,
                    animationSpec = if (reducedMotion) tween(0) else StudioMotion.tabLensSpring(),
                    label = "navPillOffset",
                )

                // Soft rounded active capsule wrapping icon + label
                Box(
                    modifier = Modifier
                        .offset(x = targetOffset)
                        .width(pillWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(StudioRadius.pill))
                        .background(c.accentSoft),
                )

                Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    tabs.forEach { spec ->
                        val isSelected = spec.tab == selectedTab
                        val iconTint by animateColorAsState(
                            targetValue = if (isSelected) c.accent else c.textMuted,
                            animationSpec = tween(StudioMotion.fastMs),
                            label = "tabIconTint",
                        )
                        val labelColor by animateColorAsState(
                            targetValue = if (isSelected) c.textPrimary else c.textMuted,
                            animationSpec = tween(StudioMotion.fastMs),
                            label = "tabLabelTint",
                        )
                        val interaction = remember { MutableInteractionSource() }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(StudioRadius.pill))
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
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(21.dp),
                                )
                                if (spec.tab == AppTab.DOWNLOADS && activeJobsCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 12.dp, y = (-3).dp)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(c.accent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = activeJobsCount.coerceAtMost(9).toString(),
                                            color = c.onAccent,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = spec.label,
                                color = labelColor,
                                fontSize = 11.5.sp,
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
