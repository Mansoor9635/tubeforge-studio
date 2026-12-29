package com.tubeforge.studio.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.SlimProgressBar
import com.tubeforge.studio.ui.components.StudioBottomSheetOverlay
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import com.tubeforge.studio.ui.theme.studioTextFieldColors

/**
 * Shared-sheet media converter workflow:
 * 1. Choose media -> 2. Output format -> 3. Optional settings -> Convert media.
 */
@Composable
fun ConverterSheetOverlay(
    visible: Boolean,
    state: TubeForgeUiState,
    onDismiss: () -> Unit,
    onImportUri: (Uri) -> Unit,
    onSelectFile: (String) -> Unit,
    onFormatChange: (String) -> Unit,
    onResolutionChange: (String) -> Unit,
    onPresetChange: (String) -> Unit,
    onBitrateChange: (String) -> Unit,
    onFpsChange: (String) -> Unit,
    onTrimStartChange: (String) -> Unit,
    onTrimEndChange: (String) -> Unit,
    onMuteChange: (Boolean) -> Unit,
    onConvert: () -> Unit,
) {
    val c = LocalStudioColors.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onImportUri(uri)
    }
    var showAdvanced by remember { mutableStateOf(false) }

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

    StudioBottomSheetOverlay(
        visible = visible,
        onDismiss = onDismiss,
        title = "Convert media",
        closeContentDescription = "Close converter",
    ) {
        // Step 1: Select media
        Text("1. Choose media", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)

        OutlinedButton(
            onClick = { filePicker.launch("*/*") },
            enabled = !state.isUploading && state.health != null,
            shape = RoundedCornerShape(StudioRadius.input),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (probe != null) "Choose a different file" else "Choose from device")
        }

        if (state.isUploading) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(state.uploadLabel, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                SlimProgressBar(progress = state.uploadProgress)
            }
        }

        if (convertibleFiles.isNotEmpty()) {
            StudioDropdown("Or select from My Library", state.selectedFileId.orEmpty(), convertibleFiles, onSelectFile)
        }

        probe?.let { info ->
            StudioCard(elevated = true) {
                Column(modifier = Modifier.padding(StudioSpace.md), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(info.filename, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                    Text(
                        "${info.durationString ?: "-"} · ${formatBytes(info.sizeBytes)} · ${info.width?.let { "${it}×${info.height}" } ?: "Audio only"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
            }
        }

        // Step 2: Output format
        if (formatOptions.isNotEmpty()) {
            Text("2. Output format", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
            StudioDropdown("Format", state.convertFormat, formatOptions, onFormatChange)
        }

        // Step 3: Optional settings (collapsed by default)
        StudioCard(onClick = { showAdvanced = !showAdvanced }) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioSpace.base, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Optional settings", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                    Icon(
                        if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (showAdvanced) "Hide optional settings" else "Show optional settings",
                        tint = c.textSecondary,
                    )
                }
                AnimatedVisibility(visible = showAdvanced, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column(
                        modifier = Modifier.padding(start = StudioSpace.base, end = StudioSpace.base, bottom = StudioSpace.base),
                        verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                    ) {
                        if (selectedProfile?.supportsResolution == true) {
                            StudioDropdown(
                                "Resolution",
                                state.convertResolution,
                                listOf("original" to "Original", "2160" to "4K", "1440" to "2K", "1080" to "1080p", "720" to "720p", "480" to "480p", "360" to "360p"),
                                onResolutionChange,
                            )
                        }
                        if (selectedProfile?.kind == "video") {
                            StudioDropdown(
                                "Quality",
                                state.convertPreset,
                                listOf("high" to "High quality", "balanced" to "Balanced", "compact" to "Smaller file"),
                                onPresetChange,
                            )
                        }
                        if (selectedProfile?.supportsAudioBitrate == true && !state.convertMute) {
                            StudioDropdown(
                                "Audio bitrate",
                                state.convertBitrate,
                                listOf("320k" to "320 kbps", "256k" to "256 kbps", "192k" to "192 kbps", "128k" to "128 kbps", "96k" to "96 kbps"),
                                onBitrateChange,
                            )
                        }
                        if (selectedProfile != null && selectedProfile.kind != "audio") {
                            StudioDropdown(
                                "Frame rate",
                                state.convertFps,
                                listOf("" to "Original", "60" to "60 fps", "30" to "30 fps", "24" to "24 fps", "15" to "15 fps (GIF)", "10" to "10 fps (Light GIF)"),
                                onFpsChange,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = state.convertTrimStart,
                                onValueChange = onTrimStartChange,
                                label = { Text("Start time") },
                                placeholder = { Text("00:05") },
                                shape = RoundedCornerShape(StudioRadius.input),
                                colors = studioTextFieldColors(),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = state.convertTrimEnd,
                                onValueChange = onTrimEndChange,
                                label = { Text("End time") },
                                placeholder = { Text("00:25") },
                                shape = RoundedCornerShape(StudioRadius.input),
                                colors = studioTextFieldColors(),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (selectedProfile?.kind == "video") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { onMuteChange(!state.convertMute) },
                            ) {
                                Checkbox(
                                    checked = state.convertMute,
                                    onCheckedChange = onMuteChange,
                                    colors = CheckboxDefaults.colors(checkedColor = c.accent),
                                )
                                Text("Remove audio track", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        if (state.selectedFileId == null) {
            Text(
                text = "Select a file above to enable conversion.",
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        Button(
            onClick = onConvert,
            enabled = state.selectedFileId != null,
            shape = RoundedCornerShape(StudioRadius.button),
            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text("Convert media · ${state.convertFormat.uppercase()}", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(2.dp))
    }
}
