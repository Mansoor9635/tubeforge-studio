package com.tubeforge.studio.ui.components

import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.engine.DevicePerformanceProfile
import com.tubeforge.studio.ui.theme.LocalStudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val videoFrameCache = object : LruCache<String, Bitmap>(64) {}
private val AUDIO_EXTS_SET = setOf("mp3", "m4a", "wav", "flac", "ogg", "opus", "aac")
private val IMAGE_EXTS_SET = setOf("jpg", "jpeg", "png", "webp", "gif")

/**
 * Checks whether a decoded video frame is virtually black (e.g. fade-in intros).
 * Samples a tiny 8x8 grid so it runs in <0.1ms.
 */
private fun isMostlyBlackFrame(bmp: Bitmap): Boolean {
    val w = bmp.width
    val h = bmp.height
    if (w < 8 || h < 8) return false
    var sumLuma = 0L
    var count = 0
    for (xi in 1..7) {
        val x = (w * xi) / 8
        for (yi in 1..7) {
            val y = (h * yi) / 8
            val px = bmp.getPixel(x, y)
            val luma = (Color.red(px) * 30 + Color.green(px) * 59 + Color.blue(px) * 11) / 100
            sumLuma += luma
            count++
        }
    }
    return count > 0 && (sumLuma / count) < 16L
}

private fun retrieveScaled(mmr: MediaMetadataRetriever, timeUs: Long, maxPx: Int): Bitmap? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        mmr.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, maxPx, maxPx)
    } else {
        mmr.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
    }
}

/**
 * Renders a cached real thumbnail for local photos and video files.
 * For videos, automatically skips black intro fade-ins by sampling deeper into the clip.
 */
@Composable
fun LocalMediaThumbnail(
    file: MediaFileRecord,
    diskFile: File?,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    val ext = file.ext.lowercase()
    val isImage = ext in IMAGE_EXTS_SET
    val isAudio = ext in AUDIO_EXTS_SET
    val isZip = ext == "zip"
    val isVideo = !isImage && !isAudio && !isZip

    val context = LocalContext.current
    val maxPx = remember(context) { DevicePerformanceProfile.get(context).thumbDecodePx }
    var frame by remember(file.fileId) {
        mutableStateOf(if (isVideo) videoFrameCache.get(file.fileId) else null)
    }

    LaunchedEffect(file.fileId, diskFile) {
        if (isVideo && frame == null && diskFile != null && diskFile.isFile) {
            val extracted = withContext(Dispatchers.IO) {
                runCatching {
                    val mmr = MediaMetadataRetriever()
                    try {
                        mmr.setDataSource(diskFile.absolutePath)
                        val durMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        val candidatesUs = buildList {
                            if (durMs > 12_000L) {
                                add(3_000_000L)
                                add(8_000_000L)
                                add((durMs * 1000L) / 4L)
                                add((durMs * 1000L) / 2L)
                            } else if (durMs > 2_000L) {
                                add((durMs * 1000L) / 3L)
                                add(1_000_000L)
                            } else {
                                add(500_000L)
                            }
                        }
                        var chosen: Bitmap? = null
                        for (tUs in candidatesUs) {
                            val bmp = retrieveScaled(mmr, tUs, maxPx) ?: continue
                            if (chosen == null) chosen = bmp
                            if (!isMostlyBlackFrame(bmp)) {
                                chosen = bmp
                                break
                            }
                        }
                        val finalBmp = chosen ?: mmr.frameAtTime
                        finalBmp?.let { videoFrameCache.put(file.fileId, it) }
                        finalBmp
                    } finally {
                        mmr.release()
                    }
                }.getOrNull()
            }
            if (extracted != null) frame = extracted
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when {
            isImage && diskFile != null -> AsyncImage(
                model = diskFile,
                contentDescription = file.filename,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            frame != null -> Image(
                bitmap = frame!!.asImageBitmap(),
                contentDescription = file.filename,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            isAudio -> Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(22.dp),
            )
            isZip -> Icon(
                imageVector = Icons.Rounded.FolderZip,
                contentDescription = null,
                tint = c.textSecondary,
                modifier = Modifier.size(22.dp),
            )
            else -> Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = c.textSecondary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
