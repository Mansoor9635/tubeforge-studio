package com.tubeforge.studio.ui.screens

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.EmptyStateView
import com.tubeforge.studio.ui.components.LocalMediaThumbnail
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioChip
import com.tubeforge.studio.ui.components.StudioIconButton
import com.tubeforge.studio.ui.components.StudioTopBar
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import com.tubeforge.studio.ui.theme.studioTextFieldColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.io.File

private val AUDIO_EXTS = setOf("mp3", "m4a", "wav", "flac", "ogg", "opus", "aac")
private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif")

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LibraryScreen(
    state: TubeForgeUiState,
    hazeState: HazeState,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    onQueryChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onSortChange: (String) -> Unit,
    onOpenConverter: (String?) -> Unit,
    onOpenItem: (MediaFileRecord) -> Unit,
    onSaveFile: (MediaFileRecord) -> Unit,
    onShareFile: (MediaFileRecord) -> Unit,
    onRenameFile: (String, String) -> Unit,
    onDeleteFile: (String) -> Unit,
    fileResolver: (MediaFileRecord) -> File?,
) {
    val c = LocalStudioColors.current
    var sortMenuOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<MediaFileRecord?>(null) }
    var renameText by remember { mutableStateOf("") }

    val filtered = remember(state.files, state.libraryFilter, state.libraryQuery, state.librarySort) {
        val q = state.libraryQuery.trim().lowercase()
        val list = state.files.filter { file ->
            val ext = file.ext.lowercase()
            val matchesFilter = when (state.libraryFilter) {
                "video" -> ext !in AUDIO_EXTS && ext !in IMAGE_EXTS && ext != "zip"
                "audio" -> ext in AUDIO_EXTS
                "image" -> ext in IMAGE_EXTS
                "converted" -> file.source == "converted"
                else -> true
            }
            val matchesQuery = q.isEmpty() || file.filename.lowercase().contains(q) || ext.contains(q)
            matchesFilter && matchesQuery
        }
        when (state.librarySort) {
            "name" -> list.sortedBy { it.filename.lowercase() }
            "size" -> list.sortedByDescending { it.sizeBytes }
            else -> list.sortedByDescending { it.createdAt }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = c.surface,
            title = { Text("Rename", color = c.textPrimary) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    shape = RoundedCornerShape(StudioRadius.sm),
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
                    shape = RoundedCornerShape(StudioRadius.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = c.textSecondary) }
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(c.canvas)) {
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
            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
        ) {
            // Search input
            item {
                Surface(
                    shape = RoundedCornerShape(StudioRadius.md),
                    color = c.surface,
                    border = BorderStroke(1.dp, c.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (state.libraryQuery.isEmpty()) {
                                Text("Search saved media", style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
                            }
                            BasicTextField(
                                value = state.libraryQuery,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textPrimary),
                                cursorBrush = SolidColor(c.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (state.libraryQuery.isNotEmpty()) {
                            StudioIconButton(Icons.Rounded.Close, "Clear search", { onQueryChange("") }, tint = c.textMuted)
                        }
                    }
                }
            }

            // Filter chips row
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    val chips = listOf(
                        "all" to "All",
                        "video" to "Videos",
                        "audio" to "Audio",
                        "image" to "Photos",
                        "converted" to "Converted",
                    )
                    items(chips, key = { it.first }) { (key, label) ->
                        StudioChip(
                            label = label,
                            selected = state.libraryFilter == key,
                            onClick = { onFilterChange(key) },
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.FolderOpen,
                        title = if (state.files.isEmpty()) "Library is empty" else "No matches",
                        subtitle = if (state.files.isEmpty()) {
                            "Saved videos, audio, photos, and converted files appear here."
                        } else {
                            "Try a different search or filter."
                        },
                        actionLabel = "Convert a file",
                        onAction = { onOpenConverter(null) },
                    )
                }
            } else {
                items(filtered, key = { it.fileId }) { file ->
                    LibraryItemRow(
                        file = file,
                        diskFile = fileResolver(file),
                        sharedTransitionScope = sharedTransitionScope,
                        animatedContentScope = animatedContentScope,
                        onOpen = { onOpenItem(file) },
                        onSave = { onSaveFile(file) },
                        onShare = { onShareFile(file) },
                        onRename = {
                            renameTarget = file
                            renameText = file.filename.substringBeforeLast('.')
                        },
                        onConvert = { onOpenConverter(file.fileId) },
                        onDelete = { onDeleteFile(file.fileId) },
                    )
                }
            }
        }

        StudioTopBar(
            title = "Library",
            modifier = Modifier.align(Alignment.TopCenter),
            actions = {
                StudioIconButton(
                    icon = Icons.Rounded.Transform,
                    contentDescription = "Convert a file",
                    tint = c.accent,
                    onClick = { onOpenConverter(null) },
                )
                Box {
                    StudioIconButton(
                        icon = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = "Sort library",
                        onClick = { sortMenuOpen = true },
                    )
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        listOf("newest" to "Newest first", "name" to "Name", "size" to "Largest first").forEach { (key, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        label,
                                        fontWeight = if (state.librarySort == key) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (state.librarySort == key) c.accent else c.textPrimary,
                                    )
                                },
                                onClick = {
                                    sortMenuOpen = false
                                    onSortChange(key)
                                },
                            )
                        }
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun LibraryItemRow(
    file: MediaFileRecord,
    diskFile: File?,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    onOpen: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onConvert: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalStudioColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val ext = file.ext.lowercase()
    val isAudio = ext in AUDIO_EXTS
    val isImage = ext in IMAGE_EXTS
    val canConvert = ext !in NON_CONVERTIBLE_EXTS
    val meta = buildList {
        add(ext.uppercase())
        file.probe?.durationString?.let(::add)
        add(formatBytes(file.sizeBytes))
    }.joinToString(" · ")

    with(sharedTransitionScope) {
        StudioCard(onClick = onOpen) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LocalMediaThumbnail(
                    file = file,
                    diskFile = diskFile,
                    modifier = Modifier
                        .size(width = 64.dp, height = 48.dp)
                        .sharedElement(
                            state = rememberSharedContentState(key = "media-${file.fileId}"),
                            animatedVisibilityScope = animatedContentScope,
                        )
                        .clip(RoundedCornerShape(StudioRadius.sm))
                        .background(c.surfaceSubtle),
                )
                Spacer(Modifier.width(StudioSpace.md))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = file.filename.substringBeforeLast('.'),
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary,
                        maxLines = 1,
                    )
                }
                Box {
                    StudioIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "File actions",
                        onClick = { menuOpen = true },
                    )
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Save to Downloads") }, onClick = { menuOpen = false; onSave() })
                        DropdownMenuItem(text = { Text("Share") }, onClick = { menuOpen = false; onShare() })
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; onRename() })
                        if (canConvert) {
                            DropdownMenuItem(text = { Text("Convert") }, onClick = { menuOpen = false; onConvert() })
                        }
                        DropdownMenuItem(
                            text = { Text("Delete", color = c.danger) },
                            onClick = { menuOpen = false; onDelete() },
                        )
                    }
                }
            }
        }
    }
}
