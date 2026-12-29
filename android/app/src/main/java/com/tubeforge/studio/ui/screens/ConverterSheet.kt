package com.tubeforge.studio.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.GlassSurface
import com.tubeforge.studio.ui.components.SlimProgressBar
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioIconButton
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioMotion
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import com.tubeforge.studio.ui.theme.studioTextFieldColors

/**
 * Floating frosted Converter sheet preserving all 13 FFmpeg profiles, probe, trim, mute, FPS & bitrate.
 * Accessible from Library so everyday screens stay uncluttered.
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

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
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
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(StudioMotion.sheetSpring()) { it / 2 } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(200)) { it / 2 } + fadeOut(tween(150)),
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StudioSpace.sm, vertical = StudioSpace.sm)
                    .navigationBarsPadding(),
                shape = RoundedCornerShape(StudioRadius.sheet),
                blurRadius = 30.dp,
                strong = true,
                shadowElevation = 20.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = StudioSpace.screen, vertical = StudioSpace.md),
                    verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(width = 38.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(c.borderStrong),
                        )
                        StudioIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close converter",
                            tint = c.textMuted,
                            onClick = onDismiss,
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )
                    }

                    Text("Convert media", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)

                    OutlinedButton(
                        onClick = { filePicker.launch("*/*") },
                        enabled = !state.isUploading && state.health != null,
                        shape = RoundedCornerShape(StudioRadius.md),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Choose video or audio file")
                    }

                    if (state.isUploading) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(state.uploadLabel, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                            SlimProgressBar(progress = state.uploadProgress)
                        }
                    }

                    if (convertibleFiles.isNotEmpty()) {
                        StudioDropdown("Or pick from Library", state.selectedFileId.orEmpty(), convertibleFiles, onSelectFile)
                    }

                    probe?.let { info ->
                        StudioCard(elevated = true) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(info.filename, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                Text(
                                    "${info.durationString ?: "-"} · ${formatBytes(info.sizeBytes)} · ${info.width?.let { "${it}×${info.height}" } ?: "Audio only"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                        }
                    }

                    if (formatOptions.isNotEmpty()) {
                        StudioDropdown("Output format", state.convertFormat, formatOptions, onFormatChange)
                    }

                    StudioCard(onClick = { showAdvanced = !showAdvanced }) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = StudioSpace.base, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("More options", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                                Icon(
                                    if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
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
                                            "Compression",
                                            state.convertPreset,
                                            listOf("high" to "High quality", "balanced" to "Balanced", "compact" to "Compact"),
                                            onPresetChange,
                                        )
                                    }
                                    if (selectedProfile?.supportsAudioBitrate == true && !state.convertMute) {
                                        StudioDropdown(
                                            "Audio quality",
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
                                            label = { Text("Start") },
                                            placeholder = { Text("00:05") },
                                            shape = RoundedCornerShape(StudioRadius.sm),
                                            colors = studioTextFieldColors(),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = state.convertTrimEnd,
                                            onValueChange = onTrimEndChange,
                                            label = { Text("End") },
                                            placeholder = { Text("00:25") },
                                            shape = RoundedCornerShape(StudioRadius.sm),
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
                                            Text("Remove audio", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.selectedFileId == null) {
                        Text(
                            text = "Choose a media file above to unlock conversion.",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }
                    Button(
                        onClick = onConvert,
                        enabled = state.selectedFileId != null,
                        shape = RoundedCornerShape(StudioRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Text("Convert to ${state.convertFormat.uppercase()}", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}
