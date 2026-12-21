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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.StatusPill
import com.tubeforge.studio.ui.theme.StudioBorder
import com.tubeforge.studio.ui.theme.StudioCard
import com.tubeforge.studio.ui.theme.StudioDanger
import com.tubeforge.studio.ui.theme.StudioMuted
import com.tubeforge.studio.ui.theme.StudioSuccess

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: TubeForgeUiState,
    onSaveServerUrl: (String) -> Unit,
) {
    var draftUrl by remember(state.serverUrl) { mutableStateOf(state.serverUrl) }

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
                    Text("Backend Server", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Point this app to your TubeForge Studio server running on your PC (same Wi-Fi) or deployed on Railway/Docker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )

                    OutlinedTextField(
                        value = draftUrl,
                        onValueChange = { draftUrl = it },
                        label = { Text("Server Base URL") },
                        placeholder = { Text("http://192.168.1.100:8000 or https://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = { draftUrl = "http://10.0.2.2:8000" },
                            label = { Text("Emulator (8000)") },
                        )
                        AssistChip(
                            onClick = { draftUrl = "http://10.0.2.2:8765" },
                            label = { Text("Desktop (8765)") },
                        )
                    }

                    Button(
                        onClick = { onSaveServerUrl(draftUrl) },
                        enabled = !state.isConnecting && draftUrl.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text(if (state.isConnecting) "Connecting..." else "Save & Test Connection")
                    }

                    state.health?.let { health ->
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                text = if (health.ytDlpAvailable) "yt-dlp ${health.ytDlpVersion ?: "ok"}" else "yt-dlp missing",
                                tint = if (health.ytDlpAvailable) StudioSuccess else StudioDanger,
                            )
                            StatusPill(
                                text = if (health.ffmpegAvailable) "FFmpeg ready" else "FFmpeg missing",
                                tint = if (health.ffmpegAvailable) StudioSuccess else StudioDanger,
                            )
                            StatusPill(
                                text = "${health.profiles.size} formats",
                                tint = StudioSuccess,
                            )
                        }
                    }

                    state.connectionError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = StudioDanger)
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
                    Text("Tips & Usage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "• Share directly from YouTube or Instagram: tap Share → TubeForge Studio to pre-fill and inspect the link automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )
                    Text(
                        "• Saved files are stored on your phone in Downloads/TubeForgeStudio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )
                    Text(
                        "• Intended for personal, educational, and authorized downloads only. Instagram supports publicly accessible posts, reels, and carousels.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioMuted,
                    )
                }
            }
        }
    }
}
