package com.tubeforge.studio.data

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(message: String, val statusCode: Int = 0) : IOException(message)

class TubeForgeApi {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    private val sseClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .build()

    private val eventSourceFactory = EventSources.createFactory(sseClient)

    private fun buildUrl(baseUrl: String, path: String): String =
        baseUrl.trimEnd('/') + path

    fun downloadUrl(baseUrl: String, fileId: String): String =
        buildUrl(baseUrl, "/api/media/files/$fileId/download")

    private suspend fun execute(request: Request): String = withContext(Dispatchers.IO) {
        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val msg = runCatching {
                    json.decodeFromString(ApiErrorDetail.serializer(), bodyStr).detail
                }.getOrElse {
                    bodyStr.ifBlank { "HTTP ${response.code} ${response.message}" }
                }
                throw ApiException(msg, response.code)
            }
            bodyStr
        }
    }

    suspend fun health(baseUrl: String): HealthStatus {
        val req = Request.Builder().url(buildUrl(baseUrl, "/api/health")).get().build()
        return json.decodeFromString(execute(req))
    }

    suspend fun inspectMedia(baseUrl: String, url: String): MediaSourceInfo {
        val payload = json.encodeToString(MediaInspectRequest(url))
        val req = Request.Builder()
            .url(buildUrl(baseUrl, "/api/media/inspect"))
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        return json.decodeFromString(execute(req))
    }

    suspend fun startDownload(baseUrl: String, requestBody: MediaDownloadRequest): JobRecord {
        val payload = json.encodeToString(requestBody)
        val req = Request.Builder()
            .url(buildUrl(baseUrl, "/api/media/download"))
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        return json.decodeFromString(execute(req))
    }

    suspend fun listFiles(baseUrl: String): List<MediaFileRecord> {
        val req = Request.Builder().url(buildUrl(baseUrl, "/api/media/files")).get().build()
        return json.decodeFromString(execute(req))
    }

    suspend fun probeFile(baseUrl: String, fileId: String): MediaProbeInfo {
        val req = Request.Builder().url(buildUrl(baseUrl, "/api/media/files/$fileId/probe")).get().build()
        return json.decodeFromString(execute(req))
    }

    suspend fun deleteFile(baseUrl: String, fileId: String) {
        val req = Request.Builder().url(buildUrl(baseUrl, "/api/media/files/$fileId")).delete().build()
        execute(req)
    }

    suspend fun startConvert(baseUrl: String, requestBody: ConvertRequest): JobRecord {
        val payload = json.encodeToString(requestBody)
        val req = Request.Builder()
            .url(buildUrl(baseUrl, "/api/media/convert"))
            .post(payload.toRequestBody(jsonMediaType))
            .build()
        return json.decodeFromString(execute(req))
    }

    suspend fun listJobs(baseUrl: String): List<JobRecord> {
        val req = Request.Builder().url(buildUrl(baseUrl, "/api/jobs")).get().build()
        return json.decodeFromString(execute(req))
    }

    suspend fun getJob(baseUrl: String, jobId: String): JobRecord {
        val req = Request.Builder().url(buildUrl(baseUrl, "/api/jobs/$jobId")).get().build()
        return json.decodeFromString(execute(req))
    }

    suspend fun cancelJob(baseUrl: String, jobId: String): JobRecord {
        val emptyBody = ByteArray(0).toRequestBody(null)
        val req = Request.Builder()
            .url(buildUrl(baseUrl, "/api/jobs/$jobId/cancel"))
            .post(emptyBody)
            .build()
        return json.decodeFromString(execute(req))
    }

    suspend fun deleteJob(baseUrl: String, jobId: String) {
        val req = Request.Builder().url(buildUrl(baseUrl, "/api/jobs/$jobId")).delete().build()
        execute(req)
    }

    suspend fun uploadMedia(
        baseUrl: String,
        contentResolver: ContentResolver,
        uri: Uri,
        displayName: String,
        mimeType: String,
        totalBytes: Long,
        onProgress: (Float) -> Unit,
    ): MediaFileRecord = withContext(Dispatchers.IO) {
        val mediaType = (mimeType.ifBlank { "application/octet-stream" }).toMediaType()
        val streamingBody = object : RequestBody() {
            override fun contentType() = mediaType
            override fun contentLength() = if (totalBytes > 0L) totalBytes else -1L

            override fun writeTo(sink: BufferedSink) {
                contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var sent = 0L
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        sink.write(buffer, 0, read)
                        sent += read
                        if (totalBytes > 0L) {
                            onProgress((sent.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                } ?: throw IOException("Unable to open selected media file.")
            }
        }

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", displayName, streamingBody)
            .build()

        val req = Request.Builder()
            .url(buildUrl(baseUrl, "/api/media/upload"))
            .post(multipart)
            .build()
        val bodyStr = execute(req)
        json.decodeFromString(bodyStr)
    }

    fun observeJobEvents(baseUrl: String, jobId: String): Flow<JobRecord> = callbackFlow {
        val req = Request.Builder()
            .url(buildUrl(baseUrl, "/api/jobs/$jobId/events"))
            .header("Accept", "text/event-stream")
            .build()

        val listener = object : EventSourceListener() {
            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                runCatching { json.decodeFromString(JobRecord.serializer(), data) }
                    .onSuccess { record ->
                        trySend(record)
                        if (record.isTerminal) {
                            eventSource.cancel()
                            close()
                        }
                    }
            }

            override fun onClosed(eventSource: EventSource) {
                close()
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                close(t)
            }
        }

        val source = eventSourceFactory.newEventSource(req, listener)
        awaitClose { source.cancel() }
    }
}
