package com.tubeforge.studio.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.detectPlatform
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.LocalMediaThumbnail
import com.tubeforge.studio.ui.components.OfflineBanner
import com.tubeforge.studio.ui.components.PlatformTag
import com.tubeforge.studio.ui.components.SectionHeader
import com.tubeforge.studio.ui.components.SlimProgressBar
import com.tubeforge.studio.ui.components.StatusBadge
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioIconButton
import com.tubeforge.studio.ui.components.StudioTopBar
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    state: TubeForgeUiState,
    hazeState: HazeState,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    onUrlChange: (String) -> Unit,
    onPasteAndPreview: (String) -> Unit,
    onSubmitUrl: () -> Unit,
    onRetryNetwork: () -> Unit,
    onOpenRecent: (MediaFileRecord) -> Unit,
    onViewAllLibrary: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenConverter: () -> Unit,
    onOpenStatus: () -> Unit,
    onOpenUpdates: () -> Unit,
    fileResolver: (MediaFileRecord) -> File?,
) {
    val c = LocalStudioColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val recentFiles = state.files.take(6)
    val activeJobs = state.jobs.filter { it.isActive }
    val detected = detectPlatform(state.urlInput)

    val stageLabel = when {
        state.inlineUrlError != null -> null
        state.isInspecting -> "Finding available media"
        detected != null && state.showPreviewSheet -> "Ready to continue"
        detected != null -> "Source detected"
        state.urlInput.isNotBlank() -> "Check link format"
        else -> null
    }

    Box(modifier = Modifier.fillMaxSize().background(c.canvas)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
            contentPadding = PaddingValues(
                top = StudioSpace.topBarHeight + 56.dp,
                bottom = StudioSpace.tabBarHeight + 64.dp,
                start = StudioSpace.screen,
                end = StudioSpace.screen,
            ),
            verticalArrangement = Arrangement.spacedBy(StudioSpace.xl),
        ) {
            if (state.isOffline) {
                item { OfflineBanner(onRetry = onRetryNetwork) }
            }

            // Primary link-entry workspace (left-aligned, purposeful, restrained)
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Paste a link",
                            style = MaterialTheme.typography.displaySmall,
                            color = c.textPrimary,
                        )
                        Text(
                            text = "We'll check the source and show available formats.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary,
                        )
                    }

                    StudioCard(shape = RoundedCornerShape(StudioRadius.lg)) {
                        Column(
                            modifier = Modifier.padding(StudioSpace.md),
                            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(StudioRadius.md),
                                color = c.surfaceSecondary,
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        state.inlineUrlError != null -> c.danger
                                        detected != null -> c.accent
                                        else -> c.border
                                    },
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .padding(start = 14.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = if (detected != null) c.accent else c.textMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        if (state.urlInput.isBlank()) {
                                            Text(
                                                text = "https://...",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = c.textMuted,
                                            )
                                        }
                                        BasicTextField(
                                            value = state.urlInput,
                                            onValueChange = onUrlChange,
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.textPrimary),
                                            cursorBrush = SolidColor(c.accent),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Uri,
                                                imeAction = ImeAction.Go,
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onGo = {
                                                    keyboardController?.hide()
                                                    focusManager.clearFocus()
                                                    onSubmitUrl()
                                                },
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .semantics { contentDescription = "Link input field" },
                                        )
                                    }
                                    if (state.urlInput.isNotBlank()) {
                                        StudioIconButton(
                                            icon = Icons.Rounded.Close,
                                            contentDescription = "Clear link",
                                            tint = c.textMuted,
                                            onClick = { onUrlChange("") },
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = state.inlineUrlError != null || detected != null || state.multiUrlNotice != null,
                                enter = fadeIn(),
                                exit = fadeOut(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (state.inlineUrlError != null) {
                                        Text(
                                            text = state.inlineUrlError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.danger,
                                        )
                                    } else if (detected != null) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            PlatformTag(platform = detected)
                                            stageLabel?.let { lbl ->
                                                Text(
                                                    text = lbl,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = c.textSecondary,
                                                )
                                            }
                                        }
                                    }
                                    state.multiUrlNotice?.let { notice ->
                                        Text(
                                            text = notice,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.warning,
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    if (state.urlInput.isNotBlank()) {
                                        onSubmitUrl()
                                    } else {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = cb.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                        onPasteAndPreview(clip)
                                    }
                                },
                                shape = RoundedCornerShape(StudioRadius.md),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.accent,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                            ) {
                                if (state.urlInput.isBlank()) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentPaste,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    text = if (state.urlInput.isNotBlank()) "Preview link" else "Paste link",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // Live Active Downloads strip (only shown when downloads are running)
            if (activeJobs.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                        SectionHeader(
                            title = if (activeJobs.size == 1) "Active download" else "Active downloads (${activeJobs.size})",
                            actionLabel = "Open",
                            onAction = onOpenDownloads,
                        )
                        ActiveJobPreviewStrip(job = activeJobs.first(), onClick = onOpenDownloads)
                    }
                }
            }

            // Compact quick access row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    SectionHeader(title = "Quick access")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickActionTile(
                            icon = Icons.Rounded.Download,
                            label = "Downloads",
                            badge = if (activeJobs.isNotEmpty()) activeJobs.size.toString() else null,
                            onClick = onOpenDownloads,
                            modifier = Modifier.weight(1f),
                        )
                        QuickActionTile(
                            icon = Icons.Rounded.Transform,
                            label = "Convert",
                            onClick = onOpenConverter,
                            modifier = Modifier.weight(1f),
                        )
                        QuickActionTile(
                            icon = Icons.Rounded.ChatBubbleOutline,
                            label = "Status",
                            onClick = onOpenStatus,
                            modifier = Modifier.weight(1f),
                        )
                        QuickActionTile(
                            icon = Icons.Rounded.Folder,
                            label = "Library",
                            onClick = onViewAllLibrary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Recent saves strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.md)) {
                    SectionHeader(
                        title = "Recent saves",
                        actionLabel = if (recentFiles.isNotEmpty()) "See all" else null,
                        onAction = if (recentFiles.isNotEmpty()) onViewAllLibrary else null,
                    )

                    if (recentFiles.isEmpty()) {
                        StudioCard(onClick = onOpenStatus) {
                            Row(
                                modifier = Modifier.padding(StudioSpace.base),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(StudioRadius.sm))
                                        .background(c.surfaceSubtle),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = c.textSecondary)
                                }
                                Spacer(Modifier.width(StudioSpace.md))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "Your saved media will appear here",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.textPrimary,
                                    )
                                    Text(
                                        "Paste a link above or check WhatsApp statuses",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
                                    )
                                }
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(StudioSpace.md)) {
                            items(recentFiles, key = { it.fileId }) { file ->
                                RecentThumbnailCard(
                                    file = file,
                                    diskFile = fileResolver(file),
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedContentScope = animatedContentScope,
                                    onClick = { onOpenRecent(file) },
                                )
                            }
                        }
                    }
                }
            }

            // Honest supported sources section (no unverified counts!)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    Text(
                        text = "Supported sources",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SourceBadgeItem(Icons.Rounded.SmartDisplay, "YouTube", c.youtube, Modifier.weight(1f))
                        SourceBadgeItem(Icons.Rounded.PhotoCamera, "Instagram", c.instagram, Modifier.weight(1f))
                        SourceBadgeItem(Icons.Rounded.Public, "Facebook", c.facebook, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SourceBadgeItem(Icons.Rounded.ChatBubbleOutline, "WA Status", c.whatsapp, Modifier.weight(1f))
                        SourceBadgeItem(Icons.Rounded.Language, "Direct public links", c.textSecondary, Modifier.weight(2f))
                    }
                    Text(
                        text = "Save only content you own or have permission to use.",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        StudioTopBar(
            title = "TubeForge",
            subtitle = "Paste. Save. Enjoy.",
            showEmblem = true,
            modifier = Modifier.align(Alignment.TopCenter),
            actions = {
                state.availableAppUpdate?.let { update ->
                    StatusBadge(
                        text = "v${update.latestVersion}",
                        tint = c.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(StudioRadius.xs))
                            .clickable(onClick = onOpenUpdates)
                            .padding(end = 6.dp),
                    )
                }
            },
        )
    }
}

@Composable
private fun ActiveJobPreviewStrip(
    job: JobRecord,
    onClick: () -> Unit,
) {
    val c = LocalStudioColors.current
    val pct = (job.progress / 100.0).toFloat().coerceIn(0f, 1f)
    val meta = buildList {
        if (job.status == "converting") add("Finishing")
        else if (job.status == "queued") add("Waiting")
        else add("${job.progress.roundToInt()}%")
        job.speed?.takeIf { it.isNotBlank() }?.let(::add)
        job.eta?.takeIf { it.isNotBlank() }?.let { add("$it left") }
    }.joinToString(" · ")

    StudioCard(onClick = onClick) {
        Column(
            modifier = Modifier.padding(horizontal = StudioSpace.base, vertical = StudioSpace.md),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = job.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.accent,
                    maxLines = 1,
                )
            }
            SlimProgressBar(progress = pct, color = c.accent, height = 4.dp)
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    val c = LocalStudioColors.current
    StudioCard(
        modifier = modifier.semantics {
            role = Role.Button
            contentDescription = if (badge != null) "$label, $badge active" else label
        },
        shape = RoundedCornerShape(StudioRadius.md),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(21.dp),
                )
                if (badge != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.accent)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(badge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SourceBadgeItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(StudioRadius.sm))
            .background(c.surface)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = c.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun RecentThumbnailCard(
    file: MediaFileRecord,
    diskFile: File?,
    sharedTransitionScope: SharedTransitionScope,
    animatedContentScope: AnimatedContentScope,
    onClick: () -> Unit,
) {
    val c = LocalStudioColors.current
    val isAudio = file.ext.lowercase() in setOf("mp3", "m4a", "wav", "flac", "ogg", "opus", "aac")
    with(sharedTransitionScope) {
        Column(
            modifier = Modifier
                .width(146.dp)
                .clickable(onClick = onClick),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .sharedElement(
                        state = rememberSharedContentState(key = "media-${file.fileId}"),
                        animatedVisibilityScope = animatedContentScope,
                    )
                    .clip(RoundedCornerShape(StudioRadius.md))
                    .background(if (isAudio) c.accentSoft else c.surfaceSubtle),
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
            }
            Text(
                text = file.filename.substringBeforeLast('.'),
                style = MaterialTheme.typography.labelMedium,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${file.ext.uppercase()} · ${formatBytes(file.sizeBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
                maxLines = 1,
            )
        }
    }
}
