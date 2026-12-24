package com.tubeforge.studio.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.StatusPill
import com.tubeforge.studio.ui.theme.StudioAccent
import com.tubeforge.studio.ui.theme.StudioBorder
import com.tubeforge.studio.ui.theme.StudioCard
import com.tubeforge.studio.ui.theme.StudioDanger
import com.tubeforge.studio.ui.theme.StudioMuted
import com.tubeforge.studio.ui.theme.StudioSuccess
import com.tubeforge.studio.ui.theme.StudioWarning

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: TubeForgeUiState,
    onRetryInit: () -> Unit,
    onUpdateYtDlp: () -> Unit,
    onClearTempCache: () -> Unit,
) {
    val health = state.health

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = StudioCard),
                border = BorderStroke(1.dp, StudioBorder),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("On-Device Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "TubeForge Studio runs Python, yt-dlp, and FFmpeg directly on your Android device — no PC, Windows app, or external server is required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            text = when {
                                state.isInitializing -> "Initializing..."
                                health?.ytDlpAvailable == true -> "yt-dlp ${health.ytDlpVersion ?: "ready"}"
                                else -> "yt-dlp unavailable"
                            },
                            tint = when {
                                state.isInitializing -> StudioWarning
                                health?.ytDlpAvailable == true -> StudioSuccess
                                else -> StudioDanger
                            },
                        )
                        StatusPill(
                            text = when {
                                state.isInitializing -> "Loading FFmpeg..."
                                health?.ffmpegAvailable == true -> "FFmpeg ready"
                                else -> "FFmpeg unavailable"
                            },
                            tint = when {
                                state.isInitializing -> StudioWarning
                                health?.ffmpegAvailable == true -> StudioSuccess
                                else -> StudioDanger
                            },
                        )
                        StatusPill(
                            text = "${state.profiles.size} formats",
                            tint = StudioAccent,
                        )
                    }

                    state.engineError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = StudioDanger)
                        OutlinedButton(onClick = onRetryInit, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Retry Engine Initialization")
                        }
                    }

                    Button(
                        onClick = onUpdateYtDlp,
                        enabled = !state.isInitializing && !state.isUpdatingYtDlp && health?.ytDlpAvailable == true,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        if (state.isUpdatingYtDlp) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Updating yt-dlp...")
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Update yt-dlp Engine")
                        }
                    }
                    Text(
                        "Keep yt-dlp updated if YouTube or Instagram changes its stream format.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = StudioCard),
                border = BorderStroke(1.dp, StudioBorder),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Local Storage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "App workspace usage: ${formatBytes(state.storageUsageBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Exported files are saved directly to Downloads/TubeForgeStudio on your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )
                    OutlinedButton(
                        onClick = onClearTempCache,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Clear Temporary Files")
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = StudioCard),
                border = BorderStroke(1.dp, StudioBorder),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tips & Legal Notice", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "• Share directly from YouTube or Instagram: tap Share → TubeForge Studio to auto-fill and inspect the link.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )
                    Text(
                        "• Instagram supports publicly accessible posts, reels, TV videos, photos, and multi-slide carousels (packaged as .zip).",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )
                    Text(
                        "• Intended strictly for personal, educational, and legally authorized downloads. Do not bypass private accounts or login walls.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
