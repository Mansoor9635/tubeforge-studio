package com.tubeforge.studio.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.StatusPill
import com.tubeforge.studio.ui.components.StudioSurface
import com.tubeforge.studio.ui.theme.LocalStudioColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: TubeForgeUiState,
    onThemeModeChange: (String) -> Unit,
    onDefaultQualityChange: (String) -> Unit,
    onDefaultFormatChange: (String) -> Unit,
    onOpenStatusSaver: () -> Unit,
    onRetryInit: () -> Unit,
    onUpdateYtDlp: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onInstallPendingApk: () -> Unit,
    onClearTempCache: () -> Unit,
) {
    val c = LocalStudioColors.current
    val health = state.health

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Spacer(Modifier.height(2.dp)) }

        // Appearance
        item {
            StudioSurface {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Text("Switch between warm-dark studio mode, light mode, or system preference.", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("dark" to "Dark", "light" to "Light", "system" to "System").forEach { (mode, label) ->
                            FilterChip(
                                selected = state.themeMode == mode,
                                onClick = { onThemeModeChange(mode) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }

        // Download Preferences
        item {
            StudioSurface {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Download defaults", style = MaterialTheme.typography.titleMedium)
                    SimpleDropdown(
                        "Default resolution",
                        state.defaultQuality,
                        listOf("best" to "Best available", "2160" to "2160p (4K)", "1440" to "1440p (2K)", "1080" to "1080p", "720" to "720p", "480" to "480p"),
                        onDefaultQualityChange,
                    )
                    SimpleDropdown(
                        "Default format",
                        state.defaultFormat,
                        listOf("mp4" to "MP4 (H.264 / AAC)", "mkv" to "MKV", "webm" to "WebM", "mp3" to "MP3 Audio", "m4a" to "M4A Audio"),
                        onDefaultFormatChange,
                    )
                    OutlinedButton(
                        onClick = onOpenStatusSaver,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = c.whatsapp, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open WhatsApp Status Saver")
                    }
                }
            }
        }

        // App Updates (GitHub Releases)
        item {
            StudioSurface {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("App updates", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(text = "Installed v${state.appVersion}", tint = c.indigo)
                        state.availableAppUpdate?.let { upd ->
                            StatusPill(text = "New v${upd.latestVersion}", tint = c.success)
                            upd.assetSizeBytes?.let { StatusPill(text = formatBytes(it), tint = c.muted) }
                        }
                    }

                    state.availableAppUpdate?.let { upd ->
                        if (upd.releaseNotes.isNotBlank()) {
                            Text(upd.releaseNotes, style = MaterialTheme.typography.bodySmall, maxLines = 4)
                        }
                    }

                    if (state.isDownloadingAppUpdate) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(state.appUpdateStatus.ifBlank { "Downloading update..." }, style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(
                                progress = { state.appUpdateProgress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(99.dp)),
                                color = c.accent,
                                trackColor = c.border,
                            )
                        }
                    } else if (state.pendingInstallApk != null) {
                        Button(
                            onClick = onInstallPendingApk,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                        ) {
                            Icon(Icons.Rounded.InstallMobile, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Install downloaded APK")
                        }
                    } else if (state.availableAppUpdate != null) {
                        Button(
                            onClick = onDownloadAppUpdate,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Download & install v${state.availableAppUpdate.latestVersion}")
                        }
                    }

                    OutlinedButton(
                        onClick = onCheckAppUpdate,
                        enabled = !state.isCheckingAppUpdate && !state.isDownloadingAppUpdate,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (state.isCheckingAppUpdate) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = c.accent)
                            Spacer(Modifier.width(8.dp))
                            Text("Checking GitHub...")
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Check for updates")
                        }
                    }
                }
            }
        }

        // On-Device Engine
        item {
            StudioSurface {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("On-device engine", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            text = if (health?.ytDlpAvailable == true) "yt-dlp ${health.ytDlpVersion ?: "ready"}" else "yt-dlp loading",
                            tint = if (health?.ytDlpAvailable == true) c.success else c.warning,
                        )
                        StatusPill(
                            text = if (health?.ffmpegAvailable == true) "FFmpeg ready" else "FFmpeg loading",
                            tint = if (health?.ffmpegAvailable == true) c.success else c.warning,
                        )
                    }
                    state.engineError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = c.danger)
                        OutlinedButton(onClick = onRetryInit, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("Retry initialization")
                        }
                    }
                    OutlinedButton(
                        onClick = onUpdateYtDlp,
                        enabled = !state.isInitializing && !state.isUpdatingYtDlp && health?.ytDlpAvailable == true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (state.isUpdatingYtDlp) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = c.accent)
                            Spacer(Modifier.width(8.dp))
                            Text("Updating yt-dlp...")
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Update yt-dlp engine")
                        }
                    }
                }
            }
        }

        // Storage & About
        item {
            StudioSurface {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Storage & location", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Workspace used: ${formatBytes(state.storageUsageBytes)} · Device free: ${formatBytes(state.deviceFreeBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text("Exports save to Downloads/TubeForgeStudio.", style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(
                        onClick = onClearTempCache,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear temporary files")
                    }
                }
            }
        }

        item {
            StudioSurface {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("About TubeForge Studio", style = MaterialTheme.typography.titleMedium)
                    Text("Version ${state.appVersion} · Runs locally with embedded Python, yt-dlp, and FFmpeg 7.1.1.", style = MaterialTheme.typography.bodySmall)
                    Text("Intended for personal, educational, and legally authorized downloads of public media only.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
