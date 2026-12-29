package com.tubeforge.studio.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.ViewerTarget
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import kotlinx.coroutines.delay

private val AUDIO_VIEWER_EXTS = setOf("mp3", "m4a", "wav", "flac", "ogg", "opus", "aac")
private val IMAGE_VIEWER_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif")
private val SPEED_OPTIONS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

/**
 * Full-screen offline media viewer/player:
 * - Dedicated restrained Audio Player UI (seek, -10/+10, speed)
 * - Video Player (ExoPlayer + -10/+10, speed, landscape toggle, error recovery)
 * - Photo Viewer (pinch zoom, double-tap zoom, clamped pan, tap to hide chrome)
 */
@OptIn(UnstableApi::class)
@Composable
fun MediaViewerScreen(
    target: ViewerTarget,
    defaultPlaybackSpeed: Float = 1.0f,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onConvert: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val c = LocalStudioColors.current
    val context = LocalContext.current
    val activity = context as? Activity
    var showChrome by remember { mutableStateOf(true) }
    var isLandscape by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val meta = remember(target) {
        when (target) {
            is ViewerTarget.LibraryItem -> {
                val ext = target.record.ext.lowercase()
                ViewerMeta(
                    title = target.record.filename.substringBeforeLast('.'),
                    subtitle = buildList {
                        add(ext.uppercase())
                        target.record.probe?.bitrateKbps?.let { add("$it kbps") }
                        add(formatBytes(target.record.sizeBytes))
                    }.joinToString(" · "),
                    uri = Uri.fromFile(target.file),
                    isImage = ext in IMAGE_VIEWER_EXTS,
                    isAudio = ext in AUDIO_VIEWER_EXTS,
                    canConvert = ext !in NON_CONVERTIBLE_EXTS,
                )
            }
            is ViewerTarget.StatusItem -> ViewerMeta(
                title = "${target.item.sourceLabel} status",
                subtitle = formatBytes(target.item.sizeBytes),
                uri = Uri.parse(target.item.uriString),
                isImage = !target.item.isVideo,
                isAudio = false,
                canConvert = target.item.isVideo,
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler {
        if (isLandscape) {
            isLandscape = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            onClose()
        }
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = c.surface,
            title = { Text("Delete this file?", color = c.textPrimary) },
            text = {
                Text(
                    "\"${meta.title}\" will be removed from your TubeForge library.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    shape = RoundedCornerShape(StudioRadius.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = c.onAccent),
                ) { Text("Delete file") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = c.textSecondary) }
            },
        )
    }

    if (meta.isImage) {
        ImageViewerBody(
            meta = meta,
            showChrome = showChrome,
            onToggleChrome = { showChrome = !showChrome },
            onClose = onClose,
            onSave = onSave,
            onShare = onShare,
            onConvert = onConvert,
            onDelete = onDelete?.let { { confirmDelete = true } },
        )
    } else {
        // Shared ExoPlayer for both audio & video
        var playbackSpeed by remember { mutableFloatStateOf(defaultPlaybackSpeed.coerceIn(0.5f, 2.0f)) }
        var isPlaying by remember { mutableStateOf(true) }
        var positionMs by remember { mutableLongStateOf(0L) }
        var durationMs by remember { mutableLongStateOf(0L) }
        var playbackError by remember { mutableStateOf<String?>(null) }

        val player = remember(meta.uri) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(meta.uri))
                setPlaybackSpeed(playbackSpeed)
                prepare()
                playWhenReady = true
            }
        }

        DisposableEffect(player) {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        durationMs = player.duration.coerceAtLeast(0L)
                        playbackError = null
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    playbackError = "This file can't be played here. Try sharing it to another media player."
                }
            }
            player.addListener(listener)
            onDispose {
                player.removeListener(listener)
                player.release()
            }
        }

        LaunchedEffect(player, isPlaying) {
            while (true) {
                positionMs = player.currentPosition.coerceAtLeast(0L)
                val d = player.duration
                if (d > 0L) durationMs = d
                delay(250)
            }
        }

        val applySpeed: (Float) -> Unit = { s ->
            playbackSpeed = s
            player.setPlaybackSpeed(s)
        }

        if (meta.isAudio) {
            AudioPlayerBody(
                meta = meta,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                speed = playbackSpeed,
                errorText = playbackError,
                onTogglePlay = {
                    if (player.isPlaying) player.pause()
                    else {
                        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                        player.play()
                    }
                },
                onSeekTo = { player.seekTo(it.coerceIn(0L, durationMs.coerceAtLeast(1L))) },
                onSkip = { delta -> player.seekTo((player.currentPosition + delta).coerceIn(0L, durationMs.coerceAtLeast(1L))) },
                onSpeedChange = applySpeed,
                onRetry = {
                    playbackError = null
                    player.prepare()
                    player.play()
                },
                onClose = onClose,
                onSave = onSave,
                onShare = onShare,
                onConvert = onConvert,
                onDelete = onDelete?.let { { confirmDelete = true } },
            )
        } else {
            VideoPlayerBody(
                meta = meta,
                player = player,
                speed = playbackSpeed,
                isLandscape = isLandscape,
                errorText = playbackError,
                onSpeedChange = applySpeed,
                onSkip = { delta -> player.seekTo((player.currentPosition + delta).coerceIn(0L, durationMs.coerceAtLeast(1L))) },
                onToggleOrientation = {
                    isLandscape = !isLandscape
                    activity?.requestedOrientation = if (isLandscape) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                },
                onRetry = {
                    playbackError = null
                    player.prepare()
                    player.play()
                },
                onClose = {
                    if (isLandscape) {
                        isLandscape = false
                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    } else {
                        onClose()
                    }
                },
                onSave = onSave,
                onShare = onShare,
                onConvert = onConvert,
                onDelete = onDelete?.let { { confirmDelete = true } },
            )
        }
    }
}

@Composable
private fun ImageViewerBody(
    meta: ViewerMeta,
    showChrome: Boolean,
    onToggleChrome: () -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onConvert: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val c = LocalStudioColors.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.mediaCanvas)
            .onSizeChanged { containerSize = it },
    ) {
        AsyncImage(
            model = meta.uri,
            contentDescription = meta.title,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onToggleChrome() },
                        onDoubleTap = {
                            if (scale > 1.1f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        if (nextScale <= 1.01f) {
                            offset = Offset.Zero
                        } else {
                            val maxX = (containerSize.width * (nextScale - 1f)) / 2f
                            val maxY = (containerSize.height * (nextScale - 1f)) / 2f
                            offset = Offset(
                                x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                            )
                        }
                    }
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )

        AnimatedVisibility(visible = showChrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            ViewerTopBar(meta = meta, onClose = onClose)
        }
        AnimatedVisibility(visible = showChrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            ViewerBottomActions(onSave = onSave, onShare = onShare, onConvert = onConvert, onDelete = onDelete)
        }
    }
}

@Composable
private fun AudioPlayerBody(
    meta: ViewerMeta,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    speed: Float,
    errorText: String?,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkip: (Long) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onConvert: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val c = LocalStudioColors.current
    var speedMenu by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(c.canvas)) {
        ViewerTopBar(
            meta = meta.copy(subtitle = "Audio player"),
            onClose = onClose,
            darkContent = !c.isDark,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(horizontal = StudioSpace.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(StudioSpace.lg),
        ) {
            Surface(
                modifier = Modifier.size(164.dp),
                shape = RoundedCornerShape(StudioRadius.sheet),
                color = c.accentSoft,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(64.dp),
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = meta.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = c.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = meta.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }

            if (errorText != null) {
                PlaybackErrorPanel(errorText = errorText, onRetry = onRetry)
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Slider(
                        value = if (durationMs > 0) positionMs.toFloat().coerceIn(0f, durationMs.toFloat()) else 0f,
                        onValueChange = { onSeekTo(it.toLong()) },
                        valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = c.accent,
                            activeTrackColor = c.accent,
                            inactiveTrackColor = c.surfaceSubtle,
                        ),
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatMs(positionMs), style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                        Text(formatMs(durationMs), style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onSkip(-10_000L) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "Back 10 seconds", tint = c.textPrimary, modifier = Modifier.size(28.dp))
                    }
                    Surface(
                        modifier = Modifier.size(68.dp).clip(CircleShape).clickable(onClick = onTogglePlay),
                        shape = CircleShape,
                        color = c.accent,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    IconButton(onClick = { onSkip(10_000L) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds", tint = c.textPrimary, modifier = Modifier.size(28.dp))
                    }
                }

                Box {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(StudioRadius.sm))
                            .clickable { speedMenu = true },
                        shape = RoundedCornerShape(StudioRadius.sm),
                        color = c.surfaceSecondary,
                    ) {
                        Text(
                            text = formatSpeed(speed),
                            style = MaterialTheme.typography.labelLarge,
                            color = c.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                    DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                        SPEED_OPTIONS.forEach { s ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        formatSpeed(s),
                                        fontWeight = if (s == speed) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (s == speed) c.accent else c.textPrimary,
                                    )
                                },
                                onClick = { speedMenu = false; onSpeedChange(s) },
                            )
                        }
                    }
                }
            }
        }

        ViewerBottomActions(
            onSave = onSave,
            onShare = onShare,
            onConvert = onConvert,
            onDelete = onDelete,
            darkContent = !c.isDark,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayerBody(
    meta: ViewerMeta,
    player: ExoPlayer,
    speed: Float,
    isLandscape: Boolean,
    errorText: String?,
    onSpeedChange: (Float) -> Unit,
    onSkip: (Long) -> Unit,
    onToggleOrientation: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onConvert: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val c = LocalStudioColors.current
    var speedMenu by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(c.mediaCanvas)) {
        if (errorText != null) {
            Box(modifier = Modifier.fillMaxSize().padding(StudioSpace.xl), contentAlignment = Alignment.Center) {
                PlaybackErrorPanel(errorText = errorText, onRetry = onRetry)
            }
        } else {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = true
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(c.mediaScrimTop, Color.Transparent)))
                .statusBarsPadding()
                .padding(horizontal = StudioSpace.sm, vertical = StudioSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close viewer", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(meta.title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(meta.subtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f), maxLines = 1)
            }
            Box {
                Text(
                    text = formatSpeed(speed),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(StudioRadius.xs))
                        .clickable { speedMenu = true }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
                DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                    SPEED_OPTIONS.forEach { s ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    formatSpeed(s),
                                    fontWeight = if (s == speed) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (s == speed) c.accent else c.textPrimary,
                                )
                            },
                            onClick = { speedMenu = false; onSpeedChange(s) },
                        )
                    }
                }
            }
            IconButton(onClick = onToggleOrientation, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (isLandscape) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    contentDescription = if (isLandscape) "Exit full screen" else "Rotate full screen",
                    tint = Color.White,
                )
            }
        }

        if (!isLandscape) {
            ViewerBottomActions(
                onSave = onSave,
                onShare = onShare,
                onConvert = onConvert,
                onDelete = onDelete,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun PlaybackErrorPanel(errorText: String, onRetry: () -> Unit) {
    val c = LocalStudioColors.current
    Surface(
        shape = RoundedCornerShape(StudioRadius.md),
        color = c.surface,
    ) {
        Column(
            modifier = Modifier.padding(StudioSpace.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = c.danger, modifier = Modifier.size(32.dp))
            Text(errorText, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary, textAlign = TextAlign.Center)
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(StudioRadius.sm),
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
            ) { Text("Try again") }
        }
    }
}

@Composable
private fun ViewerTopBar(
    meta: ViewerMeta,
    onClose: () -> Unit,
    darkContent: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    val fg = if (darkContent) c.textPrimary else Color.White
    val bgModifier = if (darkContent) Modifier else Modifier.background(Brush.verticalGradient(listOf(c.mediaScrimTop, Color.Transparent)))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(bgModifier)
            .statusBarsPadding()
            .padding(horizontal = StudioSpace.sm, vertical = StudioSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Close viewer", tint = fg)
        }
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(meta.title, style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta.subtitle, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.78f), maxLines = 1)
        }
    }
}

@Composable
private fun ViewerBottomActions(
    onSave: () -> Unit,
    onShare: () -> Unit,
    onConvert: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    darkContent: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    val fg = if (darkContent) c.textPrimary else Color.White
    val bgModifier = if (darkContent) Modifier else Modifier.background(Brush.verticalGradient(listOf(Color.Transparent, c.mediaScrimTop)))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(bgModifier)
            .navigationBarsPadding()
            .padding(horizontal = StudioSpace.xl, vertical = StudioSpace.base),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViewerAction(Icons.Rounded.Download, "Save", fg, onSave)
        ViewerAction(Icons.Rounded.IosShare, "Share", fg, onShare)
        if (onConvert != null) {
            ViewerAction(Icons.Rounded.Transform, "Convert", fg, onConvert)
        }
        if (onDelete != null) {
            ViewerAction(Icons.Rounded.DeleteOutline, "Delete", fg, onDelete)
        }
    }
}

private data class ViewerMeta(
    val title: String,
    val subtitle: String,
    val uri: Uri,
    val isImage: Boolean,
    val isAudio: Boolean,
    val canConvert: Boolean,
)

@Composable
private fun ViewerAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint.copy(alpha = 0.9f))
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) "%d:%02d:%02d".format(hrs, mins, secs) else "%d:%02d".format(mins, secs)
}

private fun formatSpeed(speed: Float): String =
    if (speed == 1.0f) "1×" else if (speed == 2.0f) "2×" else "${speed}×"
