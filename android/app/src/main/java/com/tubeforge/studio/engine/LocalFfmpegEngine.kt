package com.tubeforge.studio.engine

import android.content.Context
import com.tubeforge.studio.data.MediaProbeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.util.ArrayDeque
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class LocalFfmpegEngine(private val context: Context) {

    private val durationRegex = Regex("""Duration:\s*(\d+):(\d+):(\d+(?:\.\d+)?)""")
    private val bitrateRegex = Regex("""bitrate:\s*(\d+)\s*kb/s""")
    private val videoLineRegex = Regex("""Stream\s+#\d+:\d+.*?:\s*Video:\s*([^\s,(]+)""")
    private val dimensionsRegex = Regex(""",\s*(\d{2,5})x(\d{2,5})(?:[\s,\[]|$)""")
    private val fpsRegex = Regex("""(\d+(?:\.\d+)?)\s*(?:fps|tbr)\b""")
    private val audioLineRegex = Regex("""Stream\s+#\d+:\d+.*?:\s*Audio:\s*([^\s,(]+).*?(\d+)\s*Hz,\s*([^,\s]+)""")

    fun ffmpegExecutable(): File = File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")

    fun ffprobeExecutable(): File = File(context.applicationInfo.nativeLibraryDir, "libffprobe.so")

    fun isAvailable(): Boolean = ffmpegExecutable().isFile

    private fun buildLibraryPath(): String {
        val nativeDir = context.applicationInfo.nativeLibraryDir
        val packagesDir = File(context.noBackupFilesDir, "youtubedl-android/packages")
        val ffmpegLibDir = File(packagesDir, "ffmpeg/usr/lib")
        val pythonLibDir = File(packagesDir, "python/usr/lib")
        val candidates = listOf(ffmpegLibDir.absolutePath, pythonLibDir.absolutePath, nativeDir)
        val existing = System.getenv("LD_LIBRARY_PATH")
        return if (!existing.isNullOrBlank()) {
            (candidates + existing).joinToString(":")
        } else {
            candidates.joinToString(":")
        }
    }

    private fun configureEnv(pb: ProcessBuilder) {
        val env = pb.environment()
        env["LD_LIBRARY_PATH"] = buildLibraryPath()
        env["HOME"] = context.filesDir.absolutePath
        env["TMPDIR"] = context.cacheDir.absolutePath
    }

    suspend fun probeMedia(
        file: File,
        fileId: String = "",
        displayName: String = file.name,
        source: String = "upload",
    ): MediaProbeInfo = withContext(Dispatchers.IO) {
        if (!file.isFile) {
            throw IOException("Media file not found: ${file.name}")
        }
        val exe = ffmpegExecutable()
        if (!exe.isFile) {
            throw IOException("Bundled FFmpeg binary is unavailable.")
        }
        val pb = ProcessBuilder(exe.absolutePath, "-hide_banner", "-i", file.absolutePath)
        configureEnv(pb)
        pb.redirectErrorStream(true)

        val process = pb.start()
        val output = StringBuilder()
        BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                output.appendLine(line)
            }
        }
        process.waitFor(20, TimeUnit.SECONDS)
        val text = output.toString()

        var durationSec: Double? = null
        durationRegex.find(text)?.let { m ->
            val hrs = m.groupValues[1].toInt()
            val mins = m.groupValues[2].toInt()
            val secs = m.groupValues[3].toDouble()
            durationSec = kotlin.math.round((hrs * 3600.0 + mins * 60.0 + secs) * 1000.0) / 1000.0
        }

        val bitrateKbps = bitrateRegex.find(text)?.groupValues?.get(1)?.toIntOrNull()

        var videoCodec: String? = null
        var width: Int? = null
        var height: Int? = null
        var fps: Double? = null
        var audioCodec: String? = null
        var sampleRate: Int? = null
        var channels: String? = null

        for (rawLine in text.lineSequence()) {
            if (videoCodec == null && ": Video:" in rawLine) {
                videoCodec = videoLineRegex.find(rawLine)?.groupValues?.get(1)
                dimensionsRegex.find(rawLine)?.let { dm ->
                    width = dm.groupValues[1].toIntOrNull()
                    height = dm.groupValues[2].toIntOrNull()
                }
                fps = fpsRegex.find(rawLine)?.groupValues?.get(1)?.toDoubleOrNull()
            } else if (audioCodec == null && ": Audio:" in rawLine) {
                audioLineRegex.find(rawLine)?.let { am ->
                    audioCodec = am.groupValues[1]
                    sampleRate = am.groupValues[2].toIntOrNull()
                    channels = am.groupValues[3]
                }
            }
        }

        MediaProbeInfo(
            fileId = fileId,
            filename = displayName,
            sizeBytes = file.length(),
            duration = durationSec,
            durationString = LocalValidators.formatDuration(durationSec),
            bitrateKbps = bitrateKbps,
            videoCodec = videoCodec,
            width = width,
            height = height,
            fps = fps,
            audioCodec = audioCodec,
            sampleRate = sampleRate,
            channels = channels,
            source = source,
        )
    }

    suspend fun runConversion(
        cmd: List<String>,
        outputFile: File,
        expectedDurationSec: Double?,
        isCancelled: AtomicBoolean,
        registerProcess: (Process?) -> Unit,
        onProgress: (Double, String?) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val pb = ProcessBuilder(cmd)
        configureEnv(pb)
        val process = pb.start()
        registerProcess(process)

        val stderrTail = ArrayDeque<String>(60)
        val stderrThread = Thread({
            runCatching {
                BufferedReader(InputStreamReader(process.errorStream)).use { errReader ->
                    var line: String?
                    while (errReader.readLine().also { line = it } != null) {
                        val trimmed = line!!.trim()
                        if (trimmed.isNotEmpty()) {
                            synchronized(stderrTail) {
                                if (stderrTail.size >= 60) stderrTail.removeFirst()
                                stderrTail.addLast(trimmed)
                            }
                        }
                    }
                }
            }
        }, "tf-ffmpeg-stderr").apply {
            isDaemon = true
            start()
        }

        var currentSpeed: String? = null
        var lastPct = 0.0

        try {
            BufferedReader(InputStreamReader(process.inputStream)).use { outReader ->
                var rawLine: String?
                while (outReader.readLine().also { rawLine = it } != null) {
                    if (isCancelled.get()) {
                        process.destroy()
                        break
                    }
                    val line = rawLine!!.trim()
                    val eqIdx = line.indexOf('=')
                    if (eqIdx <= 0) continue
                    val key = line.substring(0, eqIdx)
                    val value = line.substring(eqIdx + 1).trim()
                    when (key) {
                        "speed" -> if (value != "N/A") currentSpeed = value
                        "out_time_us", "out_time_ms" -> if (value != "N/A" && value.isNotEmpty()) {
                            val rawNum = value.toLongOrNull() ?: continue
                            val outSec = (rawNum / 1_000_000.0).coerceAtLeast(0.0)
                            if (expectedDurationSec != null && expectedDurationSec > 0.0) {
                                val pct = ((outSec / expectedDurationSec) * 100.0).coerceAtMost(99.0)
                                if (pct >= lastPct) {
                                    lastPct = pct
                                    onProgress(kotlin.math.round(pct * 10.0) / 10.0, currentSpeed)
                                }
                            }
                        }
                        "progress" -> if (value == "end") {
                            onProgress(100.0, currentSpeed)
                        }
                    }
                }
            }

            val exitCode = process.waitFor()
            stderrThread.join(2000)

            if (isCancelled.get()) {
                outputFile.delete()
                throw InterruptedException("Conversion cancelled by user.")
            }
            if (exitCode != 0 || !outputFile.isFile || outputFile.length() == 0L) {
                outputFile.delete()
                val errMsg = synchronized(stderrTail) { stderrTail.joinToString(" | ") }
                    .ifBlank { "FFmpeg exited with status $exitCode." }
                throw IOException("Media conversion failed: $errMsg")
            }
        } finally {
            registerProcess(null)
            if (process.isAlive) {
                process.destroyForcibly()
            }
        }
    }
}
