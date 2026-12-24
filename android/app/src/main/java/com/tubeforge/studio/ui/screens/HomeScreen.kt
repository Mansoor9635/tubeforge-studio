package com.tubeforge.studio.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.detectPlatform
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.StatusPill
import com.tubeforge.studio.ui.components.StudioSurface
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.studioTextFieldColors

@Composable
fun HomeScreen(
    state: TubeForgeUiState,
    onUrlChange: (String) -> Unit,
    onInspectAndOpenDownloader: () -> Unit,
    onOpenTab: (String) -> Unit,
    onOpenStatusSaver: () -> Unit,
    onSaveFile: (MediaFileRecord) -> Unit,
    onShareFile: (MediaFileRecord) -> Unit,
) {
    val c = LocalStudioColors.current
    val context = LocalContext.current
    val detected = detectPlatform(state.urlInput)
    val recentFiles = state.files.take(4)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { Spacer(Modifier.height(2.dp)) }

        // Primary URL Focus Section (clean, not nested cards)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Save media from anywhere",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    if (detected != null) {
                        StatusPill(
                            text = when (detected) {
                                "instagram" -> "Instagram"
                                "facebook" -> "Facebook"
                                else -> "YouTube"
                            },
                            tint = when (detected) {
                                "instagram" -> c.instagram
                                "facebook" -> c.facebook
                                else -> c.youtube
                            },
                        )
                    }
                }
                Text(
                    "YouTube videos & Shorts, public Instagram posts & reels, or public Facebook videos & stories.",
                    style = MaterialTheme.typography.bodySmall,
                )

                OutlinedTextField(
                    value = state.urlInput,
                    onValueChange = onUrlChange,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = studioTextFieldColors(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, tint = c.muted) },
                    placeholder = { Text("Paste a video, reel, or post URL") },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.urlInput.isNotBlank()) {
                                IconButton(onClick = { onUrlChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear URL", tint = c.muted)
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

                Button(
                    onClick = onInspectAndOpenDownloader,
                    enabled = state.urlInput.isNotBlank() && state.health != null,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.isInitializing) "Preparing engine..." else "Inspect & download")
                }
            }
        }

        // Dedicated Platform Identity Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Supported platforms", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlatformBadgeTile("YouTube", "4K & Shorts", c.youtube, Modifier.weight(1f)) { onOpenTab("download") }
                    PlatformBadgeTile("Instagram", "Reels & Posts", c.instagram, Modifier.weight(1f)) { onOpenTab("download") }
                    PlatformBadgeTile("Facebook", "Video & Stories", c.facebook, Modifier.weight(1f)) { onOpenTab("download") }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenStatusSaver() },
                    shape = RoundedCornerShape(12.dp),
                    color = c.successSoft,
                    border = BorderStroke(1.dp, c.whatsapp.copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = c.whatsapp, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("WhatsApp Status Saver", style = MaterialTheme.typography.titleSmall, color = c.text)
                            Text("Save viewed photo & video statuses on-device", style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = c.whatsapp, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Quick Access Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionTile("Download", Icons.Rounded.Download, Modifier.weight(1f)) { onOpenTab("download") }
                QuickActionTile("Convert", Icons.Rounded.Transform, Modifier.weight(1f)) { onOpenTab("convert") }
                QuickActionTile("History", Icons.Rounded.Folder, Modifier.weight(1f)) { onOpenTab("library") }
            }
        }

        // Recent Downloads List
        item {
            StudioSurface {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Recent downloads", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { onOpenTab("library") }) {
                            Text("View all", color = c.accent)
                        }
                    }

                    if (recentFiles.isEmpty()) {
                        Text(
                            "Files you download or convert appear right here.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    } else {
                        recentFiles.forEachIndexed { idx, file ->
                            if (idx > 0) HorizontalDivider(color = c.border)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 42.dp, height = 34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(c.indigoSoft),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        file.ext.take(4).uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.indigo,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        file.filename,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${file.ext.uppercase()} · ${formatBytes(file.sizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                IconButton(onClick = { onSaveFile(file) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Save", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onShareFile(file) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Compact Storage Overview
        item {
            val total = state.deviceTotalBytes.coerceAtLeast(1L)
            val usedPct = (state.storageUsageBytes.toFloat() / total.toFloat()).coerceIn(0.02f, 1f)
            StudioSurface {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Storage overview", style = MaterialTheme.typography.titleSmall)
                        Text("${formatBytes(state.deviceFreeBytes)} free", style = MaterialTheme.typography.bodySmall)
                    }
                    LinearProgressIndicator(
                        progress = { usedPct },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = c.accent,
                        trackColor = c.border,
                    )
                    Text(
                        "App workspace: ${formatBytes(state.storageUsageBytes)} across ${state.files.size} files",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PlatformBadgeTile(
    name: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = LocalStudioColors.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.border),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .size(width = 18.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
            )
            Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = LocalStudioColors.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = c.surface,
        border = BorderStroke(1.dp, c.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
