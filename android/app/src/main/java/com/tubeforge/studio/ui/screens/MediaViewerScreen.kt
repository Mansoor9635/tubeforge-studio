package com.tubeforge.studio.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.ViewerTarget
import com.tubeforge.studio.ui.theme.StudioSpace

/**
 * Full-screen in-app Media3 ExoPlayer (video & audio) and pinch-zoom photo viewer.
 * Works offline for Library files and WhatsApp statuses.
 */
@OptIn(UnstableApi::class)
@Composable
fun MediaViewerScreen(
    target: ViewerTarget,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onConvert: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    BackHandler { onClose() }

    val (title, subtitle, uri, isImage) = remember(target) {
        when (target) {
            is ViewerTarget.LibraryItem -> {
                val ext = target.record.ext.lowercase()
                ViewerMeta(
                    title = target.record.filename.substringBeforeLast('.'),
                    subtitle = "${ext.uppercase()} · ${formatBytes(target.record.sizeBytes)}",
                    uri = Uri.fromFile(target.file),
                    isImage = ext in setOf("jpg", "jpeg", "png", "webp", "gif"),
                    canConvert = ext !in NON_CONVERTIBLE_EXTS,
                )
            }
            is ViewerTarget.StatusItem -> ViewerMeta(
                title = "${target.item.sourceLabel} status",
                subtitle = formatBytes(target.item.sizeBytes),
                uri = Uri.parse(target.item.uriString),
                isImage = !target.item.isVideo,
                canConvert = target.item.isVideo,
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF07080A))) {
        if (isImage) {
            var scale by remember { mutableFloatStateOf(1f) }
            var offset by remember { mutableStateOf(Offset.Zero) }
            AsyncImage(
                model = uri,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = nextScale
                            offset = if (nextScale > 1f) offset + pan else Offset.Zero
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
        } else {
            val context = LocalContext.current
            val player = remember(uri) {
                ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(uri))
                    prepare()
                    playWhenReady = true
                }
            }
            DisposableEffect(player) {
                onDispose { player.release() }
            }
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

        // Top dark scrim + close bar (guaranteed legibility over any media)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color(0xCC07080A), Color.Transparent)))
                .statusBarsPadding()
                .padding(horizontal = StudioSpace.sm, vertical = StudioSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close viewer", tint = Color.White)
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                )
            }
        }

        // Bottom dark scrim + crisp actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC07080A))))
                .navigationBarsPadding()
                .padding(horizontal = StudioSpace.xl, vertical = StudioSpace.base),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ViewerAction(Icons.Rounded.Download, "Save", onSave)
            ViewerAction(Icons.Rounded.IosShare, "Share", onShare)
            if (onConvert != null) {
                ViewerAction(Icons.Rounded.Transform, "Convert", onConvert)
            }
            if (onDelete != null) {
                ViewerAction(Icons.Rounded.DeleteOutline, "Delete", onDelete)
            }
        }
    }
}

private data class ViewerMeta(
    val title: String,
    val subtitle: String,
    val uri: Uri,
    val isImage: Boolean,
    val canConvert: Boolean,
)

@Composable
private fun ViewerAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.88f))
    }
}
