package com.tubeforge.studio.service

import android.app.Application
import com.tubeforge.studio.data.ConvertRequest
import com.tubeforge.studio.data.HealthStatus
import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.LocalStorageStore
import com.tubeforge.studio.data.MediaDownloadRequest
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.MediaSourceInfo
import com.tubeforge.studio.data.findMatchingActiveJob
import com.tubeforge.studio.engine.AppUpdateManager
import com.tubeforge.studio.engine.ErrorMapper
import com.tubeforge.studio.engine.LocalTubeForgeEngine
import com.tubeforge.studio.engine.NetworkGuard
import com.tubeforge.studio.engine.WhatsAppStatusManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Application-scoped download & conversion coordinator.
 * Survives Activity/ViewModel recreation so transfers finish cleanly in the background.
 */
class DownloadCoordinator(private val app: Application) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val store = LocalStorageStore(app)
    val engine = LocalTubeForgeEngine(app, store)
    val appUpdater = AppUpdateManager(app)
    val waManager = WhatsAppStatusManager(app)

    private val activeHandles = ConcurrentHashMap<String, Job>()

    private val _jobsFlow = MutableStateFlow(store.listJobs())
    val jobsFlow: StateFlow<List<JobRecord>> = _jobsFlow.asStateFlow()

    private val _filesFlow = MutableStateFlow(store.listFiles())
    val filesFlow: StateFlow<List<MediaFileRecord>> = _filesFlow.asStateFlow()

    private val _healthFlow = MutableStateFlow<HealthStatus?>(null)
    val healthFlow: StateFlow<HealthStatus?> = _healthFlow.asStateFlow()

    private val _isInitializingFlow = MutableStateFlow(true)
    val isInitializingFlow: StateFlow<Boolean> = _isInitializingFlow.asStateFlow()

    private val _engineErrorFlow = MutableStateFlow<String?>(null)
    val engineErrorFlow: StateFlow<String?> = _engineErrorFlow.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        DownloadNotifications.ensureChannels(app)
        initializeEngine()
    }

    fun activeJobs(): List<JobRecord> = _jobsFlow.value.filter { it.isActive }

    /** Returns an active or paused matching job to prevent duplicate submissions. */
    fun findActiveDuplicate(req: MediaDownloadRequest): JobRecord? =
        findMatchingActiveJob(_jobsFlow.value, req)

    fun refreshFromStore() {
        _jobsFlow.value = store.listJobs()
        _filesFlow.value = store.listFiles()
    }

    fun initializeEngine() {
        scope.launch {
            _isInitializingFlow.value = true
            _engineErrorFlow.value = null
            runCatching { engine.initialize() }
                .onSuccess { health ->
                    _healthFlow.value = health
                    _isInitializingFlow.value = false
                    // Pre-warm persistent Python yt-dlp worker on mid-range & high-end phones
                    scope.launch { engine.warmUpDaemon() }
                    scope.launch {
                        engine.autoUpdateYtDlpIfNeeded()?.let { updated ->
                            _healthFlow.value = updated
                        }
                    }
                }
                .onFailure { exc ->
                    _isInitializingFlow.value = false
                    _engineErrorFlow.value = ErrorMapper.map(exc).message
                }
        }
    }

    suspend fun updateYtDlp(): Pair<String, HealthStatus> {
        val result = engine.updateYtDlp()
        _healthFlow.value = result.second
        return result
    }

    /**
     * Checks Wi-Fi-only preference & storage space before starting a download.
     * Returns null when safe, or a user-facing error message when blocked.
     */
    fun preflightDownload(wifiOnly: Boolean, estimatedBytes: Long?): String? {
        if (!NetworkGuard.isOnline(app)) {
            return "You're offline. Check your connection and try again."
        }
        if (wifiOnly && !NetworkGuard.isOnWifi(app)) {
            return "Wi-Fi only is enabled. Connect to Wi-Fi or turn it off in Settings."
        }
        val (freeBytes, _) = store.deviceStorageBytes()
        val required = (estimatedBytes ?: 25L * 1024L * 1024L) + (20L * 1024L * 1024L)
        if (freeBytes in 1 until required) {
            val needMb = required / (1024L * 1024L)
            val freeMb = freeBytes / (1024L * 1024L)
            return "Not enough space (need ~$needMb MB, $freeMb MB free). Free up space in Library."
        }
        return null
    }

    fun enqueueDownload(
        req: MediaDownloadRequest,
        platform: String,
        titleHint: String?,
        thumbnailHint: String?,
        estimatedBytes: Long? = null,
        existingJobId: String? = null,
    ): String {
        val jobId = existingJobId ?: UUID.randomUUID().toString().replace("-", "").take(12)
        val prev = existingJobId?.let { store.getJob(it) }
        val now = Instant.now().toString()
        val platLabel = when (platform) {
            "instagram" -> "Instagram"
            "facebook" -> "Facebook"
            "youtube" -> "YouTube"
            else -> "Web"
        }
        val jobKind = when (platform) {
            "instagram" -> "instagram_download"
            "facebook" -> "facebook_download"
            "youtube" -> "youtube_download"
            else -> "web_download"
        }
        val job = JobRecord(
            jobId = jobId,
            kind = jobKind,
            status = "queued",
            title = titleHint?.takeIf { it.isNotBlank() } ?: prev?.title ?: "$platLabel download",
            stageLabel = if (existingJobId != null) "Resuming..." else "Starting...",
            progress = prev?.progress ?: 0.0,
            createdAt = prev?.createdAt ?: now,
            updatedAt = now,
            targetFormat = req.targetFormat,
            thumbnail = thumbnailHint ?: prev?.thumbnail,
            sourceUrl = req.url,
            sourceSizeBytes = estimatedBytes ?: prev?.sourceSizeBytes,
            mode = req.mode,
            quality = req.quality,
            audioBitrate = req.audioBitrate,
            qualityPreset = req.qualityPreset,
            startTime = req.startTime,
            endTime = req.endTime,
            reencodeCompat = req.reencodeForCompatibility,
            platform = platform,
        )
        store.upsertJob(job)
        upsertJobFlow(job)
        DownloadForegroundService.start(app)

        val handle = scope.launch {
            engine.runDownloadJob(
                jobId = jobId,
                req = req,
                platform = platform,
                titleHint = job.title,
                thumbnailHint = job.thumbnail,
                resumeFromPart = existingJobId != null,
            ) { updated ->
                upsertJobFlow(updated)
                if (updated.isTerminal || updated.status == "paused") {
                    refreshFromStore()
                    when (updated.status) {
                        "completed" -> {
                            _events.tryEmit("Saved: ${updated.outputFilename ?: updated.title}")
                            DownloadNotifications.notifyComplete(app, updated)
                        }
                        "failed" -> {
                            val friendly = ErrorMapper.mapMessage(updated.error.orEmpty()).message
                            _events.tryEmit(friendly)
                            DownloadNotifications.notifyFailed(app, updated, friendly)
                        }
                    }
                }
            }
            activeHandles.remove(jobId)
        }
        activeHandles[jobId] = handle
        return jobId
    }

    fun enqueueConversion(req: ConvertRequest, sourceTitle: String, sourceSizeBytes: Long): String {
        val jobId = UUID.randomUUID().toString().replace("-", "").take(12)
        val now = Instant.now().toString()
        val job = JobRecord(
            jobId = jobId,
            kind = "media_conversion",
            status = "queued",
            title = sourceTitle,
            stageLabel = "Preparing conversion...",
            progress = 0.0,
            createdAt = now,
            updatedAt = now,
            targetFormat = req.targetFormat,
            sourceSizeBytes = sourceSizeBytes,
        )
        store.upsertJob(job)
        upsertJobFlow(job)
        DownloadForegroundService.start(app)

        val handle = scope.launch {
            engine.runConversionJob(jobId, req) { updated ->
                upsertJobFlow(updated)
                if (updated.isTerminal) {
                    refreshFromStore()
                    if (updated.status == "completed") {
                        _events.tryEmit("Converted: ${updated.outputFilename ?: updated.title}")
                        DownloadNotifications.notifyComplete(app, updated)
                    } else if (updated.status == "failed") {
                        val friendly = ErrorMapper.mapMessage(updated.error.orEmpty()).message
                        _events.tryEmit(friendly)
                        DownloadNotifications.notifyFailed(app, updated, friendly)
                    }
                }
            }
            activeHandles.remove(jobId)
        }
        activeHandles[jobId] = handle
        return jobId
    }

    fun pauseJob(jobId: String) {
        engine.pauseJob(jobId)
        activeHandles.remove(jobId)?.cancel()
        val prev = store.getJob(jobId) ?: return
        if (prev.isActive) {
            val paused = prev.copy(
                status = "paused",
                stageLabel = "Paused",
                speed = null,
                eta = null,
                updatedAt = Instant.now().toString(),
            )
            store.upsertJob(paused)
            upsertJobFlow(paused)
        }
    }

    fun resumeJob(jobId: String, wifiOnly: Boolean): String? {
        val prev = store.getJob(jobId) ?: return null
        val url = prev.sourceUrl ?: return "This item can't be resumed. Paste the link again."
        val err = preflightDownload(wifiOnly, prev.sourceSizeBytes)
        if (err != null) return err
        val req = MediaDownloadRequest(
            url = url,
            mode = prev.mode,
            targetFormat = prev.targetFormat,
            quality = prev.quality,
            audioBitrate = prev.audioBitrate,
            qualityPreset = prev.qualityPreset,
            startTime = prev.startTime,
            endTime = prev.endTime,
            reencodeForCompatibility = prev.reencodeCompat,
        )
        enqueueDownload(
            req = req,
            platform = prev.platform.ifBlank { "web" },
            titleHint = prev.title,
            thumbnailHint = prev.thumbnail,
            estimatedBytes = prev.sourceSizeBytes,
            existingJobId = jobId,
        )
        return null
    }

    fun retryJob(jobId: String, wifiOnly: Boolean): String? = resumeJob(jobId, wifiOnly)

    fun cancelJob(jobId: String) {
        engine.cancelJob(jobId)
        activeHandles.remove(jobId)?.cancel()
        val prev = store.getJob(jobId) ?: return
        if (!prev.isTerminal) {
            val cancelled = prev.copy(
                status = "cancelled",
                stageLabel = "Cancelled",
                speed = null,
                eta = null,
                error = null,
                updatedAt = Instant.now().toString(),
            )
            store.upsertJob(cancelled)
            upsertJobFlow(cancelled)
        }
        store.clearJobTempDir(jobId)
    }

    fun deleteJob(jobId: String) {
        if (store.deleteJob(jobId)) {
            store.clearJobTempDir(jobId)
            refreshFromStore()
        }
    }

    private fun upsertJobFlow(job: JobRecord) {
        _jobsFlow.update { cur ->
            val list = cur.toMutableList()
            val idx = list.indexOfFirst { it.jobId == job.jobId }
            if (idx >= 0) list[idx] = job else list.add(0, job)
            list
        }
    }
}
