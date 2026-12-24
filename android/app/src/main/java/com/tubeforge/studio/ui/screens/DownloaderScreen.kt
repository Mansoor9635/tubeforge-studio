package com.tubeforge.studio.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.tubeforge.studio.ui.theme.StudioAccent
import com.tubeforge.studio.ui.theme.StudioBorder
import com.tubeforge.studio.ui.theme.StudioCard
import com.tubeforge.studio.ui.theme.StudioFacebook
import com.tubeforge.studio.ui.theme.StudioInstagram
import com.tubeforge.studio.ui.theme.StudioMuted
import com.tubeforge.studio.ui.theme.StudioWhatsApp
import com.tubeforge.studio.ui.theme.StudioYouTube
import com.tubeforge.studio.ui.theme.studioTextFieldColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    val context = LocalContext.current
    val inspected = state.inspectedInfo
    val detectedPlatform = detectPlatform(state.urlInput) ?: inspected?.platform
    val isInstagram = detectedPlatform == "instagram"
    val isFacebook = detectedPlatform == "facebook"
    val isMeta = isInstagram || isFacebook
    val isImageOrCarousel = (inspected?.platform == "instagram" || inspected?.platform == "facebook") &&
        (inspected.mediaType == "image" || inspected.mediaType == "carousel")

    val formatOptions = remember(state.profiles, state.downloadMode, isMeta) {
        buildList {
            if (isMeta && state.downloadMode == "video") {
                add("original" to "Original (Photo / Video / ZIP)")
            }
            state.profiles
                .filter { if (state.downloadMode == "audio") it.kind == "audio" else it.kind != "audio" }
                .forEach { add(it.key to it.label) }
        }
    }
    val qualityOptions = remember(state.inspectedInfo) {
        val tiers = state.inspectedInfo?.qualityChoices?.takeIf { it.isNotEmpty() }
            ?: listOf("best", "2160", "1440", "1080", "720", "480", "360")
        tiers.map { q ->
            q to when (q) {
                "best" -> "Best Available"
                "2160" -> "2160p (4K)"
                "1440" -> "1440p (2K)"
                "1080" -> "1080p (Full HD)"
                "720" -> "720p (HD)"
                "480" -> "480p (SD)"
                else -> "${q}p"
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = StudioCard),
                border = BorderStroke(1.dp, StudioAccent.copy(alpha = 0.34f)),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Omni-Media Downloader",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (detectedPlatform != null) {
                            StatusPill(
                                text = when (detectedPlatform) {
                                    "instagram" -> "Instagram"
                                    "facebook" -> "Facebook"
                                    else -> "YouTube"
                                },
                                tint = when (detectedPlatform) {
                                    "instagram" -> StudioInstagram
                                    "facebook" -> StudioFacebook
                                    else -> StudioYouTube
                                },
                            )
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(text = "YouTube 4K", tint = StudioYouTube)
                        StatusPill(text = "IG Reels/Posts", tint = StudioInstagram)
                        StatusPill(text = "FB Videos/Stories", tint = StudioFacebook)
                        StatusPill(text = "WA Status", tint = StudioWhatsApp)
                    }

                    Text(
                        text = "Paste a YouTube video/short link, public Instagram post/reel/carousel, or public Facebook video, reel, post, or story link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )

                    OutlinedTextField(
                        value = state.urlInput,
                        onValueChange = onUrlChange,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = studioTextFieldColors(),
                        textStyle = MaterialTheme.typography.bodyLarge,
                        label = { Text("Video, Post or Story URL") },
                        placeholder = { Text("YouTube, Instagram, or Facebook link...") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = cb.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                    if (!clip.isNullOrBlank()) onUrlChange(clip.trim())
                                },
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste link")
                            }
                        },
                    )

                    OutlinedButton(
                        onClick = onInspect,
                        enabled = !state.isInspecting && state.urlInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (state.isInspecting) {
                            CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Inspecting...")
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Inspect Link")
                        }
                    }

                    AnimatedVisibility(
                        visible = state.inspectedInfo != null,
                        enter = fadeIn() + scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)) + expandVertically(),
                        exit = fadeOut(),
                    ) {
                        state.inspectedInfo?.let { info ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF070B18)),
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
                                        "carousel" -> "${info.itemCount} items (ZIP)"
                                        "image" -> "Photo"
                                        else -> info.durationString ?: "Video"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(8.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color(0xDD050713))
                                            .padding(horizontal = 9.dp, vertical = 3.dp),
                                    ) {
                                        Text(badge, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                    }
                                }
                                Text(info.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        text = when (info.platform) {
                                            "instagram" -> "Instagram"
                                            "facebook" -> "Facebook"
                                            else -> "YouTube"
                                        },
                                        tint = when (info.platform) {
                                            "instagram" -> StudioInstagram
                                            "facebook" -> StudioFacebook
                                            else -> StudioYouTube
                                        },
                                    )
                                    if (!info.uploader.isNullOrBlank()) {
                                        StatusPill(text = info.uploader, tint = StudioMuted)
                                    }
                                    if (info.mediaType == "carousel") {
                                        StatusPill(text = "${info.itemCount} items", tint = StudioAccent)
                                    } else if (info.mediaType == "image") {
                                        StatusPill(text = "Image Post", tint = StudioAccent)
                                    }
                                }
                                if (!info.description.isNullOrBlank()) {
                                    Text(info.description, style = MaterialTheme.typography.bodySmall, color = StudioMuted, maxLines = 3)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = StudioCard),
                border = BorderStroke(1.dp, StudioBorder),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Output Configuration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.downloadMode == "video",
                            onClick = { onModeChange("video") },
                            label = { Text("Video / Post") },
                        )
                        FilterChip(
                            selected = state.downloadMode == "audio",
                            onClick = { onModeChange("audio") },
                            label = { Text("Audio Only") },
                            enabled = !isImageOrCarousel,
                        )
                    }

                    SimpleDropdown(
                        label = "Target Format",
                        selectedKey = state.downloadFormat,
                        options = formatOptions,
                        onSelect = onFormatChange,
                    )

                    if (state.downloadMode == "video" && !isImageOrCarousel) {
                        SimpleDropdown(
                            label = "Max Resolution",
                            selectedKey = state.downloadQuality,
                            options = qualityOptions,
                            onSelect = onQualityChange,
                        )
                    }

                    val selectedProfile = state.profiles.find { it.key == state.downloadFormat }
                    val isOriginal = state.downloadFormat == "original"
                    if (!isOriginal && state.downloadMode == "video" && state.downloadFormat != "gif") {
                        SimpleDropdown(
                            label = "Encoding Quality",
                            selectedKey = state.downloadPreset,
                            options = listOf("high" to "High Quality", "balanced" to "Balanced", "compact" to "Compact"),
                            onSelect = onPresetChange,
                        )
                    }

                    if (!isOriginal && (selectedProfile?.supportsAudioBitrate == true || state.downloadMode == "audio")) {
                        SimpleDropdown(
                            label = "Audio Bitrate",
                            selectedKey = state.downloadBitrate,
                            options = listOf(
                                "320k" to "320 kbps",
                                "256k" to "256 kbps",
                                "192k" to "192 kbps",
                                "128k" to "128 kbps",
                                "96k" to "96 kbps",
                            ),
                            onSelect = onBitrateChange,
                        )
                    }

                    if (!isImageOrCarousel) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = state.downloadTrimStart,
                                onValueChange = onTrimStartChange,
                                label = { Text("Trim Start") },
                                placeholder = { Text("00:30") },
                                shape = RoundedCornerShape(14.dp),
                                colors = studioTextFieldColors(),
                                textStyle = MaterialTheme.typography.bodyMedium,
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = state.downloadTrimEnd,
                                onValueChange = onTrimEndChange,
                                label = { Text("Trim End") },
                                placeholder = { Text("02:15") },
                                shape = RoundedCornerShape(14.dp),
                                colors = studioTextFieldColors(),
                                textStyle = MaterialTheme.typography.bodyMedium,
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (!isOriginal && state.downloadMode == "video" && !isImageOrCarousel) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = state.downloadCompatReencode, onCheckedChange = onCompatChange)
                            Text(
                                "Transcode to H.264 / AAC for universal playback",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    Button(
                        onClick = onStartDownload,
                        enabled = !state.isQueueingDownload && state.urlInput.isNotBlank() && state.health != null,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                state.isInitializing -> "Preparing Engine..."
                                state.isQueueingDownload -> "Queueing..."
                                else -> "Start Download"
                            }
                        )
                    }
                }
            }
        }

        if (state.jobs.isNotEmpty()) {
            item {
                Text(
                    "Recent Activity",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(state.jobs.take(4), key = { it.jobId }) { job ->
                JobProgressCard(
                    job = job,
                    onCancel = onCancelJob,
                    onSave = onSaveJob,
                    onShare = onShareJob,
                    onConvert = onConvertFile,
                    onDismiss = onDismissJob,
                )
            }
        }

        item { Spacer(Modifier.height(112.dp)) }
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
            shape = RoundedCornerShape(14.dp),
            colors = studioTextFieldColors(),
            textStyle = MaterialTheme.typography.bodyLarge,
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
