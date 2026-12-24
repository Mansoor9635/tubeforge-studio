package com.tubeforge.studio.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.ui.components.AuroraBackground
import com.tubeforge.studio.ui.components.IosPillBottomBar
import com.tubeforge.studio.ui.components.PillTabSpec
import com.tubeforge.studio.ui.components.StatusPill
import com.tubeforge.studio.ui.screens.ConverterScreen
import com.tubeforge.studio.ui.screens.DownloaderScreen
import com.tubeforge.studio.ui.screens.LibraryScreen
import com.tubeforge.studio.ui.screens.SettingsScreen
import com.tubeforge.studio.ui.screens.StatusSaverScreen
import com.tubeforge.studio.ui.theme.StudioDanger
import com.tubeforge.studio.ui.theme.StudioSuccess
import com.tubeforge.studio.ui.theme.StudioText
import com.tubeforge.studio.ui.theme.StudioWarning

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TubeForgeRoot(viewModel: TubeForgeViewModel) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val activeJobsCount = state.jobs.count { !it.isTerminal }
    val pillTabs = remember {
        listOf(
            PillTabSpec(AppTab.DOWNLOAD, Icons.Rounded.Download, "Download"),
            PillTabSpec(AppTab.STATUS, Icons.Rounded.AutoAwesome, "Status"),
            PillTabSpec(AppTab.CONVERT, Icons.Rounded.Transform, "Convert"),
            PillTabSpec(AppTab.LIBRARY, Icons.Rounded.Folder, "Library"),
            PillTabSpec(AppTab.SETTINGS, Icons.Rounded.Settings, "Settings"),
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground()

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 86.dp),
                )
            },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color(0xE8060A18),
                        titleContentColor = StudioText,
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "TubeForge Studio",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            StatusPill(
                                text = when {
                                    state.isInitializing -> "Loading..."
                                    state.health?.ytDlpAvailable == true && state.health?.ffmpegAvailable == true -> "On-Device"
                                    else -> "Setup Issue"
                                },
                                tint = when {
                                    state.isInitializing -> StudioWarning
                                    state.health?.ytDlpAvailable == true && state.health?.ffmpegAvailable == true -> StudioSuccess
                                    else -> StudioDanger
                                },
                            )
                            state.availableAppUpdate?.let { update ->
                                Box(modifier = Modifier.clickable { viewModel.selectTab(AppTab.SETTINGS) }) {
                                    StatusPill(
                                        text = "v${update.latestVersion}",
                                        tint = StudioSuccess,
                                    )
                                }
                            }
                        }
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding()),
            ) {
                AnimatedContent(
                    targetState = state.activeTab,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val slideIn = slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ) { width -> if (forward) width / 6 else -width / 6 }
                        val slideOut = slideOutHorizontally(
                            animationSpec = tween(180),
                        ) { width -> if (forward) -width / 8 else width / 8 }
                        (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)) + slideIn)
                            .togetherWith(fadeOut(tween(150)) + slideOut)
                    },
                    label = "tabTransition",
                ) { tab ->
                    when (tab) {
                        AppTab.DOWNLOAD -> DownloaderScreen(
                            state = state,
                            onUrlChange = viewModel::updateUrlInput,
                            onInspect = viewModel::inspectCurrentUrl,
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

                        AppTab.STATUS -> StatusSaverScreen(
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
                            onCancelJob = viewModel::cancelJob,
                            onSaveJob = viewModel::saveJobOutputToDevice,
                            onShareJob = viewModel::shareJobOutput,
                            onDismissJob = viewModel::dismissJob,
                            onDownloadFile = viewModel::saveFileToDevice,
                            onShareFile = viewModel::shareFile,
                            onConvertFile = { viewModel.selectSourceFile(it, switchToConverter = true) },
                            onDeleteFile = viewModel::deleteFile,
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            state = state,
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

        // iOS-style floating pill bottom navigation bar
        IosPillBottomBar(
            tabs = pillTabs,
            selectedTab = state.activeTab,
            activeJobsCount = activeJobsCount,
            onSelect = viewModel::selectTab,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
