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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.StudioSurface
import com.tubeforge.studio.ui.theme.LocalStudioColors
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
    val c = LocalStudioColors.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadUri(uri)
    }

    val convertibleFiles = remember(state.files) {
        state.files
            .filter { it.ext.lowercase() !in NON_CONVERTIBLE_EXTS }
            .map { it.fileId to "${it.filename} (${formatBytes(it.sizeBytes)})" }
    }

    val probe = state.selectedProbe
    val audioOnly = probe != null && probe.videoCodec == null
    val noAudio = probe != null && probe.audioCodec == null

    val formatOptions = remember(state.profiles, audioOnly, noAudio) {
        state.profiles
            .filter { p -> !(audioOnly && p.kind != "audio") && !(noAudio && p.kind == "audio") }
            .map { it.key to it.label }
    }
    val selectedProfile = state.profiles.find { it.key == state.convertFormat }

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
                    Text("Source media", style = MaterialTheme.typography.titleMedium)

                    OutlinedButton(
                        onClick = { filePicker.launch("*/*") },
                        enabled = !state.isUploading && state.health != null,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Import video or audio")
                    }

                    if (state.isUploading) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(state.uploadLabel, style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(
                                progress = { state.uploadProgress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)),
                                color = c.accent,
                                trackColor = c.border,
                            )
                        }
                    }

                    if (convertibleFiles.isNotEmpty()) {
                        SimpleDropdown("Or pick from history", state.selectedFileId.orEmpty(), convertibleFiles, onSelectLibraryFile)
                    }

                    probe?.let { info ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = c.chrome,
                            border = BorderStroke(1.dp, c.border),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(info.filename, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${info.durationString ?: "-"} · ${formatBytes(info.sizeBytes)} · ${info.bitrateKbps?.let { "$it kb/s" } ?: "Variable"}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Text(
                                    "Video: ${info.videoCodec ?: "None"}${if (info.width != null && info.height != null) " (${info.width}×${info.height})" else ""} · Audio: ${info.audioCodec ?: "None"}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                if (audioOnly) {
                                    Text("Audio-only file: only audio outputs are available.", style = MaterialTheme.typography.bodySmall, color = c.warning)
                                } else if (noAudio) {
                                    Text("Silent video: audio extraction formats are disabled.", style = MaterialTheme.typography.bodySmall, color = c.warning)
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
                    Text("Output settings", style = MaterialTheme.typography.titleMedium)

                    if (formatOptions.isNotEmpty()) {
                        SimpleDropdown("Output format", state.convertFormat, formatOptions, onFormatChange)
                    }
                    selectedProfile?.description?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

                    if (selectedProfile?.supportsResolution == true) {
                        SimpleDropdown(
                            "Resolution",
                            state.convertResolution,
                            listOf("original" to "Keep original", "2160" to "2160p (4K)", "1440" to "1440p (2K)", "1080" to "1080p", "720" to "720p", "480" to "480p", "360" to "360p"),
                            onResolutionChange,
                        )
                    }
                    if (selectedProfile != null && selectedProfile.kind == "video") {
                        SimpleDropdown(
                            "Quality",
                            state.convertPreset,
                            listOf("high" to "High quality", "balanced" to "Balanced", "compact" to "Compact"),
                            onPresetChange,
                        )
                    }
                    if (selectedProfile?.supportsAudioBitrate == true && !state.convertMute) {
                        SimpleDropdown(
                            "Audio bitrate",
                            state.convertBitrate,
                            listOf("320k" to "320 kbps", "256k" to "256 kbps", "192k" to "192 kbps", "128k" to "128 kbps", "96k" to "96 kbps"),
                            onBitrateChange,
                        )
                    }
                    if (selectedProfile != null && selectedProfile.kind != "audio") {
                        SimpleDropdown(
                            "Frame rate",
                            state.convertFps,
                            listOf("" to "Keep original", "60" to "60 fps", "30" to "30 fps", "24" to "24 fps", "15" to "15 fps (GIF)", "10" to "10 fps (Light GIF)"),
                            onFpsChange,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = state.convertTrimStart,
                            onValueChange = onTrimStartChange,
                            label = { Text("Trim start") },
                            placeholder = { Text("00:05") },
                            shape = RoundedCornerShape(10.dp),
                            colors = studioTextFieldColors(),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = state.convertTrimEnd,
                            onValueChange = onTrimEndChange,
                            label = { Text("Trim end") },
                            placeholder = { Text("00:25") },
                            shape = RoundedCornerShape(10.dp),
                            colors = studioTextFieldColors(),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (selectedProfile?.kind == "video") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = state.convertMute, onCheckedChange = onMuteChange)
                            Text("Strip audio track (silent video)", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                    }

                    Text("Output saves inside workspace & ready to export to Downloads.", style = MaterialTheme.typography.bodySmall)

                    Button(
                        onClick = onStartConvert,
                        enabled = !state.isQueueingConvert && state.selectedFileId != null,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Transform, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (state.isQueueingConvert) "Queueing..." else "Convert media")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
