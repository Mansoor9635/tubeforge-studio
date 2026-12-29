package com.tubeforge.studio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.engine.FriendlyErrorKind
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.DownloadButtonPhase
import com.tubeforge.studio.ui.components.FriendlyErrorCard
import com.tubeforge.studio.ui.components.GlassSurface
import com.tubeforge.studio.ui.components.MorphDownloadButton
import com.tubeforge.studio.ui.components.PlatformTag
import com.tubeforge.studio.ui.components.PreviewSheetSkeleton
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioChip
import com.tubeforge.studio.ui.components.StudioIconButton
import com.tubeforge.studio.ui.components.StudioSegmentedControl
import com.tubeforge.studio.ui.theme.LocalReducedMotion
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioMotion
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import com.tubeforge.studio.ui.theme.studioTextFieldColors
import kotlinx.coroutines.delay

/**
 * Floating frosted liquid-glass Preview sheet.
 * Shared between HomeScreen (3-tap flow) and ShareSheetActivity (compact overlay from other apps).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreviewSheetOverlay(
    visible: Boolean,
    state: TubeForgeUiState,
    onDismiss: () -> Unit,
    onModeChange: (String) -> Unit,
    onQualityChange: (String) -> Unit,
    onFormatChange: (String) -> Unit,
    onPresetChange: (String) -> Unit,
    onBitrateChange: (String) -> Unit,
    onTrimStartChange: (String) -> Unit,
    onTrimEndChange: (String) -> Unit,
    onCompatChange: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onOpenDownloads: () -> Unit,
    onErrorAction: (FriendlyErrorKind) -> Unit,
    autoDismissOnComplete: Boolean = false,
) {
    val c = LocalStudioColors.current
    val reducedMotion = LocalReducedMotion.current
    var dragAccum by remember { mutableFloatStateOf(0f) }

    // Auto-close softly 900ms after checkmark when requested (Share sheet flow)
    val job = state.previewJob
    LaunchedEffect(job?.status, autoDismissOnComplete) {
        if (autoDismissOnComplete && job != null && (job.status == "downloading" || job.status == "completed")) {
            delay(850)
            onOpenDownloads()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180)),
        ) {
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
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (reducedMotion) fadeIn(tween(180)) else slideInVertically(StudioMotion.sheetSpring()) { it / 2 } + fadeIn(tween(180)),
            exit = if (reducedMotion) fadeOut(tween(140)) else slideOutVertically(tween(200)) { it / 2 } + fadeOut(tween(150)),
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StudioSpace.sm, vertical = StudioSpace.sm)
                    .navigationBarsPadding()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragAccum > 140f) onDismiss()
                                dragAccum = 0f
                            },
                            onDragCancel = { dragAccum = 0f },
                        ) { _, dy -> if (dy > 0) dragAccum += dy }
                    },
                shape = RoundedCornerShape(StudioRadius.sheet),
                blurRadius = 32.dp,
                strong = true,
                shadowElevation = 24.dp,
            ) {
                PreviewSheetBody(
                    state = state,
                    onDismiss = onDismiss,
                    onModeChange = onModeChange,
                    onQualityChange = onQualityChange,
                    onFormatChange = onFormatChange,
                    onPresetChange = onPresetChange,
                    onBitrateChange = onBitrateChange,
                    onTrimStartChange = onTrimStartChange,
                    onTrimEndChange = onTrimEndChange,
                    onCompatChange = onCompatChange,
                    onDownload = onDownload,
                    onOpenDownloads = onOpenDownloads,
                    onErrorAction = onErrorAction,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewSheetBody(
    state: TubeForgeUiState,
    onDismiss: () -> Unit,
    onModeChange: (String) -> Unit,
    onQualityChange: (String) -> Unit,
    onFormatChange: (String) -> Unit,
    onPresetChange: (String) -> Unit,
    onBitrateChange: (String) -> Unit,
    onTrimStartChange: (String) -> Unit,
    onTrimEndChange: (String) -> Unit,
    onCompatChange: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onOpenDownloads: () -> Unit,
    onErrorAction: (FriendlyErrorKind) -> Unit,
) {
    val c = LocalStudioColors.current
    var showMore by remember { mutableStateOf(false) }

    val info = state.inspectedInfo
    val isMeta = info?.platform == "instagram" || info?.platform == "facebook"
    val isImageOrCarousel = isMeta && (info?.mediaType == "image" || info?.mediaType == "carousel")
    val qualityTiers = remember(info) {
        info?.qualityChoices?.takeIf { it.isNotEmpty() } ?: listOf("best", "1080", "720", "480", "360")
    }
    val formatOptions = remember(state.profiles, state.downloadMode, isMeta) {
        buildList {
            if (isMeta && state.downloadMode == "video") add("original" to "Original")
            state.profiles
                .filter { if (state.downloadMode == "audio") it.kind == "audio" else it.kind != "audio" }
                .forEach { add(it.key to it.label) }
        }
    }

    val activeJob = state.previewJob
    val btnPhase = when {
        activeJob == null -> DownloadButtonPhase.IDLE
        activeJob.status == "completed" -> DownloadButtonPhase.DONE
        activeJob.isActive -> DownloadButtonPhase.PROGRESS
        else -> DownloadButtonPhase.IDLE
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StudioSpace.base, vertical = StudioSpace.md),
        verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
    ) {
        // Drag handle + close
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(c.borderStrong),
            )
            StudioIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Close preview",
                tint = c.textMuted,
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }

        when {
            state.isInspecting && info == null -> PreviewSheetSkeleton()

            state.previewError != null && info == null -> {
                val err = state.previewError
                val errIcon = when (err.kind) {
                    FriendlyErrorKind.OFFLINE -> Icons.Rounded.WifiOff
                    FriendlyErrorKind.WIFI_ONLY -> Icons.Rounded.Wifi
                    FriendlyErrorKind.PRIVATE_CONTENT -> Icons.Rounded.Lock
                    FriendlyErrorKind.LOW_STORAGE -> Icons.Rounded.Storage
                    FriendlyErrorKind.UNSUPPORTED_SITE -> Icons.Rounded.LinkOff
                    else -> Icons.Rounded.ErrorOutline
                }
                FriendlyErrorCard(
                    icon = errIcon,
                    title = err.title,
                    message = err.message,
                    actionLabel = err.actionLabel,
                    onAction = { onErrorAction(err.kind) },
                    tint = if (err.kind == FriendlyErrorKind.OFFLINE || err.kind == FriendlyErrorKind.WIFI_ONLY) c.warning else c.danger,
                )
            }

            info != null -> {
                // Thumbnail with scrim + source + duration
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(StudioRadius.md))
                        .background(c.surfaceSubtle),
                ) {
                    if (!info.thumbnail.isNullOrBlank()) {
                        AsyncImage(
                            model = info.thumbnail,
                            contentDescription = info.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0B0D12)))),
                    )
                    PlatformTag(
                        platform = info.platform,
                        darkOverlay = true,
                        modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                    )
                    val badge = when (info.mediaType) {
                        "carousel" -> "${info.itemCount} items"
                        "image" -> "Photo"
                        else -> info.durationString ?: "Video"
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(StudioRadius.xs))
                            .background(Color(0xB80B0D12))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(badge, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Title & creator
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = info.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!info.uploader.isNullOrBlank()) {
                        Text(
                            text = info.uploader,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Video | Audio segmented control
                if (!isImageOrCarousel) {
                    StudioSegmentedControl(
                        options = listOf("video" to "Video", "audio" to "Audio"),
                        selectedKey = state.downloadMode,
                        onSelect = onModeChange,
                    )
                }

                // Quality chips + estimated file size
                if (state.downloadMode == "video" && !isImageOrCarousel) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        ) {
                            qualityTiers.take(5).forEach { q ->
                                val label = when (q) {
                                    "best" -> "Best available"
                                    "2160" -> "4K"
                                    "1440" -> "2K"
                                    "360" -> "360p"
                                    else -> "${q}p"
                                }
                                StudioChip(
                                    label = label,
                                    selected = state.downloadQuality == q,
                                    onClick = { onQualityChange(q) },
                                )
                            }
                        }
                        state.estimatedDownloadBytes?.let { est ->
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Est. ${formatBytes(est)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textMuted,
                            )
                        }
                    }
                }

                // Preflight error inline (e.g. Wi-Fi only / low storage)
                state.previewError?.let { err ->
                    FriendlyErrorCard(
                        icon = Icons.Rounded.ErrorOutline,
                        title = err.title,
                        message = err.message,
                        actionLabel = err.actionLabel,
                        onAction = { onErrorAction(err.kind) },
                        tint = if (err.kind == FriendlyErrorKind.WIFI_ONLY) c.warning else c.danger,
                    )
                }

                // Progressive disclosure: More options hidden until tapped
                StudioCard(onClick = { showMore = !showMore }) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = StudioSpace.base, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("More options", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                            Icon(
                                imageVector = if (showMore) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showMore) "Hide options" else "Show more options",
                                tint = c.textSecondary,
                            )
                        }
                        AnimatedVisibility(
                            visible = showMore,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column(
                                modifier = Modifier.padding(
                                    start = StudioSpace.base,
                                    end = StudioSpace.base,
                                    bottom = StudioSpace.base,
                                ),
                                verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                            ) {
                                StudioDropdown("Format", state.downloadFormat, formatOptions, onFormatChange)
                                if (state.downloadFormat != "original" && state.downloadMode == "video") {
                                    StudioDropdown(
                                        "Compression",
                                        state.downloadPreset,
                                        listOf("high" to "High quality", "balanced" to "Balanced", "compact" to "Compact"),
                                        onPresetChange,
                                    )
                                }
                                if (state.downloadFormat != "original" && state.downloadMode == "audio") {
                                    StudioDropdown(
                                        "Audio quality",
                                        state.downloadBitrate,
                                        listOf("320k" to "320 kbps", "256k" to "256 kbps", "192k" to "192 kbps", "128k" to "128 kbps"),
                                        onBitrateChange,
                                    )
                                }
                                if (!isImageOrCarousel) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = state.downloadTrimStart,
                                            onValueChange = onTrimStartChange,
                                            label = { Text("Start") },
                                            placeholder = { Text("00:30") },
                                            shape = RoundedCornerShape(StudioRadius.sm),
                                            colors = studioTextFieldColors(),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = state.downloadTrimEnd,
                                            onValueChange = onTrimEndChange,
                                            label = { Text("End") },
                                            placeholder = { Text("02:15") },
                                            shape = RoundedCornerShape(StudioRadius.sm),
                                            colors = studioTextFieldColors(),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                if (!isImageOrCarousel && state.downloadMode == "video" && state.downloadFormat != "original") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable { onCompatChange(!state.downloadCompatReencode) },
                                    ) {
                                        Checkbox(
                                            checked = state.downloadCompatReencode,
                                            onCheckedChange = onCompatChange,
                                            colors = CheckboxDefaults.colors(checkedColor = c.accent),
                                        )
                                        Text("Maximum compatibility (older players)", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                // Destination & duplicate hint
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Saves to Downloads/${state.saveFolder}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                    )
                    if (state.duplicateNoticeJobId != null) {
                        Text(
                            text = "Already queued",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = c.warning,
                        )
                    }
                }

                // Single clear primary action -> morphs into ring -> checkmark
                val ctaLabel = when {
                    isImageOrCarousel && info.mediaType == "carousel" -> "Download · ${info.itemCount} items"
                    isImageOrCarousel -> "Download photo"
                    state.downloadMode == "audio" -> "Download audio · ${state.downloadFormat.uppercase()}"
                    else -> {
                        val q = when (state.downloadQuality) {
                            "best" -> "Best"
                            "2160" -> "4K"
                            "1440" -> "2K"
                            else -> "${state.downloadQuality}p"
                        }
                        "Download · $q"
                    }
                }
                MorphDownloadButton(
                    label = ctaLabel,
                    phase = btnPhase,
                    progress = ((activeJob?.progress ?: 0.0) / 100.0).toFloat(),
                    enabled = !state.isInitializing,
                    onClick = onDownload,
                )

                if (btnPhase == DownloadButtonPhase.PROGRESS || btnPhase == DownloadButtonPhase.DONE) {
                    Text(
                        text = when {
                            btnPhase == DownloadButtonPhase.DONE -> "Saved successfully — view in Downloads"
                            state.duplicateNoticeJobId != null -> "Already downloading — open Downloads"
                            else -> "Download started — open Downloads"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = c.accent,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(StudioRadius.xs))
                            .clickable(onClick = onOpenDownloads)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioDropdown(
    label: String,
    selectedKey: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedKey }?.second ?: selectedKey

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            shape = RoundedCornerShape(StudioRadius.sm),
            colors = studioTextFieldColors(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
            singleLine = true,
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (key, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelect(key)
                        expanded = false
                    },
                )
            }
        }
    }
}
