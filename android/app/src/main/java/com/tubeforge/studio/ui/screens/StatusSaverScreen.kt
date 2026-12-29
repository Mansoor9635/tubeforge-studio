package com.tubeforge.studio.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tubeforge.studio.data.WhatsAppStatusItem
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.EmptyStateView
import com.tubeforge.studio.ui.components.GlassSurface
import com.tubeforge.studio.ui.components.StatusGridSkeleton
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioChip
import com.tubeforge.studio.ui.components.StudioIconButton
import com.tubeforge.studio.ui.components.StudioSegmentedControl
import com.tubeforge.studio.ui.components.StudioTopBar
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun StatusSaverScreen(
    state: TubeForgeUiState,
    hazeState: HazeState,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    buildFolderPickerIntent: (Boolean) -> Intent,
    onFolderGranted: (Uri) -> Unit,
    onToggleBusiness: (Boolean) -> Unit,
    onFilterChange: (String) -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onLoadVideoThumb: suspend (WhatsAppStatusItem) -> Bitmap?,
    onOpenPreview: (WhatsAppStatusItem) -> Unit,
    onToggleSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onSaveSelected: () -> Unit,
) {
    val c = LocalStudioColors.current
    val haptic = LocalHapticFeedback.current
    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let(onFolderGranted)
        }
    }

    val selecting = state.waSelectedIds.isNotEmpty()
    BackHandler(enabled = selecting) { onClearSelection() }

    val filtered = remember(state.waStatuses, state.waFilter) {
        when (state.waFilter) {
            "photo" -> state.waStatuses.filter { !it.isVideo }
            "video" -> state.waStatuses.filter { it.isVideo }
            else -> state.waStatuses
        }
    }
    val rows = remember(filtered) { filtered.chunked(2) }

    Box(modifier = Modifier.fillMaxSize().background(c.canvas), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            StudioTopBar(
                title = if (selecting) "${state.waSelectedIds.size} selected" else "WhatsApp Status",
                navigationIcon = {
                    if (selecting) {
                        StudioIconButton(Icons.Rounded.Close, "Clear selection", onClearSelection)
                    } else {
                        StudioIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back to Home", onBack)
                    }
                },
                actions = {
                    if (!selecting && state.waHasPermission) {
                        StudioIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Refresh statuses",
                            enabled = !state.isLoadingWaStatuses,
                            onClick = onRefresh,
                        )
                    }
                },
            )
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = StudioSpace.maxContentWidth)
                    .hazeSource(hazeState),
                contentPadding = PaddingValues(
                    top = StudioSpace.sm,
                    bottom = if (selecting) 112.dp else 44.dp,
                    start = StudioSpace.screen,
                    end = StudioSpace.screen,
                ),
                verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
            ) {
            item {
                StudioSegmentedControl(
                    options = listOf("personal" to "WhatsApp", "business" to "WA Business"),
                    selectedKey = if (state.waIsBusiness) "business" else "personal",
                    onSelect = { onToggleBusiness(it == "business") },
                )
            }

            if (!state.waHasPermission) {
                item {
                    FolderGuideCard(
                        isBusiness = state.waIsBusiness,
                        onChooseFolder = { folderLauncher.launch(buildFolderPickerIntent(state.waIsBusiness)) },
                    )
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StudioChip("All", state.waFilter == "all", { onFilterChange("all") })
                        StudioChip("Photos", state.waFilter == "photo", { onFilterChange("photo") })
                        StudioChip("Videos", state.waFilter == "video", { onFilterChange("video") })
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.accent,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .clickable { folderLauncher.launch(buildFolderPickerIntent(state.waIsBusiness)) },
                        )
                    }
                }

                when {
                    state.isLoadingWaStatuses -> item { StatusGridSkeleton() }

                    rows.isEmpty() -> item {
                        EmptyStateView(
                            icon = Icons.Rounded.PhotoLibrary,
                            title = "No statuses available",
                            subtitle = "View a status in ${if (state.waIsBusiness) "WhatsApp Business" else "WhatsApp"}, then return here and refresh.",
                            actionLabel = "Refresh",
                            onAction = onRefresh,
                        )
                    }

                    else -> {
                        items(rows, key = { pair -> pair.joinToString("|") { it.id } }) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
                            ) {
                                pair.forEach { item ->
                                    val isSelected = item.id in state.waSelectedIds
                                    StatusThumbTile(
                                        item = item,
                                        selected = isSelected,
                                        selectionMode = selecting,
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedContentScope = animatedContentScope,
                                        onLoadVideoThumb = onLoadVideoThumb,
                                        onClick = {
                                            if (selecting) onToggleSelect(item.id)
                                            else onOpenPreview(item)
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onToggleSelect(item.id)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        }

        // Multi-select save bar (no bottom nav on this focused screen)
        AnimatedVisibility(
            visible = selecting,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = StudioSpace.base, start = StudioSpace.screen, end = StudioSpace.screen),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            GlassSurface(
                shape = RoundedCornerShape(StudioRadius.pill),
                blurRadius = 24.dp,
                shadowElevation = 12.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${state.waSelectedIds.size} ready to save",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary,
                    )
                    Button(
                        onClick = onSaveSelected,
                        shape = RoundedCornerShape(StudioRadius.pill),
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save all")
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderGuideCard(
    isBusiness: Boolean,
    onChooseFolder: () -> Unit,
) {
    val c = LocalStudioColors.current
    val appLabel = if (isBusiness) "WhatsApp Business" else "WhatsApp"

    StudioCard {
        Column(
            modifier = Modifier.padding(StudioSpace.lg),
            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(StudioRadius.sm))
                    .background(c.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = c.accent, modifier = Modifier.size(24.dp))
            }
            Text("Allow access to view available statuses", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
            Text(
                text = "TubeForge needs one-time access to the $appLabel status folder to display statuses available on your device. Everything stays private locally.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GuideStep("1", "View the photo or video status inside $appLabel.")
                GuideStep("2", "Tap Choose folder below — it opens right to the status folder.")
                GuideStep("3", "Tap \"Use this folder\" and allow access.")
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onChooseFolder,
                shape = RoundedCornerShape(StudioRadius.button),
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("Choose folder", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun GuideStep(number: String, text: String) {
    val c = LocalStudioColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(c.surfaceSubtle),
            contentAlignment = Alignment.Center,
        ) {
            Text(number, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c.textPrimary)
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun StatusThumbTile(
    item: WhatsAppStatusItem,
    selected: Boolean,
    selectionMode: Boolean,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    onLoadVideoThumb: suspend (WhatsAppStatusItem) -> Bitmap?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    var videoThumb by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.id) {
        if (item.isVideo) videoThumb = onLoadVideoThumb(item)
    }

    with(sharedTransitionScope) {
        Box(
            modifier = modifier
                .aspectRatio(0.82f)
                .sharedElement(
                    state = rememberSharedContentState(key = "status-${item.id}"),
                    animatedVisibilityScope = animatedContentScope,
                )
                .clip(RoundedCornerShape(StudioRadius.md))
                .background(c.surfaceSubtle)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) c.accent else c.border,
                    shape = RoundedCornerShape(StudioRadius.md),
                )
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .semantics {
                    contentDescription = "${if (item.isVideo) "Video" else "Photo"} status, ${formatBytes(item.sizeBytes)}"
                },
        ) {
            if (item.isVideo) {
                videoThumb?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(c.mediaChipBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                }
            } else {
                AsyncImage(
                    model = Uri.parse(item.uriString),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, c.mediaScrimBottom))),
            )
            Text(
                text = formatBytes(item.sizeBytes),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
            )

            if (selectionMode || selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (selected) c.accent else c.mediaSelectBg)
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
