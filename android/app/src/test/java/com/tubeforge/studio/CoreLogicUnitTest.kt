package com.tubeforge.studio

import com.tubeforge.studio.data.JobRecord
import com.tubeforge.studio.data.MediaDownloadRequest
import com.tubeforge.studio.data.findMatchingActiveJob
import com.tubeforge.studio.engine.ErrorMapper
import com.tubeforge.studio.engine.FastChunkedDownloader
import com.tubeforge.studio.engine.FriendlyErrorKind
import com.tubeforge.studio.engine.LocalValidators
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.BufferedReader
import java.io.Closeable
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class CoreLogicUnitTest {

    @get:Rule
    val tmp = TemporaryFolder()

    // --- LocalValidators ---

    @Test
    fun detectAndValidateSupportedPlatforms() {
        assertEquals("youtube", LocalValidators.validateMediaUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ").second)
        assertEquals("youtube", LocalValidators.validateMediaUrl("https://youtu.be/jNQXAC9IVRw").second)
        assertEquals("youtube", LocalValidators.validateMediaUrl("https://music.youtube.com/watch?v=dQw4w9WgXcQ").second)
        assertEquals("youtube", LocalValidators.validateMediaUrl("https://www.youtube.com/shorts/abc123XYZ").second)

        assertEquals("instagram", LocalValidators.validateMediaUrl("https://www.instagram.com/reel/C8ReelCode99/").second)
        assertEquals("instagram", LocalValidators.validateMediaUrl("https://instagr.am/p/C8AbCdEf123/").second)
        assertEquals("instagram", LocalValidators.validateMediaUrl("https://www.instagram.com/natgeo/p/C8AbCdEf123/").second)

        assertEquals("facebook", LocalValidators.validateMediaUrl("https://www.facebook.com/watch?v=1234567890").second)
        assertEquals("facebook", LocalValidators.validateMediaUrl("https://fb.watch/abc123XYZ/").second)
        assertEquals("facebook", LocalValidators.validateMediaUrl("https://www.facebook.com/reel/9876543210/").second)
        assertEquals("facebook", LocalValidators.validateMediaUrl("https://www.facebook.com/stories/10001234/abc/").second)

        assertEquals("web", LocalValidators.validateMediaUrl("https://vimeo.com/76979871").second)
    }

    @Test
    fun rejectInvalidAndPrivateHosts() {
        val bad = listOf(
            "",
            "not-a-url",
            "file:///etc/passwd",
            "javascript:alert(1)",
            "https://www.youtube.com/watch",
            "https://youtu.be/",
            "https://www.instagram.com/",
            "https://www.facebook.com/watch",
            "https://www.youtube.com/watch?v=abc\nrm -rf /",
            "http://localhost/video.mp4",
            "http://127.0.0.1:8000/secret",
            "http://192.168.1.10/media",
            "http://10.0.0.5/internal",
            "http://172.16.0.9/internal",
            "http://169.254.169.254/latest/meta-data",
        )
        for (url in bad) {
            val failed = runCatching { LocalValidators.validateMediaUrl(url) }.isFailure
            assertTrue("Expected rejection for: $url", failed)
        }
    }

    @Test
    fun cdnAllowlistsBlockSpoofedHosts() {
        assertTrue(LocalValidators.isAllowedInstagramCdnUrl("https://scontent.cdninstagram.com/v/t50/file.mp4"))
        assertTrue(LocalValidators.isAllowedFacebookCdnUrl("https://video.fbcdn.net/v/t42/file.mp4"))
        assertFalse(LocalValidators.isAllowedInstagramCdnUrl("http://scontent.cdninstagram.com/file.mp4"))
        assertFalse(LocalValidators.isAllowedInstagramCdnUrl("https://cdninstagram.com.evil.example/file.mp4"))
        assertFalse(LocalValidators.isAllowedFacebookCdnUrl("https://evil-fbcdn.net/file.mp4"))
    }

    @Test
    fun extractUrlsHandlesMultipleLinksAndPunctuation() {
        assertEquals(emptyList<String>(), LocalValidators.extractUrls(""))
        assertEquals(emptyList<String>(), LocalValidators.extractUrls("Just some random notes with no link"))
        assertEquals(
            listOf("https://youtu.be/jNQXAC9IVRw"),
            LocalValidators.extractUrls("Check this out: (https://youtu.be/jNQXAC9IVRw)!"),
        )
        assertEquals(
            listOf(
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                "https://www.instagram.com/reel/C8ReelCode99/",
            ),
            LocalValidators.extractUrls(
                "First https://www.youtube.com/watch?v=dQw4w9WgXcQ, second https://www.instagram.com/reel/C8ReelCode99/. Repeat https://www.youtube.com/watch?v=dQw4w9WgXcQ;"
            ),
        )
        assertEquals(
            listOf("https://en.wikipedia.org/wiki/Video_(media)"),
            LocalValidators.extractUrls("See https://en.wikipedia.org/wiki/Video_(media))."),
        )
    }

    @Test
    fun jobStateHelpersAndDuplicateDetection() {
        val base = JobRecord(
            jobId = "j1",
            kind = "youtube_download",
            status = "downloading",
            title = "Clip",
            stageLabel = "Downloading",
            createdAt = "2026-01-01T00:00:00Z",
            updatedAt = "2026-01-01T00:00:00Z",
            targetFormat = "mp4",
            sourceUrl = "https://youtu.be/jNQXAC9IVRw",
            mode = "video",
            quality = "1080",
        )
        val paused = base.copy(jobId = "j2", status = "paused")
        val done = base.copy(jobId = "j3", status = "completed")
        val failed = base.copy(jobId = "j4", status = "failed")
        val cancelled = base.copy(jobId = "j5", status = "cancelled")

        assertTrue(base.isActive)
        assertFalse(base.isPaused)
        assertFalse(base.isTerminal)
        assertTrue(paused.isPaused)
        assertFalse(paused.isActive)
        assertTrue(done.isTerminal)
        assertTrue(failed.isTerminal)
        assertTrue(cancelled.isTerminal)

        val sameReq = MediaDownloadRequest(
            url = " https://youtu.be/jNQXAC9IVRw ",
            mode = "video",
            targetFormat = "mp4",
            quality = "1080",
        )
        val diffQuality = sameReq.copy(quality = "720")
        val diffTrim = sameReq.copy(startTime = "00:10")

        assertEquals("j1", findMatchingActiveJob(listOf(done, failed, base), sameReq)?.jobId)
        assertEquals("j2", findMatchingActiveJob(listOf(done, paused), sameReq)?.jobId)
        assertNull(findMatchingActiveJob(listOf(done, failed, cancelled), sameReq))
        assertNull(findMatchingActiveJob(listOf(base), diffQuality))
        assertNull(findMatchingActiveJob(listOf(base), diffTrim))
    }

    @Test
    fun sanitizeFilenameDurationTimestampAndMime() {
        assertEquals("CON_file", LocalValidators.sanitizeFilename("CON"))
        assertEquals("clip", LocalValidators.sanitizeFilename("../../secret\\clip?"))
        assertEquals("clip .mp4", LocalValidators.sanitizeFilename("../../secret\\clip?.mp4"))
        assertEquals("a b", LocalValidators.sanitizeFilename("  a<>:\"|?*b..  "))
        assertEquals("3:33", LocalValidators.formatDuration(213.0))
        assertEquals("1:02:03", LocalValidators.formatDuration(3723.0))
        assertNull(LocalValidators.formatDuration(-1.0))
        assertEquals(90.0 to 125.5, LocalValidators.validateTrimRange("01:30", "02:05.5"))
        assertTrue(runCatching { LocalValidators.validateTrimRange("02:00", "01:00") }.isFailure)
        assertEquals("video/mp4", LocalValidators.guessMimeType("clip.MP4"))
        assertEquals("audio/mpeg", LocalValidators.guessMimeType("song.mp3"))
    }

    // --- ErrorMapper ---

    @Test
    fun errorMapperClassifiesAllStatesCleanly() {
        assertEquals(FriendlyErrorKind.OFFLINE, ErrorMapper.map(UnknownHostException("x")).kind)
        assertEquals(FriendlyErrorKind.WIFI_ONLY, ErrorMapper.mapMessage("Blocked: Wi-Fi only mode").kind)
        assertEquals(FriendlyErrorKind.LOW_STORAGE, ErrorMapper.mapMessage("No space left on device (ENOSPC)").kind)
        assertEquals(FriendlyErrorKind.INVALID_LINK, ErrorMapper.mapMessage("Please enter a valid YouTube URL").kind)
        assertEquals(FriendlyErrorKind.INVALID_LINK, ErrorMapper.mapMessage("That doesn't look like a valid public link.").kind)
        assertEquals(FriendlyErrorKind.UNSUPPORTED_SITE, ErrorMapper.mapMessage("Unsupported URL: https://x.test").kind)
        assertEquals(FriendlyErrorKind.PRIVATE_CONTENT, ErrorMapper.mapMessage("Video unavailable: private video, sign in").kind)
        assertEquals(FriendlyErrorKind.RATE_LIMITED, ErrorMapper.mapMessage("HTTP Error 429: Too Many Requests").kind)
        assertEquals(FriendlyErrorKind.PERMISSION_DENIED, ErrorMapper.mapMessage("Permission denied").kind)
        assertEquals(FriendlyErrorKind.FAILED, ErrorMapper.map(SocketTimeoutException("read")).kind)

        val scrubbed = ErrorMapper.mapMessage("ERROR: [youtube] id: boom at https://secret.example/token=abc")
        assertFalse(scrubbed.message.contains("https://"))
        assertTrue(scrubbed.message.contains("the source link"))
    }

    // --- FastChunkedDownloader ---

    private class MiniRangeServer(
        private val payload: ByteArray,
        private val forceStatus: Int? = null,
        private val ignoreRange: Boolean = false,
        val hits: AtomicInteger = AtomicInteger(0),
    ) : Closeable {
        private val socket = ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"))
        private val pool = Executors.newCachedThreadPool()
        private val running = AtomicBoolean(true)
        val url: String = "http://127.0.0.1:${socket.localPort}/media"

        init {
            pool.execute {
                while (running.get()) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    pool.execute {
                        client.use { s ->
                            hits.incrementAndGet()
                            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                            val reqLine = reader.readLine() ?: return@use
                            if (reqLine.isEmpty()) return@use
                            var range: String? = null
                            while (true) {
                                val line = reader.readLine() ?: break
                                if (line.isEmpty()) break
                                if (line.lowercase().startsWith("range:")) {
                                    range = line.substringAfter(':').trim()
                                }
                            }
                            val out = s.getOutputStream()
                            if (forceStatus != null) {
                                out.write("HTTP/1.1 $forceStatus Error\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                                out.flush()
                                return@use
                            }
                            if (!ignoreRange && range != null && range.startsWith("bytes=")) {
                                val spec = range.removePrefix("bytes=").split('-')
                                val start = spec[0].toInt()
                                val end = if (spec.size > 1 && spec[1].isNotBlank()) spec[1].toInt() else payload.lastIndex
                                val safeEnd = minOf(end, payload.lastIndex)
                                val len = safeEnd - start + 1
                                val header = "HTTP/1.1 206 Partial Content\r\nAccept-Ranges: bytes\r\nContent-Range: bytes $start-$safeEnd/${payload.size}\r\nContent-Length: $len\r\nConnection: close\r\n\r\n"
                                out.write(header.toByteArray())
                                out.write(payload, start, len)
                                out.flush()
                            } else {
                                val header = "HTTP/1.1 200 OK\r\nContent-Length: ${payload.size}\r\nConnection: close\r\n\r\n"
                                out.write(header.toByteArray())
                                out.write(payload)
                                out.flush()
                            }
                        }
                    }
                }
            }
        }

        override fun close() {
            running.set(false)
            runCatching { socket.close() }
            pool.shutdownNow()
        }
    }

    @Test
    fun fastDownloaderParallelIntegrityAndResume() = runBlocking {
        val data = ByteArray(1_500_000) { i -> ((i * 31 + 7) and 0xFF).toByte() }
        MiniRangeServer(data).use { server ->
            val dest = File(tmp.root, "video.mp4")

            // Seed segment 0 as partially downloaded to test resume accuracy
            val chunkSize = (data.size + 4 - 1) / 4
            val seg0 = File(tmp.root, "video.mp4.seg0")
            seg0.writeBytes(data.copyOfRange(0, minOf(123_456, chunkSize)))

            val ok = FastChunkedDownloader.downloadParallel(
                client = OkHttpClient(),
                stream = FastChunkedDownloader.DirectStream(server.url, "mp4", emptyMap(), data.size.toLong()),
                destFile = dest,
                connections = 4,
                bufferBytes = 64 * 1024,
                cancelFlag = AtomicBoolean(false),
                pauseFlag = AtomicBoolean(false),
            ) { _, _ -> }

            assertTrue(ok)
            assertArrayEquals(data, dest.readBytes())
            assertFalse(seg0.exists())
        }
    }

    @Test
    fun fastDownloaderFallbackCleansSegmentsOn403() = runBlocking {
        val data = ByteArray(800_000) { 1 }
        MiniRangeServer(data, forceStatus = 403).use { server ->
            val dest = File(tmp.root, "fail.mp4")
            val ok = FastChunkedDownloader.downloadParallel(
                client = OkHttpClient(),
                stream = FastChunkedDownloader.DirectStream(server.url, "mp4", emptyMap(), data.size.toLong()),
                destFile = dest,
                connections = 4,
                bufferBytes = 32 * 1024,
                cancelFlag = AtomicBoolean(false),
                pauseFlag = AtomicBoolean(false),
            ) { _, _ -> }
            assertFalse(ok)
            assertEquals(0, tmp.root.listFiles()?.count { ".seg" in it.name } ?: 0)
        }
    }

    @Test
    fun fastDownloaderTruncatesStaleFileOn200Overwrite() = runBlocking {
        val data = ByteArray(100_000) { i -> (i and 0x7F).toByte() }
        MiniRangeServer(data, ignoreRange = true).use { server ->
            val dest = File(tmp.root, "small.mp4")
            // Seed stale longer content to confirm raf.setLength(0L) prevents trailing garbage
            dest.writeBytes(ByteArray(250_000) { 0x55 })
            val ok = FastChunkedDownloader.downloadParallel(
                client = OkHttpClient(),
                stream = FastChunkedDownloader.DirectStream(server.url, "mp4", emptyMap(), data.size.toLong()),
                destFile = dest,
                connections = 4,
                bufferBytes = 32 * 1024,
                cancelFlag = AtomicBoolean(false),
                pauseFlag = AtomicBoolean(false),
            ) { _, _ -> }
            assertTrue(ok)
            assertArrayEquals(data, dest.readBytes())
        }
    }

    @Test
    fun fastDownloaderPausePreservesSegments() = runBlocking {
        val data = ByteArray(900_000) { 2 }
        MiniRangeServer(data).use { server ->
            val dest = File(tmp.root, "paused.mp4")
            val pause = AtomicBoolean(true)
            val ok = FastChunkedDownloader.downloadParallel(
                client = OkHttpClient(),
                stream = FastChunkedDownloader.DirectStream(server.url, "mp4", emptyMap(), data.size.toLong()),
                destFile = dest,
                connections = 3,
                bufferBytes = 32 * 1024,
                cancelFlag = AtomicBoolean(false),
                pauseFlag = pause,
            ) { _, _ -> }
            assertFalse(ok)
            assertFalse(dest.exists())
        }
    }
}
