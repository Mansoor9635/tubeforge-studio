package com.tubeforge.studio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.theme.StudioAccent
import com.tubeforge.studio.ui.theme.StudioBorder
import com.tubeforge.studio.ui.theme.StudioDanger
import com.tubeforge.studio.ui.theme.StudioInput
import com.tubeforge.studio.ui.theme.StudioMuted
import com.tubeforge.studio.ui.theme.StudioSuccess
import kotlin.math.roundToInt

@Composable
fun StatusPill(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.4f)),
    ) {
        Text(
            text = text,
            color = tint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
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
                            .size(width = 64.dp, height = 38.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF0A0F1D)),
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = job.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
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
                    progress = { (job.progress / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = badgeColor,
                    trackColor = Color(0xFF1E293B),
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!job.isTerminal) {
                    OutlinedButton(
                        onClick = { onCancel(job.jobId) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioDanger),
                        border = BorderStroke(1.dp, StudioDanger.copy(alpha = 0.4f)),
                    ) {
                        Text("Cancel")
                    }
                } else {
                    if (job.status == "completed" && job.outputFileId != null) {
                        Button(onClick = { onSave(job) }) {
                            Text("Save")
                        }
                        OutlinedButton(onClick = { onShare(job) }) {
                            Text("Share")
                        }
                    }
                    if (canConvert) {
                        OutlinedButton(onClick = { onConvert(job.outputFileId!!) }) {
                            Text("Convert")
                        }
                    }
                    OutlinedButton(onClick = { onDismiss(job.jobId) }) {
                        Text("Dismiss")
                    }
                }
            }
        }
    }
}
