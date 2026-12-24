package com.tubeforge.studio.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tubeforge.studio.BuildConfig
import com.tubeforge.studio.data.ConvertRequest
import com.tubeforge.studio.data.DownloadHelper
import com.tubeforge.studio.data.HealthStatus
import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.LocalStorageStore
import com.tubeforge.studio.data.MediaDownloadRequest
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.MediaProbeInfo
import com.tubeforge.studio.data.MediaSourceInfo
import com.tubeforge.studio.data.ProfileDescriptor
import com.tubeforge.studio.data.WhatsAppStatusItem
import com.tubeforge.studio.engine.AppUpdateInfo
import com.tubeforge.studio.engine.AppUpdateManager
import com.tubeforge.studio.engine.ConversionProfiles
import com.tubeforge.studio.engine.LocalTubeForgeEngine
import com.tubeforge.studio.engine.LocalValidators
import com.tubeforge.studio.engine.WhatsAppStatusManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.util.UUID

enum class AppTab(val label: String) {
    HOME("Home"),
    DOWNLOAD("Download"),
    CONVERT("Convert"),
    LIBRARY("History"),
    SETTINGS("Settings"),
}

data class TubeForgeUiState(
    val activeTab: AppTab = AppTab.HOME,
    val showStatusSaver: Boolean = false,
    val themeMode: String = "dark",
    val defaultQuality: String = "1080",
    val defaultFormat: String = "mp4",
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
    // Downloader
    val urlInput: String = "",
    val isInspecting: Boolean = false,
    val inspectedInfo: MediaSourceInfo? = null,
    val downloadMode: String = "video",
    val downloadFormat: String = "mp4",
    val downloadQuality: String = "1080",
    val downloadPreset: String = "balanced",
    val downloadBitrate: String = "192k",
    val downloadTrimStart: String = "",
    val downloadTrimEnd: String = "",
    val downloadCompatReencode: Boolean = false,
    val isQueueingDownload: Boolean = false,
    // Converter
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
    val isQueueingConvert: Boolean = false,
    // Queue & History
    val jobs: List<JobRecord> = emptyList(),
    val files: List<MediaFileRecord> = emptyList(),
    val libraryFilter: String = "all",
    val historyQuery: String = "",
    // WhatsApp Status Saver
    val waIsBusiness: Boolean = false,
    val waHasPermission: Boolean = false,
    val waStatuses: List<WhatsAppStatusItem> = emptyList(),
    val waFilter: String = "all",
    val isLoadingWaStatuses: Boolean = false,
) {
    val profiles: List<ProfileDescriptor>
        get() = health?.profiles?.takeIf { it.isNotEmpty() } ?: ConversionProfiles.DESCRIPTORS
}

class TubeForgeViewModel(application: Application) : AndroidViewModel(application) {
    private val uiPrefs = application.getSharedPreferences("tubeforge_ui_prefs", Context.MODE_PRIVATE)
    private val store = LocalStorageStore(application)
    private val engine = LocalTubeForgeEngine(application, store)
    private val appUpdater = AppUpdateManager(application)
    private val waManager = WhatsAppStatusManager(application)
    private val activeJobCoroutines = mutableMapOf<String, Job>()
    private var pendingSharedUrl: String? = null

    private val initialTheme = uiPrefs.getString("theme_mode", "dark") ?: "dark"
    private val initialQuality = uiPrefs.getString("default_quality", "1080") ?: "1080"
    private val initialFormat = uiPrefs.getString("default_format", "mp4") ?: "mp4"
    private val initialDisk = store.deviceStorageBytes()

    private val _state = MutableStateFlow(
        TubeForgeUiState(
            themeMode = initialTheme,
            defaultQuality = initialQuality,
            defaultFormat = initialFormat,
            downloadQuality = initialQuality,
            downloadFormat = initialFormat,
            jobs = store.listJobs(),
            files = store.listFiles(),
            storageUsageBytes = store.totalStorageBytes(),
            deviceFreeBytes = initialDisk.first,
            deviceTotalBytes = initialDisk.second,
        )
    )
    val state: StateFlow<TubeForgeUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        initializeEngine()
        refreshWaStatuses()
    }

    fun setThemeMode(mode: String) {
        uiPrefs.edit().putString("theme_mode", mode).apply()
        _state.update { it.copy(themeMode = mode) }
    }

    fun toggleQuickTheme() {
        val next = if (_state.value.themeMode == "light") "dark" else "light"
        setThemeMode(next)
    }

    fun setDefaultQuality(quality: String) {
        uiPrefs.edit().putString("default_quality", quality).apply()
        _state.update { it.copy(defaultQuality = quality, downloadQuality = quality) }
    }

    fun setDefaultFormat(format: String) {
        uiPrefs.edit().putString("default_format", format).apply()
        _state.update { it.copy(defaultFormat = format, downloadFormat = format) }
    }

    fun openStatusSaver() {
        _state.update { it.copy(showStatusSaver = true) }
        refreshWaStatuses()
    }

    fun closeStatusSaver() {
        _state.update { it.copy(showStatusSaver = false) }
    }

    fun selectTabByKey(key: String) {
        val tab = when (key) {
            "home" -> AppTab.HOME
            "download" -> AppTab.DOWNLOAD
            "convert" -> AppTab.CONVERT
            "library" -> AppTab.LIBRARY
            "settings" -> AppTab.SETTINGS
            else -> AppTab.HOME
        }
        selectTab(tab)
    }

    fun buildWaFolderPickerIntent(isBusiness: Boolean): Intent = waManager.buildFolderPickerIntent(isBusiness)

    fun onWaFolderGranted(uri: Uri) {
        waManager.persistTreePermission(uri, _state.value.waIsBusiness)
        refreshWaStatuses()
        _messages.tryEmit("WhatsApp status folder connected")
    }

    fun toggleWaBusiness(isBusiness: Boolean) {
        _state.update { it.copy(waIsBusiness = isBusiness) }
        refreshWaStatuses()
    }

    fun setWaFilter(filter: String) {
        _state.update { it.copy(waFilter = filter) }
    }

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
                    _messages.tryEmit("Could not read statuses: ${exc.message}")
                }
        }
    }

    suspend fun loadWaVideoThumb(item: WhatsAppStatusItem): Bitmap? = waManager.loadVideoThumbnail(item)

    fun saveWaStatus(item: WhatsAppStatusItem) {
        viewModelScope.launch {
            runCatching { waManager.saveStatusToDownloads(item) }
                .onSuccess { loc -> _messages.tryEmit("Saved to $loc") }
                .onFailure { exc -> _messages.tryEmit("Save failed: ${exc.message}") }
        }
    }

    fun shareWaStatus(item: WhatsAppStatusItem) {
        viewModelScope.launch {
            runCatching {
                val (rec, file) = waManager.importStatusToWorkspace(item, store)
                refreshLibraryAndJobs()
                DownloadHelper.shareFile(getApplication(), file, rec.mimeType)
            }.onFailure { exc -> _messages.tryEmit("Share failed: ${exc.message}") }
        }
    }

    fun convertWaStatus(item: WhatsAppStatusItem) {
        viewModelScope.launch {
            runCatching {
                val (rec, _) = waManager.importStatusToWorkspace(item, store)
                refreshLibraryAndJobs()
                rec.fileId
            }.onSuccess { fileId ->
                _state.update { it.copy(showStatusSaver = false) }
                selectSourceFile(fileId, switchToConverter = true)
            }.onFailure { exc -> _messages.tryEmit("Could not import status: ${exc.message}") }
        }
    }

    fun initializeEngine() {
        viewModelScope.launch {
            _state.update { it.copy(isInitializing = true, engineError = null) }
            runCatching { engine.initialize() }
                .onSuccess { health ->
                    val disk = store.deviceStorageBytes()
                    _state.update {
                        it.copy(
                            health = health,
                            isInitializing = false,
                            engineError = null,
                            storageUsageBytes = store.totalStorageBytes(),
                            deviceFreeBytes = disk.first,
                            deviceTotalBytes = disk.second,
                        )
                    }
                    val queuedUrl = pendingSharedUrl
                    pendingSharedUrl = null
                    if (!queuedUrl.isNullOrBlank()) {
                        inspectCurrentUrl(jumpToDownloader = true)
                    }
                    viewModelScope.launch {
                        engine.autoUpdateYtDlpIfNeeded()?.let { updatedHealth ->
                            _state.update { it.copy(health = updatedHealth) }
                            _messages.tryEmit("yt-dlp updated to ${updatedHealth.ytDlpVersion ?: "latest"}")
                        }
                    }
                    checkForAppUpdates(silent = true)
                }
                .onFailure { exc ->
                    _state.update {
                        it.copy(
                            isInitializing = false,
                            engineError = "Engine initialization failed: ${exc.message}",
                        )
                    }
                }
        }
    }

    fun updateYtDlpEngine() {
        viewModelScope.launch {
            _state.update { it.copy(isUpdatingYtDlp = true) }
            runCatching { engine.updateYtDlp() }
                .onSuccess { (msg, health) ->
                    _state.update { it.copy(isUpdatingYtDlp = false, health = health) }
                    _messages.tryEmit(msg)
                }
                .onFailure { exc ->
                    _state.update { it.copy(isUpdatingYtDlp = false) }
                    _messages.tryEmit("Update failed: ${exc.message}")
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
                        if (info.updateAvailable) _messages.tryEmit("Update v${info.latestVersion} is available!")
                        else _messages.tryEmit("You're on the latest version (v${info.currentVersion}).")
                    }
                }
                .onFailure { exc ->
                    _state.update { it.copy(isCheckingAppUpdate = false) }
                    if (!silent) _messages.tryEmit("Update check failed: ${exc.message}")
                }
        }
    }

    fun downloadAndInstallAppUpdate() {
        val update = _state.value.availableAppUpdate ?: return
        viewModelScope.launch {
            _state.update {
                it.copy(isDownloadingAppUpdate = true, appUpdateProgress = 0f, appUpdateStatus = "Starting download...")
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
                        appUpdateStatus = "Ready to install v${update.latestVersion}",
                        pendingInstallApk = apkFile,
                    )
                }
                installPendingApk()
            }.onFailure { exc ->
                _state.update { it.copy(isDownloadingAppUpdate = false, appUpdateProgress = 0f, appUpdateStatus = "") }
                _messages.tryEmit("App update failed: ${exc.message}")
            }
        }
    }

    fun installPendingApk() {
        val apkFile = _state.value.pendingInstallApk ?: return
        if (!apkFile.isFile) {
            _state.update { it.copy(pendingInstallApk = null) }
            _messages.tryEmit("Downloaded APK was removed. Please download it again.")
            return
        }
        if (!appUpdater.canInstallUnknownApps()) {
            _messages.tryEmit("Allow 'Install unknown apps', then tap Install APK.")
            runCatching { appUpdater.openUnknownAppsSettings() }
                .onFailure { exc -> _messages.tryEmit("Open Settings manually: ${exc.message}") }
            return
        }
        runCatching { appUpdater.installApk(apkFile) }
            .onFailure { exc -> _messages.tryEmit("Could not launch installer: ${exc.message}") }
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
            _messages.tryEmit("Temporary files cleared")
        }
    }

    fun selectTab(tab: AppTab) {
        _state.update { it.copy(activeTab = tab, showStatusSaver = false) }
    }

    fun updateUrlInput(value: String) {
        _state.update { it.copy(urlInput = value, inspectedInfo = null) }
    }

    fun handleSharedUrl(sharedText: String) {
        val urlMatch = Regex("""https?://\S+""").find(sharedText)?.value ?: return
        _state.update {
            it.copy(
                activeTab = AppTab.DOWNLOAD,
                showStatusSaver = false,
                urlInput = urlMatch,
                inspectedInfo = null,
            )
        }
        if (_state.value.health != null && !_state.value.isInitializing) {
            inspectCurrentUrl()
        } else {
            pendingSharedUrl = urlMatch
        }
    }

    fun refreshLibraryAndJobs() {
        val disk = store.deviceStorageBytes()
        _state.update {
            it.copy(
                jobs = store.listJobs(),
                files = store.listFiles(),
                storageUsageBytes = store.totalStorageBytes(),
                deviceFreeBytes = disk.first,
                deviceTotalBytes = disk.second,
            )
        }
    }

    fun inspectCurrentUrl(jumpToDownloader: Boolean = false) {
        val st = _state.value
        val target = st.urlInput.trim()
        if (target.isEmpty()) {
            _messages.tryEmit("Paste a YouTube, Instagram, or Facebook link first.")
            return
        }
        if (jumpToDownloader) {
            _state.update { it.copy(activeTab = AppTab.DOWNLOAD, showStatusSaver = false) }
        }
        viewModelScope.launch {
            _state.update { it.copy(isInspecting = true) }
            runCatching {
                engine.inspectMedia(target) { preview ->
                    _state.update { cur ->
                        if (cur.isInspecting && cur.urlInput.trim() == target) {
                            cur.copy(inspectedInfo = preview)
                        } else {
                            cur
                        }
                    }
                }
            }
                .onSuccess { info ->
                    val isMeta = info.platform == "instagram" || info.platform == "facebook"
                    val defaultFormat = when {
                        isMeta && (info.mediaType == "image" || info.mediaType == "carousel") -> "original"
                        st.downloadMode == "audio" -> "mp3"
                        isMeta -> "original"
                        else -> st.defaultFormat
                    }
                    val defaultQuality = when {
                        info.qualityChoices.contains(st.defaultQuality) -> st.defaultQuality
                        info.qualityChoices.contains("1080") -> "1080"
                        else -> info.qualityChoices.firstOrNull() ?: "best"
                    }
                    _state.update {
                        it.copy(
                            isInspecting = false,
                            inspectedInfo = info,
                            downloadFormat = defaultFormat,
                            downloadQuality = defaultQuality,
                        )
                    }
                }
                .onFailure { exc ->
                    _state.update { it.copy(isInspecting = false) }
                    _messages.tryEmit(exc.message ?: "Failed to inspect URL")
                }
        }
    }

    fun setDownloadMode(mode: String) {
        _state.update { st ->
            val fmt = if (mode == "audio") {
                if (st.profiles.any { it.key == st.downloadFormat && it.kind == "audio" }) st.downloadFormat else "mp3"
            } else {
                if (st.downloadFormat == "original" || st.profiles.any { it.key == st.downloadFormat && it.kind != "audio" }) {
                    st.downloadFormat
                } else {
                    st.defaultFormat
                }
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

    fun startDownload() {
        val st = _state.value
        val rawUrl = st.urlInput.trim()
        if (rawUrl.isEmpty()) {
            _messages.tryEmit("Enter a YouTube, Instagram, or Facebook URL first.")
            return
        }
        val (cleanUrl, platform) = runCatching { LocalValidators.validateMediaUrl(rawUrl) }
            .getOrElse { exc ->
                _messages.tryEmit(exc.message ?: "Invalid URL.")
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

        val platLabel = when (platform) {
            "instagram" -> "Instagram"
            "facebook" -> "Facebook"
            else -> "YouTube"
        }
        val jobKind = when (platform) {
            "instagram" -> "instagram_download"
            "facebook" -> "facebook_download"
            else -> "youtube_download"
        }
        val jobId = UUID.randomUUID().toString().replace("-", "").take(12)
        val now = Instant.now().toString()
        val job = JobRecord(
            jobId = jobId,
            kind = jobKind,
            status = "queued",
            title = st.inspectedInfo?.title?.takeIf { it.isNotBlank() } ?: "Queued $platLabel download",
            stageLabel = "Queued...",
            progress = 0.0,
            createdAt = now,
            updatedAt = now,
            targetFormat = req.targetFormat,
            thumbnail = st.inspectedInfo?.thumbnail,
            sourceUrl = cleanUrl,
        )
        store.upsertJob(job)
        refreshLibraryAndJobs()
        _messages.tryEmit("$platLabel download started")

        val handle = viewModelScope.launch {
            engine.runDownloadJob(
                jobId = jobId,
                req = req,
                platform = platform,
                titleHint = st.inspectedInfo?.title,
                thumbnailHint = st.inspectedInfo?.thumbnail,
            ) { updated ->
                upsertJobInUi(updated)
                if (updated.isTerminal) {
                    refreshLibraryAndJobs()
                    if (updated.status == "completed") {
                        _messages.tryEmit("Finished: ${updated.outputFilename ?: updated.title}")
                    } else if (updated.status == "failed") {
                        _messages.tryEmit("Failed: ${updated.error ?: "Unknown error"}")
                    }
                }
            }
            activeJobCoroutines.remove(jobId)
        }
        activeJobCoroutines[jobId] = handle
    }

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
                refreshLibraryAndJobs()
                selectSourceFile(record.fileId)
                _messages.tryEmit("Imported ${record.filename}")
            }.onFailure { exc ->
                _state.update { it.copy(isUploading = false, uploadProgress = 0f, uploadLabel = "") }
                _messages.tryEmit(exc.message ?: "Import failed")
            }
        }
    }

    fun selectSourceFile(fileId: String, switchToConverter: Boolean = false) {
        viewModelScope.launch {
            runCatching { engine.probeStoredFile(fileId) }
                .onSuccess { probe ->
                    val fallbackFmt = if (probe.videoCodec == null) "mp3" else _state.value.convertFormat
                    _state.update {
                        it.copy(
                            activeTab = if (switchToConverter) AppTab.CONVERT else it.activeTab,
                            showStatusSaver = false,
                            selectedFileId = fileId,
                            selectedProbe = probe,
                            convertFormat = fallbackFmt,
                        )
                    }
                }
                .onFailure { exc -> _messages.tryEmit(exc.message ?: "Could not inspect media file") }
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
        val fileId = st.selectedFileId ?: run {
            _messages.tryEmit("Select or pick a media file first.")
            return
        }
        val sourceRec = store.getFile(fileId)?.first ?: run {
            _messages.tryEmit("Source file was deleted.")
            return
        }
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
        val jobId = UUID.randomUUID().toString().replace("-", "").take(12)
        val now = Instant.now().toString()
        val job = JobRecord(
            jobId = jobId,
            kind = "media_conversion",
            status = "queued",
            title = "Convert ${sourceRec.filename}",
            stageLabel = "Queued...",
            progress = 0.0,
            createdAt = now,
            updatedAt = now,
            targetFormat = req.targetFormat,
            sourceSizeBytes = sourceRec.sizeBytes,
        )
        store.upsertJob(job)
        refreshLibraryAndJobs()
        _messages.tryEmit("Conversion started (${st.convertFormat.uppercase()})")

        val handle = viewModelScope.launch {
            engine.runConversionJob(jobId, req) { updated ->
                upsertJobInUi(updated)
                if (updated.isTerminal) {
                    refreshLibraryAndJobs()
                    if (updated.status == "completed") {
                        _messages.tryEmit("Converted: ${updated.outputFilename ?: updated.title}")
                    } else if (updated.status == "failed") {
                        _messages.tryEmit("Conversion failed: ${updated.error ?: "Unknown error"}")
                    }
                }
            }
            activeJobCoroutines.remove(jobId)
        }
        activeJobCoroutines[jobId] = handle
    }

    fun setLibraryFilter(filter: String) {
        _state.update { it.copy(libraryFilter = filter) }
    }

    fun setHistoryQuery(query: String) {
        _state.update { it.copy(historyQuery = query) }
    }

    fun renameFile(fileId: String, newName: String) {
        if (store.renameFile(fileId, newName) != null) {
            refreshLibraryAndJobs()
            _messages.tryEmit("File renamed")
        }
    }

    fun openFile(file: MediaFileRecord) {
        val (rec, path) = store.getFile(file.fileId) ?: run {
            _messages.tryEmit("File not found on device.")
            return
        }
        runCatching { DownloadHelper.openFile(getApplication(), path, rec.mimeType) }
            .onFailure { exc -> _messages.tryEmit("Could not open file: ${exc.message}") }
    }

    fun cancelJob(jobId: String) {
        engine.cancelJob(jobId)
        activeJobCoroutines.remove(jobId)?.cancel()
        val prev = store.getJob(jobId) ?: return
        if (!prev.isTerminal) {
            val updated = prev.copy(
                status = "cancelled",
                stageLabel = "Cancelled",
                error = "Cancelled by user.",
                updatedAt = Instant.now().toString(),
            )
            store.upsertJob(updated)
            upsertJobInUi(updated)
        }
    }

    fun dismissJob(jobId: String) {
        if (store.deleteJob(jobId)) refreshLibraryAndJobs()
    }

    fun deleteFile(fileId: String) {
        if (store.deleteFile(fileId)) {
            if (_state.value.selectedFileId == fileId) {
                _state.update { it.copy(selectedFileId = null, selectedProbe = null) }
            }
            refreshLibraryAndJobs()
            _messages.tryEmit("Deleted file from history")
        }
    }

    fun saveJobOutputToDevice(job: JobRecord) { job.outputFileId?.let(::saveStoredFileById) }
    fun saveFileToDevice(file: MediaFileRecord) { saveStoredFileById(file.fileId) }

    private fun saveStoredFileById(fileId: String) {
        val (rec, file) = store.getFile(fileId) ?: run {
            _messages.tryEmit("File not found on device.")
            return
        }
        viewModelScope.launch {
            runCatching {
                DownloadHelper.saveLocalFileToDownloads(getApplication(), file, rec.filename, rec.mimeType)
            }.onSuccess { loc -> _messages.tryEmit("Saved to $loc") }
                .onFailure { exc -> _messages.tryEmit("Save failed: ${exc.message}") }
        }
    }

    fun shareJobOutput(job: JobRecord) { job.outputFileId?.let(::shareStoredFileById) }
    fun shareFile(file: MediaFileRecord) { shareStoredFileById(file.fileId) }

    private fun shareStoredFileById(fileId: String) {
        val (rec, file) = store.getFile(fileId) ?: run {
            _messages.tryEmit("File not found on device.")
            return
        }
        runCatching { DownloadHelper.shareFile(getApplication(), file, rec.mimeType) }
            .onFailure { exc -> _messages.tryEmit("Share failed: ${exc.message}") }
    }

    private fun upsertJobInUi(job: JobRecord) {
        _state.update { st ->
            val updated = st.jobs.toMutableList()
            val idx = updated.indexOfFirst { it.jobId == job.jobId }
            if (idx >= 0) updated[idx] = job else updated.add(0, job)
            st.copy(jobs = updated)
        }
    }

    override fun onCleared() {
        activeJobCoroutines.keys.toList().forEach { engine.cancelJob(it) }
        activeJobCoroutines.values.forEach { it.cancel() }
        activeJobCoroutines.clear()
        super.onCleared()
    }
}
