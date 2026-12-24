package com.tubeforge.studio.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.detectPlatform
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.JobProgressCard
import com.tubeforge.studio.ui.components.StatusPill
import com.tubeforge.studio.ui.components.StudioSurface
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.studioTextFieldColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloaderScreen(
    state: TubeForgeUiState,
    onUrlChange: (String) -> Unit,
    onInspect: () -> Unit,
    onModeChange: (String) -> Unit,
    onFormatChange: (String) -> Unit,
    onQualityChange: (String) -> Unit,
    onPresetChange: (String) -> Unit,
    onBitrateChange: (String) -> Unit,
    onTrimStartChange: (String) -> Unit,
    onTrimEndChange: (String) -> Unit,
    onCompatChange: (Boolean) -> Unit,
    onStartDownload: () -> Unit,
    onCancelJob: (String) -> Unit,
    onSaveJob: (JobRecord) -> Unit,
    onShareJob: (JobRecord) -> Unit,
    onConvertFile: (String) -> Unit,
    onDismissJob: (String) -> Unit,
) {
    val c = LocalStudioColors.current
    val context = LocalContext.current
    val inspected = state.inspectedInfo
    val detectedPlatform = detectPlatform(state.urlInput) ?: inspected?.platform
    val isMeta = detectedPlatform == "instagram" || detectedPlatform == "facebook"
    val isImageOrCarousel = (inspected?.platform == "instagram" || inspected?.platform == "facebook") &&
        (inspected.mediaType == "image" || inspected.mediaType == "carousel")

    val formatOptions = remember(state.profiles, state.downloadMode, isMeta) {
        buildList {
            if (isMeta && state.downloadMode == "video") add("original" to "Original (photo / video / ZIP)")
            state.profiles
                .filter { if (state.downloadMode == "audio") it.kind == "audio" else it.kind != "audio" }
                .forEach { add(it.key to it.label) }
        }
    }
    val qualityTiers = remember(state.inspectedInfo) {
        state.inspectedInfo?.qualityChoices?.takeIf { it.isNotEmpty() }
            ?: listOf("best", "2160", "1440", "1080", "720", "480", "360")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Spacer(Modifier.height(2.dp)) }

        item {
            StudioSurface {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Source link", style = MaterialTheme.typography.titleMedium)
                        if (detectedPlatform != null) {
                            StatusPill(
                                text = when (detectedPlatform) {
                                    "instagram" -> "Instagram"
                                    "facebook" -> "Facebook"
                                    else -> "YouTube"
                                },
                                tint = when (detectedPlatform) {
                                    "instagram" -> c.instagram
                                    "facebook" -> c.facebook
                                    else -> c.youtube
                                },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = state.urlInput,
                        onValueChange = onUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = studioTextFieldColors(),
                        singleLine = true,
                        placeholder = { Text("Paste YouTube, Instagram, or Facebook URL") },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (state.urlInput.isNotBlank()) {
                                    IconButton(onClick = { onUrlChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear link", tint = c.muted)
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = cb.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                        if (!clip.isNullOrBlank()) onUrlChange(clip.trim())
                                    },
                                ) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste link", tint = c.accent)
                                }
                            }
                        },
                    )

                    OutlinedButton(
                        onClick = onInspect,
                        enabled = !state.isInspecting && state.urlInput.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) {
                        if (state.isInspecting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = c.accent)
                            Spacer(Modifier.width(8.dp))
                            Text("Inspecting...")
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Inspect link")
                        }
                    }

                    AnimatedVisibility(
                        visible = state.inspectedInfo != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut(),
                    ) {
                        state.inspectedInfo?.let { info ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(c.chrome),
                                ) {
                                    if (!info.thumbnail.isNullOrBlank()) {
                                        AsyncImage(
                                            model = info.thumbnail,
                                            contentDescription = info.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    val badge = when (info.mediaType) {
                                        "carousel" -> "${info.itemCount} items"
                                        "image" -> "Photo"
                                        else -> info.durationString ?: "Video"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xDD0C0C0F))
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                    ) {
                                        Text(badge, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                    }
                                }
                                Text(info.title, style = MaterialTheme.typography.titleSmall)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (!info.uploader.isNullOrBlank()) StatusPill(text = info.uploader, tint = c.muted)
                                    if (info.mediaType == "carousel") StatusPill(text = "Carousel (ZIP)", tint = c.indigo)
                                    else if (info.mediaType == "image") StatusPill(text = "Image", tint = c.indigo)
                                }
                                if (!info.description.isNullOrBlank()) {
                                    Text(info.description, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            StudioSurface {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Download options", style = MaterialTheme.typography.titleMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.downloadMode == "video",
                            onClick = { onModeChange("video") },
                            label = { Text("Video / Post") },
                        )
                        FilterChip(
                            selected = state.downloadMode == "audio",
                            onClick = { onModeChange("audio") },
                            label = { Text("Audio only") },
                            enabled = !isImageOrCarousel,
                        )
                    }

                    if (state.downloadMode == "video" && !isImageOrCarousel) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Resolution", style = MaterialTheme.typography.labelMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                qualityTiers.forEach { q ->
                                    val selected = state.downloadQuality == q
                                    val label = when (q) {
                                        "best" -> "Best"
                                        "2160" -> "4K"
                                        "1440" -> "2K"
                                        else -> "${q}p"
                                    }
                                    Surface(
                                        modifier = Modifier.clickable { onQualityChange(q) },
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (selected) c.accentSoft else c.chrome,
                                        border = BorderStroke(1.dp, if (selected) c.accent else c.border),
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) c.accent else c.textSecondary,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    SimpleDropdown("Format", state.downloadFormat, formatOptions, onFormatChange)

                    val selectedProfile = state.profiles.find { it.key == state.downloadFormat }
                    val isOriginal = state.downloadFormat == "original"
                    if (!isOriginal && state.downloadMode == "video" && state.downloadFormat != "gif") {
                        SimpleDropdown(
                            "Quality",
                            state.downloadPreset,
                            listOf("high" to "High quality", "balanced" to "Balanced", "compact" to "Compact"),
                            onPresetChange,
                        )
                    }
                    if (!isOriginal && (selectedProfile?.supportsAudioBitrate == true || state.downloadMode == "audio")) {
                        SimpleDropdown(
                            "Audio bitrate",
                            state.downloadBitrate,
                            listOf("320k" to "320 kbps", "256k" to "256 kbps", "192k" to "192 kbps", "128k" to "128 kbps", "96k" to "96 kbps"),
                            onBitrateChange,
                        )
                    }

                    if (!isImageOrCarousel) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = state.downloadTrimStart,
                                onValueChange = onTrimStartChange,
                                label = { Text("Trim start") },
                                placeholder = { Text("00:30") },
                                shape = RoundedCornerShape(10.dp),
                                colors = studioTextFieldColors(),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = state.downloadTrimEnd,
                                onValueChange = onTrimEndChange,
                                label = { Text("Trim end") },
                                placeholder = { Text("02:15") },
                                shape = RoundedCornerShape(10.dp),
                                colors = studioTextFieldColors(),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (!isOriginal && state.downloadMode == "video" && !isImageOrCarousel) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = state.downloadCompatReencode, onCheckedChange = onCompatChange)
                            Text("Transcode to universal H.264 / AAC", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                    }

                    Text("Saves to Downloads/TubeForgeStudio on your phone.", style = MaterialTheme.typography.bodySmall)

                    Button(
                        onClick = onStartDownload,
                        enabled = !state.isQueueingDownload && state.urlInput.isNotBlank() && state.health != null,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (state.isInitializing) "Preparing engine..." else "Start download")
                    }
                }
            }
        }

        if (state.jobs.isNotEmpty()) {
            item { Text("Active & recent progress", style = MaterialTheme.typography.titleMedium) }
            items(state.jobs.take(5), key = { it.jobId }) { job ->
                JobProgressCard(job, onCancelJob, onSaveJob, onShareJob, onConvertFile, onDismissJob)
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleDropdown(
    label: String,
    selectedKey: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedKey }?.second ?: selectedKey

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            shape = RoundedCornerShape(10.dp),
            colors = studioTextFieldColors(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
            singleLine = true,
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (key, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelect(key)
                        expanded = false
                    },
                )
            }
        }
    }
}
