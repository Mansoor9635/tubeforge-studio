package com.tubeforge.studio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.engine.ErrorMapper
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.EmptyStateView
import com.tubeforge.studio.ui.components.GlassSurface
import com.tubeforge.studio.ui.components.PlatformTag
import com.tubeforge.studio.ui.components.SectionHeader
import com.tubeforge.studio.ui.components.SlimProgressBar
import com.tubeforge.studio.ui.components.StatusBadge
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioChip
import com.tubeforge.studio.ui.components.StudioIconButton
import com.tubeforge.studio.ui.components.StudioTopBar
import com.tubeforge.studio.ui.theme.LocalReducedMotion
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioMotion
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun DownloadsScreen(
    state: TubeForgeUiState,
    hazeState: HazeState,
    onFilterChange: (String) -> Unit,
    onOpenDetails: (JobRecord) -> Unit,
    onCloseDetails: () -> Unit,
    onPlayJob: (JobRecord) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRemove: (String) -> Unit,
    onRemoveAndDeleteFile: (String) -> Unit,
    onSave: (JobRecord) -> Unit,
    onShare: (JobRecord) -> Unit,
    onClearCompleted: () -> Unit,
    onGoHome: () -> Unit,
) {
    val c = LocalStudioColors.current
    val active = remember(state.jobs) { state.jobs.filter { it.status == "downloading" || it.status == "converting" || it.status == "inspecting" } }
    val waiting = remember(state.jobs) { state.jobs.filter { it.status == "queued" } }
    val paused = remember(state.jobs) { state.jobs.filter { it.isPaused } }
    val failed = remember(state.jobs) { state.jobs.filter { it.status == "failed" } }
    val completed = remember(state.jobs) { state.jobs.filter { it.status == "completed" } }
    var showMenu by remember { mutableStateOf(false) }

    val filter = state.downloadsFilter
    val hasAny = state.jobs.any { it.status != "cancelled" }

    Box(modifier = Modifier.fillMaxSize().background(c.canvas)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
            contentPadding = PaddingValues(
                top = StudioSpace.topBarHeight + 56.dp,
                bottom = StudioSpace.tabBarHeight + 64.dp,
                start = StudioSpace.screen,
                end = StudioSpace.screen,
            ),
            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
        ) {
            if (hasAny) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val activeCount = active.size + waiting.size
                        val chips = listOf(
                            "all" to "All",
                            "active" to if (activeCount > 0) "Active ($activeCount)" else "Active",
                            "paused" to if (paused.isNotEmpty()) "Paused (${paused.size})" else "Paused",
                            "completed" to if (completed.isNotEmpty()) "Done (${completed.size})" else "Done",
                            "failed" to if (failed.isNotEmpty()) "Failed (${failed.size})" else "Failed",
                        )
                        items(chips, key = { it.first }) { (key, label) ->
                            StudioChip(
                                label = label,
                                selected = filter == key,
                                onClick = { onFilterChange(key) },
                            )
                        }
                    }
                }
            }

            if (!hasAny) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.Download,
                        title = "Nothing downloading yet",
                        subtitle = "Paste a link on Home and your progress will show up here.",
                        actionLabel = "Paste a link",
                        onAction = onGoHome,
                    )
                }
            } else {
                val showActive = (filter == "all" || filter == "active") && active.isNotEmpty()
                val showWaiting = (filter == "all" || filter == "active") && waiting.isNotEmpty()
                val showPaused = (filter == "all" || filter == "paused") && paused.isNotEmpty()
                val showFailed = (filter == "all" || filter == "failed") && failed.isNotEmpty()
                val showCompleted = (filter == "all" || filter == "completed") && completed.isNotEmpty()
                val anyVisible = showActive || showWaiting || showPaused || showFailed || showCompleted

                if (!anyVisible) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.Download,
                            title = "No items in this section",
                            subtitle = "Switch filters to see other downloads.",
                        )
                    }
                }

                if (showActive) {
                    item { SectionHeader(title = "Active") }
                    items(active, key = { it.jobId }) { job ->
                        JobProgressRow(
                            job = job,
                            onClick = { onOpenDetails(job) },
                            onPause = { onPause(job.jobId) },
                            onResume = { onResume(job.jobId) },
                            onRetry = { onRetry(job.jobId) },
                            onCancel = { onCancel(job.jobId) },
                        )
                    }
                }

                if (showWaiting) {
                    item { SectionHeader(title = "Waiting") }
                    items(waiting, key = { it.jobId }) { job ->
                        JobProgressRow(
                            job = job,
                            onClick = { onOpenDetails(job) },
                            onPause = { onPause(job.jobId) },
                            onResume = { onResume(job.jobId) },
                            onRetry = { onRetry(job.jobId) },
                            onCancel = { onCancel(job.jobId) },
                        )
                    }
                }

                if (showPaused) {
                    item { SectionHeader(title = "Paused") }
                    items(paused, key = { it.jobId }) { job ->
                        JobProgressRow(
                            job = job,
                            onClick = { onOpenDetails(job) },
                            onPause = { onPause(job.jobId) },
                            onResume = { onResume(job.jobId) },
                            onRetry = { onRetry(job.jobId) },
                            onCancel = { onCancel(job.jobId) },
                        )
                    }
                }

                if (showFailed) {
                    item { SectionHeader(title = "Failed") }
                    items(failed, key = { it.jobId }) { job ->
                        JobProgressRow(
                            job = job,
                            onClick = { onOpenDetails(job) },
                            onPause = { onPause(job.jobId) },
                            onResume = { onResume(job.jobId) },
                            onRetry = { onRetry(job.jobId) },
                            onCancel = { onRemove(job.jobId) },
                        )
                    }
                }

                if (showCompleted) {
                    item {
                        Spacer(Modifier.height(if (showActive || showWaiting || showPaused || showFailed) StudioSpace.xs else 0.dp))
                        SectionHeader(title = "Completed")
                    }
                    items(completed, key = { it.jobId }) { job ->
                        CompletedJobRow(
                            job = job,
                            onOpenDetails = { onOpenDetails(job) },
                            onPlay = { onPlayJob(job) },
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
                if (completed.isNotEmpty() || failed.isNotEmpty()) {
                    Box {
                        StudioIconButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "Download options",
                            onClick = { showMenu = true },
                        )
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Clear finished history") },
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

        // Download Details sheet
        val detailsJob = state.detailsJob
        DownloadDetailsSheet(
            job = detailsJob,
            saveFolder = state.saveFolder,
            onDismiss = onCloseDetails,
            onPlay = { detailsJob?.let(onPlayJob) },
            onSave = { detailsJob?.let(onSave) },
            onShare = { detailsJob?.let(onShare) },
            onRetry = { detailsJob?.let { onRetry(it.jobId); onCloseDetails() } },
            onPause = { detailsJob?.let { onPause(it.jobId) } },
            onResume = { detailsJob?.let { onResume(it.jobId) } },
            onRemoveHistory = { detailsJob?.let { onRemove(it.jobId) } },
            onDeleteFile = { detailsJob?.let { onRemoveAndDeleteFile(it.jobId) } },
        )
    }
}

@Composable
private fun JobProgressRow(
    job: JobRecord,
    onClick: () -> Unit,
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
        job.status == "queued" -> "Waiting to start"
        job.status == "inspecting" -> "Preparing media"
        job.status == "converting" -> "Finishing · ${job.progress.roundToInt()}%"
        else -> buildList {
            add("${job.progress.roundToInt()}%")
            job.speed?.takeIf { it.isNotBlank() }?.let(::add)
            job.eta?.takeIf { it.isNotBlank() }?.let { add("$it left") }
        }.joinToString(" · ")
    }

    StudioCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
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
                contentDescription = if (isFailed) "Remove from history" else "Cancel download",
                tint = c.textMuted,
                onClick = onCancel,
            )
        }
    }
}

@Composable
private fun CompletedJobRow(
    job: JobRecord,
    onOpenDetails: () -> Unit,
    onPlay: () -> Unit,
    onShare: () -> Unit,
) {
    val c = LocalStudioColors.current
    val meta = buildList {
        if (job.mode == "audio") add(job.targetFormat.uppercase())
        else add("${job.quality.let { if (it == "best") "Best" else "${it}p" }} ${job.targetFormat.uppercase()}")
        job.outputSizeBytes?.let { add(formatBytes(it)) }
        relativeTime(job.updatedAt)?.let(::add)
    }.joinToString(" · ")

    StudioCard(onClick = onOpenDetails) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Saved successfully",
                        tint = c.success,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            StudioIconButton(
                icon = Icons.Rounded.PlayArrow,
                contentDescription = "Open or play",
                tint = c.accent,
                onClick = onPlay,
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
private fun DownloadDetailsSheet(
    job: JobRecord?,
    saveFolder: String,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemoveHistory: () -> Unit,
    onDeleteFile: () -> Unit,
) {
    val c = LocalStudioColors.current
    val reducedMotion = LocalReducedMotion.current
    var confirmDeleteFile by remember { mutableStateOf(false) }

    if (confirmDeleteFile && job != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteFile = false },
            containerColor = c.surface,
            title = { Text("Delete file from device?", color = c.textPrimary) },
            text = {
                Text(
                    "This removes \"${job.outputFilename ?: job.title}\" from your TubeForge library and deletes its history entry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteFile = false
                        onDeleteFile()
                    },
                    shape = RoundedCornerShape(StudioRadius.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = Color.White),
                ) { Text("Delete file") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteFile = false }) { Text("Cancel", color = c.textSecondary) }
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = job != null, enter = fadeIn(tween(150)), exit = fadeOut(tween(130))) {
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
            visible = job != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (reducedMotion) fadeIn(tween(150)) else slideInVertically(StudioMotion.sheetSpring()) { it / 2 } + fadeIn(tween(150)),
            exit = if (reducedMotion) fadeOut(tween(130)) else slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(130)),
        ) {
            job?.let { item ->
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioSpace.sm, vertical = StudioSpace.sm)
                        .navigationBarsPadding(),
                    shape = RoundedCornerShape(StudioRadius.sheet),
                    strong = true,
                    shadowElevation = 16.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(StudioSpace.lg),
                        verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                    ) {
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
                                contentDescription = "Close details",
                                tint = c.textMuted,
                                onClick = onDismiss,
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
                        ) {
                            JobThumb(job = item)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = item.outputFilename?.substringBeforeLast('.') ?: item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    PlatformTag(platform = item.platform)
                                    val statusTint = when (item.status) {
                                        "completed" -> c.success
                                        "failed" -> c.danger
                                        "paused" -> c.warning
                                        else -> c.accent
                                    }
                                    StatusBadge(text = item.status.replaceFirstChar { it.uppercase() }, tint = statusTint)
                                }
                            }
                        }

                        if (item.status == "failed" && !item.error.isNullOrBlank()) {
                            Text(
                                text = ErrorMapper.mapMessage(item.error).message,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.danger,
                            )
                        }

                        StudioCard(elevated = true) {
                            Column(
                                modifier = Modifier.padding(StudioSpace.base),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                DetailRow("Format", item.targetFormat.uppercase())
                                if (item.mode == "video") {
                                    DetailRow("Quality", if (item.quality == "best") "Best available" else "${item.quality}p")
                                } else {
                                    DetailRow("Audio quality", item.audioBitrate)
                                }
                                DetailRow("File size", formatBytes(item.outputSizeBytes ?: item.sourceSizeBytes))
                                item.outputFilename?.let { DetailRow("File name", it) }
                                DetailRow("Saved folder", "Downloads/$saveFolder")
                                formatTimestamp(item.updatedAt)?.let { DetailRow("Updated", it) }
                            }
                        }

                        if (item.status == "completed") {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = onPlay,
                                    shape = RoundedCornerShape(StudioRadius.md),
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Play", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = onSave,
                                    shape = RoundedCornerShape(StudioRadius.md),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export")
                                }
                            }
                        } else if (item.status == "failed" || item.isPaused) {
                            Button(
                                onClick = if (item.status == "failed") onRetry else onResume,
                                shape = RoundedCornerShape(StudioRadius.md),
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Text(if (item.status == "failed") "Retry download" else "Resume download", fontWeight = FontWeight.SemiBold)
                            }
                        } else if (item.isActive && item.kind != "media_conversion") {
                            OutlinedButton(
                                onClick = onPause,
                                shape = RoundedCornerShape(StudioRadius.md),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) { Text("Pause download") }
                        }

                        HorizontalDivider(color = c.border)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = onRemoveHistory) {
                                Text("Remove from history", color = c.textSecondary)
                            }
                            if (item.status == "completed" && item.outputFileId != null) {
                                TextButton(onClick = { confirmDeleteFile = true }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = c.danger, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete file", color = c.danger)
                                }
                            } else if (item.status == "completed") {
                                TextButton(onClick = onShare) {
                                    Text("Share", color = c.accent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val c = LocalStudioColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = c.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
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

private fun formatTimestamp(iso: String): String? = runCatching {
    val instant = Instant.parse(iso)
    DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(instant)
}.getOrNull()
