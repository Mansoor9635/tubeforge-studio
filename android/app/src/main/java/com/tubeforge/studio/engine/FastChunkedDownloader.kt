package com.tubeforge.studio.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Native Kotlin/OkHttp parallel multi-connection HTTP Range downloader.
 * Bypasses Python urllib's single-socket GIL bottleneck on direct CDN URLs so Android matches
 * (and beats) desktop download speeds on Wi-Fi/5G, with automatic clean fallback to yt-dlp
 * whenever a CDN rejects Range requests or returns 403.
 */
object FastChunkedDownloader {

    data class DirectStream(
        val url: String,
        val ext: String,
        val headers: Map<String, String>,
        val knownSize: Long? = null,
    )

    suspend fun downloadParallel(
        client: OkHttpClient,
        stream: DirectStream,
        destFile: File,
        connections: Int,
        bufferBytes: Int,
        cancelFlag: AtomicBoolean,
        pauseFlag: AtomicBoolean,
        onBytes: (downloaded: Long, total: Long) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        if (cancelFlag.get() || pauseFlag.get()) return@withContext false

        // Probe exact size & Accept-Ranges support using a tiny 1-byte Range GET
        val totalSize = stream.knownSize?.takeIf { it > 0L } ?: probeRangeSize(client, stream) ?: return@withContext false
        if (totalSize < 512L * 1024L || connections <= 1) {
            // Tiny file: single fast OkHttp HTTP/2 pull beats chunk overhead
            return@withContext downloadSingle(client, stream, destFile, totalSize, bufferBytes, cancelFlag, pauseFlag, onBytes)
        }

        val chunkCount = connections.coerceIn(2, 8)
        val chunkSize = (totalSize + chunkCount - 1L) / chunkCount
        val totalDownloaded = AtomicLong(0L)
        val partFiles = Array(chunkCount) { i -> File(destFile.parentFile, "${destFile.name}.seg$i") }

        // Resume any already-downloaded segment bytes cleanly
        val startingBytes = partFiles.sumOf { if (it.isFile) it.length() else 0L }
        totalDownloaded.set(startingBytes)
        if (startingBytes > 0L) onBytes(startingBytes, totalSize)

        try {
            coroutineScope {
                val results = (0 until chunkCount).map { idx ->
                    async(Dispatchers.IO) {
                        val rangeStart = idx * chunkSize
                        val rangeEnd = minOf(totalSize - 1L, (idx + 1L) * chunkSize - 1L)
                        if (rangeStart > rangeEnd) return@async true

                        val segFile = partFiles[idx]
                        val existing = if (segFile.isFile) segFile.length() else 0L
                        val expectedLen = (rangeEnd - rangeStart) + 1L
                        if (existing >= expectedLen) return@async true

                        val resumeFrom = rangeStart + existing
                        val reqBuilder = Request.Builder()
                            .url(stream.url)
                            .header("Range", "bytes=$resumeFrom-$rangeEnd")
                        stream.headers.forEach { (k, v) ->
                            if (!k.equals("Range", ignoreCase = true) && !k.equals("Host", ignoreCase = true)) {
                                reqBuilder.header(k, v)
                            }
                        }

                        client.newCall(reqBuilder.build()).execute().use { resp ->
                            if (resp.code != 206 && !(resp.code == 200 && existing == 0L && chunkCount == 1)) {
                                throw IOException("HTTP ${resp.code} range rejected")
                            }
                            val body = resp.body ?: throw IOException("Empty response body")
                            RandomAccessFile(segFile, "rw").use { raf ->
                                raf.seek(existing)
                                val buf = ByteArray(bufferBytes)
                                body.byteStream().use { input ->
                                    var read: Int
                                    while (input.read(buf).also { read = it } != -1) {
                                        if (cancelFlag.get() || pauseFlag.get()) {
                                            return@async false
                                        }
                                        raf.write(buf, 0, read)
                                        val nowTotal = totalDownloaded.addAndGet(read.toLong())
                                        onBytes(nowTotal, totalSize)
                                    }
                                }
                            }
                        }
                        segFile.length() >= expectedLen
                    }
                }.awaitAll()

                if (results.any { !it }) return@coroutineScope false

                // Fast contiguous stitch into destination file
                destFile.outputStream().buffered(bufferBytes).use { out ->
                    val buf = ByteArray(bufferBytes)
                    for (seg in partFiles) {
                        seg.inputStream().use { input ->
                            var read: Int
                            while (input.read(buf).also { read = it } != -1) {
                                out.write(buf, 0, read)
                            }
                        }
                        seg.delete()
                    }
                }
                destFile.isFile && destFile.length() == totalSize
            }
        } catch (_: Exception) {
            if (!pauseFlag.get()) {
                partFiles.forEach { it.delete() }
            }
            false
        }
    }

    private fun downloadSingle(
        client: OkHttpClient,
        stream: DirectStream,
        destFile: File,
        expectedTotal: Long,
        bufferBytes: Int,
        cancelFlag: AtomicBoolean,
        pauseFlag: AtomicBoolean,
        onBytes: (Long, Long) -> Unit,
    ): Boolean {
        val existing = if (destFile.isFile) destFile.length() else 0L
        val reqBuilder = Request.Builder().url(stream.url)
        if (existing > 0L) reqBuilder.header("Range", "bytes=$existing-")
        stream.headers.forEach { (k, v) ->
            if (!k.equals("Range", ignoreCase = true) && !k.equals("Host", ignoreCase = true)) {
                reqBuilder.header(k, v)
            }
        }
        return runCatching {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return false
                val body = resp.body ?: return false
                val total = if (expectedTotal > 0L) expectedTotal else body.contentLength()
                RandomAccessFile(destFile, "rw").use { raf ->
                    val seekPos = if (resp.code == 206) existing else 0L
                    if (resp.code != 206) raf.setLength(0L)
                    raf.seek(seekPos)
                    var done = seekPos
                    val buf = ByteArray(bufferBytes)
                    body.byteStream().use { input ->
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            if (cancelFlag.get() || pauseFlag.get()) return false
                            raf.write(buf, 0, read)
                            done += read
                            onBytes(done, total.coerceAtLeast(done))
                        }
                    }
                }
                true
            }
        }.getOrDefault(false)
    }

    private fun probeRangeSize(client: OkHttpClient, stream: DirectStream): Long? {
        val reqBuilder = Request.Builder()
            .url(stream.url)
            .header("Range", "bytes=0-0")
        stream.headers.forEach { (k, v) ->
            if (!k.equals("Range", ignoreCase = true) && !k.equals("Host", ignoreCase = true)) {
                reqBuilder.header(k, v)
            }
        }
        return runCatching {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code != 206) return null
                val contentRange = resp.header("Content-Range") ?: return null
                contentRange.substringAfter('/').trim().toLongOrNull()?.takeIf { it > 0L }
            }
        }.getOrNull()
    }
}
