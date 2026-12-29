package com.tubeforge.studio.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.EmptyStateView
import com.tubeforge.studio.ui.components.GlassSurface
import com.tubeforge.studio.ui.components.LocalMediaThumbnail
import com.tubeforge.studio.ui.components.SectionHeader
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioChip
import com.tubeforge.studio.ui.components.StudioIconButton
import com.tubeforge.studio.ui.components.StudioTopBar
import com.tubeforge.studio.ui.theme.LocalReducedMotion
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioMotion
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import com.tubeforge.studio.ui.theme.studioTextFieldColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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
    onViewModeChange: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
    onOpenDetails: (MediaFileRecord) -> Unit,
    onCloseDetails: () -> Unit,
    onOpenConverter: (String?) -> Unit,
    onOpenItem: (MediaFileRecord) -> Unit,
    onSaveFile: (MediaFileRecord) -> Unit,
    onShareFile: (MediaFileRecord) -> Unit,
    onRenameFile: (String, String) -> Unit,
    onDeleteFile: (String) -> Unit,
    fileResolver: (MediaFileRecord) -> File?,
) {
    val c = LocalStudioColors.current
    val haptic = LocalHapticFeedback.current
    var sortMenuOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<MediaFileRecord?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteConfirmTarget by remember { mutableStateOf<MediaFileRecord?>(null) }
    var deleteSelectedConfirm by remember { mutableStateOf(false) }

    val selecting = state.librarySelectedIds.isNotEmpty()
    val isGrid = state.libraryViewMode == "grid"

    BackHandler(enabled = selecting) { onClearSelection() }

    val filtered = remember(state.files, state.libraryFilter, state.libraryQueryDebounced, state.librarySort) {
        val q = state.libraryQueryDebounced.trim().lowercase()
        val list = state.files.filter { file ->
            val ext = file.ext.lowercase()
            val matchesFilter = when (state.libraryFilter) {
                "video" -> ext !in AUDIO_EXTS && ext !in IMAGE_EXTS && ext != "zip"
                "audio" -> ext in AUDIO_EXTS
                "image" -> ext in IMAGE_EXTS
                "converted" -> file.source == "converted"
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                file.filename.lowercase().contains(q) ||
                ext.contains(q) ||
                file.source.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
        when (state.librarySort) {
            "name" -> list.sortedBy { it.filename.lowercase() }
            "size" -> list.sortedByDescending { it.sizeBytes }
            else -> list.sortedByDescending { it.createdAt }
        }
    }

    val grouped = remember(filtered, state.librarySort) {
        if (state.librarySort != "newest") {
            listOf("" to filtered)
        } else {
            val today = LocalDate.now()
            val weekAgo = today.minusDays(7)
            val buckets = linkedMapOf<String, MutableList<MediaFileRecord>>()
            filtered.forEach { file ->
                val bucket = runCatching {
                    val d = Instant.parse(file.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
                    when {
                        d == today -> "Today"
                        d == today.minusDays(1) -> "Yesterday"
                        !d.isBefore(weekAgo) -> "This week"
                        else -> "Earlier"
                    }
                }.getOrDefault("Earlier")
                buckets.getOrPut(bucket) { mutableListOf() }.add(file)
            }
            buckets.entries.map { it.key to it.value.toList() }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = c.surface,
            title = { Text("Rename file", color = c.textPrimary) },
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

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            containerColor = c.surface,
            title = { Text("Delete this file?", color = c.textPrimary) },
            text = {
                Text(
                    "\"${target.filename}\" will be permanently removed from your TubeForge library. Copies already exported to Downloads stay untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFile(target.fileId)
                        deleteConfirmTarget = null
                    },
                    shape = RoundedCornerShape(StudioRadius.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = Color.White),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) { Text("Cancel", color = c.textSecondary) }
            },
        )
    }

    if (deleteSelectedConfirm) {
        val count = state.librarySelectedIds.size
        AlertDialog(
            onDismissRequest = { deleteSelectedConfirm = false },
            containerColor = c.surface,
            title = { Text("Delete $count file${if (count == 1) "" else "s"}?", color = c.textPrimary) },
            text = {
                Text(
                    "Selected items will be removed from your TubeForge library. Copies already exported to Downloads stay untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteSelectedConfirm = false
                        onDeleteSelected()
                    },
                    shape = RoundedCornerShape(StudioRadius.sm),
                    colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = Color.White),
                ) { Text("Delete all") }
            },
            dismissButton = {
                TextButton(onClick = { deleteSelectedConfirm = false }) { Text("Cancel", color = c.textSecondary) }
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
                bottom = StudioSpace.tabBarHeight + if (selecting) 112.dp else 64.dp,
                start = StudioSpace.screen,
                end = StudioSpace.screen,
            ),
            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
        ) {
            // Search input (separate from Home Paste Link input)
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
                            .padding(start = 14.dp, end = 4.dp),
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "Search library" },
                            )
                        }
                        if (state.libraryQuery.isNotEmpty()) {
                            StudioIconButton(Icons.Rounded.Close, "Clear search", { onQueryChange("") }, tint = c.textMuted)
                        }
                    }
                }
            }

            // Category filter chips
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
                        title = if (state.files.isEmpty()) "Your saved media will appear here" else "No matches found",
                        subtitle = if (state.files.isEmpty()) {
                            "Downloads, photos, audio, and converted files are organized here automatically."
                        } else {
                            "Try another keyword or clear your active filter."
                        },
                        actionLabel = if (state.files.isEmpty()) "Convert a file" else "Clear search",
                        onAction = {
                            if (state.files.isEmpty()) onOpenConverter(null)
                            else {
                                onQueryChange("")
                                onFilterChange("all")
                            }
                        },
                    )
                }
            } else {
                grouped.forEach { (sectionLabel, groupItems) ->
                    if (sectionLabel.isNotEmpty()) {
                        item(key = "hdr-$sectionLabel") {
                            Spacer(Modifier.height(2.dp))
                            SectionHeader(title = sectionLabel)
                        }
                    }

                    if (isGrid) {
                        val rows = groupItems.chunked(2)
                        items(rows, key = { row -> "grid-${sectionLabel}-${row.joinToString("|") { it.fileId }}" }) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
                            ) {
                                pair.forEach { file ->
                                    val selected = file.fileId in state.librarySelectedIds
                                    LibraryGridTile(
                                        file = file,
                                        diskFile = fileResolver(file),
                                        selected = selected,
                                        selectionMode = selecting,
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedContentScope = animatedContentScope,
                                        onClick = {
                                            if (selecting) onToggleSelect(file.fileId)
                                            else onOpenItem(file)
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onToggleSelect(file.fileId)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    } else {
                        items(groupItems, key = { it.fileId }) { file ->
                            val selected = file.fileId in state.librarySelectedIds
                            LibraryItemRow(
                                file = file,
                                diskFile = fileResolver(file),
                                selected = selected,
                                selectionMode = selecting,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedContentScope = animatedContentScope,
                                onOpen = {
                                    if (selecting) onToggleSelect(file.fileId)
                                    else onOpenItem(file)
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleSelect(file.fileId)
                                },
                                onDetails = { onOpenDetails(file) },
                                onSave = { onSaveFile(file) },
                                onShare = { onShareFile(file) },
                                onRename = {
                                    renameTarget = file
                                    renameText = file.filename.substringBeforeLast('.')
                                },
                                onConvert = { onOpenConverter(file.fileId) },
                                onDelete = { deleteConfirmTarget = file },
                            )
                        }
                    }
                }
            }
        }

        StudioTopBar(
            title = if (selecting) "${state.librarySelectedIds.size} selected" else "Library",
            modifier = Modifier.align(Alignment.TopCenter),
            navigationIcon = if (selecting) {
                { StudioIconButton(Icons.Rounded.Close, "Clear selection", onClearSelection) }
            } else null,
            actions = {
                if (!selecting) {
                    StudioIconButton(
                        icon = if (isGrid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = if (isGrid) "Switch to list view" else "Switch to grid view",
                        onClick = { onViewModeChange(if (isGrid) "list" else "grid") },
                    )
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
                }
            },
        )

        // Multi-select bottom action bar
        AnimatedVisibility(
            visible = selecting,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = StudioSpace.tabBarHeight + 16.dp, start = StudioSpace.screen, end = StudioSpace.screen),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            GlassSurface(
                shape = RoundedCornerShape(StudioRadius.lg),
                strong = true,
                shadowElevation = 10.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${state.librarySelectedIds.size} selected",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary,
                    )
                    Button(
                        onClick = { deleteSelectedConfirm = true },
                        shape = RoundedCornerShape(StudioRadius.sm),
                        colors = ButtonDefaults.buttonColors(containerColor = c.danger, contentColor = Color.White),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
            }
        }

        // Media Details sheet
        val detailsFile = state.detailsFile
        MediaDetailsSheet(
            file = detailsFile,
            diskFile = detailsFile?.let(fileResolver),
            saveFolder = state.saveFolder,
            onDismiss = onCloseDetails,
            onPlay = { detailsFile?.let { onCloseDetails(); onOpenItem(it) } },
            onSave = { detailsFile?.let(onSaveFile) },
            onShare = { detailsFile?.let(onShareFile) },
            onConvert = { detailsFile?.let { onCloseDetails(); onOpenConverter(it.fileId) } },
            onRename = {
                detailsFile?.let {
                    onCloseDetails()
                    renameTarget = it
                    renameText = it.filename.substringBeforeLast('.')
                }
            },
            onDelete = {
                detailsFile?.let {
                    onCloseDetails()
                    deleteConfirmTarget = it
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun LibraryItemRow(
    file: MediaFileRecord,
    diskFile: File?,
    selected: Boolean,
    selectionMode: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    onOpen: () -> Unit,
    onLongClick: () -> Unit,
    onDetails: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onConvert: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalStudioColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val ext = file.ext.lowercase()
    val canConvert = ext !in NON_CONVERTIBLE_EXTS
    val meta = buildList {
        add(ext.uppercase())
        file.probe?.durationString?.let(::add)
        add(formatBytes(file.sizeBytes))
    }.joinToString(" · ")

    with(sharedTransitionScope) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(StudioRadius.md))
                .combinedClickable(onClick = onOpen, onLongClick = onLongClick),
            shape = RoundedCornerShape(StudioRadius.md),
            color = if (selected) c.accentSoft else c.surface,
            border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) c.accent else c.border),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 68.dp, height = 48.dp)
                        .sharedElement(
                            state = rememberSharedContentState(key = "media-${file.fileId}"),
                            animatedVisibilityScope = animatedContentScope,
                        )
                        .clip(RoundedCornerShape(StudioRadius.sm))
                        .background(c.surfaceSubtle),
                ) {
                    LocalMediaThumbnail(
                        file = file,
                        diskFile = diskFile,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (selectionMode || selected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (selected) c.accent else Color(0x990B0D12))
                                .border(1.5.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }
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
                if (!selectionMode) {
                    Box {
                        StudioIconButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "File actions",
                            onClick = { menuOpen = true },
                        )
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Details") }, onClick = { menuOpen = false; onDetails() })
                            DropdownMenuItem(text = { Text("Save to Downloads") }, onClick = { menuOpen = false; onSave() })
                            DropdownMenuItem(text = { Text("Share") }, onClick = { menuOpen = false; onShare() })
                            DropdownMenuItem(text = { Text("Rename") }, onClick = { menuOpen = false; onRename() })
                            if (canConvert) {
                                DropdownMenuItem(text = { Text("Convert") }, onClick = { menuOpen = false; onConvert() })
                            }
                            DropdownMenuItem(
                                text = { Text("Delete file", color = c.danger) },
                                onClick = { menuOpen = false; onDelete() },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun LibraryGridTile(
    file: MediaFileRecord,
    diskFile: File?,
    selected: Boolean,
    selectionMode: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    val isAudio = file.ext.lowercase() in AUDIO_EXTS
    with(sharedTransitionScope) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(StudioRadius.xs))
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(bottom = 2.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.2f)
                    .sharedElement(
                        state = rememberSharedContentState(key = "media-${file.fileId}"),
                        animatedVisibilityScope = animatedContentScope,
                    )
                    .clip(RoundedCornerShape(StudioRadius.md))
                    .background(if (isAudio) c.accentSoft else c.surfaceSubtle)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) c.accent else c.border,
                        shape = RoundedCornerShape(StudioRadius.md),
                    ),
            ) {
                LocalMediaThumbnail(
                    file = file,
                    diskFile = diskFile,
                    modifier = Modifier.fillMaxSize(),
                )
                if (!isAudio) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0B0D12)))),
                    )
                }
                val badgeBg = if (isAudio) c.surface.copy(alpha = 0.92f) else Color.Transparent
                val badgeFg = if (isAudio) c.textPrimary else Color.White
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeBg)
                        .padding(horizontal = if (isAudio) 6.dp else 2.dp, vertical = if (isAudio) 2.dp else 0.dp),
                ) {
                    Text(
                        text = file.probe?.durationString ?: file.ext.uppercase(),
                        color = badgeFg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (selectionMode || selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (selected) c.accent else Color(0x880B0D12))
                            .border(1.5.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
            Text(
                text = file.filename.substringBeforeLast('.'),
                style = MaterialTheme.typography.labelMedium,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
            Text(
                text = "${file.ext.uppercase()} · ${formatBytes(file.sizeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
private fun MediaDetailsSheet(
    file: MediaFileRecord?,
    diskFile: File?,
    saveFolder: String,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onConvert: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalStudioColors.current
    val reducedMotion = LocalReducedMotion.current

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = file != null, enter = fadeIn(tween(150)), exit = fadeOut(tween(130))) {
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
            visible = file != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (reducedMotion) fadeIn(tween(150)) else slideInVertically(StudioMotion.sheetSpring()) { it / 2 } + fadeIn(tween(150)),
            exit = if (reducedMotion) fadeOut(tween(130)) else slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(130)),
        ) {
            file?.let { rec ->
                val canConvert = rec.ext.lowercase() !in NON_CONVERTIBLE_EXTS
                val missing = diskFile == null || !diskFile.exists()
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioSpace.sm, vertical = StudioSpace.sm)
                        .navigationBarsPadding(),
                    shape = RoundedCornerShape(StudioRadius.sheet),
                    strong = true,
                    shadowElevation = 16.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(StudioSpace.lg),
                        verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(width = 36.dp, height = 4.dp)
                                    .clip(CircleShape)
                                    .background(c.borderStrong),
                            )
                            StudioIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Close details",
                                tint = c.textMuted,
                                onClick = onDismiss,
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 76.dp, height = 56.dp)
                                    .clip(RoundedCornerShape(StudioRadius.sm))
                                    .background(c.surfaceSubtle),
                            ) {
                                LocalMediaThumbnail(file = rec, diskFile = diskFile, modifier = Modifier.fillMaxSize())
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = rec.filename.substringBeforeLast('.'),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${rec.ext.uppercase()} · ${formatBytes(rec.sizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                )
                            }
                        }

                        if (missing) {
                            Text(
                                text = "This file is missing from device storage. You can delete this stale entry.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.danger,
                            )
                        }

                        StudioCard(elevated = true) {
                            Column(
                                modifier = Modifier.padding(StudioSpace.base),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MetaDetailRow("File name", rec.filename)
                                MetaDetailRow("Format", rec.ext.uppercase())
                                MetaDetailRow("Size", formatBytes(rec.sizeBytes))
                                rec.probe?.durationString?.let { MetaDetailRow("Duration", it) }
                                rec.probe?.let { p ->
                                    if (p.width != null && p.height != null) {
                                        MetaDetailRow("Resolution", "${p.width}×${p.height}")
                                    }
                                    p.bitrateKbps?.let { MetaDetailRow("Bitrate", "$it kbps") }
                                }
                                MetaDetailRow("Source", rec.source.replaceFirstChar { it.uppercase() })
                                MetaDetailRow("Export folder", "Downloads/$saveFolder")
                                formatCreatedAt(rec.createdAt)?.let { MetaDetailRow("Saved on", it) }
                            }
                        }

                        if (!missing) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = onPlay,
                                    shape = RoundedCornerShape(StudioRadius.md),
                                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = onSave,
                                    shape = RoundedCornerShape(StudioRadius.md),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export")
                                }
                            }
                        }

                        HorizontalDivider(color = c.border)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row {
                                if (!missing) {
                                    TextButton(onClick = onShare) {
                                        Icon(Icons.Rounded.IosShare, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.textSecondary)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share", color = c.textSecondary)
                                    }
                                    if (canConvert) {
                                        TextButton(onClick = onConvert) { Text("Convert", color = c.accent) }
                                    } else {
                                        TextButton(onClick = onRename) { Text("Rename", color = c.textSecondary) }
                                    }
                                }
                            }
                            TextButton(onClick = onDelete) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = c.danger, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete file", color = c.danger)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaDetailRow(label: String, value: String) {
    val c = LocalStudioColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = c.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun formatCreatedAt(iso: String): String? = runCatching {
    DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.parse(iso))
}.getOrNull()
