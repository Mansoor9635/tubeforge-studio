package com.tubeforge.studio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tubeforge.studio.ui.components.StatusPill
import com.tubeforge.studio.ui.screens.ConverterScreen
import com.tubeforge.studio.ui.screens.DownloaderScreen
import com.tubeforge.studio.ui.screens.LibraryScreen
import com.tubeforge.studio.ui.screens.SettingsScreen
import com.tubeforge.studio.ui.theme.StudioBg
import com.tubeforge.studio.ui.theme.StudioDanger
import com.tubeforge.studio.ui.theme.StudioElevated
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

    Scaffold(
        containerColor = StudioBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = StudioElevated,
                    titleContentColor = StudioText,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("TubeForge Studio", fontWeight = FontWeight.Bold)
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
                                    text = "Update v${update.latestVersion}",
                                    tint = StudioSuccess,
                                )
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = StudioElevated) {
                AppTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        AppTab.DOWNLOAD -> Icons.Rounded.Download
                        AppTab.CONVERT -> Icons.Rounded.Transform
                        AppTab.LIBRARY -> Icons.Rounded.Folder
                        AppTab.SETTINGS -> Icons.Rounded.Settings
                    }
                    NavigationBarItem(
                        selected = state.activeTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        icon = {
                            if (tab == AppTab.LIBRARY && activeJobsCount > 0) {
                                BadgedBox(badge = { Badge { Text(activeJobsCount.toString()) } }) {
                                    Icon(icon, contentDescription = tab.label)
                                }
                            } else {
                                Icon(icon, contentDescription = tab.label)
                            }
                        },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (state.activeTab) {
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
