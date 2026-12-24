package com.tubeforge.studio.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.JobProgressCard
import com.tubeforge.studio.ui.theme.StudioBorder
import com.tubeforge.studio.ui.theme.StudioDanger
import com.tubeforge.studio.ui.theme.StudioInput
import com.tubeforge.studio.ui.theme.StudioMuted

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    state: TubeForgeUiState,
    onRefresh: () -> Unit,
    onFilterChange: (String) -> Unit,
    onCancelJob: (String) -> Unit,
    onSaveJob: (JobRecord) -> Unit,
    onShareJob: (JobRecord) -> Unit,
    onDismissJob: (String) -> Unit,
    onDownloadFile: (MediaFileRecord) -> Unit,
    onShareFile: (MediaFileRecord) -> Unit,
    onConvertFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
) {
    val filteredFiles = remember(state.files, state.libraryFilter) {
        if (state.libraryFilter == "all") state.files else state.files.filter { it.source == state.libraryFilter }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Jobs Queue (${state.jobs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onRefresh) { Text("Refresh") }
            }
        }

        if (state.jobs.isEmpty()) {
            item {
                Text(
                    "No download or conversion jobs yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioMuted,
                )
            }
        } else {
            items(state.jobs, key = { it.jobId }) { job ->
                JobProgressCard(
                    job = job,
                    onCancel = onCancelJob,
                    onSave = onSaveJob,
                    onShare = onShareJob,
                    onConvert = onConvertFile,
                    onDismiss = onDismissJob,
                )
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Media Library (${filteredFiles.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "All", "download" to "Downloads", "converted" to "Converted", "upload" to "Uploads").forEach { (key, label) ->
                    FilterChip(
                        selected = state.libraryFilter == key,
                        onClick = { onFilterChange(key) },
                        label = { Text(label) },
                    )
                }
            }
        }

        if (filteredFiles.isEmpty()) {
            item {
                Text(
                    "No stored media files match this filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioMuted,
                )
            }
        } else {
            items(filteredFiles, key = { it.fileId }) { file ->
                val canConvert = file.ext.lowercase() !in NON_CONVERTIBLE_EXTS
                val p = file.probe
                val details = buildList {
                    add(file.source.uppercase())
                    p?.durationString?.let { add(it) }
                    if (p?.width != null && p.height != null) {
                        add("${p.width}x${p.height}")
                    }
                    p?.videoCodec?.let { add(it) }
                    p?.audioCodec?.let { add(it) }
                    add(formatBytes(file.sizeBytes))
                }.joinToString(" · ")

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = StudioInput),
                    border = BorderStroke(1.dp, StudioBorder),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            file.filename,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(details, style = MaterialTheme.typography.bodySmall, color = StudioMuted)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onDownloadFile(file) }) { Text("Save") }
                            OutlinedButton(onClick = { onShareFile(file) }) { Text("Share") }
                            if (canConvert) {
                                OutlinedButton(onClick = { onConvertFile(file.fileId) }) { Text("Convert") }
                            }
                            OutlinedButton(
                                onClick = { onDeleteFile(file.fileId) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioDanger),
                                border = BorderStroke(1.dp, StudioDanger.copy(alpha = 0.4f)),
                            ) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(112.dp)) }
    }
}
