package com.tubeforge.studio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.tubeforge.studio.ui.theme.StudioSpace

data class NavTabSpec(
    val tab: AppTab,
    val icon: ImageVector,
    val label: String,
)

/**
 * Clean, grounded Android bottom navigation bar with persistent labels, hairline divider,
 * subtle sliding active indicator, and comfortable 48dp+ touch targets.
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.navContainer),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalDivider(color = c.border, thickness = 0.8.dp)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = StudioSpace.maxContentWidth)
                .navigationBarsPadding()
                .height(StudioSpace.tabBarHeight)
                .padding(horizontal = 6.dp),
        ) {
            val tabWidth = maxWidth / tabs.size.coerceAtLeast(1)
            val pillWidth = 56.dp.coerceAtMost(tabWidth - 10.dp)
            val targetOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex + (tabWidth - pillWidth) / 2,
                animationSpec = if (reducedMotion) tween(0) else StudioMotion.tabLensSpring(),
                label = "navIndicator",
            )

            // Crisp active icon pill (minimal, zero heavy blur or glow)
            Box(
                modifier = Modifier
                    .offset(x = targetOffset, y = 8.dp)
                    .width(pillWidth)
                    .height(32.dp)
                    .clip(RoundedCornerShape(16.dp))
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
                        Box(
                            modifier = Modifier.height(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp),
                            )
                            if (spec.tab == AppTab.DOWNLOADS && activeJobsCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 12.dp, y = (-1).dp)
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
