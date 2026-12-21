package com.tubeforge.studio.ui

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tubeforge.studio.data.ConvertRequest
import com.tubeforge.studio.data.DownloadHelper
import com.tubeforge.studio.data.HealthStatus
import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.MediaDownloadRequest
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.MediaProbeInfo
import com.tubeforge.studio.data.MediaSourceInfo
import com.tubeforge.studio.data.ProfileDescriptor
import com.tubeforge.studio.data.ServerPreferences
import com.tubeforge.studio.data.TubeForgeApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    DOWNLOAD("Download"),
    CONVERT("Convert"),
    LIBRARY("Library"),
    SETTINGS("Settings"),
}

data class TubeForgeUiState(
    val activeTab: AppTab = AppTab.DOWNLOAD,
    val serverUrl: String = ServerPreferences.DEFAULT_SERVER_URL,
    val health: HealthStatus? = null,
    val isConnecting: Boolean = false,
    val connectionError: String? = null,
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
    // Queue & Library
    val jobs: List<JobRecord> = emptyList(),
    val files: List<MediaFileRecord> = emptyList(),
    val libraryFilter: String = "all",
) {
    val profiles: List<ProfileDescriptor>
        get() = health?.profiles.orEmpty()
}

class TubeForgeViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = ServerPreferences(application)
    private val api = TubeForgeApi()
    private val trackedJobs = mutableMapOf<String, Job>()

    private val _state = MutableStateFlow(TubeForgeUiState())
    val state: StateFlow<TubeForgeUiState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            val savedUrl = prefs.serverUrlFlow.first()
            _state.update { it.copy(serverUrl = savedUrl) }
            connectAndRefresh(savedUrl)
        }
    }

    fun selectTab(tab: AppTab) {
        _state.update { it.copy(activeTab = tab) }
    }

    fun updateUrlInput(value: String) {
        _state.update { it.copy(urlInput = value, inspectedInfo = null) }
    }

    fun handleSharedUrl(sharedText: String) {
        val urlMatch = Regex("https?://\\S+").find(sharedText)?.value ?: return
        _state.update {
            it.copy(
                activeTab = AppTab.DOWNLOAD,
                urlInput = urlMatch,
                inspectedInfo = null,
            )
        }
        if (_state.value.health != null) {
            inspectCurrentUrl()
        }
    }

    fun saveAndConnectServer(rawUrl: String) {
        viewModelScope.launch {
            val cleaned = prefs.saveServerUrl(rawUrl)
            _state.update { it.copy(serverUrl = cleaned) }
            connectAndRefresh(cleaned)
        }
    }

    fun connectAndRefresh(url: String = _state.value.serverUrl) {
        viewModelScope.launch {
            _state.update { it.copy(isConnecting = true, connectionError = null) }
            try {
                val health = api.health(url)
                val jobs = api.listJobs(url)
                val files = api.listFiles(url)
                _state.update {
                    it.copy(
                        health = health,
                        jobs = jobs,
                        files = files,
                        isConnecting = false,
                        connectionError = null,
                    )
                }
                jobs.filterNot { it.isTerminal }.forEach { trackJob(it.jobId) }
                _messages.tryEmit("Connected to TubeForge Studio")
            } catch (exc: Exception) {
                _state.update {
                    it.copy(
                        health = null,
                        isConnecting = false,
                        connectionError = exc.message ?: "Could not reach server at $url",
                    )
                }
            }
        }
    }

    fun refreshLibraryAndJobs() {
        val url = _state.value.serverUrl
        viewModelScope.launch {
            runCatching {
                val jobs = api.listJobs(url)
                val files = api.listFiles(url)
                _state.update { it.copy(jobs = jobs, files = files) }
                jobs.filterNot { it.isTerminal }.forEach { trackJob(it.jobId) }
            }.onFailure {
                _messages.tryEmit(it.message ?: "Failed to refresh library")
            }
        }
    }

    fun inspectCurrentUrl() {
        val st = _state.value
        val target = st.urlInput.trim()
        if (target.isEmpty()) {
            _messages.tryEmit("Paste a YouTube or Instagram link first.")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isInspecting = true) }
            runCatching { api.inspectMedia(st.serverUrl, target) }
                .onSuccess { info ->
                    val defaultFormat = when {
                        info.platform == "instagram" && (info.mediaType == "image" || info.mediaType == "carousel") -> "original"
                        st.downloadMode == "audio" -> "mp3"
                        else -> st.downloadFormat
                    }
                    val defaultQuality = when {
                        info.qualityChoices.contains(st.downloadQuality) -> st.downloadQuality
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
                    "mp4"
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
        val target = st.urlInput.trim()
        if (target.isEmpty()) {
            _messages.tryEmit("Enter a YouTube or Instagram URL first.")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isQueueingDownload = true) }
            runCatching {
                api.startDownload(
                    st.serverUrl,
                    MediaDownloadRequest(
                        url = target,
                        mode = st.downloadMode,
                        targetFormat = st.downloadFormat,
                        quality = st.downloadQuality,
                        audioBitrate = st.downloadBitrate,
                        qualityPreset = st.downloadPreset,
                        startTime = st.downloadTrimStart.trim().ifBlank { null },
                        endTime = st.downloadTrimEnd.trim().ifBlank { null },
                        reencodeForCompatibility = st.downloadCompatReencode,
                    ),
                )
            }.onSuccess { job ->
                upsertJob(job)
                trackJob(job.jobId)
                _state.update { it.copy(isQueueingDownload = false) }
                _messages.tryEmit("Download queued")
            }.onFailure { exc ->
                _state.update { it.copy(isQueueingDownload = false) }
                _messages.tryEmit(exc.message ?: "Failed to start download")
            }
        }
    }

    fun uploadFileForConversion(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        val (name, size) = queryFileMeta(resolver, uri)
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val baseUrl = _state.value.serverUrl

        viewModelScope.launch {
            _state.update { it.copy(isUploading = true, uploadProgress = 0f, uploadLabel = "Uploading $name...") }
            runCatching {
                api.uploadMedia(baseUrl, resolver, uri, name, mime, size) { pct ->
                    _state.update {
                        it.copy(
                            uploadProgress = pct,
                            uploadLabel = if (pct >= 0.99f) "Probing streams..." else "Uploading $name (${(pct * 100).toInt()}%)",
                        )
                    }
                }
            }.onSuccess { record ->
                _state.update { it.copy(isUploading = false, uploadProgress = 0f, uploadLabel = "") }
                refreshLibraryAndJobs()
                selectSourceFile(record.fileId)
                _messages.tryEmit("Uploaded ${record.filename}")
            }.onFailure { exc ->
                _state.update { it.copy(isUploading = false, uploadProgress = 0f, uploadLabel = "") }
                _messages.tryEmit(exc.message ?: "Upload failed")
            }
        }
    }

    private fun queryFileMeta(resolver: ContentResolver, uri: Uri): Pair<String, Long> {
        var name = "media_file"
        var size = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }

    fun selectSourceFile(fileId: String, switchToConverter: Boolean = false) {
        val baseUrl = _state.value.serverUrl
        viewModelScope.launch {
            runCatching { api.probeFile(baseUrl, fileId) }
                .onSuccess { probe ->
                    val fallbackFmt = if (probe.videoCodec == null) "mp3" else _state.value.convertFormat
                    _state.update {
                        it.copy(
                            activeTab = if (switchToConverter) AppTab.CONVERT else it.activeTab,
                            selectedFileId = fileId,
                            selectedProbe = probe,
                            convertFormat = fallbackFmt,
                        )
                    }
                }
                .onFailure { exc ->
                    _messages.tryEmit(exc.message ?: "Could not inspect media file")
                }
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
            _messages.tryEmit("Select or upload a media file first.")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isQueueingConvert = true) }
            runCatching {
                api.startConvert(
                    st.serverUrl,
                    ConvertRequest(
                        sourceFileId = fileId,
                        targetFormat = st.convertFormat,
                        qualityPreset = st.convertPreset,
                        resolution = st.convertResolution,
                        audioBitrate = st.convertBitrate,
                        startTime = st.convertTrimStart.trim().ifBlank { null },
                        endTime = st.convertTrimEnd.trim().ifBlank { null },
                        muteAudio = st.convertMute,
                        fps = st.convertFps.trim().toIntOrNull(),
                    ),
                )
            }.onSuccess { job ->
                upsertJob(job)
                trackJob(job.jobId)
                _state.update { it.copy(isQueueingConvert = false) }
                _messages.tryEmit("Conversion queued (${st.convertFormat.uppercase()})")
            }.onFailure { exc ->
                _state.update { it.copy(isQueueingConvert = false) }
                _messages.tryEmit(exc.message ?: "Failed to start conversion")
            }
        }
    }

    fun setLibraryFilter(filter: String) {
        _state.update { it.copy(libraryFilter = filter) }
    }

    fun cancelJob(jobId: String) {
        val baseUrl = _state.value.serverUrl
        viewModelScope.launch {
            runCatching { api.cancelJob(baseUrl, jobId) }
                .onSuccess { updated ->
                    upsertJob(updated)
                    trackedJobs.remove(jobId)?.cancel()
                }
                .onFailure { _messages.tryEmit(it.message ?: "Failed to cancel job") }
        }
    }

    fun dismissJob(jobId: String) {
        val baseUrl = _state.value.serverUrl
        viewModelScope.launch {
            runCatching { api.deleteJob(baseUrl, jobId) }
                .onSuccess { _state.update { st -> st.copy(jobs = st.jobs.filterNot { it.jobId == jobId }) } }
                .onFailure { _messages.tryEmit(it.message ?: "Failed to dismiss job") }
        }
    }

    fun deleteFile(fileId: String) {
        val baseUrl = _state.value.serverUrl
        viewModelScope.launch {
            runCatching { api.deleteFile(baseUrl, fileId) }
                .onSuccess {
                    if (_state.value.selectedFileId == fileId) {
                        _state.update { it.copy(selectedFileId = null, selectedProbe = null) }
                    }
                    refreshLibraryAndJobs()
                    _messages.tryEmit("Deleted file from server library")
                }
                .onFailure { _messages.tryEmit(it.message ?: "Failed to delete file") }
        }
    }

    fun saveJobOutputToDevice(job: JobRecord) {
        val fileId = job.outputFileId ?: return
        val url = api.downloadUrl(_state.value.serverUrl, fileId)
        runCatching {
            DownloadHelper.enqueueDownload(
                context = getApplication(),
                url = url,
                filename = job.outputFilename ?: "${job.title}.${job.targetFormat}",
                mimeType = null,
            )
            _messages.tryEmit("Saving to Downloads/TubeForgeStudio")
        }.onFailure {
            _messages.tryEmit("Download failed: ${it.message}")
        }
    }

    fun saveFileToDevice(file: MediaFileRecord) {
        val url = api.downloadUrl(_state.value.serverUrl, file.fileId)
        runCatching {
            DownloadHelper.enqueueDownload(
                context = getApplication(),
                url = url,
                filename = file.filename,
                mimeType = file.mimeType,
            )
            _messages.tryEmit("Saving ${file.filename} to Downloads/TubeForgeStudio")
        }.onFailure {
            _messages.tryEmit("Download failed: ${it.message}")
        }
    }

    private fun upsertJob(job: JobRecord) {
        _state.update { st ->
            val updated = st.jobs.toMutableList()
            val idx = updated.indexOfFirst { it.jobId == job.jobId }
            if (idx >= 0) updated[idx] = job else updated.add(0, job)
            st.copy(jobs = updated)
        }
    }

    private fun trackJob(jobId: String) {
        if (trackedJobs.containsKey(jobId)) return
        val baseUrl = _state.value.serverUrl
        trackedJobs[jobId] = viewModelScope.launch {
            try {
                api.observeJobEvents(baseUrl, jobId).collect { job ->
                    upsertJob(job)
                    if (job.isTerminal) {
                        refreshLibraryAndJobs()
                        if (job.status == "completed") {
                            _messages.tryEmit("Finished: ${job.outputFilename ?: job.title}")
                        } else if (job.status == "failed") {
                            _messages.tryEmit("Failed: ${job.error ?: "Unknown error"}")
                        }
                    }
                }
            } catch (_: Exception) {
                // Polling fallback when SSE drops on mobile network changes
                while (true) {
                    delay(1500)
                    val fetched = runCatching { api.getJob(baseUrl, jobId) }.getOrNull() ?: break
                    upsertJob(fetched)
                    if (fetched.isTerminal) {
                        refreshLibraryAndJobs()
                        break
                    }
                }
            } finally {
                trackedJobs.remove(jobId)
            }
        }
    }

    override fun onCleared() {
        trackedJobs.values.forEach { it.cancel() }
        trackedJobs.clear()
        super.onCleared()
    }
}
