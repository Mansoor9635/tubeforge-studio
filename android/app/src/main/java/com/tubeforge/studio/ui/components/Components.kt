package com.tubeforge.studio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.AppTab
import com.tubeforge.studio.ui.theme.StudioAccent
import com.tubeforge.studio.ui.theme.StudioBg
import com.tubeforge.studio.ui.theme.StudioBorder
import com.tubeforge.studio.ui.theme.StudioDanger
import com.tubeforge.studio.ui.theme.StudioIndigo
import com.tubeforge.studio.ui.theme.StudioInput
import com.tubeforge.studio.ui.theme.StudioMagenta
import com.tubeforge.studio.ui.theme.StudioMuted
import com.tubeforge.studio.ui.theme.StudioSuccess
import com.tubeforge.studio.ui.theme.StudioViolet
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun Modifier.bounceClick(onClick: () -> Unit): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "bounceScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
}

@Composable
fun AuroraBackground(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "aurora")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "auroraPhase",
    )

    Canvas(modifier = modifier.fillMaxSize().background(StudioBg)) {
        val w = size.width
        val h = size.height

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(StudioAccent.copy(alpha = 0.15f), Color.Transparent),
                center = Offset(w * (0.2f + 0.1f * cos(phase)), h * (0.12f + 0.05f * sin(phase))),
                radius = w * 0.8f,
            ),
            radius = w * 0.8f,
            center = Offset(w * (0.2f + 0.1f * cos(phase)), h * (0.12f + 0.05f * sin(phase))),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(StudioViolet.copy(alpha = 0.16f), Color.Transparent),
                center = Offset(w * (0.85f - 0.12f * sin(phase)), h * (0.34f + 0.08f * cos(phase))),
                radius = w * 0.85f,
            ),
            radius = w * 0.85f,
            center = Offset(w * (0.85f - 0.12f * sin(phase)), h * (0.34f + 0.08f * cos(phase))),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(StudioMagenta.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(w * (0.45f + 0.14f * cos(phase * 0.8f)), h * (0.86f - 0.05f * sin(phase))),
                radius = w * 0.78f,
            ),
            radius = w * 0.78f,
            center = Offset(w * (0.45f + 0.14f * cos(phase * 0.8f)), h * (0.86f - 0.05f * sin(phase))),
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.20f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
    ) {
        Text(
            text = text,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
        )
    }
}

data class PillTabSpec(
    val tab: AppTab,
    val icon: ImageVector,
    val label: String,
)

@Composable
fun IosPillBottomBar(
    tabs: List<PillTabSpec>,
    selectedTab: AppTab,
    activeJobsCount: Int,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = tabs.indexOfFirst { it.tab == selectedTab }.coerceAtLeast(0)
    val rimBrush = remember {
        Brush.linearGradient(
            listOf(
                Color(0x66BAE6FD),
                Color(0x44A855F7),
                Color(0x55F472B6),
            )
        )
    }
    val indicatorBrush = remember {
        Brush.horizontalGradient(
            listOf(
                StudioAccent.copy(alpha = 0.34f),
                StudioIndigo.copy(alpha = 0.38f),
                StudioMagenta.copy(alpha = 0.30f),
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .shadow(
                    elevation = 24.dp,
                    shape = RoundedCornerShape(999.dp),
                    ambientColor = StudioAccent.copy(alpha = 0.28f),
                    spotColor = StudioViolet.copy(alpha = 0.34f),
                )
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xF20A1024))
                .border(1.2.dp, rimBrush, RoundedCornerShape(999.dp))
                .padding(6.dp),
        ) {
            val slotWidth = maxWidth / tabs.size.toFloat()
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "pillOffset",
            )

            // Sliding glowing iOS pill indicator
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(indicatorBrush)
                    .border(
                        1.dp,
                        Color(0x887DD3FC),
                        RoundedCornerShape(999.dp),
                    ),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEach { spec ->
                    val isSelected = spec.tab == selectedTab
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.18f else 0.96f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "tabIconScale",
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) Color.White else Color(0xFFD1DCF2),
                        animationSpec = tween(220),
                        label = "tabColor",
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .bounceClick { onSelect(spec.tab) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = spec.label,
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        },
                                )
                                if (spec.tab == AppTab.LIBRARY && activeJobsCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 7.dp, y = (-4).dp)
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(StudioAccent, StudioViolet))),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = activeJobsCount.coerceAtMost(9).toString(),
                                            color = Color(0xFF050713),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = spec.label,
                                color = contentColor,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobProgressCard(
    job: JobRecord,
    onCancel: (String) -> Unit,
    onSave: (JobRecord) -> Unit,
    onShare: (JobRecord) -> Unit = {},
    onConvert: (String) -> Unit,
    onDismiss: (String) -> Unit,
) {
    val badgeColor = when (job.status) {
        "completed" -> StudioSuccess
        "failed" -> StudioDanger
        "cancelled" -> StudioMuted
        else -> StudioAccent
    }
    val subtitleParts = buildList {
        add(job.stageLabel)
        if (!job.speed.isNullOrBlank()) add(job.speed)
        if (!job.eta.isNullOrBlank()) add("ETA ${job.eta}")
        if (job.status == "completed" && job.outputSizeBytes != null) {
            if (job.sourceSizeBytes != null && job.sourceSizeBytes > 0L) {
                val delta = (((job.outputSizeBytes - job.sourceSizeBytes).toDouble() / job.sourceSizeBytes) * 100).roundToInt()
                val sign = if (delta > 0) "+" else ""
                add("${formatBytes(job.sourceSizeBytes)} -> ${formatBytes(job.outputSizeBytes)} ($sign$delta%)")
            } else {
                add(formatBytes(job.outputSizeBytes))
            }
        }
        if (!job.error.isNullOrBlank()) add(job.error)
    }
    val outExt = job.outputFilename?.substringAfterLast('.', "")?.lowercase().orEmpty()
    val canConvert = job.status == "completed" && job.outputFileId != null && outExt !in NON_CONVERTIBLE_EXTS
    val animatedProgress by animateFloatAsState(
        targetValue = (job.progress / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "jobProgress",
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = StudioInput),
        border = BorderStroke(1.dp, StudioBorder),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!job.thumbnail.isNullOrBlank()) {
                    AsyncImage(
                        model = job.thumbnail,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 66.dp, height = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF070B18)),
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitleParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(text = job.status.uppercase(), tint = badgeColor)
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = job.targetFormat.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioMuted,
                    )
                    Text(
                        text = "${job.progress.roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioMuted,
                    )
                }
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = badgeColor,
                    trackColor = Color(0xFF1E2945),
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!job.isTerminal) {
                    OutlinedButton(
                        onClick = { onCancel(job.jobId) },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioDanger),
                        border = BorderStroke(1.dp, StudioDanger.copy(alpha = 0.45f)),
                    ) {
                        Text("Cancel")
                    }
                } else {
                    if (job.status == "completed" && job.outputFileId != null) {
                        Button(onClick = { onSave(job) }, shape = RoundedCornerShape(999.dp)) {
                            Text("Save")
                        }
                        OutlinedButton(onClick = { onShare(job) }, shape = RoundedCornerShape(999.dp)) {
                            Text("Share")
                        }
                    }
                    if (canConvert) {
                        OutlinedButton(onClick = { onConvert(job.outputFileId!!) }, shape = RoundedCornerShape(999.dp)) {
                            Text("Convert")
                        }
                    }
                    OutlinedButton(onClick = { onDismiss(job.jobId) }, shape = RoundedCornerShape(999.dp)) {
                        Text("Dismiss")
                    }
                }
            }
        }
    }
}
