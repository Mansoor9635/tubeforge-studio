package com.tubeforge.studio.engine

import com.tubeforge.studio.data.FormatOption
import com.tubeforge.studio.data.MediaCarouselItem
import com.tubeforge.studio.data.MediaSourceInfo
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object LocalFacebookHelper {

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

    private val OG_META_REGEX = Regex(
        """<meta\s+[^>]*?(?:property|name)=["'](og:[a-z:]+)["'][^>]*?content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val OG_META_REV_REGEX = Regex(
        """<meta\s+[^>]*?content=["']([^"']+)["'][^>]*?(?:property|name)=["'](og:[a-z:]+)["']""",
        RegexOption.IGNORE_CASE,
    )

    private val httpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun extractFbId(url: String): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: return UUID.randomUUID().toString().take(8)
        val query = uri.rawQuery.orEmpty()
        for (key in listOf("v", "fbid", "story_fbid")) {
            val found = query.split('&').firstOrNull { it.startsWith("$key=") }?.substringAfter('=')
            if (!found.isNullOrBlank()) {
                return found.replace(Regex("[^A-Za-z0-9_-]"), "").take(24).ifBlank { UUID.randomUUID().toString().take(8) }
            }
        }
        val lastSeg = uri.rawPath.orEmpty().split('/').lastOrNull { it.isNotBlank() }.orEmpty()
        return lastSeg.replace(Regex("[^A-Za-z0-9_-]"), "").take(24).ifBlank { UUID.randomUUID().toString().take(8) }
    }

    fun normalizeFriendlyError(message: String): String {
        val lower = message.lowercase()
        return when {
            listOf("login", "sign in", "private", "cookies", "cannot parse data", "you must log in", "checkpoint", "401", "403")
                .any { it in lower } ->
                "This Facebook video, post, or story is private, unavailable, or requires login. Only publicly accessible Facebook media can be downloaded."
            "rate-limit" in lower || "429" in lower ->
                "Facebook temporarily rate-limited this request. Please wait a minute and try again."
            else -> "Could not fetch Facebook media: $message"
        }
    }

    private fun htmlUnescape(input: String): String = input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&#x2F;", "/")
        .replace("&#064;", "@")

    private fun parseOgTags(pageHtml: String): MutableMap<String, String> {
        val tags = mutableMapOf<String, String>()
        OG_META_REGEX.findAll(pageHtml).forEach { m ->
            tags.putIfAbsent(m.groupValues[1].lowercase(), htmlUnescape(m.groupValues[2]))
        }
        OG_META_REV_REGEX.findAll(pageHtml).forEach { m ->
            tags.putIfAbsent(m.groupValues[2].lowercase(), htmlUnescape(m.groupValues[1]))
        }
        return tags
    }

    fun fetchPublicOgInfo(url: String): Map<String, String> {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")
            .get()
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val code = resp.code
            if (code in setOf(301, 302, 303, 307, 308)) {
                val loc = resp.header("Location")?.lowercase().orEmpty()
                if ("login" in loc || "checkpoint" in loc) {
                    throw SecurityException(
                        "This Facebook post or story requires login. Only publicly accessible posts and videos can be downloaded."
                    )
                }
                throw SecurityException(
                    "This Facebook post or story is private or unavailable. Only public media can be downloaded."
                )
            }
            if (code == 401 || code == 403) {
                throw SecurityException(
                    "Facebook restricted access to this post or story. Only public media can be downloaded."
                )
            }
            if (code != 200) {
                throw IOException("Could not read public Facebook post metadata (HTTP $code).")
            }
            val text = resp.body?.string().orEmpty()
            val tags = parseOgTags(text)
            if (!tags["og:video:secure_url"].isNullOrBlank() || !tags["og:video"].isNullOrBlank() || !tags["og:image"].isNullOrBlank()) {
                return tags
            }
            throw SecurityException(
                "This Facebook video, post, or story is private, unavailable, or requires login. Only publicly accessible media can be downloaded."
            )
        }
    }

    fun buildInfoFromOg(url: String, tags: Map<String, String>): MediaSourceInfo {
        val fbId = extractFbId(url)
        val rawVideo = tags["og:video:secure_url"] ?: tags["og:video"]
        val hasVideo = !rawVideo.isNullOrBlank() && LocalValidators.isAllowedFacebookCdnUrl(rawVideo)
        val rawThumb = tags["og:image"]
        val thumb = if (!rawThumb.isNullOrBlank() && LocalValidators.isAllowedFacebookCdnUrl(rawThumb)) rawThumb else null
        var title = (tags["og:title"] ?: "Facebook Post $fbId").trim()
        if (title.length > 140) title = title.take(137).trimEnd() + "..."
        var desc = (tags["og:description"] ?: "").trim()
        if (desc.length > 320) desc = desc.take(317).trimEnd() + "..."

        val item = MediaCarouselItem(index = 1, kind = if (hasVideo) "video" else "image", thumbnail = thumb)
        val formats = if (hasVideo) {
            listOf(FormatOption(formatId = "og_video", label = "Original Video (MP4)", ext = "mp4", hasVideo = true, hasAudio = true))
        } else {
            listOf(FormatOption(formatId = "og_image", label = "Original Image (JPG)", ext = "jpg", hasVideo = false, hasAudio = false))
        }
        return MediaSourceInfo(
            videoId = fbId,
            title = title,
            thumbnail = thumb,
            webpageUrl = url,
            description = desc.ifBlank { null },
            qualityChoices = listOf("best"),
            formats = formats,
            platform = "facebook",
            mediaType = if (hasVideo) "video" else "image",
            itemCount = 1,
            items = listOf(item),
        )
    }

    private fun guessImageExt(contentType: String, url: String): String {
        val ct = contentType.substringBefore(';').trim().lowercase()
        return when (ct) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            else -> {
                val pathExt = runCatching { URI(url).rawPath }.getOrNull().orEmpty()
                    .substringAfterLast('.', "")
                    .lowercase()
                when (pathExt) {
                    "jpg", "jpeg" -> "jpg"
                    "png", "webp", "gif" -> pathExt
                    else -> "jpg"
                }
            }
        }
    }

    fun downloadCdnAsset(assetUrl: String, destDir: File, baseName: String, expectedKind: String): File {
        if (!LocalValidators.isAllowedFacebookCdnUrl(assetUrl)) {
            throw SecurityException("Refusing to download from an unrecognized media host.")
        }
        val req = Request.Builder()
            .url(assetUrl)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("Facebook CDN returned HTTP ${resp.code}.")
            }
            val contentType = resp.header("Content-Type").orEmpty()
            val ext = if (expectedKind == "image") guessImageExt(contentType, assetUrl) else "mp4"
            val outFile = File(destDir, "$baseName.$ext")
            val body = resp.body ?: throw IOException("Facebook CDN returned an empty body.")
            body.byteStream().use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            if (!outFile.isFile || outFile.length() == 0L) {
                outFile.delete()
                throw IOException("Downloaded media file was empty.")
            }
            return outFile
        }
    }

    fun packageCarouselZip(files: List<File>, destZip: File, safeStem: String) {
        ZipOutputStream(FileOutputStream(destZip)).use { zos ->
            files.forEachIndexed { idx, file ->
                val ext = file.extension.lowercase().ifBlank { "bin" }
                val entryName = "${safeStem}_item_%02d.%s".format(idx + 1, ext)
                zos.putNextEntry(ZipEntry(entryName))
                file.inputStream().use { input -> input.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }
}
