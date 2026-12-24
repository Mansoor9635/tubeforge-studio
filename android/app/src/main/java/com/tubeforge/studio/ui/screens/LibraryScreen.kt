package com.tubeforge.studio.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.JobProgressCard
import com.tubeforge.studio.ui.components.StudioSurface
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.studioTextFieldColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    state: TubeForgeUiState,
    onRefresh: () -> Unit,
    onFilterChange: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onCancelJob: (String) -> Unit,
    onSaveJob: (JobRecord) -> Unit,
    onShareJob: (JobRecord) -> Unit,
    onDismissJob: (String) -> Unit,
    onOpenFile: (MediaFileRecord) -> Unit,
    onDownloadFile: (MediaFileRecord) -> Unit,
    onShareFile: (MediaFileRecord) -> Unit,
    onRenameFile: (String, String) -> Unit,
    onConvertFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
) {
    val c = LocalStudioColors.current
    var renameTarget by remember { mutableStateOf<MediaFileRecord?>(null) }
    var renameText by remember { mutableStateOf("") }

    val filteredFiles = remember(state.files, state.libraryFilter, state.historyQuery) {
        val q = state.historyQuery.trim().lowercase()
        state.files.filter { file ->
            val matchType = state.libraryFilter == "all" || file.source == state.libraryFilter
            val matchQuery = q.isEmpty() || file.filename.lowercase().contains(q) || file.ext.lowercase().contains(q)
            matchType && matchQuery
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename file") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New name") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = studioTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (renameText.isNotBlank()) onRenameFile(target.fileId, renameText.trim())
                        renameTarget = null
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            },
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Spacer(Modifier.height(2.dp)) }

        item {
            OutlinedTextField(
                value = state.historyQuery,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = studioTextFieldColors(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.muted) },
                placeholder = { Text("Search downloads or converted files") },
                trailingIcon = {
                    if (state.historyQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = c.muted)
                        }
                    }
                },
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Queue (${state.jobs.size})", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onRefresh) { Text("Refresh", color = c.accent) }
            }
        }

        if (state.jobs.isEmpty()) {
            item { Text("No active or recent jobs.", style = MaterialTheme.typography.bodySmall) }
        } else {
            items(state.jobs, key = { it.jobId }) { job ->
                JobProgressCard(job, onCancelJob, onSaveJob, onShareJob, onConvertFile, onDismissJob)
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("Library (${filteredFiles.size})", style = MaterialTheme.typography.titleMedium)
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "All", "download" to "Downloads", "converted" to "Converted", "upload" to "Imports").forEach { (key, label) ->
                    FilterChip(
                        selected = state.libraryFilter == key,
                        onClick = { onFilterChange(key) },
                        label = { Text(label) },
                    )
                }
            }
        }

        if (filteredFiles.isEmpty()) {
            item { Text("No saved files match your filter.", style = MaterialTheme.typography.bodySmall) }
        } else {
            items(filteredFiles, key = { it.fileId }) { file ->
                val canConvert = file.ext.lowercase() !in NON_CONVERTIBLE_EXTS
                val dateShort = file.createdAt.take(10)
                val details = buildList {
                    add(file.ext.uppercase())
                    file.probe?.durationString?.let { add(it) }
                    add(formatBytes(file.sizeBytes))
                    if (dateShort.isNotBlank()) add(dateShort)
                }.joinToString(" · ")

                StudioSurface {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(width = 44.dp, height = 36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(c.indigoSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(file.ext.take(4).uppercase(), style = MaterialTheme.typography.labelSmall, color = c.indigo)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.filename, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(details, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { onOpenFile(file) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                            ) { Text("Open") }
                            OutlinedButton(onClick = { onDownloadFile(file) }, shape = RoundedCornerShape(8.dp)) { Text("Save") }
                            OutlinedButton(onClick = { onShareFile(file) }, shape = RoundedCornerShape(8.dp)) { Text("Share") }
                            OutlinedButton(
                                onClick = {
                                    renameTarget = file
                                    renameText = file.filename.substringBeforeLast('.')
                                },
                                shape = RoundedCornerShape(8.dp),
                            ) { Text("Rename") }
                            if (canConvert) {
                                OutlinedButton(onClick = { onConvertFile(file.fileId) }, shape = RoundedCornerShape(8.dp)) { Text("Convert") }
                            }
                            OutlinedButton(
                                onClick = { onDeleteFile(file.fileId) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = c.danger),
                                border = BorderStroke(1.dp, c.danger.copy(alpha = 0.4f)),
                            ) { Text("Delete") }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
