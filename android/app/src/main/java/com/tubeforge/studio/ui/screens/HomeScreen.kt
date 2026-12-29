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
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.tubeforge.studio.ui.components.StudioBottomSheetOverlay
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioIconButton
import com.tubeforge.studio.ui.components.StudioTopBar
import com.tubeforge.studio.ui.components.TintedIconBox
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.io.File
import kotlin.math.roundToInt

private val HOME_AUDIO_EXTS = setOf("mp3", "m4a", "wav", "flac", "ogg", "opus", "aac")

/**
 * A2Z Studio-inspired Home screen:
 * compact brand header + theme toggle, quick-action link bar, START HERE hero card,
 * 2×2 tinted-icon tool grid (+ All tools sheet), Recent activity, and Supported sources.
 */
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
    onOpenAllTools: () -> Unit,
    onToggleTheme: () -> Unit,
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

    val heroButtonLabel = when {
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
                top = StudioSpace.topBarHeight + 58.dp,
                bottom = StudioSpace.navClearance + 24.dp,
                start = StudioSpace.screen,
                end = StudioSpace.screen,
            ),
            verticalArrangement = Arrangement.spacedBy(StudioSpace.xl),
        ) {
            if (state.isOffline) {
                item { OfflineBanner(onRetry = onRetryNetwork) }
            }

            // Quick-action link field (functional equivalent of A2Z Studio's "What do you want to do?" bar)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(StudioRadius.input),
                        color = c.inputBg,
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
                                .heightIn(min = 54.dp)
                                .padding(start = 16.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = if (detected != null) c.accent else c.textMuted,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Box(
                                modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (state.urlInput.isBlank()) {
                                    Text(
                                        text = "Paste a media link",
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
                                        .semantics { contentDescription = "Paste a media link" },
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
                        Column(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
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
                                    Text(
                                        text = if (state.isInspecting) "Finding media details…" else "Source recognized",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textSecondary,
                                    )
                                }
                            }
                            state.multiUrlNotice?.let { notice ->
                                Text(notice, style = MaterialTheme.typography.labelSmall, color = c.warning)
                            }
                        }
                    }
                }
            }

            // Signature Hero Card ("START HERE" / "Save your media")
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(StudioRadius.lg),
                    color = c.surface,
                    border = BorderStroke(1.dp, c.border),
                ) {
                    Column(
                        modifier = Modifier.padding(StudioSpace.lg),
                        verticalArrangement = Arrangement.spacedBy(StudioSpace.base),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = StudioSpace.md),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "START HERE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp,
                                    color = c.accent,
                                )
                                Text(
                                    text = "Save your media",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = c.textPrimary,
                                )
                                Text(
                                    text = "Paste a link and choose how to save it.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.textSecondary,
                                )
                            }
                            TintedIconBox(
                                icon = Icons.Rounded.Download,
                                tint = c.catDownload,
                                containerColor = c.catDownloadBg,
                                boxSize = 54.dp,
                                iconSize = 26.dp,
                            )
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                if (state.urlInput.isNotBlank()) onSubmitUrl()
                                else onPasteAndPreview(readClipboard())
                            },
                            shape = RoundedCornerShape(StudioRadius.button),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.accent,
                                contentColor = c.onAccent,
                            ),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            Text(
                                text = heroButtonLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Text(
                            text = "Your media, ready when you need it.",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted,
                        )
                    }
                }
            }

            // Live active download strip (when a download is active)
            if (activeJobs.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                        SectionHeader(
                            title = if (activeJobs.size == 1) "Active download" else "Active downloads (${activeJobs.size})",
                            actionLabel = "View all →",
                            onAction = onOpenDownloads,
                        )
                        ActiveJobPreviewStrip(job = activeJobs.first(), onClick = onOpenDownloads)
                    }
                }
            }

            // 2×2 Feature Tool Cards ("What do you want to do?")
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.md)) {
                    SectionHeader(
                        title = "What do you want to do?",
                        actionLabel = "All tools →",
                        onAction = onOpenAllTools,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
                    ) {
                        A2ZFeatureCard(
                            icon = Icons.Rounded.Download,
                            title = "Downloads",
                            subtitle = if (activeJobs.isNotEmpty()) "${activeJobs.size} active now" else "Track your saved files",
                            tint = c.catDownload,
                            containerBg = c.catDownloadBg,
                            onClick = onOpenDownloads,
                            modifier = Modifier.weight(1f),
                        )
                        A2ZFeatureCard(
                            icon = Icons.Rounded.Transform,
                            title = "Convert media",
                            subtitle = "Change video or audio formats",
                            tint = c.catConvert,
                            containerBg = c.catConvertBg,
                            onClick = onOpenConverter,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
                    ) {
                        A2ZFeatureCard(
                            icon = Icons.Rounded.ChatBubbleOutline,
                            title = "WhatsApp Status",
                            subtitle = "View and save statuses",
                            tint = c.catStatus,
                            containerBg = c.catStatusBg,
                            onClick = onOpenStatus,
                            modifier = Modifier.weight(1f),
                        )
                        A2ZFeatureCard(
                            icon = Icons.Rounded.Folder,
                            title = "My Library",
                            subtitle = "Find your saved media",
                            tint = c.catLibrary,
                            containerBg = c.catLibraryBg,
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
                        actionLabel = if (recentFiles.isNotEmpty()) "View all →" else null,
                        onAction = if (recentFiles.isNotEmpty()) onViewAllLibrary else null,
                    )

                    if (recentFiles.isEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(StudioRadius.md),
                            color = c.surface,
                            border = BorderStroke(1.dp, c.border),
                        ) {
                            Row(
                                modifier = Modifier.padding(StudioSpace.lg),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
                            ) {
                                TintedIconBox(
                                    icon = Icons.Rounded.PlayArrow,
                                    tint = c.textSecondary,
                                    containerColor = c.surfaceSecondary,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Nothing here yet", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                    Text("Your saved media will appear here.", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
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

            // Compact secondary Supported sources
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.sm)) {
                    Text(
                        text = "Supported sources",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm),
                    ) {
                        SourcePillItem(Icons.Rounded.SmartDisplay, "YouTube", c.youtube, Modifier.weight(1f))
                        SourcePillItem(Icons.Rounded.PhotoCamera, "Instagram", c.instagram, Modifier.weight(1f))
                        SourcePillItem(Icons.Rounded.Public, "Facebook", c.facebook, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioSpace.sm),
                    ) {
                        SourcePillItem(Icons.Rounded.ChatBubbleOutline, "WhatsApp Status", c.whatsapp, Modifier.weight(1f))
                        SourcePillItem(Icons.Rounded.Language, "Direct public links", c.textSecondary, Modifier.weight(1f))
                    }
                }
            }
        }

        // Compact brand header with quick theme switch
        StudioTopBar(
            title = "TubeForge",
            subtitle = "Paste. Save. Enjoy.",
            showEmblem = true,
            modifier = Modifier.align(Alignment.TopCenter),
            actions = {
                StudioIconButton(
                    icon = if (c.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (c.isDark) "Switch to light mode" else "Switch to dark mode",
                    tint = c.textSecondary,
                    onClick = onToggleTheme,
                )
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
                Text(meta, style = MaterialTheme.typography.labelSmall, color = c.accent, maxLines = 1)
            }
            SlimProgressBar(progress = pct, color = c.accent, height = 4.dp)
        }
    }
}

@Composable
private fun A2ZFeatureCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    containerBg: Color,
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
                .heightIn(min = 132.dp)
                .padding(StudioSpace.base),
            verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
        ) {
            TintedIconBox(
                icon = icon,
                tint = tint,
                containerColor = containerBg,
                boxSize = 48.dp,
                iconSize = 22.dp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ToolSheetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
) {
    val c = LocalStudioColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(StudioRadius.md))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(StudioRadius.md),
        color = c.surfaceSecondary,
        border = BorderStroke(1.dp, c.border),
    ) {
        Row(
            modifier = Modifier.padding(StudioSpace.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
        ) {
            TintedIconBox(icon = icon, tint = tint, containerColor = bg, boxSize = 44.dp, iconSize = 20.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
    }
}

@Composable
private fun SourcePillItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val c = LocalStudioColors.current
    Surface(
        modifier = modifier.heightIn(min = 42.dp),
        shape = RoundedCornerShape(StudioRadius.sm),
        color = c.surface,
        border = BorderStroke(1.dp, c.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
                .width(152.dp)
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
                    .background(if (isAudio) c.catConvertBg else c.surfaceSecondary),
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
                        fontWeight = FontWeight.Medium,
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
