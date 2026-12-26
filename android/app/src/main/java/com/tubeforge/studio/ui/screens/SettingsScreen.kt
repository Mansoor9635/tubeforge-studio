package com.tubeforge.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.SectionHeader
import com.tubeforge.studio.ui.components.SlimProgressBar
import com.tubeforge.studio.ui.components.StatusBadge
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioSegmentedControl
import com.tubeforge.studio.ui.components.StudioTopBar
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import com.tubeforge.studio.ui.theme.studioTextFieldColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun SettingsScreen(
    state: TubeForgeUiState,
    hazeState: HazeState,
    onThemeModeChange: (String) -> Unit,
    onReduceTransparencyChange: (Boolean) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onSaveFolderChange: (String) -> Unit,
    onDefaultQualityChange: (String) -> Unit,
    onDefaultFormatChange: (String) -> Unit,
    onRetryInit: () -> Unit,
    onUpdateYtDlp: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onInstallPendingApk: () -> Unit,
    onClearTempCache: () -> Unit,
) {
    val c = LocalStudioColors.current
    val health = state.health
    var editFolderDialog by remember { mutableStateOf(false) }
    var folderDraft by remember(state.saveFolder) { mutableStateOf(state.saveFolder) }

    if (editFolderDialog) {
        AlertDialog(
            onDismissRequest = { editFolderDialog = false },
            containerColor = c.surface,
            title = { Text("Save folder", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Inside your phone's Downloads folder.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    OutlinedTextField(
                        value = folderDraft,
                        onValueChange = { folderDraft = it },
                        singleLine = true,
                        shape = RoundedCornerShape(StudioRadius.sm),
                        colors = studioTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveFolderChange(folderDraft)
                        editFolderDialog = false
                    },
                    shape = RoundedCornerShape(StudioRadius.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editFolderDialog = false }) { Text("Cancel", color = c.textSecondary) }
            },
        )
    }

    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize().background(c.canvas)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
            contentPadding = PaddingValues(
                top = StudioSpace.topBarHeight + 56.dp,
                bottom = StudioSpace.tabBarHeight + 52.dp,
                start = StudioSpace.base,
                end = StudioSpace.base,
            ),
            verticalArrangement = Arrangement.spacedBy(StudioSpace.lg),
        ) {
            // Appearance
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    SectionHeader("Appearance")
                    StudioCard {
                        Column(
                            modifier = Modifier.padding(StudioSpace.base),
                            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                        ) {
                            StudioSegmentedControl(
                                options = listOf("system" to "System", "light" to "Light", "dark" to "Dark"),
                                selectedKey = state.themeMode,
                                onSelect = onThemeModeChange,
                            )
                            HorizontalDivider(color = c.border)
                            SettingSwitchRow(
                                title = "Reduce transparency",
                                subtitle = "Use solid surfaces on floating bars and sheets.",
                                checked = state.reduceTransparency,
                                onCheckedChange = onReduceTransparencyChange,
                            )
                        }
                    }
                }
            }

            // Downloads
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    SectionHeader("Downloads")
                    StudioCard {
                        Column(modifier = Modifier.padding(StudioSpace.base), verticalArrangement = Arrangement.spacedBy(StudioSpace.md)) {
                            SettingRow(
                                title = "Save location",
                                value = "Downloads/${state.saveFolder}",
                                onClick = { editFolderDialog = true },
                            )
                            HorizontalDivider(color = c.border)
                            SettingSwitchRow(
                                title = "Wi-Fi only",
                                subtitle = "Pause new downloads when on mobile data.",
                                checked = state.wifiOnly,
                                onCheckedChange = onWifiOnlyChange,
                            )
                            HorizontalDivider(color = c.border)
                            StudioDropdown(
                                "Default quality",
                                state.defaultQuality,
                                listOf("best" to "Best", "2160" to "4K", "1440" to "2K", "1080" to "1080p", "720" to "720p", "480" to "480p"),
                                onDefaultQualityChange,
                            )
                            StudioDropdown(
                                "Default format",
                                state.defaultFormat,
                                listOf("mp4" to "MP4 (Video)", "mkv" to "MKV (Video)", "webm" to "WebM (Video)", "mp3" to "MP3 (Audio)", "m4a" to "M4A (Audio)"),
                                onDefaultFormatChange,
                            )
                        }
                    }
                }
            }

            // Storage
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    SectionHeader("Storage")
                    StudioCard {
                        Column(modifier = Modifier.padding(StudioSpace.base), verticalArrangement = Arrangement.spacedBy(StudioSpace.md)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Workspace used", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                Text(formatBytes(state.storageUsageBytes), style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Available on device", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                Text(formatBytes(state.deviceFreeBytes), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                            }
                            val pct = if (state.deviceTotalBytes > 0 && state.storageUsageBytes > 0) {
                                (state.storageUsageBytes.toFloat() / state.deviceTotalBytes.toFloat()).coerceIn(0.01f, 1f)
                            } else 0f
                            SlimProgressBar(progress = pct)
                            Text(
                                text = "Clear temporary files",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.accent,
                                modifier = Modifier
                                    .clickable(onClick = onClearTempCache)
                                    .padding(vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Updates & Engine
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    SectionHeader("Updates & engine")
                    StudioCard {
                        Column(modifier = Modifier.padding(StudioSpace.base), verticalArrangement = Arrangement.spacedBy(StudioSpace.md)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("TubeForge app", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                    Text(
                                        state.availableAppUpdate?.let { "Version ${it.latestVersion} available" } ?: "Version ${state.appVersion}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
                                    )
                                }
                                StatusBadge(
                                    text = state.availableAppUpdate?.let { "Update" } ?: "Current",
                                    tint = if (state.availableAppUpdate != null) c.accent else c.success,
                                )
                            }

                            if (state.isDownloadingAppUpdate) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(state.appUpdateStatus, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                    SlimProgressBar(progress = state.appUpdateProgress)
                                }
                            } else if (state.pendingInstallApk != null) {
                                Button(
                                    onClick = onInstallPendingApk,
                                    shape = RoundedCornerShape(StudioRadius.md),
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                ) { Text("Install update", fontWeight = FontWeight.SemiBold) }
                            } else if (state.availableAppUpdate != null) {
                                Button(
                                    onClick = onDownloadAppUpdate,
                                    shape = RoundedCornerShape(StudioRadius.md),
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                ) { Text("Download v${state.availableAppUpdate.latestVersion}", fontWeight = FontWeight.SemiBold) }
                            } else {
                                TextButton(
                                    onClick = onCheckAppUpdate,
                                    enabled = !state.isCheckingAppUpdate,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    if (state.isCheckingAppUpdate) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = c.accent)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text("Check for updates", color = c.accent, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            HorizontalDivider(color = c.border)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Fixed: no duplicate "yt-dlp yt-dlp" prefix!
                                val ytLabel = if (health?.ytDlpAvailable == true) {
                                    "yt-dlp ${health.ytDlpVersion ?: "ready"}"
                                } else "Engine loading"
                                StatusBadge(
                                    text = ytLabel,
                                    tint = if (health?.ytDlpAvailable == true) c.success else c.warning,
                                )
                                StatusBadge(
                                    text = if (health?.ffmpegAvailable == true) "FFmpeg ready" else "FFmpeg loading",
                                    tint = if (health?.ffmpegAvailable == true) c.success else c.warning,
                                )
                            }

                            state.engineError?.let { err ->
                                Text(err, style = MaterialTheme.typography.bodySmall, color = c.danger)
                                TextButton(onClick = onRetryInit) { Text("Retry setup", color = c.accent) }
                            }

                            TextButton(
                                onClick = onUpdateYtDlp,
                                enabled = !state.isInitializing && !state.isUpdatingYtDlp && health?.ytDlpAvailable == true,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (state.isUpdatingYtDlp) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = c.accent)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(if (state.isUpdatingYtDlp) "Updating engine..." else "Update download engine", color = c.accent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // About & Notice
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = "TubeForge v${state.appVersion} · Runs locally on your device.",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                    )
                    Text(
                        text = "Save only content you own or have permission to use.",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                    )
                }
            }
        }

        StudioTopBar(title = "Settings", modifier = Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun SettingRow(
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    val c = LocalStudioColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
            Text(value, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Text("Edit", style = MaterialTheme.typography.labelLarge, color = c.accent)
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val c = LocalStudioColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = c.accent,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = if (c.isDark) Color(0xFFD1D5DB) else Color.White,
                uncheckedTrackColor = if (c.isDark) Color(0xFF2B2F39) else Color(0xFFD8DCE3),
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}
