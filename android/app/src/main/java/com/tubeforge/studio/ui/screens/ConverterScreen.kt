package com.tubeforge.studio.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.theme.StudioBorder
import com.tubeforge.studio.ui.theme.StudioCard
import com.tubeforge.studio.ui.theme.StudioInput
import com.tubeforge.studio.ui.theme.StudioMuted
import com.tubeforge.studio.ui.theme.StudioWarning
import com.tubeforge.studio.ui.theme.studioTextFieldColors

@Composable
fun ConverterScreen(
    state: TubeForgeUiState,
    onUploadUri: (Uri) -> Unit,
    onSelectLibraryFile: (String) -> Unit,
    onFormatChange: (String) -> Unit,
    onResolutionChange: (String) -> Unit,
    onPresetChange: (String) -> Unit,
    onBitrateChange: (String) -> Unit,
    onFpsChange: (String) -> Unit,
    onTrimStartChange: (String) -> Unit,
    onTrimEndChange: (String) -> Unit,
    onMuteChange: (Boolean) -> Unit,
    onStartConvert: () -> Unit,
) {
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadUri(uri)
    }

    val convertibleFiles = remember(state.files) {
        state.files
            .filter { it.ext.lowercase() !in NON_CONVERTIBLE_EXTS }
            .map { it.fileId to "[${it.source.uppercase()}] ${it.filename} (${formatBytes(it.sizeBytes)})" }
    }

    val probe = state.selectedProbe
    val audioOnly = probe != null && probe.videoCodec == null
    val noAudio = probe != null && probe.audioCodec == null

    val formatOptions = remember(state.profiles, audioOnly, noAudio) {
        state.profiles
            .filter { p ->
                !(audioOnly && p.kind != "audio") && !(noAudio && p.kind == "audio")
            }
            .map { it.key to it.label }
    }
    val selectedProfile = state.profiles.find { it.key == state.convertFormat }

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
                border = BorderStroke(1.dp, StudioBorder),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("1. Source Media", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    OutlinedButton(
                        onClick = { filePicker.launch("*/*") },
                        enabled = !state.isUploading && state.health != null,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Video or Audio from Phone")
                    }

                    if (state.isUploading) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(state.uploadLabel, style = MaterialTheme.typography.bodySmall, color = StudioMuted)
                            LinearProgressIndicator(
                                progress = { state.uploadProgress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                                trackColor = Color(0xFF1E293B),
                            )
                        }
                    }

                    if (convertibleFiles.isNotEmpty()) {
                        SimpleDropdown(
                            label = "Or pick from Workspace Library",
                            selectedKey = state.selectedFileId.orEmpty(),
                            options = convertibleFiles,
                            onSelect = onSelectLibraryFile,
                        )
                    }

                    probe?.let { info ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = StudioInput),
                            border = BorderStroke(1.dp, StudioBorder),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(info.filename, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Duration: ${info.durationString ?: "-"} · Size: ${formatBytes(info.sizeBytes)} · Bitrate: ${info.bitrateKbps?.let { "$it kb/s" } ?: "Variable"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioMuted,
                                )
                                Text(
                                    "Video: ${info.videoCodec ?: "None"}${if (info.width != null && info.height != null) " (${info.width}x${info.height})" else ""} · Audio: ${info.audioCodec ?: "None"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioMuted,
                                )
                                if (audioOnly) {
                                    Text(
                                        "Audio-only file detected: only audio formats are available.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioWarning,
                                    )
                                } else if (noAudio) {
                                    Text(
                                        "Silent video detected: audio extraction formats are disabled.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioWarning,
                                    )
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("2. Conversion Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    if (formatOptions.isNotEmpty()) {
                        SimpleDropdown(
                            label = "Output Format",
                            selectedKey = state.convertFormat,
                            options = formatOptions,
                            onSelect = onFormatChange,
                        )
                    }
                    selectedProfile?.description?.let { desc ->
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = StudioMuted)
                    }

                    if (selectedProfile?.supportsResolution == true) {
                        SimpleDropdown(
                            label = "Target Resolution",
                            selectedKey = state.convertResolution,
                            options = listOf(
                                "original" to "Keep Original",
                                "2160" to "2160p (4K)",
                                "1440" to "1440p (2K)",
                                "1080" to "1080p (Full HD)",
                                "720" to "720p (HD)",
                                "480" to "480p (SD)",
                                "360" to "360p",
                            ),
                            onSelect = onResolutionChange,
                        )
                    }

                    if (selectedProfile != null && selectedProfile.kind == "video") {
                        SimpleDropdown(
                            label = "Quality / Compression",
                            selectedKey = state.convertPreset,
                            options = listOf("high" to "High Quality", "balanced" to "Balanced", "compact" to "Compact"),
                            onSelect = onPresetChange,
                        )
                    }

                    if (selectedProfile?.supportsAudioBitrate == true && !state.convertMute) {
                        SimpleDropdown(
                            label = "Audio Bitrate",
                            selectedKey = state.convertBitrate,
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

                    if (selectedProfile != null && selectedProfile.kind != "audio") {
                        SimpleDropdown(
                            label = "Frame Rate (FPS)",
                            selectedKey = state.convertFps,
                            options = listOf(
                                "" to "Keep Original",
                                "60" to "60 fps",
                                "30" to "30 fps",
                                "24" to "24 fps",
                                "15" to "15 fps (GIF)",
                                "10" to "10 fps (Light GIF)",
                            ),
                            onSelect = onFpsChange,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = state.convertTrimStart,
                            onValueChange = onTrimStartChange,
                            label = { Text("Trim Start") },
                            placeholder = { Text("00:05") },
                            shape = RoundedCornerShape(14.dp),
                            colors = studioTextFieldColors(),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = state.convertTrimEnd,
                            onValueChange = onTrimEndChange,
                            label = { Text("Trim End") },
                            placeholder = { Text("00:25") },
                            shape = RoundedCornerShape(14.dp),
                            colors = studioTextFieldColors(),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (selectedProfile?.kind == "video") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = state.convertMute, onCheckedChange = onMuteChange)
                            Text("Strip audio track (silent video)", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Button(
                        onClick = onStartConvert,
                        enabled = !state.isQueueingConvert && state.selectedFileId != null,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Icon(Icons.Rounded.Transform, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (state.isQueueingConvert) "Queueing..." else "Convert Media")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(112.dp)) }
    }
}
