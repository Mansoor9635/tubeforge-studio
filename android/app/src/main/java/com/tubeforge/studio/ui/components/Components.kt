package com.tubeforge.studio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.tubeforge.studio.ui.theme.LocalStudioColors
import kotlin.math.roundToInt

@Composable
fun StatusPill(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
    ) {
        Text(
            text = text,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

data class NavTabSpec(
    val tab: AppTab,
    val icon: ImageVector,
    val label: String,
)

@Composable
fun StudioBottomBar(
    tabs: List<NavTabSpec>,
    selectedTab: AppTab,
    activeJobsCount: Int,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.chrome)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = c.border, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { spec ->
                val selected = spec.tab == selectedTab
                val fg by animateColorAsState(
                    targetValue = if (selected) c.text else c.muted,
                    animationSpec = tween(160),
                    label = "navFg",
                )
                val bg by animateColorAsState(
                    targetValue = if (selected) c.accentSoft else Color.Transparent,
                    animationSpec = tween(160),
                    label = "navBg",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(spec.tab) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .padding(horizontal = 14.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = spec.label,
                                tint = if (selected) c.accent else fg,
                                modifier = Modifier.size(20.dp),
                            )
                            if (spec.tab == AppTab.LIBRARY && activeJobsCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 8.dp, y = (-3).dp)
                                        .size(15.dp)
                                        .clip(CircleShape)
                                        .background(c.accent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = activeJobsCount.coerceAtMost(9).toString(),
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = spec.label,
                        color = fg,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun StudioSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val c = LocalStudioColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.border),
    ) {
        content()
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
    val c = LocalStudioColors.current
    val badgeColor = when (job.status) {
        "completed" -> c.success
        "failed" -> c.danger
        "cancelled" -> c.muted
        else -> c.accent
    }
    val subtitleParts = buildList {
        add(job.stageLabel)
        if (!job.speed.isNullOrBlank()) add(job.speed)
        if (!job.eta.isNullOrBlank()) add("ETA ${job.eta}")
        if (job.status == "completed" && job.outputSizeBytes != null) {
            if (job.sourceSizeBytes != null && job.sourceSizeBytes > 0L) {
                val delta = (((job.outputSizeBytes - job.sourceSizeBytes).toDouble() / job.sourceSizeBytes) * 100).roundToInt()
                add("${formatBytes(job.sourceSizeBytes)} → ${formatBytes(job.outputSizeBytes)} (${if (delta > 0) "+" else ""}$delta%)")
            } else {
                add(formatBytes(job.outputSizeBytes))
            }
        }
        if (!job.error.isNullOrBlank()) add(job.error)
    }
    val outExt = job.outputFilename?.substringAfterLast('.', "")?.lowercase().orEmpty()
    val canConvert = job.status == "completed" && job.outputFileId != null && outExt !in NON_CONVERTIBLE_EXTS
    val animProgress by animateFloatAsState(
        targetValue = (job.progress / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "jobProg",
    )

    StudioSurface {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!job.thumbnail.isNullOrBlank()) {
                    AsyncImage(
                        model = job.thumbnail,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 58.dp, height = 36.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.chrome),
                    )
                    Spacer(Modifier.width(10.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = 36.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.indigoSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = job.targetFormat.take(4).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.indigo,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitleParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(text = job.status.replaceFirstChar { it.uppercase() }, tint = badgeColor)
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(job.targetFormat.uppercase(), style = MaterialTheme.typography.labelSmall, color = c.muted)
                    Text("${job.progress.roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                }
                LinearProgressIndicator(
                    progress = { animProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = badgeColor,
                    trackColor = c.border,
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!job.isTerminal) {
                    OutlinedButton(
                        onClick = { onCancel(job.jobId) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.danger),
                        border = BorderStroke(1.dp, c.danger.copy(alpha = 0.4f)),
                    ) { Text("Cancel") }
                } else {
                    if (job.status == "completed" && job.outputFileId != null) {
                        Button(
                            onClick = { onSave(job) },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                        ) { Text("Save") }
                        OutlinedButton(onClick = { onShare(job) }, shape = RoundedCornerShape(8.dp)) { Text("Share") }
                    }
                    if (canConvert) {
                        OutlinedButton(onClick = { onConvert(job.outputFileId!!) }, shape = RoundedCornerShape(8.dp)) { Text("Convert") }
                    }
                    OutlinedButton(onClick = { onDismiss(job.jobId) }, shape = RoundedCornerShape(8.dp)) { Text("Remove") }
                }
            }
        }
    }
}
