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
import androidx.compose.foundation.layout.widthIn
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
import com.tubeforge.studio.ui.components.EmptyStateView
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

private val HOME_AUDIO_EXTS = setOf("mp3", "m4a", "wav", "flac", "ogg", "opus", "aac")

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

    val readClipboard: () -> String = {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    }

    val stageLabel = when {
        state.inlineUrlError != null -> null
        state.isInspecting -> "Finding media details…"
        detected != null && state.showPreviewSheet -> "Ready to choose quality"
        detected != null -> "Source detected"
        state.urlInput.isNotBlank() -> "Check link format"
        else -> null
    }

    val primaryButtonLabel = when {
        state.inlineUrlError != null && state.urlInput.isNotBlank() -> "Try again"
        state.urlInput.isNotBlank() -> "Continue"
        else -> "Paste link"
    }

    Box(modifier = Modifier.fillMaxSize().background(c.canvas), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = StudioSpace.maxContentWidth)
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

            // Unified link-entry primary action
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "What would you like to save?",
                            style = MaterialTheme.typography.headlineSmall,
                            color = c.textPrimary,
                        )
                        Text(
                            text = "Paste a video or media link to get started.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary,
                        )
                    }

                    StudioCard(shape = RoundedCornerShape(StudioRadius.lg)) {
                        Column(
                            modifier = Modifier.padding(StudioSpace.base),
                            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(StudioRadius.input),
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
                                                text = "Paste your link here",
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
                                    } else {
                                        StudioIconButton(
                                            icon = Icons.Rounded.ContentPaste,
                                            contentDescription = "Paste link from clipboard",
                                            tint = c.accent,
                                            onClick = {
                                                keyboardController?.hide()
                                                focusManager.clearFocus()
                                                onPasteAndPreview(readClipboard())
                                            },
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
                                        onPasteAndPreview(readClipboard())
                                    }
                                },
                                shape = RoundedCornerShape(StudioRadius.input),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.accent,
                                    contentColor = c.onAccent,
                                ),
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                            ) {
                                Text(
                                    text = primaryButtonLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            Text(
                                text = "Copy → Paste → Choose quality → Save",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Live active download strip (shown only when transfers are running)
            if (activeJobs.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                        SectionHeader(
                            title = if (activeJobs.size == 1) "Active download" else "Active downloads (${activeJobs.size})",
                            actionLabel = "View all",
                            onAction = onOpenDownloads,
                        )
                        ActiveJobPreviewStrip(job = activeJobs.first(), onClick = onOpenDownloads)
                    }
                }
            }

            // 2×2 Feature shortcuts with plain-language descriptions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.md)) {
                    SectionHeader(title = "Tools")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
                    ) {
                        FeatureShortcutCard(
                            icon = Icons.Rounded.Download,
                            title = "Downloads",
                            subtitle = if (activeJobs.isNotEmpty()) "${activeJobs.size} active now" else "Track your files",
                            accentTint = c.accent,
                            onClick = onOpenDownloads,
                            modifier = Modifier.weight(1f),
                        )
                        FeatureShortcutCard(
                            icon = Icons.Rounded.Transform,
                            title = "Convert media",
                            subtitle = "Change file formats",
                            accentTint = c.info,
                            onClick = onOpenConverter,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
                    ) {
                        FeatureShortcutCard(
                            icon = Icons.Rounded.ChatBubbleOutline,
                            title = "WhatsApp Status",
                            subtitle = "View and save statuses",
                            accentTint = c.whatsapp,
                            onClick = onOpenStatus,
                            modifier = Modifier.weight(1f),
                        )
                        FeatureShortcutCard(
                            icon = Icons.Rounded.Folder,
                            title = "My Library",
                            subtitle = "Find saved media",
                            accentTint = c.textSecondary,
                            onClick = onViewAllLibrary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Recent activity
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.md)) {
                    SectionHeader(
                        title = "Recent activity",
                        actionLabel = if (recentFiles.isNotEmpty()) "See all" else null,
                        onAction = if (recentFiles.isNotEmpty()) onViewAllLibrary else null,
                    )

                    if (recentFiles.isEmpty()) {
                        StudioCard {
                            EmptyStateView(
                                icon = Icons.Rounded.PlayArrow,
                                title = "Nothing saved yet",
                                subtitle = "Your downloads will appear here.",
                                actionLabel = "Save your first media",
                                onAction = { onPasteAndPreview(readClipboard()) },
                            )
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

            // Supported platforms (compact, accurate, secondary)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    Text(
                        text = "Supported platforms",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm),
                    ) {
                        SourceBadgeItem(Icons.Rounded.SmartDisplay, "YouTube", c.youtube, Modifier.weight(1f))
                        SourceBadgeItem(Icons.Rounded.PhotoCamera, "Instagram", c.instagram, Modifier.weight(1f))
                        SourceBadgeItem(Icons.Rounded.Public, "Facebook", c.facebook, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm),
                    ) {
                        SourceBadgeItem(Icons.Rounded.ChatBubbleOutline, "WhatsApp Status", c.whatsapp, Modifier.weight(1f))
                        SourceBadgeItem(Icons.Rounded.Language, "Direct public links", c.textSecondary, Modifier.weight(1f))
                    }
                    Text(
                        text = "Save only media you own or have permission to use.",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        modifier = Modifier.padding(top = 4.dp),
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
        when (job.status) {
            "converting" -> add("Finishing")
            "queued" -> add("Queued")
            else -> add("${job.progress.roundToInt()}%")
        }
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
private fun FeatureShortcutCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    StudioCard(
        modifier = modifier.semantics {
            role = Role.Button
            contentDescription = "$title, $subtitle"
        },
        shape = RoundedCornerShape(StudioRadius.md),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
                .padding(StudioSpace.base),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(StudioRadius.xs))
                    .background(accentTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
    val isAudio = file.ext.lowercase() in HOME_AUDIO_EXTS
    with(sharedTransitionScope) {
        Column(
            modifier = Modifier
                .width(148.dp)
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
                            .background(Brush.verticalGradient(listOf(Color.Transparent, c.mediaScrimBottom))),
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
