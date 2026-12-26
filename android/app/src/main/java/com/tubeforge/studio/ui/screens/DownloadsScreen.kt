package com.tubeforge.studio.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.engine.ErrorMapper
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.EmptyStateView
import com.tubeforge.studio.ui.components.SectionHeader
import com.tubeforge.studio.ui.components.SlimProgressBar
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioIconButton
import com.tubeforge.studio.ui.components.StudioTopBar
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioMotion
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.time.Duration
import java.time.Instant
import kotlin.math.roundToInt

@Composable
fun DownloadsScreen(
    state: TubeForgeUiState,
    hazeState: HazeState,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRemove: (String) -> Unit,
    onSave: (JobRecord) -> Unit,
    onShare: (JobRecord) -> Unit,
    onClearCompleted: () -> Unit,
    onGoHome: () -> Unit,
) {
    val c = LocalStudioColors.current
    val active = remember(state.jobs) { state.jobs.filter { it.isActive || it.isPaused || it.status == "failed" } }
    val completed = remember(state.jobs) { state.jobs.filter { it.status == "completed" } }
    var showMenu by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(c.canvas)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
            contentPadding = PaddingValues(
                top = StudioSpace.topBarHeight + 56.dp,
                bottom = StudioSpace.tabBarHeight + 52.dp,
                start = StudioSpace.base,
                end = StudioSpace.base,
            ),
            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
        ) {
            if (active.isEmpty() && completed.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.Download,
                        title = "No downloads yet",
                        subtitle = "Paste a link on Home and your progress shows up here.",
                        actionLabel = "Paste a link",
                        onAction = onGoHome,
                    )
                }
            } else {
                if (active.isNotEmpty()) {
                    item { SectionHeader(title = "Active") }
                    items(active, key = { it.jobId }) { job ->
                        ActiveJobRow(
                            job = job,
                            onPause = { onPause(job.jobId) },
                            onResume = { onResume(job.jobId) },
                            onRetry = { onRetry(job.jobId) },
                            onCancel = { if (job.status == "failed") onRemove(job.jobId) else onCancel(job.jobId) },
                        )
                    }
                }

                if (completed.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(if (active.isNotEmpty()) StudioSpace.sm else 0.dp))
                        SectionHeader(title = "Completed")
                    }
                    items(completed, key = { it.jobId }) { job ->
                        CompletedJobRow(
                            job = job,
                            onSave = { onSave(job) },
                            onShare = { onShare(job) },
                        )
                    }
                }
            }
        }

        StudioTopBar(
            title = "Downloads",
            modifier = Modifier.align(Alignment.TopCenter),
            actions = {
                if (completed.isNotEmpty()) {
                    Box {
                        StudioIconButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "Download options",
                            onClick = { showMenu = true },
                        )
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Clear completed") },
                                onClick = {
                                    showMenu = false
                                    onClearCompleted()
                                },
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun ActiveJobRow(
    job: JobRecord,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
) {
    val c = LocalStudioColors.current
    val animProg by animateFloatAsState(
        targetValue = (job.progress / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = StudioMotion.controlSpring(),
        label = "dlProg",
    )
    val isFailed = job.status == "failed"
    val isPaused = job.isPaused
    val statusLine = when {
        isFailed -> ErrorMapper.mapMessage(job.error.orEmpty()).message
        isPaused -> "Paused · ${job.progress.roundToInt()}%"
        job.status == "converting" -> "Finishing · ${job.progress.roundToInt()}%"
        else -> buildList {
            if (!job.speed.isNullOrBlank()) add(job.speed)
            else add("${job.progress.roundToInt()}%")
            if (!job.eta.isNullOrBlank()) add("${job.eta} left")
        }.joinToString(" · ")
    }

    StudioCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JobThumb(job = job)
            Spacer(Modifier.width(StudioSpace.md))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = job.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!isFailed) {
                    SlimProgressBar(
                        progress = animProg,
                        color = if (isPaused) c.textMuted else c.accent,
                    )
                }
                Text(
                    text = statusLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFailed) c.danger else c.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(4.dp))
            when {
                isFailed -> StudioIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Retry download",
                    tint = c.accent,
                    onClick = onRetry,
                )
                isPaused -> StudioIconButton(
                    icon = Icons.Rounded.PlayArrow,
                    contentDescription = "Resume download",
                    tint = c.textPrimary,
                    onClick = onResume,
                )
                job.kind != "media_conversion" -> StudioIconButton(
                    icon = Icons.Rounded.Pause,
                    contentDescription = "Pause download",
                    tint = c.textPrimary,
                    onClick = onPause,
                )
            }
            StudioIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = if (isFailed) "Remove" else "Cancel download",
                tint = c.textMuted,
                onClick = onCancel,
            )
        }
    }
}

@Composable
private fun CompletedJobRow(
    job: JobRecord,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    val c = LocalStudioColors.current
    val meta = buildList {
        if (job.mode == "audio") add(job.targetFormat.uppercase())
        else add("${job.quality.let { if (it == "best") "Best" else "${it}p" }} ${job.targetFormat.uppercase()}")
        job.outputSizeBytes?.let { add(formatBytes(it)) }
        relativeTime(job.updatedAt)?.let(::add)
    }.joinToString(" · ")

    StudioCard(onClick = onSave) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JobThumb(job = job)
            Spacer(Modifier.width(StudioSpace.md))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = job.outputFilename?.substringBeforeLast('.') ?: job.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                    maxLines = 1,
                )
            }
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Saved",
                tint = c.success,
                modifier = Modifier.size(18.dp),
            )
            StudioIconButton(
                icon = Icons.Rounded.IosShare,
                contentDescription = "Share file",
                tint = c.textSecondary,
                onClick = onShare,
            )
        }
    }
}

@Composable
private fun JobThumb(job: JobRecord) {
    val c = LocalStudioColors.current
    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 46.dp)
            .clip(RoundedCornerShape(StudioRadius.sm))
            .background(c.surfaceSubtle),
        contentAlignment = Alignment.Center,
    ) {
        if (!job.thumbnail.isNullOrBlank()) {
            AsyncImage(
                model = job.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = job.targetFormat.take(4).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = c.textSecondary,
            )
        }
    }
}

private fun relativeTime(iso: String): String? = runCatching {
    val then = Instant.parse(iso)
    val secs = Duration.between(then, Instant.now()).seconds.coerceAtLeast(0)
    when {
        secs < 60 -> "Just now"
        secs < 3600 -> "${secs / 60}m ago"
        secs < 86400 -> "${secs / 3600}h ago"
        else -> "${secs / 86400}d ago"
    }
}.getOrNull()
