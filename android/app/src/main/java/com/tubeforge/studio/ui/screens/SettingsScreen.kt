package com.tubeforge.studio.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.service.DownloadNotifications
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.SectionHeader
import com.tubeforge.studio.ui.components.SlimProgressBar
import com.tubeforge.studio.ui.components.StatusBadge
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioChip
import com.tubeforge.studio.ui.components.StudioSegmentedControl
import com.tubeforge.studio.ui.components.StudioTopBar
import com.tubeforge.studio.ui.components.TintedIconBox
import com.tubeforge.studio.ui.theme.LocalReducedMotion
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
    onDefaultPlaybackSpeedChange: (Float) -> Unit,
    onRetryInit: () -> Unit,
    onUpdateYtDlp: () -> Unit,
    onCheckAppUpdate: () -> Unit,
    onDownloadAppUpdate: () -> Unit,
    onInstallPendingApk: () -> Unit,
    onClearTempCache: () -> Unit,
) {
    val c = LocalStudioColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = LocalReducedMotion.current
    val health = state.health
    var editFolderDialog by remember { mutableStateOf(false) }
    var folderDraft by remember(state.saveFolder) { mutableStateOf(state.saveFolder) }
    var confirmClearCache by remember { mutableStateOf(false) }
    var notifEnabled by remember { mutableStateOf(DownloadNotifications.canPostNotifications(context)) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifEnabled = DownloadNotifications.canPostNotifications(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    if (editFolderDialog) {
        AlertDialog(
            onDismissRequest = { editFolderDialog = false },
            containerColor = c.surface,
            title = { Text("Save location", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Subfolder inside your device's Downloads folder.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    OutlinedTextField(
                        value = folderDraft,
                        onValueChange = { folderDraft = it },
                        singleLine = true,
                        shape = RoundedCornerShape(StudioRadius.input),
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
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editFolderDialog = false }) { Text("Cancel", color = c.textSecondary) }
            },
        )
    }

    if (confirmClearCache) {
        AlertDialog(
            onDismissRequest = { confirmClearCache = false },
            containerColor = c.surface,
            title = { Text("Clear temporary files?", color = c.textPrimary) },
            text = {
                Text(
                    "This removes leftover temporary download fragments. Your saved media stays untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearCache = false
                        onClearTempCache()
                    },
                    shape = RoundedCornerShape(StudioRadius.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                ) { Text("Clear files") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCache = false }) { Text("Cancel", color = c.textSecondary) }
            },
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().background(c.canvas),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StudioTopBar(title = "Settings")
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = StudioSpace.maxContentWidth)
                .hazeSource(hazeState),
            contentPadding = PaddingValues(
                top = StudioSpace.sm,
                bottom = StudioSpace.navClearance + 24.dp,
                start = StudioSpace.screen,
                end = StudioSpace.screen,
            ),
            verticalArrangement = Arrangement.spacedBy(StudioSpace.lg),
        ) {
            // 1. Appearance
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
                                icon = Icons.Rounded.Palette,
                                iconTint = c.catConvert,
                                iconBg = c.catConvertBg,
                                title = "Reduce transparency",
                                subtitle = "Use solid surfaces on sheets and floating bars.",
                                checked = state.reduceTransparency,
                                onCheckedChange = onReduceTransparencyChange,
                            )
                            HorizontalDivider(color = c.border)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("System reduced motion", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                    Text("Follows your Android accessibility settings.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                                StatusBadge(
                                    text = if (reducedMotion) "On" else "Off",
                                    tint = if (reducedMotion) c.accent else c.textMuted,
                                )
                            }
                        }
                    }
                }
            }

            // 2. Downloads
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    SectionHeader("Downloads")
                    StudioCard {
                        Column(
                            modifier = Modifier.padding(StudioSpace.base),
                            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                        ) {
                            SettingRow(
                                icon = Icons.Rounded.FolderOpen,
                                iconTint = c.catDownload,
                                iconBg = c.catDownloadBg,
                                title = "Save location",
                                value = "Downloads/${state.saveFolder}",
                                actionLabel = "Change",
                                onClick = { editFolderDialog = true },
                            )
                            HorizontalDivider(color = c.border)
                            SettingSwitchRow(
                                icon = Icons.Rounded.Wifi,
                                iconTint = c.catDownload,
                                iconBg = c.catDownloadBg,
                                title = "Wi-Fi only",
                                subtitle = "Require Wi-Fi before starting new downloads.",
                                checked = state.wifiOnly,
                                onCheckedChange = onWifiOnlyChange,
                            )
                            HorizontalDivider(color = c.border)
                            StudioDropdown(
                                "Default quality",
                                state.defaultQuality,
                                listOf("best" to "Best available", "2160" to "4K", "1440" to "2K", "1080" to "1080p", "720" to "720p", "480" to "480p", "360" to "360p"),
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

            // 3. Media
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    SectionHeader("Media")
                    StudioCard {
                        Column(
                            modifier = Modifier.padding(StudioSpace.base),
                            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("Default playback speed", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                    Text("Applied when playing videos and audio inside TubeForge.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                                    StudioChip(
                                        label = if (speed == 1.0f) "1×" else if (speed == 2.0f) "2×" else "${speed}×",
                                        selected = state.defaultPlaybackSpeed == speed,
                                        onClick = { onDefaultPlaybackSpeedChange(speed) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Storage
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    SectionHeader("Storage")
                    StudioCard {
                        Column(
                            modifier = Modifier.padding(StudioSpace.base),
                            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.Storage, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Workspace used", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                    Text(formatBytes(state.storageUsageBytes), style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Available on device", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                Text(formatBytes(state.deviceFreeBytes), style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
                            }
                            val pct = if (state.deviceTotalBytes > 0 && state.storageUsageBytes > 0) {
                                (state.storageUsageBytes.toFloat() / state.deviceTotalBytes.toFloat()).coerceIn(0.01f, 1f)
                            } else 0f
                            SlimProgressBar(progress = pct)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(StudioRadius.xs))
                                    .clickable { confirmClearCache = true }
                                    .padding(vertical = 6.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                                Text("Clear temporary files", style = MaterialTheme.typography.labelLarge, color = c.accent)
                            }
                        }
                    }
                }
            }

            // 5. Notifications & privacy
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    SectionHeader("Notifications & privacy")
                    StudioCard {
                        Column(
                            modifier = Modifier.padding(StudioSpace.base),
                            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                        ) {
                            SettingRow(
                                icon = Icons.Rounded.Notifications,
                                iconTint = c.catStatus,
                                iconBg = c.catStatusBg,
                                title = "Download notifications",
                                value = if (notifEnabled) "Allowed for progress and completion alerts" else "Off — open Android settings to enable alerts",
                                actionLabel = "Manage",
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", context.packageName, null)
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                            )
                            HorizontalDivider(color = c.border)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                                    Column {
                                        Text("WhatsApp Status folder", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                        Text(
                                            if (state.waHasPermission) "Folder access granted" else "Not connected yet",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.textSecondary,
                                        )
                                    }
                                }
                                StatusBadge(
                                    text = if (state.waHasPermission) "Ready" else "Not set",
                                    tint = if (state.waHasPermission) c.success else c.textMuted,
                                )
                            }
                            HorizontalDivider(color = c.border)
                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Clipboard privacy", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                    Text(
                                        "TubeForge only reads your clipboard when you tap Paste link.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. About
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    SectionHeader("About")
                    StudioCard {
                        Column(
                            modifier = Modifier.padding(StudioSpace.base),
                            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(20.dp))
                                    Column {
                                        Text("TubeForge app", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                        Text(
                                            state.availableAppUpdate?.let { "Version ${it.latestVersion} available" } ?: "Version ${state.appVersion}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.textSecondary,
                                        )
                                    }
                                }
                                StatusBadge(
                                    text = state.availableAppUpdate?.let { "Update" } ?: "Up to date",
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
                                    shape = RoundedCornerShape(StudioRadius.input),
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) { Text("Install update", fontWeight = FontWeight.SemiBold) }
                            } else if (state.availableAppUpdate != null) {
                                Button(
                                    onClick = onDownloadAppUpdate,
                                    shape = RoundedCornerShape(StudioRadius.input),
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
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
                                TextButton(onClick = onRetryInit) { Text("Try again", color = c.accent) }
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
                                Text(if (state.isUpdatingYtDlp) "Updating engine…" else "Update download engine", color = c.accent, fontWeight = FontWeight.SemiBold)
                            }

                            HorizontalDivider(color = c.border)

                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(18.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Supported: YouTube, Instagram, Facebook, WhatsApp Status, and direct public media links.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
                                    )
                                    Text(
                                        text = "All processing runs locally on your device. Save only media you own or have permission to use.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    value: String,
    actionLabel: String,
    onClick: () -> Unit,
    iconTint: Color = LocalStudioColors.current.textSecondary,
    iconBg: Color = LocalStudioColors.current.surfaceSecondary,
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
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TintedIconBox(icon = icon, tint = iconTint, containerColor = iconBg, boxSize = 40.dp, iconSize = 19.dp)
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                Text(value, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = c.accent)
    }
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    iconTint: Color = LocalStudioColors.current.textSecondary,
    iconBg: Color = LocalStudioColors.current.surfaceSecondary,
) {
    val c = LocalStudioColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TintedIconBox(icon = icon, tint = iconTint, containerColor = iconBg, boxSize = 40.dp, iconSize = 19.dp)
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent,
                checkedTrackColor = c.accent,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = c.switchThumbOff,
                uncheckedTrackColor = c.switchTrackOff,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}
