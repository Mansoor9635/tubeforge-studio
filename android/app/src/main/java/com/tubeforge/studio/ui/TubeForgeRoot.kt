package com.tubeforge.studio.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.ui.components.NavTabSpec
import com.tubeforge.studio.ui.components.StatusPill
import com.tubeforge.studio.ui.components.StudioBottomBar
import com.tubeforge.studio.ui.screens.ConverterScreen
import com.tubeforge.studio.ui.screens.DownloaderScreen
import com.tubeforge.studio.ui.screens.HomeScreen
import com.tubeforge.studio.ui.screens.LibraryScreen
import com.tubeforge.studio.ui.screens.SettingsScreen
import com.tubeforge.studio.ui.screens.StatusSaverScreen
import com.tubeforge.studio.ui.theme.LocalStudioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TubeForgeRoot(viewModel: TubeForgeViewModel) {
    val c = LocalStudioColors.current
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val activeJobsCount = state.jobs.count { !it.isTerminal }
    val navTabs = remember {
        listOf(
            NavTabSpec(AppTab.HOME, Icons.Rounded.Home, "Home"),
            NavTabSpec(AppTab.DOWNLOAD, Icons.Rounded.Download, "Download"),
            NavTabSpec(AppTab.CONVERT, Icons.Rounded.Transform, "Convert"),
            NavTabSpec(AppTab.LIBRARY, Icons.Rounded.Folder, "History"),
            NavTabSpec(AppTab.SETTINGS, Icons.Rounded.Settings, "Settings"),
        )
    }

    Scaffold(
        containerColor = c.bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = c.bg,
                        titleContentColor = c.text,
                    ),
                    navigationIcon = {
                        if (state.showStatusSaver) {
                            IconButton(onClick = viewModel::closeStatusSaver) {
                                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = c.text)
                            }
                        }
                    },
                    title = {
                        if (state.showStatusSaver) {
                            Text("WhatsApp Status Saver", style = MaterialTheme.typography.titleLarge)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(c.accent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(Modifier.width(9.dp))
                                Text("TubeForge", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                state.availableAppUpdate?.let { update ->
                                    Spacer(Modifier.width(8.dp))
                                    Box(modifier = Modifier.clickable { viewModel.selectTab(AppTab.SETTINGS) }) {
                                        StatusPill(text = "v${update.latestVersion}", tint = c.success)
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        if (!state.showStatusSaver) {
                            IconButton(onClick = viewModel::toggleQuickTheme) {
                                Icon(
                                    imageVector = if (c.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = "Toggle theme",
                                    tint = c.textSecondary,
                                )
                            }
                            if (state.activeTab != AppTab.SETTINGS) {
                                IconButton(onClick = { viewModel.selectTab(AppTab.SETTINGS) }) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = c.textSecondary)
                                }
                            }
                        }
                    },
                )
                HorizontalDivider(color = c.border, thickness = 1.dp)
            }
        },
        bottomBar = {
            if (!state.showStatusSaver) {
                StudioBottomBar(
                    tabs = navTabs,
                    selectedTab = state.activeTab,
                    activeJobsCount = activeJobsCount,
                    onSelect = viewModel::selectTab,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (state.showStatusSaver) {
                StatusSaverScreen(
                    state = state,
                    buildFolderPickerIntent = viewModel::buildWaFolderPickerIntent,
                    onFolderGranted = viewModel::onWaFolderGranted,
                    onToggleBusiness = viewModel::toggleWaBusiness,
                    onFilterChange = viewModel::setWaFilter,
                    onRefresh = viewModel::refreshWaStatuses,
                    onLoadVideoThumb = viewModel::loadWaVideoThumb,
                    onSaveStatus = viewModel::saveWaStatus,
                    onShareStatus = viewModel::shareWaStatus,
                    onConvertStatus = viewModel::convertWaStatus,
                )
            } else {
                AnimatedContent(
                    targetState = state.activeTab,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        (fadeIn(tween(180)) + slideInHorizontally(tween(180)) { w -> if (forward) w / 16 else -w / 16 })
                            .togetherWith(fadeOut(tween(120)) + slideOutHorizontally(tween(120)) { w -> if (forward) -w / 18 else w / 18 })
                    },
                    label = "screenTransition",
                ) { tab ->
                    when (tab) {
                        AppTab.HOME -> HomeScreen(
                            state = state,
                            onUrlChange = viewModel::updateUrlInput,
                            onInspectAndOpenDownloader = { viewModel.inspectCurrentUrl(jumpToDownloader = true) },
                            onOpenTab = viewModel::selectTabByKey,
                            onOpenStatusSaver = viewModel::openStatusSaver,
                            onSaveFile = viewModel::saveFileToDevice,
                            onShareFile = viewModel::shareFile,
                        )

                        AppTab.DOWNLOAD -> DownloaderScreen(
                            state = state,
                            onUrlChange = viewModel::updateUrlInput,
                            onInspect = { viewModel.inspectCurrentUrl(jumpToDownloader = false) },
                            onModeChange = viewModel::setDownloadMode,
                            onFormatChange = { viewModel.updateDownloadOptions(format = it) },
                            onQualityChange = { viewModel.updateDownloadOptions(quality = it) },
                            onPresetChange = { viewModel.updateDownloadOptions(preset = it) },
                            onBitrateChange = { viewModel.updateDownloadOptions(bitrate = it) },
                            onTrimStartChange = { viewModel.updateDownloadOptions(trimStart = it) },
                            onTrimEndChange = { viewModel.updateDownloadOptions(trimEnd = it) },
                            onCompatChange = { viewModel.updateDownloadOptions(compatReencode = it) },
                            onStartDownload = viewModel::startDownload,
                            onCancelJob = viewModel::cancelJob,
                            onSaveJob = viewModel::saveJobOutputToDevice,
                            onShareJob = viewModel::shareJobOutput,
                            onConvertFile = { viewModel.selectSourceFile(it, switchToConverter = true) },
                            onDismissJob = viewModel::dismissJob,
                        )

                        AppTab.CONVERT -> ConverterScreen(
                            state = state,
                            onUploadUri = viewModel::uploadFileForConversion,
                            onSelectLibraryFile = { viewModel.selectSourceFile(it) },
                            onFormatChange = { viewModel.updateConvertOptions(format = it) },
                            onResolutionChange = { viewModel.updateConvertOptions(resolution = it) },
                            onPresetChange = { viewModel.updateConvertOptions(preset = it) },
                            onBitrateChange = { viewModel.updateConvertOptions(bitrate = it) },
                            onFpsChange = { viewModel.updateConvertOptions(fps = it) },
                            onTrimStartChange = { viewModel.updateConvertOptions(trimStart = it) },
                            onTrimEndChange = { viewModel.updateConvertOptions(trimEnd = it) },
                            onMuteChange = { viewModel.updateConvertOptions(muteAudio = it) },
                            onStartConvert = viewModel::startConversion,
                        )

                        AppTab.LIBRARY -> LibraryScreen(
                            state = state,
                            onRefresh = viewModel::refreshLibraryAndJobs,
                            onFilterChange = viewModel::setLibraryFilter,
                            onSearchChange = viewModel::setHistoryQuery,
                            onCancelJob = viewModel::cancelJob,
                            onSaveJob = viewModel::saveJobOutputToDevice,
                            onShareJob = viewModel::shareJobOutput,
                            onDismissJob = viewModel::dismissJob,
                            onOpenFile = viewModel::openFile,
                            onDownloadFile = viewModel::saveFileToDevice,
                            onShareFile = viewModel::shareFile,
                            onRenameFile = viewModel::renameFile,
                            onConvertFile = { viewModel.selectSourceFile(it, switchToConverter = true) },
                            onDeleteFile = viewModel::deleteFile,
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onThemeModeChange = viewModel::setThemeMode,
                            onDefaultQualityChange = viewModel::setDefaultQuality,
                            onDefaultFormatChange = viewModel::setDefaultFormat,
                            onOpenStatusSaver = viewModel::openStatusSaver,
                            onRetryInit = viewModel::initializeEngine,
                            onUpdateYtDlp = viewModel::updateYtDlpEngine,
                            onCheckAppUpdate = { viewModel.checkForAppUpdates(silent = false) },
                            onDownloadAppUpdate = viewModel::downloadAndInstallAppUpdate,
                            onInstallPendingApk = viewModel::installPendingApk,
                            onClearTempCache = viewModel::clearTemporaryCache,
                        )
                    }
                }
            }
        }
    }
}
