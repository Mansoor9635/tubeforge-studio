package com.tubeforge.studio.ui.screens

import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.detectPlatform
import com.tubeforge.studio.data.formatBytes
import com.tubeforge.studio.ui.TubeForgeUiState
import com.tubeforge.studio.ui.components.LocalMediaThumbnail
import com.tubeforge.studio.ui.components.OfflineBanner
import com.tubeforge.studio.ui.components.PlatformTag
import com.tubeforge.studio.ui.components.SectionHeader
import com.tubeforge.studio.ui.components.StudioCard
import com.tubeforge.studio.ui.components.StudioIconButton
import com.tubeforge.studio.ui.components.StudioTopBar
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioRadius
import com.tubeforge.studio.ui.theme.StudioSpace
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.io.File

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
    val detected = detectPlatform(state.urlInput)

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
            verticalArrangement = Arrangement.spacedBy(StudioSpace.xl),
        ) {
            if (state.isOffline) {
                item { OfflineBanner(onRetry = onRetryNetwork) }
            }

            // Hero Paste Zone (single clear primary action)
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(StudioSpace.md),
                ) {
                    Text(
                        text = "Save from anywhere",
                        style = MaterialTheme.typography.displaySmall,
                        color = c.textPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Paste a link or share straight from another app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(4.dp))

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(StudioRadius.pill),
                        color = c.surface,
                        border = BorderStroke(1.dp, if (state.inlineUrlError != null) c.danger else c.borderStrong),
                        shadowElevation = 2.dp,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = c.textMuted,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(modifier = Modifier.weight(1f).padding(end = 6.dp), contentAlignment = Alignment.CenterStart) {
                                if (state.urlInput.isBlank()) {
                                    Text(
                                        text = "Paste a link",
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
                                shape = RoundedCornerShape(22.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                                modifier = Modifier.height(44.dp),
                            ) {
                                Text(
                                    text = if (state.urlInput.isNotBlank()) "Preview" else "Paste",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    if (state.inlineUrlError != null) {
                        Text(
                            text = state.inlineUrlError,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.danger,
                            textAlign = TextAlign.Center,
                        )
                    } else if (detected != null) {
                        PlatformTag(platform = detected)
                    }

                    // Quiet supported-sites row
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SiteIconBadge(Icons.Rounded.SmartDisplay, "YouTube", c.youtube)
                            SiteIconBadge(Icons.Rounded.PhotoCamera, "Instagram", c.instagram)
                            SiteIconBadge(Icons.Rounded.Public, "Facebook", c.facebook)
                            SiteIconBadge(Icons.Rounded.ChatBubbleOutline, "WhatsApp Status", c.whatsapp)
                            SiteIconBadge(Icons.Rounded.Language, "More sites", c.textSecondary)
                        }
                        Text(
                            text = "YouTube · Instagram · Facebook · WhatsApp Status · 1,000+ sites",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // Recent thumbnails strip (color comes from real media!)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(StudioSpace.md)) {
                    SectionHeader(
                        title = "Recent",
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Your recent saves appear here", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                                    Text("Or tap to view saved WhatsApp statuses", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                            }
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(StudioSpace.md),
                        ) {
                            items(recentFiles, key = { it.fileId }) { file ->
                                val diskFile = fileResolver(file)
                                RecentThumbnailCard(
                                    file = file,
                                    diskFile = diskFile,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedContentScope = animatedContentScope,
                                    onClick = { onOpenRecent(file) },
                                )
                            }
                        }
                    }
                }
            }

            // Short visible legal reminder
            item {
                Text(
                    text = "Save only content you own or have permission to use.",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        }

        // Floating frosted top bar (no duplicate Settings gear!)
        StudioTopBar(
            title = "TubeForge",
            showEmblem = true,
            modifier = Modifier.align(Alignment.TopCenter),
            actions = {
                if (state.availableAppUpdate != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(StudioRadius.pill))
                            .background(c.accentSoft)
                            .clickable(onClick = onOpenUpdates)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "v${state.availableAppUpdate.latestVersion}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = c.accent,
                        )
                    }
                } else {
                    val ready = state.health?.ytDlpAvailable == true && state.health.ffmpegAvailable
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .semantics {
                                contentDescription = if (ready) "Media engine ready" else "Preparing media engine"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (ready) c.success else c.warning),
                        )
                    }
                }
            },
        )
    }
}

@Composable
private fun SiteIconBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
) {
    val c = LocalStudioColors.current
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceSubtle),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint.copy(alpha = 0.85f),
            modifier = Modifier.size(17.dp),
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
    with(sharedTransitionScope) {
        Column(
            modifier = Modifier
                .width(142.dp)
                .clickable(onClick = onClick),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.12f)
                    .sharedElement(
                        state = rememberSharedContentState(key = "media-${file.fileId}"),
                        animatedVisibilityScope = animatedContentScope,
                    )
                    .clip(RoundedCornerShape(StudioRadius.md))
                    .background(c.surfaceSubtle),
            ) {
                LocalMediaThumbnail(
                    file = file,
                    diskFile = diskFile,
                    modifier = Modifier.fillMaxSize(),
                )
                // Scrim for guaranteed legibility over any thumbnail
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBB0B0D12)))),
                )
                Text(
                    text = file.probe?.durationString ?: file.ext.uppercase(),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
            Text(
                text = file.filename.substringBeforeLast('.'),
                style = MaterialTheme.typography.labelMedium,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatBytes(file.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
            )
        }
    }
}
