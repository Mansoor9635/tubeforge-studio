package com.tubeforge.studio.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tubeforge.studio.BuildConfig
import com.tubeforge.studio.TubeForgeApp
import com.tubeforge.studio.data.ConvertRequest
import com.tubeforge.studio.data.DownloadHelper
import com.tubeforge.studio.data.HealthStatus
import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.MediaDownloadRequest
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.MediaProbeInfo
import com.tubeforge.studio.data.MediaSourceInfo
import com.tubeforge.studio.data.ProfileDescriptor
import com.tubeforge.studio.data.WhatsAppStatusItem
import com.tubeforge.studio.data.detectPlatform
import com.tubeforge.studio.data.estimatedBytesFor
import com.tubeforge.studio.engine.AppUpdateInfo
import com.tubeforge.studio.engine.ConversionProfiles
import com.tubeforge.studio.engine.ErrorMapper
import com.tubeforge.studio.engine.FriendlyError
import com.tubeforge.studio.engine.FriendlyErrorKind
import com.tubeforge.studio.engine.LocalValidators
import com.tubeforge.studio.engine.NetworkGuard
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class AppTab(val label: String) {
    HOME("Home"),
    DOWNLOADS("Downloads"),
    STATUS("Status"),
    LIBRARY("Library"),
    SETTINGS("Settings"),
}

sealed class ViewerTarget {
    data class LibraryItem(val record: MediaFileRecord, val file: File) : ViewerTarget()
    data class StatusItem(val item: WhatsAppStatusItem) : ViewerTarget()
}

data class TubeForgeUiState(
    val onboardingDone: Boolean = true,
    val activeTab: AppTab = AppTab.HOME,
    val themeMode: String = "system",
    val reduceTransparency: Boolean = false,
    val wifiOnly: Boolean = false,
    val saveFolder: String = "TubeForgeStudio",
    val defaultQuality: String = "1080",
    val defaultFormat: String = "mp4",
    val defaultPlaybackSpeed: Float = 1.0f,
    val isOffline: Boolean = false,
    val health: HealthStatus? = null,
    val isInitializing: Boolean = true,
    val isUpdatingYtDlp: Boolean = false,
    val engineError: String? = null,
    val storageUsageBytes: Long = 0L,
    val deviceFreeBytes: Long = 0L,
    val deviceTotalBytes: Long = 0L,
    // App self-updater
    val appVersion: String = BuildConfig.VERSION_NAME,
    val isCheckingAppUpdate: Boolean = false,
    val availableAppUpdate: AppUpdateInfo? = null,
    val isDownloadingAppUpdate: Boolean = false,
    val appUpdateProgress: Float = 0f,
    val appUpdateStatus: String = "",
    val pendingInstallApk: File? = null,
    // Home URL & Preview sheet
    val urlInput: String = "",
    val inlineUrlError: String? = null,
    val multiUrlNotice: String? = null,
    val linkStage: String = "idle",
    val showPreviewSheet: Boolean = false,
    val isInspecting: Boolean = false,
    val inspectedInfo: MediaSourceInfo? = null,
    val previewError: FriendlyError? = null,
    val previewActiveJobId: String? = null,
    val duplicateNoticeJobId: String? = null,
    val downloadMode: String = "video",
    val downloadFormat: String = "mp4",
    val downloadQuality: String = "1080",
    val downloadPreset: String = "balanced",
    val downloadBitrate: String = "192k",
    val downloadTrimStart: String = "",
    val downloadTrimEnd: String = "",
    val downloadCompatReencode: Boolean = false,
    val requestNotifPermissionTrigger: Int = 0,
    // Converter sheet
    val showConverterSheet: Boolean = false,
    val isUploading: Boolean = false,
    val uploadProgress: Float = 0f,
    val uploadLabel: String = "",
    val selectedFileId: String? = null,
    val selectedProbe: MediaProbeInfo? = null,
    val convertFormat: String = "mp4",
    val convertResolution: String = "original",
    val convertPreset: String = "balanced",
    val convertBitrate: String = "192k",
    val convertFps: String = "",
    val convertTrimStart: String = "",
    val convertTrimEnd: String = "",
    val convertMute: Boolean = false,
    // Queue & Library
    val jobs: List<JobRecord> = emptyList(),
    val downloadsFilter: String = "all",
    val detailsJobId: String? = null,
    val files: List<MediaFileRecord> = emptyList(),
    val libraryFilter: String = "all",
    val librarySort: String = "newest",
    val libraryQuery: String = "",
    val libraryQueryDebounced: String = "",
    val libraryViewMode: String = "list",
    val librarySelectedIds: Set<String> = emptySet(),
    val detailsFileId: String? = null,
    // WhatsApp Status Saver
    val waIsBusiness: Boolean = false,
    val waHasPermission: Boolean = false,
    val waStatuses: List<WhatsAppStatusItem> = emptyList(),
    val waFilter: String = "all",
    val waSelectedIds: Set<String> = emptySet(),
    val isLoadingWaStatuses: Boolean = false,
    // Full-screen in-app viewer/player
    val viewerTarget: ViewerTarget? = null,
) {
    val profiles: List<ProfileDescriptor>
        get() = health?.profiles?.takeIf { it.isNotEmpty() } ?: ConversionProfiles.DESCRIPTORS

    val previewJob: JobRecord?
        get() = previewActiveJobId?.let { id -> jobs.firstOrNull { it.jobId == id } }

    val detailsJob: JobRecord?
        get() = detailsJobId?.let { id -> jobs.firstOrNull { it.jobId == id } }

    val detailsFile: MediaFileRecord?
        get() = detailsFileId?.let { id -> files.firstOrNull { it.fileId == id } }

    val estimatedDownloadBytes: Long?
        get() = inspectedInfo?.estimatedBytesFor(downloadQuality, downloadMode)
}

class TubeForgeViewModel(application: Application) : AndroidViewModel(application) {
    private val coordinator = (application as TubeForgeApp).coordinator
    private val store = coordinator.store
    private val engine = coordinator.engine
    private val appUpdater = coordinator.appUpdater
    private val waManager = coordinator.waManager
    private val uiPrefs = application.getSharedPreferences("tubeforge_ui_prefs", Context.MODE_PRIVATE)

    private val initialOnboarding = uiPrefs.getBoolean("onboarding_done_v4", true)
    private val initialTheme = uiPrefs.getString("theme_mode", "system") ?: "system"
    private val initialReduce = uiPrefs.getBoolean("reduce_transparency", false)
    private val initialWifiOnly = uiPrefs.getBoolean("wifi_only", false)
    private val initialFolder = uiPrefs.getString("save_folder", "TubeForgeStudio") ?: "TubeForgeStudio"
    private val initialQuality = uiPrefs.getString("default_quality", "1080") ?: "1080"
    private val initialFormat = uiPrefs.getString("default_format", "mp4") ?: "mp4"
    private val initialSpeed = uiPrefs.getFloat("default_playback_speed", 1.0f)
    private val initialViewMode = uiPrefs.getString("library_view_mode", "list") ?: "list"

    private val _state = MutableStateFlow(
        TubeForgeUiState(
            onboardingDone = initialOnboarding,
            themeMode = initialTheme,
            reduceTransparency = initialReduce,
            wifiOnly = initialWifiOnly,
            saveFolder = initialFolder,
            defaultQuality = initialQuality,
            defaultFormat = initialFormat,
            defaultPlaybackSpeed = initialSpeed,
            libraryViewMode = initialViewMode,
            downloadQuality = initialQuality,
            downloadFormat = initialFormat,
            isOffline = !NetworkGuard.isOnline(application),
        )
    )
    val state: StateFlow<TubeForgeUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var lastStorageFileCount = -1
    private var librarySearchJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            combine(
                coordinator.jobsFlow,
                coordinator.filesFlow,
                coordinator.healthFlow,
                coordinator.isInitializingFlow,
                coordinator.engineErrorFlow,
            ) { jobs, files, health, initing, err ->
                CoordinatorSnapshot(jobs, files, health, initing, err)
            }.collect { snap ->
                _state.update {
                    it.copy(
                        jobs = snap.jobs,
                        files = snap.files,
                        health = snap.health,
                        isInitializing = snap.initing,
                        engineError = snap.err,
                    )
                }
                // Only scan disk on IO when file count changes (never every 250ms during active downloads!)
                if (snap.files.size != lastStorageFileCount) {
                    lastStorageFileCount = snap.files.size
                    refreshStorageAsync()
                }
            }
        }
        viewModelScope.launch {
            coordinator.events.collect { msg -> _messages.tryEmit(msg) }
        }
        refreshStorageAsync()
        refreshWaStatuses()
        checkForAppUpdates(silent = true)
    }

    private fun refreshStorageAsync() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val used = store.totalStorageBytes()
            val disk = store.deviceStorageBytes()
            _state.update {
                it.copy(
                    storageUsageBytes = used,
                    deviceFreeBytes = disk.first,
                    deviceTotalBytes = disk.second,
                )
            }
        }
    }

    private data class CoordinatorSnapshot(
        val jobs: List<JobRecord>,
        val files: List<MediaFileRecord>,
        val health: HealthStatus?,
        val initing: Boolean,
        val err: String?,
    )

    fun completeOnboarding() {
        uiPrefs.edit().putBoolean("onboarding_done_v4", true).apply()
        _state.update { it.copy(onboardingDone = true) }
    }

    fun selectTab(tab: AppTab) {
        _state.update { it.copy(activeTab = tab, waSelectedIds = emptySet(), librarySelectedIds = emptySet()) }
        if (tab == AppTab.STATUS) refreshWaStatuses()
        if (tab == AppTab.HOME) refreshConnectivity()
        if (tab == AppTab.SETTINGS) refreshStorageAsync()
    }

    fun openTabByKey(key: String) {
        when (key.lowercase()) {
            "downloads" -> selectTab(AppTab.DOWNLOADS)
            "status" -> selectTab(AppTab.STATUS)
            "library" -> selectTab(AppTab.LIBRARY)
            "settings" -> selectTab(AppTab.SETTINGS)
            else -> selectTab(AppTab.HOME)
        }
    }

    fun refreshConnectivity() {
        val online = NetworkGuard.isOnline(getApplication())
        _state.update { it.copy(isOffline = !online) }
    }

    // Settings
    fun setThemeMode(mode: String) {
        uiPrefs.edit().putString("theme_mode", mode).apply()
        _state.update { it.copy(themeMode = mode) }
    }

    fun setReduceTransparency(enabled: Boolean) {
        uiPrefs.edit().putBoolean("reduce_transparency", enabled).apply()
        _state.update { it.copy(reduceTransparency = enabled) }
    }

    fun setWifiOnly(enabled: Boolean) {
        uiPrefs.edit().putBoolean("wifi_only", enabled).apply()
        _state.update { it.copy(wifiOnly = enabled) }
    }

    fun setSaveFolder(folder: String) {
        val clean = folder.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "TubeForgeStudio" }
        uiPrefs.edit().putString("save_folder", clean).apply()
        _state.update { it.copy(saveFolder = clean) }
    }

    fun setDefaultQuality(quality: String) {
        uiPrefs.edit().putString("default_quality", quality).apply()
        _state.update { it.copy(defaultQuality = quality, downloadQuality = quality) }
    }

    fun setDefaultFormat(format: String) {
        uiPrefs.edit().putString("default_format", format).apply()
        _state.update { it.copy(defaultFormat = format, downloadFormat = format) }
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        uiPrefs.edit().putFloat("default_playback_speed", clamped).apply()
        _state.update { it.copy(defaultPlaybackSpeed = clamped) }
    }

    fun retryEngineInit() = coordinator.initializeEngine()

    fun updateYtDlpEngine() {
        viewModelScope.launch {
            _state.update { it.copy(isUpdatingYtDlp = true) }
            runCatching { coordinator.updateYtDlp() }
                .onSuccess { (msg, _) ->
                    _state.update { it.copy(isUpdatingYtDlp = false) }
                    _messages.tryEmit(msg)
                }
                .onFailure { exc ->
                    _state.update { it.copy(isUpdatingYtDlp = false) }
                    _messages.tryEmit(ErrorMapper.map(exc).message)
                }
        }
    }

    fun checkForAppUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _state.update { it.copy(isCheckingAppUpdate = true) }
            runCatching { appUpdater.checkForUpdate() }
                .onSuccess { info ->
                    _state.update {
                        it.copy(
                            isCheckingAppUpdate = false,
                            availableAppUpdate = if (info.updateAvailable) info else null,
                        )
                    }
                    if (!silent) {
                        _messages.tryEmit(
                            if (info.updateAvailable) "Version ${info.latestVersion} is available."
                            else "You're up to date (v${info.currentVersion})."
                        )
                    }
                }
                .onFailure { exc ->
                    _state.update { it.copy(isCheckingAppUpdate = false) }
                    if (!silent) _messages.tryEmit(ErrorMapper.map(exc).message)
                }
        }
    }

    fun downloadAndInstallAppUpdate() {
        val update = _state.value.availableAppUpdate ?: return
        viewModelScope.launch {
            _state.update {
                it.copy(isDownloadingAppUpdate = true, appUpdateProgress = 0f, appUpdateStatus = "Downloading update...")
            }
            runCatching {
                appUpdater.downloadApk(update) { progress, status ->
                    _state.update { it.copy(appUpdateProgress = progress, appUpdateStatus = status) }
                }
            }.onSuccess { apkFile ->
                _state.update {
                    it.copy(
                        isDownloadingAppUpdate = false,
                        appUpdateProgress = 1f,
                        appUpdateStatus = "Ready to install",
                        pendingInstallApk = apkFile,
                    )
                }
                installPendingApk()
            }.onFailure { exc ->
                _state.update { it.copy(isDownloadingAppUpdate = false, appUpdateProgress = 0f, appUpdateStatus = "") }
                _messages.tryEmit(ErrorMapper.map(exc).message)
            }
        }
    }

    fun installPendingApk() {
        val apkFile = _state.value.pendingInstallApk ?: return
        if (!apkFile.isFile) {
            _state.update { it.copy(pendingInstallApk = null) }
            _messages.tryEmit("Update file was removed. Download it again.")
            return
        }
        if (!appUpdater.canInstallUnknownApps()) {
            _messages.tryEmit("Allow 'Install unknown apps', then tap Install.")
            runCatching { appUpdater.openUnknownAppsSettings() }
            return
        }
        runCatching { appUpdater.installApk(apkFile) }
            .onFailure { exc -> _messages.tryEmit(ErrorMapper.map(exc).message) }
    }

    fun clearTemporaryCache() {
        viewModelScope.launch {
            store.clearTempDirs()
            val disk = store.deviceStorageBytes()
            _state.update {
                it.copy(
                    storageUsageBytes = store.totalStorageBytes(),
                    deviceFreeBytes = disk.first,
                    deviceTotalBytes = disk.second,
                )
            }
            _messages.tryEmit("Temporary files cleared.")
        }
    }

    // Home URL & Preview sheet
    fun updateUrlInput(value: String) {
        val stage = when {
            value.isBlank() -> "idle"
            detectPlatform(value) != null -> "detected"
            else -> "entered"
        }
        _state.update { it.copy(urlInput = value, inlineUrlError = null, multiUrlNotice = null, linkStage = stage) }
    }

    fun pasteAndPreview(rawClipboard: String) {
        val urls = LocalValidators.extractUrls(rawClipboard)
        val extracted = urls.firstOrNull() ?: rawClipboard.trim()
        if (extracted.isBlank()) {
            _state.update { it.copy(inlineUrlError = "No link found in your clipboard. Copy a link first.", linkStage = "idle") }
            return
        }
        val notice = if (urls.size > 1) "Found ${urls.size} links. Previewing the first one." else null
        _state.update { it.copy(urlInput = extracted, inlineUrlError = null, multiUrlNotice = notice) }
        openPreviewForUrl(extracted, fromPaste = true)
    }

    fun openPreviewForUrl(rawUrl: String, fromPaste: Boolean = false) {
        val urls = LocalValidators.extractUrls(rawUrl)
        val match = urls.firstOrNull() ?: rawUrl.trim()
        if (match.isBlank()) {
            _state.update { it.copy(inlineUrlError = "Paste a link first.", linkStage = "idle") }
            return
        }
        if (detectPlatform(match) == null) {
            _state.update {
                it.copy(
                    inlineUrlError = "This link doesn't look right. Copy a full URL and try again.",
                    linkStage = "error",
                )
            }
            return
        }
        runCatching { LocalValidators.validateMediaUrl(match) }.onFailure { exc ->
            _state.update { it.copy(inlineUrlError = ErrorMapper.map(exc).message, linkStage = "error") }
            return
        }
        val multiNotice = when {
            urls.size > 1 -> "Found ${urls.size} links. Previewing the first one."
            fromPaste -> _state.value.multiUrlNotice
            else -> null
        }

        val online = NetworkGuard.isOnline(getApplication())
        _state.update {
            it.copy(
                urlInput = match,
                inlineUrlError = null,
                multiUrlNotice = multiNotice,
                linkStage = if (online) "fetching" else "error",
                isOffline = !online,
                showPreviewSheet = true,
                isInspecting = online,
                inspectedInfo = null,
                previewActiveJobId = null,
                duplicateNoticeJobId = null,
                previewError = if (!online) ErrorMapper.mapMessage("offline") else null,
                downloadMode = "video",
                downloadFormat = it.defaultFormat,
                downloadQuality = it.defaultQuality,
            )
        }
        if (!online) return

        viewModelScope.launch {
            runCatching {
                engine.inspectMedia(match) { preview ->
                    _state.update { cur ->
                        if (cur.showPreviewSheet && cur.isInspecting && cur.urlInput == match) {
                            cur.copy(inspectedInfo = preview, linkStage = "ready")
                        } else cur
                    }
                }
            }.onSuccess { info ->
                val isMeta = info.platform == "instagram" || info.platform == "facebook"
                val chosenFormat = when {
                    isMeta && (info.mediaType == "image" || info.mediaType == "carousel") -> "original"
                    isMeta -> "original"
                    else -> _state.value.defaultFormat
                }
                val chosenQuality = when {
                    info.qualityChoices.contains(_state.value.defaultQuality) -> _state.value.defaultQuality
                    info.qualityChoices.contains("1080") -> "1080"
                    else -> info.qualityChoices.firstOrNull() ?: "best"
                }
                _state.update {
                    it.copy(
                        isInspecting = false,
                        inspectedInfo = info,
                        previewError = null,
                        linkStage = "ready",
                        downloadFormat = chosenFormat,
                        downloadQuality = chosenQuality,
                    )
                }
            }.onFailure { exc ->
                _state.update {
                    it.copy(
                        isInspecting = false,
                        linkStage = "error",
                        previewError = ErrorMapper.map(exc),
                    )
                }
            }
        }
    }

    fun dismissPreviewSheet() {
        _state.update {
            val nextStage = when {
                it.urlInput.isBlank() -> "idle"
                detectPlatform(it.urlInput) != null -> "detected"
                else -> "entered"
            }
            it.copy(
                showPreviewSheet = false,
                isInspecting = false,
                previewError = null,
                previewActiveJobId = null,
                duplicateNoticeJobId = null,
                linkStage = nextStage,
            )
        }
    }

    fun setDownloadMode(mode: String) {
        _state.update { st ->
            val fmt = if (mode == "audio") {
                if (st.profiles.any { it.key == st.downloadFormat && it.kind == "audio" }) st.downloadFormat else "mp3"
            } else {
                val isMeta = st.inspectedInfo?.platform in setOf("instagram", "facebook")
                if (isMeta) "original"
                else if (st.profiles.any { it.key == st.downloadFormat && it.kind != "audio" }) st.downloadFormat
                else st.defaultFormat
            }
            st.copy(downloadMode = mode, downloadFormat = fmt)
        }
    }

    fun updateDownloadOptions(
        format: String? = null,
        quality: String? = null,
        preset: String? = null,
        bitrate: String? = null,
        trimStart: String? = null,
        trimEnd: String? = null,
        compatReencode: Boolean? = null,
    ) {
        _state.update {
            it.copy(
                downloadFormat = format ?: it.downloadFormat,
                downloadQuality = quality ?: it.downloadQuality,
                downloadPreset = preset ?: it.downloadPreset,
                downloadBitrate = bitrate ?: it.downloadBitrate,
                downloadTrimStart = trimStart ?: it.downloadTrimStart,
                downloadTrimEnd = trimEnd ?: it.downloadTrimEnd,
                downloadCompatReencode = compatReencode ?: it.downloadCompatReencode,
            )
        }
    }

    fun startDownloadFromPreview() {
        val st = _state.value
        val (cleanUrl, platform) = runCatching { LocalValidators.validateMediaUrl(st.urlInput) }
            .getOrElse { exc ->
                _state.update { it.copy(previewError = ErrorMapper.map(exc)) }
                return
            }
        val preflight = coordinator.preflightDownload(st.wifiOnly, st.estimatedDownloadBytes)
        if (preflight != null) {
            _state.update { it.copy(previewError = ErrorMapper.mapMessage(preflight)) }
            return
        }

        val req = MediaDownloadRequest(
            url = cleanUrl,
            mode = st.downloadMode,
            targetFormat = st.downloadFormat,
            quality = st.downloadQuality,
            audioBitrate = st.downloadBitrate,
            qualityPreset = st.downloadPreset,
            startTime = st.downloadTrimStart.trim().ifBlank { null },
            endTime = st.downloadTrimEnd.trim().ifBlank { null },
            reencodeForCompatibility = st.downloadCompatReencode,
        )
        coordinator.findActiveDuplicate(req)?.let { dup ->
            _state.update {
                it.copy(
                    previewActiveJobId = dup.jobId,
                    duplicateNoticeJobId = dup.jobId,
                    previewError = null,
                )
            }
            _messages.tryEmit("This download is already in your queue.")
            return
        }
        val jobId = coordinator.enqueueDownload(
            req = req,
            platform = platform,
            titleHint = st.inspectedInfo?.title,
            thumbnailHint = st.inspectedInfo?.thumbnail,
            estimatedBytes = st.estimatedDownloadBytes,
        )
        val askedNotif = uiPrefs.getBoolean("asked_notif_permission", false)
        if (!askedNotif) {
            uiPrefs.edit().putBoolean("asked_notif_permission", true).apply()
            _state.update {
                it.copy(
                    previewActiveJobId = jobId,
                    duplicateNoticeJobId = null,
                    previewError = null,
                    requestNotifPermissionTrigger = it.requestNotifPermissionTrigger + 1,
                )
            }
        } else {
            _state.update { it.copy(previewActiveJobId = jobId, duplicateNoticeJobId = null, previewError = null) }
        }
    }

    fun clearPreviewError() = _state.update { it.copy(previewError = null) }

    // Queue actions
    fun setDownloadsFilter(filter: String) = _state.update { it.copy(downloadsFilter = filter) }
    fun openJobDetails(jobId: String) = _state.update { it.copy(detailsJobId = jobId) }
    fun closeJobDetails() = _state.update { it.copy(detailsJobId = null) }

    fun pauseJob(jobId: String) = coordinator.pauseJob(jobId)

    fun resumeJob(jobId: String) {
        coordinator.resumeJob(jobId, _state.value.wifiOnly)?.let { msg ->
            _messages.tryEmit(msg)
        }
    }

    fun retryJob(jobId: String) {
        coordinator.retryJob(jobId, _state.value.wifiOnly)?.let { msg ->
            _messages.tryEmit(msg)
        }
    }

    fun cancelJob(jobId: String) = coordinator.cancelJob(jobId)
    fun deleteJob(jobId: String) {
        coordinator.deleteJob(jobId)
        if (_state.value.detailsJobId == jobId) _state.update { it.copy(detailsJobId = null) }
    }

    fun deleteJobAndFile(jobId: String) {
        val outputFileId = _state.value.jobs.firstOrNull { it.jobId == jobId }?.outputFileId
        if (outputFileId != null) {
            store.deleteFile(outputFileId)
        }
        coordinator.deleteJob(jobId)
        coordinator.refreshFromStore()
        _state.update { it.copy(detailsJobId = if (it.detailsJobId == jobId) null else it.detailsJobId) }
        _messages.tryEmit("Removed from history and deleted file.")
    }

    fun playJobOutput(job: JobRecord) {
        val fileId = job.outputFileId ?: run {
            _messages.tryEmit("This file is no longer available.")
            return
        }
        val (rec, path) = store.getFile(fileId) ?: run {
            _messages.tryEmit("The saved file was moved or deleted.")
            return
        }
        if (rec.ext.lowercase() == "zip") {
            runCatching { DownloadHelper.openFile(getApplication(), path, rec.mimeType) }
                .onFailure { _messages.tryEmit("No app found to open ZIP archives.") }
        } else {
            _state.update { it.copy(detailsJobId = null, viewerTarget = ViewerTarget.LibraryItem(rec, path)) }
        }
    }

    fun clearCompletedJobs() {
        _state.value.jobs.filter { it.isTerminal }.forEach { coordinator.deleteJob(it.jobId) }
    }

    // Library & Converter sheet
    fun setLibraryFilter(filter: String) = _state.update { it.copy(libraryFilter = filter) }
    fun setLibrarySort(sort: String) = _state.update { it.copy(librarySort = sort) }

    fun setLibraryQuery(query: String) {
        _state.update { it.copy(libraryQuery = query) }
        librarySearchJob?.cancel()
        if (query.isEmpty()) {
            _state.update { it.copy(libraryQueryDebounced = "") }
            return
        }
        librarySearchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(140)
            _state.update { it.copy(libraryQueryDebounced = query) }
        }
    }

    fun setLibraryViewMode(mode: String) {
        val clean = if (mode == "grid") "grid" else "list"
        uiPrefs.edit().putString("library_view_mode", clean).apply()
        _state.update { it.copy(libraryViewMode = clean) }
    }

    fun toggleLibrarySelection(fileId: String) {
        _state.update { st ->
            val next = st.librarySelectedIds.toMutableSet()
            if (!next.add(fileId)) next.remove(fileId)
            st.copy(librarySelectedIds = next)
        }
    }

    fun clearLibrarySelection() = _state.update { it.copy(librarySelectedIds = emptySet()) }

    fun deleteSelectedLibraryFiles() {
        val ids = _state.value.librarySelectedIds.toList()
        if (ids.isEmpty()) return
        var deleted = 0
        ids.forEach { if (store.deleteFile(it)) deleted++ }
        _state.update { it.copy(librarySelectedIds = emptySet(), detailsFileId = null) }
        coordinator.refreshFromStore()
        _messages.tryEmit("Deleted $deleted file${if (deleted == 1) "" else "s"}.")
    }

    fun openFileDetails(fileId: String) = _state.update { it.copy(detailsFileId = fileId) }
    fun closeFileDetails() = _state.update { it.copy(detailsFileId = null) }

    fun openConverterSheet(fileId: String? = null) {
        _state.update { it.copy(showConverterSheet = true) }
        if (fileId != null) selectSourceFile(fileId)
    }

    fun closeConverterSheet() = _state.update { it.copy(showConverterSheet = false) }

    fun uploadFileForConversion(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            _state.update { it.copy(isUploading = true, uploadProgress = 0f, uploadLabel = "Importing file...") }
            runCatching {
                engine.importLocalFile(resolver, uri) { pct, label ->
                    _state.update { it.copy(uploadProgress = pct, uploadLabel = label) }
                }
            }.onSuccess { record ->
                _state.update { it.copy(isUploading = false, uploadProgress = 0f, uploadLabel = "") }
                coordinator.refreshFromStore()
                selectSourceFile(record.fileId)
            }.onFailure { exc ->
                _state.update { it.copy(isUploading = false, uploadProgress = 0f, uploadLabel = "") }
                _messages.tryEmit(ErrorMapper.map(exc).message)
            }
        }
    }

    fun selectSourceFile(fileId: String) {
        viewModelScope.launch {
            runCatching { engine.probeStoredFile(fileId) }
                .onSuccess { probe ->
                    val fallbackFmt = if (probe.videoCodec == null) "mp3" else _state.value.convertFormat
                    _state.update {
                        it.copy(
                            showConverterSheet = true,
                            selectedFileId = fileId,
                            selectedProbe = probe,
                            convertFormat = fallbackFmt,
                        )
                    }
                }
                .onFailure { exc -> _messages.tryEmit(ErrorMapper.map(exc).message) }
        }
    }

    fun updateConvertOptions(
        format: String? = null,
        resolution: String? = null,
        preset: String? = null,
        bitrate: String? = null,
        fps: String? = null,
        trimStart: String? = null,
        trimEnd: String? = null,
        muteAudio: Boolean? = null,
    ) {
        _state.update {
            it.copy(
                convertFormat = format ?: it.convertFormat,
                convertResolution = resolution ?: it.convertResolution,
                convertPreset = preset ?: it.convertPreset,
                convertBitrate = bitrate ?: it.convertBitrate,
                convertFps = fps ?: it.convertFps,
                convertTrimStart = trimStart ?: it.convertTrimStart,
                convertTrimEnd = trimEnd ?: it.convertTrimEnd,
                convertMute = muteAudio ?: it.convertMute,
            )
        }
    }

    fun startConversion() {
        val st = _state.value
        val fileId = st.selectedFileId ?: return
        val sourceRec = store.getFile(fileId)?.first ?: return
        val req = ConvertRequest(
            sourceFileId = fileId,
            targetFormat = st.convertFormat,
            qualityPreset = st.convertPreset,
            resolution = st.convertResolution,
            audioBitrate = st.convertBitrate,
            startTime = st.convertTrimStart.trim().ifBlank { null },
            endTime = st.convertTrimEnd.trim().ifBlank { null },
            muteAudio = st.convertMute,
            fps = st.convertFps.trim().toIntOrNull(),
        )
        coordinator.enqueueConversion(req, "Convert ${sourceRec.filename}", sourceRec.sizeBytes)
        _state.update { it.copy(showConverterSheet = false, activeTab = AppTab.DOWNLOADS) }
        _messages.tryEmit("Conversion started.")
    }

    fun renameFile(fileId: String, newName: String) {
        if (store.renameFile(fileId, newName) != null) {
            coordinator.refreshFromStore()
            _messages.tryEmit("Renamed.")
        }
    }

    fun deleteFile(fileId: String) {
        if (store.deleteFile(fileId)) {
            if (_state.value.selectedFileId == fileId) {
                _state.update { it.copy(selectedFileId = null, selectedProbe = null) }
            }
            if (_state.value.detailsFileId == fileId) {
                _state.update { it.copy(detailsFileId = null) }
            }
            if ((_state.value.viewerTarget as? ViewerTarget.LibraryItem)?.record?.fileId == fileId) {
                _state.update { it.copy(viewerTarget = null) }
            }
            coordinator.refreshFromStore()
            _messages.tryEmit("Deleted file.")
        }
    }

    fun openInViewer(file: MediaFileRecord) {
        val (rec, path) = store.getFile(file.fileId) ?: run {
            _messages.tryEmit("This file is no longer available.")
            return
        }
        if (rec.ext.lowercase() == "zip") {
            runCatching { DownloadHelper.openFile(getApplication(), path, rec.mimeType) }
                .onFailure { _messages.tryEmit("No app found to open ZIP archives.") }
        } else {
            _state.update { it.copy(viewerTarget = ViewerTarget.LibraryItem(rec, path)) }
        }
    }

    fun openStatusInViewer(item: WhatsAppStatusItem) {
        _state.update { it.copy(viewerTarget = ViewerTarget.StatusItem(item)) }
    }

    fun closeViewer() = _state.update { it.copy(viewerTarget = null) }

    fun saveJobOutput(job: JobRecord) = job.outputFileId?.let(::saveStoredFileById)
    fun saveFile(file: MediaFileRecord) = saveStoredFileById(file.fileId)

    private fun saveStoredFileById(fileId: String) {
        val (rec, file) = store.getFile(fileId) ?: run {
            _messages.tryEmit("File not found.")
            return
        }
        viewModelScope.launch {
            runCatching {
                DownloadHelper.saveLocalFileToDownloads(
                    context = getApplication(),
                    sourceFile = file,
                    displayName = rec.filename,
                    mimeType = rec.mimeType,
                    subFolder = _state.value.saveFolder,
                )
            }.onSuccess { loc -> _messages.tryEmit("Saved to $loc") }
                .onFailure { exc -> _messages.tryEmit(ErrorMapper.map(exc).message) }
        }
    }

    fun shareJobOutput(job: JobRecord) = job.outputFileId?.let(::shareStoredFileById)
    fun shareFile(file: MediaFileRecord) = shareStoredFileById(file.fileId)

    private fun shareStoredFileById(fileId: String) {
        val (rec, file) = store.getFile(fileId) ?: run {
            _messages.tryEmit("File not found.")
            return
        }
        runCatching { DownloadHelper.shareFile(getApplication(), file, rec.mimeType) }
            .onFailure { exc -> _messages.tryEmit(ErrorMapper.map(exc).message) }
    }

    // WhatsApp Status Saver
    fun buildWaFolderPickerIntent(isBusiness: Boolean): Intent = waManager.buildFolderPickerIntent(isBusiness)

    fun onWaFolderGranted(uri: Uri) {
        waManager.persistTreePermission(uri, _state.value.waIsBusiness)
        refreshWaStatuses()
        _messages.tryEmit("Status folder connected.")
    }

    fun toggleWaBusiness(isBusiness: Boolean) {
        _state.update { it.copy(waIsBusiness = isBusiness, waSelectedIds = emptySet()) }
        refreshWaStatuses()
    }

    fun setWaFilter(filter: String) = _state.update { it.copy(waFilter = filter) }

    fun toggleWaSelection(id: String) {
        _state.update { st ->
            val next = st.waSelectedIds.toMutableSet()
            if (!next.add(id)) next.remove(id)
            st.copy(waSelectedIds = next)
        }
    }

    fun clearWaSelection() = _state.update { it.copy(waSelectedIds = emptySet()) }

    fun refreshWaStatuses() {
        val isBiz = _state.value.waIsBusiness
        val granted = waManager.hasGrantedFolder(isBiz)
        _state.update { it.copy(waHasPermission = granted, isLoadingWaStatuses = granted) }
        if (!granted) {
            _state.update { it.copy(waStatuses = emptyList(), isLoadingWaStatuses = false) }
            return
        }
        viewModelScope.launch {
            runCatching { waManager.loadStatuses(isBiz) }
                .onSuccess { list -> _state.update { it.copy(waStatuses = list, isLoadingWaStatuses = false) } }
                .onFailure { exc ->
                    _state.update { it.copy(isLoadingWaStatuses = false) }
                    _messages.tryEmit(ErrorMapper.map(exc).message)
                }
        }
    }

    suspend fun loadWaVideoThumb(item: WhatsAppStatusItem): Bitmap? = waManager.loadVideoThumbnail(item)

    fun saveWaStatus(item: WhatsAppStatusItem) {
        viewModelScope.launch {
            runCatching { waManager.saveStatusToDownloads(item) }
                .onSuccess { loc -> _messages.tryEmit("Saved to $loc") }
                .onFailure { exc -> _messages.tryEmit(ErrorMapper.map(exc).message) }
        }
    }

    fun saveSelectedWaStatuses() {
        val selected = _state.value.waStatuses.filter { it.id in _state.value.waSelectedIds }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            var saved = 0
            selected.forEach { item ->
                if (runCatching { waManager.saveStatusToDownloads(item) }.isSuccess) saved++
            }
            _state.update { it.copy(waSelectedIds = emptySet()) }
            _messages.tryEmit("Saved $saved of ${selected.size} items.")
        }
    }

    fun shareWaStatus(item: WhatsAppStatusItem) {
        viewModelScope.launch {
            runCatching {
                val (rec, file) = waManager.importStatusToWorkspace(item, store)
                coordinator.refreshFromStore()
                DownloadHelper.shareFile(getApplication(), file, rec.mimeType)
            }.onFailure { exc -> _messages.tryEmit(ErrorMapper.map(exc).message) }
        }
    }

    fun convertWaStatus(item: WhatsAppStatusItem) {
        viewModelScope.launch {
            runCatching {
                val (rec, _) = waManager.importStatusToWorkspace(item, store)
                coordinator.refreshFromStore()
                rec.fileId
            }.onSuccess { fileId ->
                _state.update { it.copy(viewerTarget = null, activeTab = AppTab.LIBRARY) }
                openConverterSheet(fileId)
            }.onFailure { exc -> _messages.tryEmit(ErrorMapper.map(exc).message) }
        }
    }

    // Active downloads survive UI dismissal!
    override fun onCleared() {
        super.onCleared()
    }
}
