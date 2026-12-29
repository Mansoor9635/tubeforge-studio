package com.tubeforge.studio.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.TubeForgeApp
import com.tubeforge.studio.engine.FriendlyErrorKind
import com.tubeforge.studio.ui.components.LiquidTabBar
import com.tubeforge.studio.ui.components.NavTabSpec
import com.tubeforge.studio.ui.components.StudioBottomSheetOverlay
import com.tubeforge.studio.ui.screens.ConverterSheetOverlay
import com.tubeforge.studio.ui.screens.DownloadsScreen
import com.tubeforge.studio.ui.screens.HomeScreen
import com.tubeforge.studio.ui.screens.LibraryScreen
import com.tubeforge.studio.ui.screens.MediaViewerScreen
import com.tubeforge.studio.ui.screens.PreviewSheetOverlay
import com.tubeforge.studio.ui.screens.SettingsScreen
import com.tubeforge.studio.ui.screens.StatusSaverScreen
import com.tubeforge.studio.ui.screens.ToolSheetRow
import com.tubeforge.studio.ui.theme.LocalHazeState
import com.tubeforge.studio.ui.theme.LocalReducedMotion
import com.tubeforge.studio.ui.theme.LocalStudioColors
import com.tubeforge.studio.ui.theme.StudioSpace
import dev.chrisbanes.haze.HazeState

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun TubeForgeRoot(viewModel: TubeForgeViewModel) {
    val c = LocalStudioColors.current
    val reducedMotion = LocalReducedMotion.current
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val hazeState = remember { HazeState() }
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as TubeForgeApp
    val store = app.coordinator.store
    var showAllTools by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* User choice honored silently */ }

    LaunchedEffect(state.requestNotifPermissionTrigger) {
        if (state.requestNotifPermissionTrigger > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Predictive back handling across sheets, details, selection & tabs
    BackHandler(enabled = showAllTools) { showAllTools = false }
    BackHandler(enabled = state.detailsJobId != null) { viewModel.closeJobDetails() }
    BackHandler(enabled = state.detailsFileId != null) { viewModel.closeFileDetails() }
    BackHandler(enabled = state.librarySelectedIds.isNotEmpty() && state.viewerTarget == null) { viewModel.clearLibrarySelection() }
    BackHandler(enabled = state.showPreviewSheet) { viewModel.dismissPreviewSheet() }
    BackHandler(enabled = state.showConverterSheet && !state.showPreviewSheet) { viewModel.closeConverterSheet() }
    BackHandler(
        enabled = !state.showPreviewSheet && !state.showConverterSheet &&
            state.detailsJobId == null && state.detailsFileId == null &&
            state.viewerTarget == null && state.waSelectedIds.isEmpty() &&
            state.librarySelectedIds.isEmpty() && state.activeTab != AppTab.HOME,
    ) { viewModel.selectTab(AppTab.HOME) }

    val activeJobsCount = state.jobs.count { it.isActive }
    val navTabs = remember {
        listOf(
            NavTabSpec(AppTab.HOME, Icons.Rounded.Home, "Home"),
            NavTabSpec(AppTab.DOWNLOADS, Icons.Rounded.Download, "Downloads"),
            NavTabSpec(AppTab.LIBRARY, Icons.Rounded.Folder, "Library"),
            NavTabSpec(AppTab.SETTINGS, Icons.Rounded.Settings, "Settings"),
        )
    }

    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(modifier = Modifier.fillMaxSize().background(c.canvas)) {
            SharedTransitionLayout {
                AnimatedContent(
                    targetState = state.activeTab,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(120)) togetherWith fadeOut(tween(100))
                        } else {
                            val forward = targetState.ordinal >= initialState.ordinal
                            (fadeIn(tween(180)) + slideInHorizontally(tween(200)) { w -> if (forward) w / 18 else -w / 18 })
                                .togetherWith(fadeOut(tween(130)) + slideOutHorizontally(tween(160)) { w -> if (forward) -w / 20 else w / 20 })
                        }
                    },
                    label = "tabTransition",
                ) { tab ->
                    when (tab) {
                        AppTab.HOME -> HomeScreen(
                            state = state,
                            hazeState = hazeState,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedContentScope = this,
                            onUrlChange = viewModel::updateUrlInput,
                            onPasteAndPreview = viewModel::pasteAndPreview,
                            onSubmitUrl = { viewModel.openPreviewForUrl(state.urlInput) },
                            onRetryNetwork = viewModel::refreshConnectivity,
                            onOpenRecent = viewModel::openInViewer,
                            onViewAllLibrary = { viewModel.selectTab(AppTab.LIBRARY) },
                            onOpenDownloads = { viewModel.selectTab(AppTab.DOWNLOADS) },
                            onOpenConverter = { viewModel.openConverterSheet(null) },
                            onOpenStatus = { viewModel.selectTab(AppTab.STATUS) },
                            onOpenUpdates = { viewModel.selectTab(AppTab.SETTINGS) },
                            onOpenAllTools = { showAllTools = true },
                            onToggleTheme = {
                                val next = if (c.isDark) "light" else "dark"
                                viewModel.setThemeMode(next)
                            },
                            fileResolver = { rec -> store.getFileFast(rec.fileId) },
                        )

                        AppTab.DOWNLOADS -> DownloadsScreen(
                            state = state,
                            hazeState = hazeState,
                            onFilterChange = viewModel::setDownloadsFilter,
                            onOpenDetails = { viewModel.openJobDetails(it.jobId) },
                            onCloseDetails = viewModel::closeJobDetails,
                            onPlayJob = viewModel::playJobOutput,
                            onPause = viewModel::pauseJob,
                            onResume = viewModel::resumeJob,
                            onRetry = viewModel::retryJob,
                            onCancel = viewModel::cancelJob,
                            onRemove = viewModel::deleteJob,
                            onRemoveAndDeleteFile = viewModel::deleteJobAndFile,
                            onSave = viewModel::saveJobOutput,
                            onShare = viewModel::shareJobOutput,
                            onClearCompleted = viewModel::clearCompletedJobs,
                            onGoHome = { viewModel.selectTab(AppTab.HOME) },
                        )

                        AppTab.STATUS -> StatusSaverScreen(
                            state = state,
                            hazeState = hazeState,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedContentScope = this,
                            buildFolderPickerIntent = viewModel::buildWaFolderPickerIntent,
                            onFolderGranted = viewModel::onWaFolderGranted,
                            onToggleBusiness = viewModel::toggleWaBusiness,
                            onFilterChange = viewModel::setWaFilter,
                            onBack = { viewModel.selectTab(AppTab.HOME) },
                            onRefresh = viewModel::refreshWaStatuses,
                            onLoadVideoThumb = viewModel::loadWaVideoThumb,
                            onOpenPreview = viewModel::openStatusInViewer,
                            onToggleSelect = viewModel::toggleWaSelection,
                            onClearSelection = viewModel::clearWaSelection,
                            onSaveSelected = viewModel::saveSelectedWaStatuses,
                        )

                        AppTab.LIBRARY -> LibraryScreen(
                            state = state,
                            hazeState = hazeState,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            animatedContentScope = this,
                            onQueryChange = viewModel::setLibraryQuery,
                            onFilterChange = viewModel::setLibraryFilter,
                            onSortChange = viewModel::setLibrarySort,
                            onViewModeChange = viewModel::setLibraryViewMode,
                            onToggleSelect = viewModel::toggleLibrarySelection,
                            onClearSelection = viewModel::clearLibrarySelection,
                            onDeleteSelected = viewModel::deleteSelectedLibraryFiles,
                            onOpenDetails = { viewModel.openFileDetails(it.fileId) },
                            onCloseDetails = viewModel::closeFileDetails,
                            onOpenConverter = viewModel::openConverterSheet,
                            onOpenItem = viewModel::openInViewer,
                            onSaveFile = viewModel::saveFile,
                            onShareFile = viewModel::shareFile,
                            onRenameFile = viewModel::renameFile,
                            onDeleteFile = viewModel::deleteFile,
                            fileResolver = { rec -> store.getFileFast(rec.fileId) },
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            state = state,
                            hazeState = hazeState,
                            onThemeModeChange = viewModel::setThemeMode,
                            onReduceTransparencyChange = viewModel::setReduceTransparency,
                            onWifiOnlyChange = viewModel::setWifiOnly,
                            onSaveFolderChange = viewModel::setSaveFolder,
                            onDefaultQualityChange = viewModel::setDefaultQuality,
                            onDefaultFormatChange = viewModel::setDefaultFormat,
                            onDefaultPlaybackSpeedChange = viewModel::setDefaultPlaybackSpeed,
                            onRetryInit = viewModel::retryEngineInit,
                            onUpdateYtDlp = viewModel::updateYtDlpEngine,
                            onCheckAppUpdate = { viewModel.checkForAppUpdates(silent = false) },
                            onDownloadAppUpdate = viewModel::downloadAndInstallAppUpdate,
                            onInstallPendingApk = viewModel::installPendingApk,
                            onClearTempCache = viewModel::clearTemporaryCache,
                        )
                    }
                }
            }

            // Floating pill bottom navigation bar (hidden in focused/immersive views & modal sheets)
            if (state.viewerTarget == null &&
                state.detailsJobId == null &&
                state.detailsFileId == null &&
                !showAllTools &&
                !state.showPreviewSheet &&
                !state.showConverterSheet &&
                state.activeTab != AppTab.STATUS
            ) {
                LiquidTabBar(
                    tabs = navTabs,
                    selectedTab = state.activeTab,
                    activeJobsCount = activeJobsCount,
                    onSelect = viewModel::selectTab,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            // Quiet snackbars hovering cleanly above the floating tab bar
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = StudioSpace.navClearance, start = 16.dp, end = 16.dp),
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = c.surfaceElevated,
                    contentColor = c.textPrimary,
                )
            }

            // Real "All tools" sheet hoisted above floating bottom navigation bar
            StudioBottomSheetOverlay(
                visible = showAllTools,
                onDismiss = { showAllTools = false },
                title = "All tools",
                closeContentDescription = "Close tools",
            ) {
                ToolSheetRow(Icons.Rounded.Download, "Downloads", "Track active and completed files", c.catDownload, c.catDownloadBg) {
                    showAllTools = false
                    viewModel.selectTab(AppTab.DOWNLOADS)
                }
                ToolSheetRow(Icons.Rounded.Transform, "Convert media", "Change video or audio formats", c.catConvert, c.catConvertBg) {
                    showAllTools = false
                    viewModel.openConverterSheet(null)
                }
                ToolSheetRow(Icons.Rounded.ChatBubbleOutline, "WhatsApp Status", "View and save available statuses", c.catStatus, c.catStatusBg) {
                    showAllTools = false
                    viewModel.selectTab(AppTab.STATUS)
                }
                ToolSheetRow(Icons.Rounded.Folder, "My Library", "Search, organize, and play saved media", c.catLibrary, c.catLibraryBg) {
                    showAllTools = false
                    viewModel.selectTab(AppTab.LIBRARY)
                }
                val upd = state.availableAppUpdate
                ToolSheetRow(
                    Icons.Rounded.SystemUpdate,
                    if (upd != null) "Update available · v${upd.latestVersion}" else "App updates & engine",
                    "Manage TubeForge version and download engine",
                    c.accent,
                    c.accentSoft,
                ) {
                    showAllTools = false
                    viewModel.selectTab(AppTab.SETTINGS)
                }
            }

            // Preview bottom sheet (expands over frosted Home)
            PreviewSheetOverlay(
                visible = state.showPreviewSheet,
                state = state,
                onDismiss = viewModel::dismissPreviewSheet,
                onModeChange = viewModel::setDownloadMode,
                onQualityChange = { viewModel.updateDownloadOptions(quality = it) },
                onFormatChange = { viewModel.updateDownloadOptions(format = it) },
                onPresetChange = { viewModel.updateDownloadOptions(preset = it) },
                onBitrateChange = { viewModel.updateDownloadOptions(bitrate = it) },
                onTrimStartChange = { viewModel.updateDownloadOptions(trimStart = it) },
                onTrimEndChange = { viewModel.updateDownloadOptions(trimEnd = it) },
                onCompatChange = { viewModel.updateDownloadOptions(compatReencode = it) },
                onDownload = viewModel::startDownloadFromPreview,
                onOpenDownloads = {
                    viewModel.dismissPreviewSheet()
                    viewModel.selectTab(AppTab.DOWNLOADS)
                },
                onErrorAction = { kind ->
                    when (kind) {
                        FriendlyErrorKind.OFFLINE -> viewModel.openPreviewForUrl(state.urlInput)
                        FriendlyErrorKind.WIFI_ONLY -> {
                            viewModel.dismissPreviewSheet()
                            viewModel.selectTab(AppTab.SETTINGS)
                        }
                        FriendlyErrorKind.LOW_STORAGE -> {
                            viewModel.dismissPreviewSheet()
                            viewModel.selectTab(AppTab.LIBRARY)
                        }
                        else -> viewModel.dismissPreviewSheet()
                    }
                },
            )

            // Converter sheet (tucked cleanly inside Library)
            ConverterSheetOverlay(
                visible = state.showConverterSheet,
                state = state,
                onDismiss = viewModel::closeConverterSheet,
                onImportUri = viewModel::uploadFileForConversion,
                onSelectFile = viewModel::selectSourceFile,
                onFormatChange = { viewModel.updateConvertOptions(format = it) },
                onResolutionChange = { viewModel.updateConvertOptions(resolution = it) },
                onPresetChange = { viewModel.updateConvertOptions(preset = it) },
                onBitrateChange = { viewModel.updateConvertOptions(bitrate = it) },
                onFpsChange = { viewModel.updateConvertOptions(fps = it) },
                onTrimStartChange = { viewModel.updateConvertOptions(trimStart = it) },
                onTrimEndChange = { viewModel.updateConvertOptions(trimEnd = it) },
                onMuteChange = { viewModel.updateConvertOptions(muteAudio = it) },
                onConvert = viewModel::startConversion,
            )

            // Full-screen Media3 player & pinch-zoom photo viewer
            state.viewerTarget?.let { target ->
                MediaViewerScreen(
                    target = target,
                    defaultPlaybackSpeed = state.defaultPlaybackSpeed,
                    onClose = viewModel::closeViewer,
                    onSave = {
                        when (target) {
                            is ViewerTarget.LibraryItem -> viewModel.saveFile(target.record)
                            is ViewerTarget.StatusItem -> viewModel.saveWaStatus(target.item)
                        }
                    },
                    onShare = {
                        when (target) {
                            is ViewerTarget.LibraryItem -> viewModel.shareFile(target.record)
                            is ViewerTarget.StatusItem -> viewModel.shareWaStatus(target.item)
                        }
                    },
                    onConvert = when (target) {
                        is ViewerTarget.LibraryItem -> if (target.record.ext.lowercase() !in com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS) {
                            {
                                viewModel.closeViewer()
                                viewModel.openConverterSheet(target.record.fileId)
                            }
                        } else null
                        is ViewerTarget.StatusItem -> if (target.item.isVideo) {
                            { viewModel.convertWaStatus(target.item) }
                        } else null
                    },
                    onDelete = when (target) {
                        is ViewerTarget.LibraryItem -> { { viewModel.deleteFile(target.record.fileId) } }
                        is ViewerTarget.StatusItem -> null
                    },
                )
            }
        }
    }
}
