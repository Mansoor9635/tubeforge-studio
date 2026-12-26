package com.tubeforge.studio.engine

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.tubeforge.studio.TubeForgeApp
import com.tubeforge.studio.data.ConvertRequest
import com.tubeforge.studio.data.FormatOption
import com.tubeforge.studio.data.HealthStatus
import com.tubeforge.studio.data.LocalStorageStore
import com.tubeforge.studio.data.MediaCarouselItem
import com.tubeforge.studio.data.MediaDownloadRequest
import com.tubeforge.studio.data.MediaFileRecord
import com.tubeforge.studio.data.MediaProbeInfo
import com.tubeforge.studio.data.MediaSourceInfo
import com.tubeforge.studio.data.NON_CONVERTIBLE_EXTS
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.Year
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class LocalTubeForgeEngine(
    private val context: Context,
    val store: LocalStorageStore,
) {
    companion object {
        private const val PREFS_NAME = "tubeforge_engine_prefs"
        private const val KEY_LAST_YT_DLP_CHECK_MS = "yt_dlp_last_update_check_ms"
        private const val UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L
        private const val INSPECT_CACHE_TTL_MS = 10L * 60L * 1000L
        private const val INSPECT_CACHE_MAX_ENTRIES = 48
        private const val UI_THROTTLE_MS = 250L
        private const val PERSIST_THROTTLE_MS = 2000L
        private val TERMINAL_STATUSES = setOf("completed", "failed", "cancelled")
    }

    private val initMutex = Mutex()
    private val updateMutex = Mutex()
    private val autoUpdateAttempted = AtomicBoolean(false)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    val ffmpeg = LocalFfmpegEngine(context)

    private val oembedClient: OkHttpClient by lazy {
        (context.applicationContext as? com.tubeforge.studio.TubeForgeApp)?.sharedHttpClient
            ?: OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
    }

    private val daemon = PersistentYtDlpDaemon(context)

    private data class DirectFormatEntry(
        val ext: String,
        val height: Int?,
        val hasVideo: Boolean,
        val hasAudio: Boolean,
        val vcodec: String?,
        val acodec: String?,
        val url: String,
        val headers: Map<String, String>,
        val filesize: Long?,
        val protocol: String,
    )

    private val inspectCache = ConcurrentHashMap<String, Pair<Long, MediaSourceInfo>>()
    private val directFormatCache = ConcurrentHashMap<String, Pair<Long, List<DirectFormatEntry>>>()

    private fun perf(): DevicePerformanceProfile = DevicePerformanceProfile.get(context)

    @Volatile
    private var initialized = false

    private val cancelFlags = ConcurrentHashMap<String, AtomicBoolean>()
    private val pauseFlags = ConcurrentHashMap<String, AtomicBoolean>()
    private val activeProcesses = ConcurrentHashMap<String, Process>()
    private val activeYtDlpIds = ConcurrentHashMap<String, String>()

    private val speedRegex = Regex("""at\s+([\d.]+\s*[KMG]?i?B/s)""", RegexOption.IGNORE_CASE)

    suspend fun initialize(): HealthStatus = withContext(Dispatchers.IO) {
        initMutex.withLock {
            if (!initialized) {
                // Recover automatically if a prior first-launch extraction was interrupted mid-unzip
                val ffmpegPkgDir = File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg")
                val ffmpegLibDir = File(ffmpegPkgDir, "usr/lib")
                val hasCorruptLib = ffmpegLibDir.isDirectory && ffmpegLibDir.listFiles()
                    ?.any { it.isFile && it.name.startsWith("libav") && it.length() == 0L } == true
                if (hasCorruptLib) {
                    ffmpegPkgDir.deleteRecursively()
                }
                YoutubeDL.getInstance().init(context.applicationContext)
                FFmpeg.getInstance().init(context.applicationContext)
                store.clearTempDirs()
                initialized = true
                Log.i("TubeForgePerf", "Device tier=${perf().tier} ram=${perf().totalRamMb}MB cores=${perf().cpuCores} daemon=${perf().usePersistentPythonDaemon} conn=${perf().parallelRangeConnections}")
            }
        }
        getHealth()
    }

    suspend fun warmUpDaemon() {
        if (perf().usePersistentPythonDaemon) {
            val t0 = System.currentTimeMillis()
            daemon.warmUp()
            Log.i("TubeForgePerf", "Persistent Python daemon warmed in ${System.currentTimeMillis() - t0}ms")
        }
    }

    fun getHealth(): HealthStatus {
        val rawVer = runCatching {
            YoutubeDL.getInstance().versionName(context) ?: YoutubeDL.getInstance().version(context)
        }.getOrNull()
        val cleanVer = rawVer
            ?.trim()
            ?.replace(Regex("""^yt-dlp\s+""", RegexOption.IGNORE_CASE), "")
            ?.takeIf { it.isNotBlank() }
        val ffReady = ffmpeg.isAvailable()
        return HealthStatus(
            status = if (initialized && ffReady) "ok" else "degraded",
            ytDlpAvailable = initialized,
            ytDlpVersion = cleanVer ?: if (initialized) "bundled" else null,
            ffmpegAvailable = ffReady,
            ffmpegPath = if (ffReady) ffmpeg.ffmpegExecutable().absolutePath else null,
            profiles = ConversionProfiles.DESCRIPTORS,
        )
    }

    suspend fun updateYtDlp(): Pair<String, HealthStatus> = withContext(Dispatchers.IO) {
        initialize()
        updateMutex.withLock {
            val status = YoutubeDL.getInstance().updateYoutubeDL(context.applicationContext, YoutubeDL.UpdateChannel.STABLE)
            if (status == YoutubeDL.UpdateStatus.DONE || status == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE) {
                prefs.edit().putLong(KEY_LAST_YT_DLP_CHECK_MS, System.currentTimeMillis()).apply()
            }
            val label = when (status) {
                YoutubeDL.UpdateStatus.DONE -> {
                    inspectCache.clear()
                    directFormatCache.clear()
                    daemon.restart()
                    "yt-dlp updated to latest version"
                }
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "yt-dlp is already up to date"
                else -> "yt-dlp update check finished"
            }
            label to getHealth()
        }
    }

    private fun shouldAutoUpdateYtDlp(): Boolean {
        val currentVersion = getHealth().ytDlpVersion.orEmpty()
        val versionYear = Regex("""^(\d{4})\.""").find(currentVersion)?.groupValues?.get(1)?.toIntOrNull()
        val currentYear = Year.now().value
        if (versionYear != null && versionYear < currentYear) {
            return true
        }
        val lastCheckMs = prefs.getLong(KEY_LAST_YT_DLP_CHECK_MS, 0L)
        return System.currentTimeMillis() - lastCheckMs >= UPDATE_CHECK_INTERVAL_MS
    }

    /**
     * Silently updates stale bundled yt-dlp (e.g. 2025.11.12) in the background so YouTube
     * does not throttle downloads or waste time retrying outdated extractors.
     */
    suspend fun autoUpdateYtDlpIfNeeded(): HealthStatus? = withContext(Dispatchers.IO) {
        if (!autoUpdateAttempted.compareAndSet(false, true)) return@withContext null
        runCatching {
            initialize()
            if (!shouldAutoUpdateYtDlp()) return@withContext null
            updateMutex.withLock {
                if (!shouldAutoUpdateYtDlp()) return@withContext null
                val status = YoutubeDL.getInstance().updateYoutubeDL(context.applicationContext, YoutubeDL.UpdateChannel.STABLE)
                if (status == YoutubeDL.UpdateStatus.DONE || status == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE) {
                    prefs.edit().putLong(KEY_LAST_YT_DLP_CHECK_MS, System.currentTimeMillis()).apply()
                }
                if (status == YoutubeDL.UpdateStatus.DONE) {
                    inspectCache.clear()
                    directFormatCache.clear()
                    daemon.restart()
                    getHealth()
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun getCachedInspect(url: String): MediaSourceInfo? {
        val entry = inspectCache[url] ?: return null
        if (System.currentTimeMillis() - entry.first > INSPECT_CACHE_TTL_MS) {
            inspectCache.remove(url)
            return null
        }
        return entry.second
    }

    private fun putCachedInspect(url: String, info: MediaSourceInfo) {
        val now = System.currentTimeMillis()
        inspectCache.entries.removeIf { now - it.value.first > INSPECT_CACHE_TTL_MS }
        if (inspectCache.size >= INSPECT_CACHE_MAX_ENTRIES) {
            inspectCache.entries.minByOrNull { it.value.first }?.key?.let { inspectCache.remove(it) }
        }
        inspectCache[url] = now to info
    }

    private fun fetchYouTubeOembed(url: String): MediaSourceInfo? {
        return runCatching {
            val encoded = URLEncoder.encode(url, StandardCharsets.UTF_8.name())
            val req = Request.Builder()
                .url("https://www.youtube.com/oembed?url=$encoded&format=json")
                .get()
                .build()
            oembedClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@runCatching null
                val obj = json.parseToJsonElement(body).jsonObject
                val title = obj.str("title")?.takeIf { it.isNotBlank() } ?: return@runCatching null
                MediaSourceInfo(
                    videoId = "",
                    title = title,
                    uploader = obj.str("author_name"),
                    durationString = "Loading formats...",
                    thumbnail = obj.str("thumbnail_url"),
                    webpageUrl = url,
                    qualityChoices = listOf("best", "1080", "720", "480", "360"),
                    platform = "youtube",
                    mediaType = "video",
                    itemCount = 1,
                )
            }
        }.getOrNull()
    }

    fun pauseJob(jobId: String) {
        pauseFlags[jobId]?.set(true)
        activeYtDlpIds[jobId]?.let { ytdlpId ->
            runCatching { YoutubeDL.getInstance().destroyProcessById(ytdlpId) }
        }
        activeProcesses[jobId]?.let { proc ->
            if (proc.isAlive) proc.destroy()
        }
    }

    fun cancelJob(jobId: String) {
        cancelFlags[jobId]?.set(true)
        activeYtDlpIds[jobId]?.let { ytdlpId ->
            runCatching { YoutubeDL.getInstance().destroyProcessById(ytdlpId) }
        }
        activeProcesses[jobId]?.let { proc ->
            if (proc.isAlive) proc.destroy()
        }
    }

    suspend fun inspectMedia(
        rawUrl: String,
        onQuickPreview: ((MediaSourceInfo) -> Unit)? = null,
    ): MediaSourceInfo = withContext(Dispatchers.IO) {
        initialize()
        val (url, platform) = LocalValidators.validateMediaUrl(rawUrl)

        if (platform == "youtube") {
            getCachedInspect(url)?.let {
                Log.i("TubeForgePerf", "Inspect CACHE HIT in 0ms for $url")
                return@withContext it
            }
        }

        val inspectStartMs = System.currentTimeMillis()
        val fullFinished = AtomicBoolean(false)
        val parsed = coroutineScope {
            val previewJob = if (platform == "youtube" && onQuickPreview != null) {
                async(Dispatchers.IO) {
                    val preview = fetchYouTubeOembed(url)
                    if (preview != null && !fullFinished.get()) {
                        onQuickPreview(preview)
                    }
                }
            } else {
                null
            }

            try {
                // Fast path: warm persistent Python yt-dlp worker (skips 4-7s cold zipimport!)
                var daemonObj: JsonObject? = null
                if (perf().usePersistentPythonDaemon) {
                    val dRes = daemon.inspect(url, platform)
                    if (dRes != null) {
                        if (dRes.isSuccess) {
                            daemonObj = dRes.getOrNull()
                            Log.i("TubeForgePerf", "Inspect WARM_DAEMON succeeded in ${System.currentTimeMillis() - inspectStartMs}ms")
                        } else {
                            val errMsg = dRes.exceptionOrNull()?.message.orEmpty()
                            val lower = errMsg.lowercase()
                            if (platform == "instagram" && ("no video" in lower || "unable to extract" in lower || "unsupported url" in lower)) {
                                val tags = LocalInstagramHelper.fetchPublicOgInfo(url)
                                return@coroutineScope LocalInstagramHelper.buildInfoFromOg(url, tags)
                            }
                            if (platform == "facebook" && ("no video" in lower || "unable to extract" in lower || "unsupported url" in lower || "cannot parse" in lower)) {
                                val tags = LocalFacebookHelper.fetchPublicOgInfo(url)
                                return@coroutineScope LocalFacebookHelper.buildInfoFromOg(url, tags)
                            }
                        }
                    }
                }

                val root = daemonObj ?: run {
                    // Fallback: cold YoutubeDL.execute WITH explicit --cache-dir (never --no-cache-dir!)
                    val request = YoutubeDLRequest(url).apply {
                        addOption("--cache-dir", daemon.cacheDir.absolutePath)
                        addOption("--dump-single-json")
                        addOption("--no-warnings")
                        addOption("--no-check-formats")
                        addOption("--skip-download")
                        addOption("--socket-timeout", "12")
                        addOption("--extractor-retries", "2")
                        if (platform == "youtube" || platform == "web") {
                            addOption("--no-playlist")
                            if (platform == "youtube") {
                                addOption("--extractor-args", "youtube:skip=translated_subs")
                            }
                        }
                    }

                    val response = try {
                        YoutubeDL.getInstance().execute(request)
                    } catch (exc: Exception) {
                        val msg = exc.message.orEmpty()
                        if (platform == "instagram") {
                            val lower = msg.lowercase()
                            if ("no video" in lower || "unable to extract" in lower || "unsupported url" in lower) {
                                val tags = LocalInstagramHelper.fetchPublicOgInfo(url)
                                return@coroutineScope LocalInstagramHelper.buildInfoFromOg(url, tags)
                            }
                            throw IllegalArgumentException(LocalInstagramHelper.normalizeFriendlyError(msg))
                        }
                        if (platform == "facebook") {
                            val lower = msg.lowercase()
                            if ("no video" in lower || "unable to extract" in lower || "unsupported url" in lower || "cannot parse" in lower) {
                                val tags = LocalFacebookHelper.fetchPublicOgInfo(url)
                                return@coroutineScope LocalFacebookHelper.buildInfoFromOg(url, tags)
                            }
                            throw IllegalArgumentException(LocalFacebookHelper.normalizeFriendlyError(msg))
                        }
                        throw IOException("Could not inspect URL: $msg")
                    }

                    val rawJson = response.out.lineSequence().lastOrNull { it.trimStart().startsWith("{") }?.trim()
                    if (rawJson.isNullOrBlank()) {
                        if (platform == "instagram") {
                            val tags = LocalInstagramHelper.fetchPublicOgInfo(url)
                            return@coroutineScope LocalInstagramHelper.buildInfoFromOg(url, tags)
                        }
                        if (platform == "facebook") {
                            val tags = LocalFacebookHelper.fetchPublicOgInfo(url)
                            return@coroutineScope LocalFacebookHelper.buildInfoFromOg(url, tags)
                        }
                        throw IOException("Unable to extract video information from the provided URL.")
                    }
                    Log.i("TubeForgePerf", "Inspect COLD_YTDLP succeeded in ${System.currentTimeMillis() - inspectStartMs}ms")
                    json.parseToJsonElement(rawJson).jsonObject
                }

                // Cache direct HTTPS format URLs in memory for instant Kotlin/OkHttp parallel download
                cacheDirectFormats(url, root)

                when (platform) {
                    "instagram" -> parseInstagramInfo(url, root)
                    "facebook" -> parseInstagramInfo(url, root).copy(platform = "facebook")
                    "web" -> parseYouTubeInfo(url, root).copy(platform = "web")
                    else -> parseYouTubeInfo(url, root)
                }
            } finally {
                fullFinished.set(true)
                previewJob?.cancel()
            }
        }

        if (platform == "youtube") {
            putCachedInspect(url, parsed)
        }
        parsed
    }

    private fun cacheDirectFormats(url: String, root: JsonObject) {
        val raw = root["formats"]?.jsonArrayOrNull() ?: return
        val list = mutableListOf<DirectFormatEntry>()
        for (elem in raw) {
            val f = elem as? JsonObject ?: continue
            val directUrl = f.str("url")?.takeIf { it.startsWith("https://") } ?: continue
            val proto = f.str("protocol").orEmpty().lowercase()
            if ("m3u8" in proto || "dash" in proto || "mpd" in proto) continue
            val vcodec = f.str("vcodec")
            val acodec = f.str("acodec")
            val hasV = !vcodec.isNullOrBlank() && vcodec != "none"
            val hasA = !acodec.isNullOrBlank() && acodec != "none"
            if (!hasV && !hasA) continue
            val headersObj = f["http_headers"] as? JsonObject
            val headers = buildMap {
                headersObj?.forEach { (k, v) ->
                    v.jsonPrimitive.contentOrNull?.let { put(k, it) }
                }
            }
            list.add(
                DirectFormatEntry(
                    ext = f.str("ext").orEmpty().lowercase(),
                    height = f.int("height"),
                    hasVideo = hasV,
                    hasAudio = hasA,
                    vcodec = if (vcodec == "none") null else vcodec,
                    acodec = if (acodec == "none") null else acodec,
                    url = directUrl,
                    headers = headers,
                    filesize = f.long("filesize") ?: f.long("filesize_approx"),
                    protocol = proto,
                )
            )
        }
        if (list.isNotEmpty()) {
            val now = System.currentTimeMillis()
            directFormatCache.entries.removeIf { now - it.value.first > INSPECT_CACHE_TTL_MS }
            directFormatCache[url] = now to list
        }
    }

    private suspend fun tryFastOkHttpDownload(
        url: String,
        req: MediaDownloadRequest,
        jobTmp: File,
        dlWeight: Double,
        cancelFlag: AtomicBoolean,
        pauseFlag: AtomicBoolean,
        onProgress: (pct: Double, speed: String?, eta: String?) -> Unit,
    ): Boolean {
        val cached = directFormatCache[url] ?: return false
        if (System.currentTimeMillis() - cached.first > INSPECT_CACHE_TTL_MS) {
            directFormatCache.remove(url)
            return false
        }
        val fmts = cached.second
        val targetH = if (req.quality in setOf("best", "original")) Int.MAX_VALUE else (req.quality.toIntOrNull() ?: Int.MAX_VALUE)
        val p = perf()
        val dlStartMs = System.currentTimeMillis()

        val formatSpeed: (Double) -> String = { bps ->
            if (bps >= 1024.0 * 1024.0) "%.1f MB/s".format(bps / (1024.0 * 1024.0))
            else "%.0f KB/s".format(bps / 1024.0)
        }

        if (req.mode == "audio") {
            val audio = fmts.filter { !it.hasVideo && it.hasAudio }
                .sortedWith(compareByDescending<DirectFormatEntry> { if (it.ext == "m4a") 1 else 0 }.thenByDescending { it.filesize ?: 0L })
                .firstOrNull() ?: return false
            val out = File(jobTmp, "source.${audio.ext.ifBlank { "m4a" }}")
            val ok = FastChunkedDownloader.downloadParallel(
                client = oembedClient,
                stream = FastChunkedDownloader.DirectStream(audio.url, audio.ext, audio.headers, audio.filesize),
                destFile = out,
                connections = p.parallelRangeConnections,
                bufferBytes = p.ioBufferBytes,
                cancelFlag = cancelFlag,
                pauseFlag = pauseFlag,
            ) { done, total ->
                val elapsed = ((System.currentTimeMillis() - dlStartMs) / 1000.0).coerceAtLeast(0.2)
                val bps = done / elapsed
                val eta = if (total > done && bps > 0) LocalValidators.formatDuration((total - done) / bps) else null
                val pct = if (total > 0) (done.toDouble() / total * 100.0 * dlWeight).coerceIn(5.0, 96.0) else 10.0
                onProgress(kotlin.math.round(pct * 10.0) / 10.0, formatSpeed(bps), eta)
            }
            if (ok) Log.i("TubeForgePerf", "OKHTTP_PARALLEL audio done in ${System.currentTimeMillis() - dlStartMs}ms (${out.length() / 1024} KB)")
            return ok
        }

        // Video: prefer progressive file matching container, else parallel DASH video + audio + instant FFmpeg copy remux!
        val bestProg = fmts.filter { it.hasVideo && it.hasAudio && (it.height ?: 0) <= targetH && it.ext == req.targetFormat }
            .maxByOrNull { it.height ?: 0 }
        val bestVid = fmts.filter { it.hasVideo && !it.hasAudio && (it.height ?: 0) <= targetH }
            .sortedWith(
                compareByDescending<DirectFormatEntry> { it.height ?: 0 }
                    .thenByDescending { if (it.vcodec?.startsWith("avc1") == true && it.ext == "mp4") 1 else 0 }
                    .thenByDescending { if (it.ext == "mp4") 1 else 0 }
            ).firstOrNull()
        val bestAud = fmts.filter { !it.hasVideo && it.hasAudio }
            .sortedWith(compareByDescending<DirectFormatEntry> { if (it.ext == "m4a") 1 else 0 }.thenByDescending { it.filesize ?: 0L })
            .firstOrNull()

        if (bestVid != null && bestAud != null && (bestProg == null || (bestVid.height ?: 0) > (bestProg.height ?: 0))) {
            Log.i("TubeForgePerf", "OKHTTP_PARALLEL DASH start v=${bestVid.height}p/${bestVid.ext}/${bestVid.filesize ?: -1}B a=${bestAud.ext}/${bestAud.filesize ?: -1}B conn=${p.parallelRangeConnections}")
            val vFile = File(jobTmp, "fast_v.${bestVid.ext.ifBlank { "mp4" }}")
            val aFile = File(jobTmp, "fast_a.${bestAud.ext.ifBlank { "m4a" }}")
            val vDone = java.util.concurrent.atomic.AtomicLong(0L)
            val aDone = java.util.concurrent.atomic.AtomicLong(0L)
            val vTot = java.util.concurrent.atomic.AtomicLong(bestVid.filesize ?: 0L)
            val aTot = java.util.concurrent.atomic.AtomicLong(bestAud.filesize ?: 0L)

            fun emitCombined() {
                val done = vDone.get() + aDone.get()
                val total = vTot.get() + aTot.get()
                val elapsed = ((System.currentTimeMillis() - dlStartMs) / 1000.0).coerceAtLeast(0.2)
                val bps = done / elapsed
                val eta = if (total > done && bps > 0) LocalValidators.formatDuration((total - done) / bps) else null
                val pct = if (total > 0) (done.toDouble() / total * 100.0 * dlWeight).coerceIn(5.0, 94.0) else 15.0
                onProgress(kotlin.math.round(pct * 10.0) / 10.0, formatSpeed(bps), eta)
            }

            val vPerTrack = (p.parallelRangeConnections - 2).coerceAtLeast(2)
            val bothOk = coroutineScope {
                val dv = async(Dispatchers.IO) {
                    FastChunkedDownloader.downloadParallel(
                        client = oembedClient,
                        stream = FastChunkedDownloader.DirectStream(bestVid.url, bestVid.ext, bestVid.headers, bestVid.filesize),
                        destFile = vFile,
                        connections = vPerTrack,
                        bufferBytes = p.ioBufferBytes,
                        cancelFlag = cancelFlag,
                        pauseFlag = pauseFlag,
                    ) { d, t -> vDone.set(d); if (t > 0) vTot.set(t); emitCombined() }
                }
                val da = async(Dispatchers.IO) {
                    FastChunkedDownloader.downloadParallel(
                        client = oembedClient,
                        stream = FastChunkedDownloader.DirectStream(bestAud.url, bestAud.ext, bestAud.headers, bestAud.filesize),
                        destFile = aFile,
                        connections = 2,
                        bufferBytes = p.ioBufferBytes,
                        cancelFlag = cancelFlag,
                        pauseFlag = pauseFlag,
                    ) { d, t -> aDone.set(d); if (t > 0) aTot.set(t); emitCombined() }
                }
                dv.await() && da.await()
            }
            if (!bothOk) {
                Log.w("TubeForgePerf", "OKHTTP_PARALLEL DASH track download returned false (cancelled=${cancelFlag.get()} paused=${pauseFlag.get()})")
                if (!pauseFlag.get()) { vFile.delete(); aFile.delete() }
                return false
            }
            val tracksMs = System.currentTimeMillis() - dlStartMs
            val outExt = if (req.targetFormat in setOf("mp4", "mkv", "webm")) req.targetFormat else "mkv"
            val remuxOut = File(jobTmp, "source.$outExt")
            val remuxCmd = buildList {
                add(ffmpeg.ffmpegExecutable().absolutePath)
                add("-hide_banner"); add("-loglevel"); add("error")
                add("-i"); add(vFile.absolutePath)
                add("-i"); add(aFile.absolutePath)
                add("-c"); add("copy")
                if (outExt == "mp4") { add("-movflags"); add("+faststart") }
                add("-y"); add(remuxOut.absolutePath)
            }
            val remuxStartMs = System.currentTimeMillis()
            var remuxErr = ""
            val remuxOk = runCatching {
                val pb = ProcessBuilder(remuxCmd)
                val env = pb.environment()
                env["LD_LIBRARY_PATH"] = ffmpeg.buildLibraryPath()
                env["HOME"] = context.filesDir.absolutePath
                env["TMPDIR"] = context.cacheDir.absolutePath
                pb.redirectErrorStream(true)
                val proc = pb.start()
                remuxErr = proc.inputStream.bufferedReader().readText().trim()
                proc.waitFor() == 0 && remuxOut.isFile && remuxOut.length() > 0L
            }.getOrElse {
                remuxErr = it.message.orEmpty()
                false
            }
            vFile.delete(); aFile.delete()
            if (remuxOk) {
                Log.i("TubeForgePerf", "OKHTTP_PARALLEL DASH+remux done in ${System.currentTimeMillis() - dlStartMs}ms (tracks=${tracksMs}ms remux=${System.currentTimeMillis() - remuxStartMs}ms size=${remuxOut.length() / 1024}KB)")
                return true
            }
            Log.w("TubeForgePerf", "OKHTTP_PARALLEL remux failed: $remuxErr")
            remuxOut.delete()
            return false
        }

        if (bestProg != null) {
            val out = File(jobTmp, "source.${bestProg.ext.ifBlank { "mp4" }}")
            val ok = FastChunkedDownloader.downloadParallel(
                client = oembedClient,
                stream = FastChunkedDownloader.DirectStream(bestProg.url, bestProg.ext, bestProg.headers, bestProg.filesize),
                destFile = out,
                connections = p.parallelRangeConnections,
                bufferBytes = p.ioBufferBytes,
                cancelFlag = cancelFlag,
                pauseFlag = pauseFlag,
            ) { done, total ->
                val elapsed = ((System.currentTimeMillis() - dlStartMs) / 1000.0).coerceAtLeast(0.2)
                val bps = done / elapsed
                val eta = if (total > done && bps > 0) LocalValidators.formatDuration((total - done) / bps) else null
                val pct = if (total > 0) (done.toDouble() / total * 100.0 * dlWeight).coerceIn(5.0, 96.0) else 10.0
                onProgress(kotlin.math.round(pct * 10.0) / 10.0, formatSpeed(bps), eta)
            }
            if (ok) Log.i("TubeForgePerf", "OKHTTP_PARALLEL progressive done in ${System.currentTimeMillis() - dlStartMs}ms (${out.length() / 1024} KB)")
            return ok
        }
        return false
    }

    private fun parseYouTubeInfo(url: String, info: JsonObject): MediaSourceInfo {
        val rawFormats = info["formats"]?.jsonArrayOrNull() ?: JsonArray(emptyList())
        val heightsSeen = mutableSetOf<Int>()
        val selectedFormats = mutableListOf<FormatOption>()

        for (elem in rawFormats) {
            val fmt = elem as? JsonObject ?: continue
            val vcodec = fmt.str("vcodec")
            val acodec = fmt.str("acodec")
            val hasVideo = !vcodec.isNullOrBlank() && vcodec != "none"
            val hasAudio = !acodec.isNullOrBlank() && acodec != "none"
            val height = fmt.int("height")
            if (hasVideo && height != null && height >= 144) heightsSeen.add(height)
            if (!hasVideo && !hasAudio) continue
            val ext = fmt.str("ext").orEmpty()
            if (ext == "mhtml") continue
            val filesize = fmt.long("filesize") ?: fmt.long("filesize_approx")
            val fps = fmt.dbl("fps")
            val label = when {
                hasVideo && height != null -> "${height}p${if (fps != null) " ${fps.toInt()}fps" else ""} (${ext.uppercase()})"
                hasAudio && !hasVideo -> fmt.dbl("abr")?.let { "Audio ${it.toInt()}kbps (${ext.uppercase()})" } ?: "Audio (${ext.uppercase()})"
                else -> fmt.str("format_note") ?: ext.uppercase()
            }
            selectedFormats.add(
                FormatOption(
                    formatId = fmt.str("format_id").orEmpty(),
                    label = label,
                    ext = ext,
                    height = height,
                    fps = fps,
                    filesize = filesize,
                    hasVideo = hasVideo,
                    hasAudio = hasAudio,
                    vcodec = if (vcodec == "none") null else vcodec,
                    acodec = if (acodec == "none") null else acodec,
                )
            )
        }

        val standardTiers = listOf(2160, 1440, 1080, 720, 480, 360)
        val available = standardTiers.filter { tier -> heightsSeen.any { it >= tier } }.map { it.toString() }
        val qualityChoices = if (available.isNotEmpty()) listOf("best") + available else listOf("best", "1080", "720", "480", "360")
        val duration = info.dbl("duration")
        var desc = info.str("description").orEmpty()
        if (desc.length > 320) desc = desc.take(317).trimEnd() + "..."

        selectedFormats.sortWith(
            compareByDescending<FormatOption> { if (it.hasVideo) 1 else 0 }
                .thenByDescending { it.height ?: 0 }
                .thenByDescending { it.filesize ?: 0L }
        )

        return MediaSourceInfo(
            videoId = info.str("id").orEmpty(),
            title = info.str("title") ?: "Untitled Video",
            uploader = info.str("uploader") ?: info.str("channel"),
            duration = duration,
            durationString = LocalValidators.formatDuration(duration) ?: info.str("duration_string"),
            viewCount = info.long("view_count"),
            uploadDate = info.str("upload_date"),
            thumbnail = info.str("thumbnail"),
            webpageUrl = info.str("webpage_url") ?: url,
            description = desc.ifBlank { null },
            qualityChoices = qualityChoices,
            formats = selectedFormats.take(24),
            platform = "youtube",
            mediaType = "video",
            itemCount = 1,
        )
    }

    private fun entryIsVideo(entry: JsonObject): Boolean {
        val vcodec = entry.str("vcodec")
        if (!vcodec.isNullOrBlank() && vcodec != "none") return true
        val ext = entry.str("ext").orEmpty().lowercase()
        if (ext in setOf("mp4", "mov", "webm", "mkv")) return true
        val formats = entry["formats"]?.jsonArrayOrNull() ?: return false
        return formats.any { elem ->
            val f = elem as? JsonObject ?: return@any false
            val vc = f.str("vcodec")
            !vc.isNullOrBlank() && vc != "none"
        }
    }

    private fun parseInstagramInfo(url: String, info: JsonObject): MediaSourceInfo {
        val entries = info["entries"]?.jsonArrayOrNull()?.mapNotNull { it as? JsonObject }.orEmpty()
        if (entries.size > 1) {
            val heightsSeen = mutableSetOf<Int>()
            val items = entries.mapIndexed { idx, entry ->
                val isVid = entryIsVideo(entry)
                val h = entry.int("height")
                if (h != null && h >= 144) heightsSeen.add(h)
                MediaCarouselItem(
                    index = idx + 1,
                    kind = if (isVid) "video" else "image",
                    thumbnail = entry.str("thumbnail"),
                    width = entry.int("width"),
                    height = h,
                    duration = entry.dbl("duration"),
                )
            }
            val available = listOf(1080, 720, 480, 360).filter { t -> heightsSeen.any { it >= t } }.map { it.toString() }
            var desc = info.str("description").orEmpty()
            if (desc.length > 320) desc = desc.take(317).trimEnd() + "..."
            return MediaSourceInfo(
                videoId = info.str("id") ?: LocalInstagramHelper.extractShortcode(url),
                title = info.str("title") ?: "Instagram Carousel (${entries.size} items)",
                uploader = info.str("uploader") ?: info.str("channel"),
                durationString = "${entries.size} items",
                viewCount = info.long("view_count") ?: info.long("like_count"),
                thumbnail = items.firstOrNull()?.thumbnail ?: info.str("thumbnail"),
                webpageUrl = info.str("webpage_url") ?: url,
                description = desc.ifBlank { null },
                qualityChoices = if (available.isNotEmpty()) listOf("best") + available else listOf("best"),
                formats = listOf(
                    FormatOption(
                        formatId = "carousel_zip",
                        label = "All ${entries.size} Slides (ZIP)",
                        ext = "zip",
                        hasVideo = items.any { it.kind == "video" },
                        hasAudio = items.any { it.kind == "video" },
                    )
                ),
                platform = "instagram",
                mediaType = "carousel",
                itemCount = entries.size,
                items = items,
            )
        }

        val single = entries.firstOrNull() ?: info
        val isVid = entryIsVideo(single)
        val rawFormats = single["formats"]?.jsonArrayOrNull() ?: JsonArray(emptyList())
        val heightsSeen = mutableSetOf<Int>()
        val selectedFormats = mutableListOf<FormatOption>()
        for (elem in rawFormats) {
            val fmt = elem as? JsonObject ?: continue
            val vc = fmt.str("vcodec")
            val ac = fmt.str("acodec")
            val hasV = !vc.isNullOrBlank() && vc != "none"
            val hasA = !ac.isNullOrBlank() && ac != "none"
            val h = fmt.int("height")
            if (hasV && h != null && h >= 144) heightsSeen.add(h)
            val ext = fmt.str("ext").orEmpty()
            if (ext.isBlank() || ext == "mhtml") continue
            selectedFormats.add(
                FormatOption(
                    formatId = fmt.str("format_id").orEmpty(),
                    label = if (hasV && h != null) "${h}p (${ext.uppercase()})" else "Media (${ext.uppercase()})",
                    ext = ext,
                    height = h,
                    fps = fmt.dbl("fps"),
                    filesize = fmt.long("filesize"),
                    hasVideo = hasV,
                    hasAudio = hasA,
                    vcodec = if (vc == "none") null else vc,
                    acodec = if (ac == "none") null else ac,
                )
            )
        }
        val available = listOf(1080, 720, 480, 360).filter { t -> heightsSeen.any { it >= t } }.map { it.toString() }
        val duration = single.dbl("duration")
        var desc = single.str("description") ?: info.str("description").orEmpty()
        if (desc.length > 320) desc = desc.take(317).trimEnd() + "..."
        val thumb = single.str("thumbnail") ?: info.str("thumbnail")

        return MediaSourceInfo(
            videoId = single.str("id") ?: LocalInstagramHelper.extractShortcode(url),
            title = single.str("title") ?: info.str("title") ?: "Instagram Post ${LocalInstagramHelper.extractShortcode(url)}",
            uploader = single.str("uploader") ?: info.str("uploader") ?: info.str("channel"),
            duration = duration,
            durationString = LocalValidators.formatDuration(duration) ?: single.str("duration_string"),
            viewCount = single.long("view_count") ?: single.long("like_count"),
            thumbnail = thumb,
            webpageUrl = info.str("webpage_url") ?: url,
            description = desc.ifBlank { null },
            qualityChoices = if (available.isNotEmpty()) listOf("best") + available else listOf("best"),
            formats = selectedFormats.take(16),
            platform = "instagram",
            mediaType = if (isVid) "video" else "image",
            itemCount = 1,
            items = listOf(
                MediaCarouselItem(
                    index = 1,
                    kind = if (isVid) "video" else "image",
                    thumbnail = thumb,
                    width = single.int("width"),
                    height = single.int("height"),
                    duration = duration,
                )
            ),
        )
    }

    suspend fun runDownloadJob(
        jobId: String,
        req: MediaDownloadRequest,
        platform: String,
        titleHint: String?,
        thumbnailHint: String?,
        resumeFromPart: Boolean = false,
        onUpdate: (com.tubeforge.studio.data.JobRecord) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val cancelFlag = AtomicBoolean(false)
        val pauseFlag = AtomicBoolean(false)
        cancelFlags[jobId] = cancelFlag
        pauseFlags[jobId] = pauseFlag

        val throttleLock = Any()
        var lastStatus = ""
        var lastUiEmitMs = 0L
        var lastPersistMs = 0L

        fun updateJob(
            status: String,
            stageLabel: String,
            progress: Double,
            title: String? = null,
            speed: String? = null,
            eta: String? = null,
            error: String? = null,
            thumbnail: String? = null,
            targetFormat: String? = null,
            outputFileId: String? = null,
            outputFilename: String? = null,
            outputSizeBytes: Long? = null,
        ) {
            val nowMs = System.currentTimeMillis()
            val shouldEmit: Boolean
            val shouldPersist: Boolean
            synchronized(throttleLock) {
                val isCritical = status != lastStatus
                    || status in TERMINAL_STATUSES
                    || outputFileId != null
                    || error != null
                    || title != null
                    || thumbnail != null
                shouldEmit = isCritical || (nowMs - lastUiEmitMs >= UI_THROTTLE_MS)
                shouldPersist = isCritical || (nowMs - lastPersistMs >= PERSIST_THROTTLE_MS)
                if (!shouldEmit && !shouldPersist) return
                lastStatus = status
                if (shouldEmit) lastUiEmitMs = nowMs
                if (shouldPersist) lastPersistMs = nowMs
            }

            val prev = store.getJob(jobId) ?: return
            val next = prev.copy(
                status = status,
                title = title ?: prev.title,
                stageLabel = stageLabel,
                progress = progress,
                speed = speed,
                eta = eta,
                error = error,
                thumbnail = thumbnail ?: prev.thumbnail,
                targetFormat = targetFormat ?: prev.targetFormat,
                outputFileId = outputFileId ?: prev.outputFileId,
                outputFilename = outputFilename ?: prev.outputFilename,
                outputSizeBytes = outputSizeBytes ?: prev.outputSizeBytes,
                updatedAt = Instant.now().toString(),
            )
            store.upsertJob(next, persist = shouldPersist)
            if (shouldEmit) {
                onUpdate(next)
            }
        }

        val jobTmp = store.jobTempDir(jobId)
        if (!resumeFromPart) {
            jobTmp.listFiles()?.forEach { it.deleteRecursively() }
        }
        var shouldPreserveTemp = false

        try {
            initialize()
            val (startSec, endSec) = LocalValidators.validateTrimRange(req.startTime, req.endTime)
            val isInstagram = platform == "instagram"
            val isFacebook = platform == "facebook"
            val isWeb = platform == "web"
            val isMeta = isInstagram || isFacebook
            val platName = when {
                isInstagram -> "Instagram"
                isFacebook -> "Facebook"
                isWeb -> "Web"
                else -> "YouTube"
            }
            var resolvedTitle = titleHint?.takeIf { it.isNotBlank() }
                ?: when {
                    isInstagram -> "Instagram Post ${LocalInstagramHelper.extractShortcode(req.url)}"
                    isFacebook -> "Facebook Media ${LocalFacebookHelper.extractFbId(req.url)}"
                    isWeb -> "Web media"
                    else -> "YouTube Media"
                }
            var resolvedThumb = thumbnailHint

            val isOriginal = req.targetFormat == "original"
            val profile = if (!isOriginal) ConversionProfiles.ALL[req.targetFormat] else null
            if (!isOriginal && profile == null) {
                throw IllegalArgumentException("Unsupported output format: ${req.targetFormat}")
            }
            if (req.mode == "audio" && profile?.kind != "audio") {
                throw IllegalArgumentException("Audio mode requires an audio format (mp3, m4a, wav, flac, ogg, opus).")
            }

            val needsPostConvert = !isOriginal && (
                req.mode == "audio"
                    || req.reencodeForCompatibility
                    || startSec != null
                    || endSec != null
                    || req.targetFormat !in setOf("mp4", "mkv", "webm")
                )
            val dlWeight = if (needsPostConvert) 0.62 else 0.96

            updateJob("inspecting", "Preparing $platName download...", 3.0, title = resolvedTitle, thumbnail = resolvedThumb)

            // Avoid spawning a duplicate Python yt-dlp inspect process before download:
            // reuse in-memory inspect cache first, else use fast YouTube oEmbed (~0.5s HTTP)
            if (titleHint.isNullOrBlank()) {
                val cached = if (!isMeta) getCachedInspect(req.url) else null
                if (cached != null) {
                    if (cached.title.isNotBlank()) resolvedTitle = cached.title
                    if (!cached.thumbnail.isNullOrBlank()) resolvedThumb = cached.thumbnail
                } else if (!isMeta && !isWeb) {
                    fetchYouTubeOembed(req.url)?.let { meta ->
                        if (meta.title.isNotBlank()) resolvedTitle = meta.title
                        if (!meta.thumbnail.isNullOrBlank()) resolvedThumb = meta.thumbnail
                    }
                }
            }
            if (cancelFlag.get()) throw InterruptedException("Download cancelled by user.")

            val ytdlpProcessId = "yt_$jobId"
            activeYtDlpIds[jobId] = ytdlpProcessId

            val heightFilter = if (req.quality in setOf("best", "original")) "" else "[height<=${req.quality.toInt()}]"
            val formatSelector = when {
                req.mode == "audio" -> "bestaudio/best"
                !isMeta && req.targetFormat == "mp4" && !needsPostConvert ->
                    "bestvideo${heightFilter}[vcodec^=avc1][ext=mp4]+bestaudio[ext=m4a]/" +
                        "bestvideo${heightFilter}[ext=mp4]+bestaudio[ext=m4a]/" +
                        "bestvideo${heightFilter}+bestaudio/best${heightFilter}/best"
                else -> "bestvideo${heightFilter}+bestaudio/best${heightFilter}/best"
            }

            val p = perf()
            fun buildDownloadRequest(): YoutubeDLRequest = YoutubeDLRequest(req.url).apply {
                addOption("--cache-dir", daemon.cacheDir.absolutePath)
                addOption("--no-warnings")
                addOption("--no-check-formats")
                addOption("--continue")
                addOption("--buffer-size", p.ytDlpBufferArg)
                addOption("--socket-timeout", "12")
                addOption("--extractor-retries", "3")
                addOption("--no-mtime")
                addOption("-f", formatSelector)
                if (isMeta) {
                    addOption("-N", if (isFacebook) p.ytDlpConcurrentFragments.coerceAtMost(8).toString() else p.ytDlpConcurrentFragments.coerceAtMost(6).toString())
                    addOption("--retries", "6")
                    addOption("--fragment-retries", "6")
                    addOption("-o", File(jobTmp, "slide_%(autonumber)02d.%(ext)s").absolutePath)
                } else if (isWeb) {
                    addOption("--no-playlist")
                    addOption("-N", p.ytDlpConcurrentFragments.coerceAtMost(8).toString())
                    addOption("--retries", "6")
                    addOption("--fragment-retries", "6")
                    addOption("-o", File(jobTmp, "source.%(ext)s").absolutePath)
                    if (!needsPostConvert && req.targetFormat in setOf("mp4", "mkv", "webm")) {
                        addOption("--merge-output-format", req.targetFormat)
                    }
                } else {
                    addOption("--no-playlist")
                    addOption("-N", p.ytDlpConcurrentFragments.toString())
                    addOption("--retries", "10")
                    addOption("--fragment-retries", "10")
                    addOption("--extractor-args", "youtube:skip=translated_subs")
                    addOption("-o", File(jobTmp, "source.%(ext)s").absolutePath)
                    if (!needsPostConvert && req.targetFormat in setOf("mp4", "mkv", "webm")) {
                        addOption("--merge-output-format", req.targetFormat)
                    } else if (req.mode != "audio") {
                        addOption("--merge-output-format", "mkv")
                    }
                }
            }

            updateJob("downloading", "Downloading: $resolvedTitle", 5.0, title = resolvedTitle, thumbnail = resolvedThumb)

            // Insane-speed path: Kotlin/OkHttp parallel multi-connection HTTP Range pull using
            // cached direct CDN URLs + instant FFmpeg copy remux (bypasses Python GIL & cold spawn!).
            val fastSucceeded = if (!isMeta && !isOriginal) {
                tryFastOkHttpDownload(
                    url = req.url,
                    req = req,
                    jobTmp = jobTmp,
                    dlWeight = dlWeight,
                    cancelFlag = cancelFlag,
                    pauseFlag = pauseFlag,
                ) { pct, spd, eta ->
                    updateJob(
                        status = "downloading",
                        stageLabel = if (isWeb) "Downloading" else "Downloading: $resolvedTitle",
                        progress = pct,
                        speed = spd,
                        eta = eta,
                    )
                }
            } else {
                false
            }
            if (pauseFlag.get()) {
                shouldPreserveTemp = true
                throw InterruptedException("Download paused.")
            }
            if (cancelFlag.get()) {
                throw InterruptedException("Download cancelled by user.")
            }

            var usedOgFallback = false
            if (!fastSucceeded) {
                // Clean any orphaned OkHttp parallel/DASH staging files before yt-dlp runs so
                // resumed/fallback jobs can never mistake leftover fragments for a carousel ZIP.
                jobTmp.listFiles()?.forEach { f ->
                    if (f.isFile && (f.name.startsWith("fast_v.") || f.name.startsWith("fast_a.") || ".seg" in f.name)) {
                        f.delete()
                    }
                }
                try {
                var attempt = 0
                while (true) {
                    try {
                        YoutubeDL.getInstance().execute(buildDownloadRequest(), ytdlpProcessId) { progress, etaInSeconds, line ->
                            if (cancelFlag.get() || pauseFlag.get()) {
                                runCatching { YoutubeDL.getInstance().destroyProcessById(ytdlpProcessId) }
                                return@execute
                            }
                            val speed = speedRegex.find(line)?.groupValues?.get(1)
                            val pct = if (progress >= 0f) {
                                (progress.toDouble() * dlWeight).coerceIn(5.0, 96.0)
                            } else {
                                store.getJob(jobId)?.progress ?: 5.0
                            }
                            val etaStr = if (etaInSeconds >= 0L) LocalValidators.formatDuration(etaInSeconds.toDouble()) else null
                            updateJob(
                                status = "downloading",
                                stageLabel = if (isWeb) "Downloading" else "Downloading: $resolvedTitle",
                                progress = kotlin.math.round(pct * 10.0) / 10.0,
                                speed = speed,
                                eta = etaStr,
                            )
                        }
                        if (pauseFlag.get()) {
                            shouldPreserveTemp = true
                            throw InterruptedException("Download paused.")
                        }
                        if (cancelFlag.get()) {
                            throw InterruptedException("Download cancelled by user.")
                        }
                        break
                    } catch (exc: YoutubeDL.CanceledException) {
                        if (pauseFlag.get()) {
                            shouldPreserveTemp = true
                            throw InterruptedException("Download paused.")
                        }
                        throw InterruptedException("Download cancelled by user.")
                    } catch (exc: Exception) {
                        if (pauseFlag.get()) {
                            shouldPreserveTemp = true
                            throw InterruptedException("Download paused.")
                        }
                        if (cancelFlag.get()) throw InterruptedException("Download cancelled by user.")
                        val msg = exc.message.orEmpty()
                        val lower = msg.lowercase()
                        if (isInstagram) {
                            if ("no video" in lower || "unable to extract" in lower || "unsupported url" in lower) {
                                usedOgFallback = true
                                break
                            }
                            throw IllegalArgumentException(LocalInstagramHelper.normalizeFriendlyError(msg))
                        }
                        if (isFacebook) {
                            if ("no video" in lower || "unable to extract" in lower || "unsupported url" in lower || "cannot parse" in lower) {
                                usedOgFallback = true
                                break
                            }
                            throw IllegalArgumentException(LocalFacebookHelper.normalizeFriendlyError(msg))
                        }
                        val isTransient403 = "403" in lower || "forbidden" in lower
                        if (attempt == 0 && isTransient403 && !cancelFlag.get()) {
                            attempt++
                            jobTmp.listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() }
                            updateJob("downloading", "Retrying stream download...", 5.0, title = resolvedTitle)
                            delay(1000L)
                            if (cancelFlag.get()) throw InterruptedException("Download cancelled by user.")
                            continue
                        }
                        throw exc
                    }
                }
            } finally {
                activeYtDlpIds.remove(jobId)
            }
            }

            if (usedOgFallback) {
                if (isFacebook) {
                    val tags = LocalFacebookHelper.fetchPublicOgInfo(req.url)
                    resolvedTitle = (tags["og:title"] ?: resolvedTitle).trim()
                    val ogImage = tags["og:image"]
                    val ogVideo = tags["og:video:secure_url"] ?: tags["og:video"]
                    if (!ogImage.isNullOrBlank() && LocalValidators.isAllowedFacebookCdnUrl(ogImage)) {
                        resolvedThumb = ogImage
                    }
                    when {
                        !ogVideo.isNullOrBlank() && LocalValidators.isAllowedFacebookCdnUrl(ogVideo) -> {
                            updateJob("downloading", "Downloading: $resolvedTitle", 40.0, title = resolvedTitle, thumbnail = resolvedThumb)
                            LocalFacebookHelper.downloadCdnAsset(ogVideo, jobTmp, "slide_01", "video")
                        }
                        !ogImage.isNullOrBlank() && LocalValidators.isAllowedFacebookCdnUrl(ogImage) -> {
                            if (req.mode == "audio") {
                                throw IllegalArgumentException("This Facebook post is an image — select Original format instead of Audio Only.")
                            }
                            updateJob("downloading", "Downloading: $resolvedTitle", 45.0, title = resolvedTitle, thumbnail = resolvedThumb)
                            LocalFacebookHelper.downloadCdnAsset(ogImage, jobTmp, "slide_01", "image")
                        }
                        else -> throw IOException("No downloadable public photo or video was found in this Facebook post.")
                    }
                } else {
                    val tags = LocalInstagramHelper.fetchPublicOgInfo(req.url)
                    resolvedTitle = (tags["og:title"] ?: resolvedTitle).trim()
                    val ogImage = tags["og:image"]
                    val ogVideo = tags["og:video"]
                    if (!ogImage.isNullOrBlank() && LocalValidators.isAllowedInstagramCdnUrl(ogImage)) {
                        resolvedThumb = ogImage
                    }
                    when {
                        !ogVideo.isNullOrBlank() && LocalValidators.isAllowedInstagramCdnUrl(ogVideo) -> {
                            updateJob("downloading", "Downloading: $resolvedTitle", 40.0, title = resolvedTitle, thumbnail = resolvedThumb)
                            LocalInstagramHelper.downloadCdnAsset(ogVideo, jobTmp, "slide_01", "video")
                        }
                        !ogImage.isNullOrBlank() && LocalValidators.isAllowedInstagramCdnUrl(ogImage) -> {
                            if (req.mode == "audio") {
                                throw IllegalArgumentException("This Instagram post is an image — select Original format instead of Audio Only.")
                            }
                            updateJob("downloading", "Downloading: $resolvedTitle", 45.0, title = resolvedTitle, thumbnail = resolvedThumb)
                            LocalInstagramHelper.downloadCdnAsset(ogImage, jobTmp, "slide_01", "image")
                        }
                        else -> throw IOException("No downloadable public photo or video was found in this Instagram post.")
                    }
                }
            }

            if (cancelFlag.get()) throw InterruptedException("Download cancelled by user.")

            val downloadedFiles = jobTmp.listFiles()
                ?.filter {
                    it.isFile &&
                        !it.name.endsWith(".part") &&
                        !it.name.endsWith(".ytdl") &&
                        ".seg" !in it.name &&
                        !it.name.startsWith("fast_v.") &&
                        !it.name.startsWith("fast_a.")
                }
                ?.sortedBy { it.name }
                .orEmpty()

            if (downloadedFiles.isEmpty()) {
                throw IOException("Download finished without producing a media file.")
            }

            val fallbackStem = when {
                isInstagram -> "instagram_media"
                isFacebook -> "facebook_media"
                isWeb -> "web_media"
                else -> "youtube_media"
            }
            val safeStem = LocalValidators.sanitizeFilename(resolvedTitle, fallback = fallbackStem)
            val unique = UUID.randomUUID().toString().replace("-", "").take(6)

            // Multi-slide Instagram/Facebook carousel -> ZIP archive
            if (downloadedFiles.size > 1) {
                val zipFile = File(store.downloadsDir, "${safeStem}_$unique.zip")
                updateJob("converting", "Packaging ${downloadedFiles.size} items into ZIP...", 88.0, title = resolvedTitle)
                if (isFacebook) {
                    LocalFacebookHelper.packageCarouselZip(downloadedFiles, zipFile, safeStem)
                } else {
                    LocalInstagramHelper.packageCarouselZip(downloadedFiles, zipFile, safeStem)
                }
                val displayName = "$safeStem.zip"
                val rec = store.registerFile(zipFile, "download", displayName, "application/zip", null)
                updateJob(
                    status = "completed",
                    stageLabel = "Ready to save",
                    progress = 100.0,
                    title = resolvedTitle,
                    thumbnail = resolvedThumb,
                    targetFormat = "zip",
                    outputFileId = rec.fileId,
                    outputFilename = rec.filename,
                    outputSizeBytes = rec.sizeBytes,
                )
                return@withContext
            }

            val sourceFile = downloadedFiles.first()
            val actualExt = sourceFile.extension.lowercase().ifBlank { "mp4" }

            // Native image post
            if (actualExt in setOf("jpg", "jpeg", "png", "webp")) {
                if (req.mode == "audio") {
                    throw IllegalArgumentException("This Instagram post is an image — choose Original format instead of Audio Only.")
                }
                val finalImg = File(store.downloadsDir, "${safeStem}_$unique.$actualExt")
                moveFile(sourceFile, finalImg)
                val displayName = "$safeStem.$actualExt"
                val rec = store.registerFile(finalImg, "download", displayName, LocalValidators.guessMimeType(displayName), null)
                updateJob(
                    status = "completed",
                    stageLabel = "Ready to save",
                    progress = 100.0,
                    title = resolvedTitle,
                    thumbnail = resolvedThumb,
                    targetFormat = actualExt,
                    outputFileId = rec.fileId,
                    outputFilename = rec.filename,
                    outputSizeBytes = rec.sizeBytes,
                )
                return@withContext
            }

            // Original video (no FFmpeg conversion)
            if (isOriginal || (!needsPostConvert && actualExt == profile?.ext)) {
                val outExt = if (isOriginal) actualExt else profile!!.ext
                val finalFile = File(store.downloadsDir, "${safeStem}_$unique.$outExt")
                moveFile(sourceFile, finalFile)
                val displayName = "$safeStem.$outExt"
                val probe = runCatching { ffmpeg.probeMedia(finalFile, displayName = displayName, source = "download") }.getOrNull()
                val rec = store.registerFile(finalFile, "download", displayName, LocalValidators.guessMimeType(displayName), probe)
                updateJob(
                    status = "completed",
                    stageLabel = "Ready to save",
                    progress = 100.0,
                    title = resolvedTitle,
                    thumbnail = resolvedThumb,
                    targetFormat = outExt,
                    outputFileId = rec.fileId,
                    outputFilename = rec.filename,
                    outputSizeBytes = rec.sizeBytes,
                )
                return@withContext
            }

            // Post-convert / audio extract / trim via bundled Android FFmpeg
            val targetProfile = profile!!
            val finalFile = File(store.downloadsDir, "${safeStem}_$unique.${targetProfile.ext}")
            val srcProbe = runCatching { ffmpeg.probeMedia(sourceFile) }.getOrNull()
            val expectedDur = computeExpectedDuration(srcProbe?.duration, startSec, endSec)
            val cmd = ConversionProfiles.buildFfmpegCommand(
                ffmpegExe = ffmpeg.ffmpegExecutable().absolutePath,
                inputFile = sourceFile,
                outputFile = finalFile,
                targetFormat = req.targetFormat,
                qualityPreset = req.qualityPreset,
                resolution = "original",
                audioBitrate = req.audioBitrate,
                startSec = startSec,
                endSec = endSec,
            )

            updateJob("converting", "Converting to ${targetProfile.label}...", 65.0, title = resolvedTitle)
            ffmpeg.runConversion(
                cmd = cmd,
                outputFile = finalFile,
                expectedDurationSec = expectedDur,
                isCancelled = cancelFlag,
                registerProcess = { proc ->
                    if (proc == null) activeProcesses.remove(jobId) else activeProcesses[jobId] = proc
                },
                onProgress = { pct, speed ->
                    val scaled = (62.0 + pct * 0.37).coerceAtMost(99.0)
                    updateJob("converting", "Converting to ${targetProfile.label}...", kotlin.math.round(scaled * 10.0) / 10.0, speed = speed)
                },
            )

            val displayName = "$safeStem.${targetProfile.ext}"
            val outProbe = runCatching { ffmpeg.probeMedia(finalFile, displayName = displayName, source = "download") }.getOrNull()
            val rec = store.registerFile(finalFile, "download", displayName, LocalValidators.guessMimeType(displayName), outProbe)
            updateJob(
                status = "completed",
                stageLabel = "Ready to save",
                progress = 100.0,
                title = resolvedTitle,
                thumbnail = resolvedThumb,
                targetFormat = targetProfile.ext,
                outputFileId = rec.fileId,
                outputFilename = rec.filename,
                outputSizeBytes = rec.sizeBytes,
            )
        } catch (_: InterruptedException) {
            if (pauseFlag.get()) {
                shouldPreserveTemp = true
                updateJob("paused", "Paused", store.getJob(jobId)?.progress ?: 0.0, error = null)
            } else {
                updateJob("cancelled", "Cancelled", store.getJob(jobId)?.progress ?: 0.0, error = null)
            }
        } catch (exc: Exception) {
            if (pauseFlag.get()) {
                shouldPreserveTemp = true
                updateJob("paused", "Paused", store.getJob(jobId)?.progress ?: 0.0, error = null)
            } else if (!cancelFlag.get()) {
                updateJob("failed", "Failed", store.getJob(jobId)?.progress ?: 0.0, error = exc.message ?: "Download failed.")
            }
        } finally {
            cancelFlags.remove(jobId)
            pauseFlags.remove(jobId)
            activeProcesses.remove(jobId)
            activeYtDlpIds.remove(jobId)
            if (!shouldPreserveTemp) {
                jobTmp.deleteRecursively()
            }
        }
    }

    suspend fun importLocalFile(
        resolver: ContentResolver,
        uri: Uri,
        onProgress: (Float, String) -> Unit,
    ): MediaFileRecord = withContext(Dispatchers.IO) {
        initialize()
        var displayName = "media_file"
        var totalBytes = -1L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nIdx >= 0) displayName = cursor.getString(nIdx) ?: displayName
                if (sIdx >= 0) totalBytes = cursor.getLong(sIdx)
            }
        }

        val rawExt = displayName.substringAfterLast('.', "").lowercase()
        val ext = if (rawExt.isNotBlank()) rawExt else "mp4"
        val stem = LocalValidators.sanitizeFilename(displayName.substringBeforeLast('.'), fallback = "media_file")
        val unique = UUID.randomUUID().toString().replace("-", "").take(6)
        val destFile = File(store.uploadsDir, "${stem}_$unique.$ext")

        onProgress(0f, "Importing $displayName...")
        try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { out ->
                    val buf = ByteArray(64 * 1024)
                    var copied = 0L
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        out.write(buf, 0, read)
                        copied += read
                        if (totalBytes > 0L) {
                            onProgress((copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.95f), "Importing $displayName...")
                        }
                    }
                }
            } ?: throw IOException("Unable to read selected file.")

            if (!destFile.isFile || destFile.length() == 0L) {
                throw IOException("Selected file is empty.")
            }

            onProgress(0.98f, "Inspecting media streams...")
            val cleanName = "$stem.$ext"
            val probe = ffmpeg.probeMedia(destFile, displayName = cleanName, source = "upload")
            if (probe.videoCodec == null && probe.audioCodec == null) {
                throw IllegalArgumentException("No valid audio or video streams detected in this file.")
            }
            val mime = resolver.getType(uri) ?: LocalValidators.guessMimeType(cleanName)
            store.registerFile(destFile, "upload", cleanName, mime, probe)
        } catch (exc: Exception) {
            destFile.delete()
            throw exc
        }
    }

    suspend fun probeStoredFile(fileId: String): MediaProbeInfo = withContext(Dispatchers.IO) {
        initialize()
        val (record, file) = store.getFile(fileId) ?: throw IOException("Source media file not found.")
        if (record.ext.lowercase() in NON_CONVERTIBLE_EXTS) {
            throw IllegalArgumentException("Stream probing is only supported for video/audio files, not '.${record.ext}'.")
        }
        record.probe?.let { return@withContext it }
        val probe = ffmpeg.probeMedia(file, fileId = fileId, displayName = record.filename, source = record.source)
        store.updateFileProbe(fileId, probe)
        probe
    }

    suspend fun runConversionJob(
        jobId: String,
        req: ConvertRequest,
        onUpdate: (com.tubeforge.studio.data.JobRecord) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val cancelFlag = AtomicBoolean(false)
        cancelFlags[jobId] = cancelFlag

        val throttleLock = Any()
        var lastStatus = ""
        var lastUiEmitMs = 0L
        var lastPersistMs = 0L

        fun updateJob(
            status: String,
            stageLabel: String,
            progress: Double,
            speed: String? = null,
            error: String? = null,
            outputFileId: String? = null,
            outputFilename: String? = null,
            outputSizeBytes: Long? = null,
        ) {
            val nowMs = System.currentTimeMillis()
            val shouldEmit: Boolean
            val shouldPersist: Boolean
            synchronized(throttleLock) {
                val isCritical = status != lastStatus
                    || status in TERMINAL_STATUSES
                    || outputFileId != null
                    || error != null
                shouldEmit = isCritical || (nowMs - lastUiEmitMs >= UI_THROTTLE_MS)
                shouldPersist = isCritical || (nowMs - lastPersistMs >= PERSIST_THROTTLE_MS)
                if (!shouldEmit && !shouldPersist) return
                lastStatus = status
                if (shouldEmit) lastUiEmitMs = nowMs
                if (shouldPersist) lastPersistMs = nowMs
            }

            val prev = store.getJob(jobId) ?: return
            val next = prev.copy(
                status = status,
                stageLabel = stageLabel,
                progress = progress,
                speed = speed,
                error = error,
                outputFileId = outputFileId ?: prev.outputFileId,
                outputFilename = outputFilename ?: prev.outputFilename,
                outputSizeBytes = outputSizeBytes ?: prev.outputSizeBytes,
                updatedAt = Instant.now().toString(),
            )
            store.upsertJob(next, persist = shouldPersist)
            if (shouldEmit) {
                onUpdate(next)
            }
        }

        try {
            initialize()
            val (sourceRec, sourceFile) = store.getFile(req.sourceFileId)
                ?: throw IOException("Source media file not found.")
            if (sourceRec.ext.lowercase() in NON_CONVERTIBLE_EXTS) {
                throw IllegalArgumentException("Cannot convert '${sourceRec.filename}' — only video/audio files can be converted.")
            }
            val (startSec, endSec) = LocalValidators.validateTrimRange(req.startTime, req.endTime)
            val profile = ConversionProfiles.ALL[req.targetFormat]
                ?: throw IllegalArgumentException("Unsupported target format: ${req.targetFormat}")
            val probe = sourceRec.probe ?: ffmpeg.probeMedia(sourceFile, sourceRec.fileId, sourceRec.filename, sourceRec.source)

            if (probe.videoCodec == null && profile.kind != "audio") {
                throw IllegalArgumentException("Source file has no video track. Choose an audio target format.")
            }
            if (probe.audioCodec == null && profile.kind == "audio") {
                throw IllegalArgumentException("Source media has no audio stream to extract.")
            }

            val stem = LocalValidators.sanitizeFilename(sourceRec.filename.substringBeforeLast('.'), fallback = "converted_media")
            val unique = UUID.randomUUID().toString().replace("-", "").take(6)
            val outFile = File(store.convertedDir, "${stem}_$unique.${profile.ext}")
            val expectedDur = computeExpectedDuration(probe.duration, startSec, endSec)
            val cmd = ConversionProfiles.buildFfmpegCommand(
                ffmpegExe = ffmpeg.ffmpegExecutable().absolutePath,
                inputFile = sourceFile,
                outputFile = outFile,
                targetFormat = req.targetFormat,
                qualityPreset = req.qualityPreset,
                resolution = req.resolution,
                audioBitrate = req.audioBitrate,
                startSec = startSec,
                endSec = endSec,
                muteAudio = req.muteAudio,
                fps = req.fps,
            )

            updateJob("converting", "Converting to ${profile.label}...", 1.0)
            ffmpeg.runConversion(
                cmd = cmd,
                outputFile = outFile,
                expectedDurationSec = expectedDur,
                isCancelled = cancelFlag,
                registerProcess = { proc ->
                    if (proc == null) activeProcesses.remove(jobId) else activeProcesses[jobId] = proc
                },
                onProgress = { pct, speed ->
                    updateJob("converting", "Converting to ${profile.label}...", pct, speed = speed)
                },
            )

            val displayName = "$stem.${profile.ext}"
            val outProbe = runCatching { ffmpeg.probeMedia(outFile, displayName = displayName, source = "converted") }.getOrNull()
            val outRec = store.registerFile(outFile, "converted", displayName, LocalValidators.guessMimeType(displayName), outProbe)
            updateJob(
                status = "completed",
                stageLabel = "Conversion complete",
                progress = 100.0,
                outputFileId = outRec.fileId,
                outputFilename = outRec.filename,
                outputSizeBytes = outRec.sizeBytes,
            )
        } catch (_: InterruptedException) {
            updateJob("cancelled", "Cancelled", store.getJob(jobId)?.progress ?: 0.0, error = "Cancelled by user.")
        } catch (exc: Exception) {
            if (!cancelFlag.get()) {
                updateJob("failed", "Failed", store.getJob(jobId)?.progress ?: 0.0, error = exc.message ?: "Conversion failed.")
            }
        } finally {
            cancelFlags.remove(jobId)
            activeProcesses.remove(jobId)
        }
    }

    private fun computeExpectedDuration(duration: Double?, startSec: Double?, endSec: Double?): Double? {
        if (startSec == null && endSec == null) return duration
        val effStart = startSec ?: 0.0
        val effEnd = endSec ?: duration ?: effStart
        return if (effEnd > effStart) effEnd - effStart else duration
    }

    private fun moveFile(src: File, dest: File) {
        if (!src.renameTo(dest)) {
            src.inputStream().use { input ->
                FileOutputStream(dest).use { out -> input.copyTo(out) }
            }
            src.delete()
        }
    }

    private fun kotlinx.serialization.json.JsonElement.jsonArrayOrNull(): JsonArray? =
        this as? JsonArray

    private fun JsonObject.str(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull

    private fun JsonObject.int(key: String): Int? =
        this[key]?.jsonPrimitive?.intOrNull

    private fun JsonObject.long(key: String): Long? =
        this[key]?.jsonPrimitive?.longOrNull

    private fun JsonObject.dbl(key: String): Double? =
        this[key]?.jsonPrimitive?.doubleOrNull
}
