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

object LocalInstagramHelper {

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
    private val SHORTCODE_REGEX = Regex("""/(?:p|reel|reels|tv|share(?:/(?:p|reel))?)/([A-Za-z0-9_-]+)""")
    private val EMBED_IMG_REGEX = Regex("""class="EmbeddedMediaImage"[^>]+src="(https://[^"]+)"""")
    private val EMBED_CAPTION_USER_REGEX = Regex("""class="CaptionUsername"[^>]*>([^<]+)<""")

    private val httpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun extractShortcode(url: String): String {
        val path = runCatching { URI(url).rawPath }.getOrNull().orEmpty()
        return SHORTCODE_REGEX.find(path)?.groupValues?.get(1) ?: UUID.randomUUID().toString().take(8)
    }

    fun normalizeFriendlyError(message: String): String {
        val lower = message.lowercase()
        return when {
            listOf("login", "sign in", "private", "cookies", "empty media response", "401").any { it in lower } ->
                "This Instagram post is private, unavailable, or requires login. Only publicly accessible posts and reels can be downloaded."
            "rate-limit" in lower || "429" in lower ->
                "Instagram temporarily rate-limited this request. Please wait a minute and try again."
            else -> "Could not fetch Instagram media: $message"
        }
    }

    private fun htmlUnescape(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&#x2F;", "/")
            .replace("&#064;", "@")
    }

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
        val shortcode = extractShortcode(url)
        val candidates = buildList {
            add(url)
            if ("/p/" in url || "/reel/" in url || "/reels/" in url) {
                add("https://www.instagram.com/p/$shortcode/embed/captioned/")
            }
        }
        var lastError: String? = null

        for (candidate in candidates) {
            val req = Request.Builder()
                .url(candidate)
                .header("User-Agent", USER_AGENT)
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()

            try {
                httpClient.newCall(req).execute().use { resp ->
                    val code = resp.code
                    if (code in setOf(301, 302, 303, 307, 308)) {
                        val loc = resp.header("Location")?.lowercase().orEmpty()
                        if ("login" in loc || "challenge" in loc || "checkpoint" in loc) {
                            throw SecurityException(
                                "This Instagram post is private or requires login. Only publicly accessible posts and reels can be downloaded."
                            )
                        }
                        return@use
                    }
                    if (code == 401 || code == 403) {
                        throw SecurityException(
                            "Instagram restricted access to this post. Only public posts and reels can be downloaded."
                        )
                    }
                    if (code != 200) {
                        lastError = "HTTP $code"
                        return@use
                    }
                    val text = resp.body?.string().orEmpty()
                    if ("accounts/login" in text && "og:image" !in text && "og:video" !in text) {
                        throw SecurityException(
                            "This Instagram post requires login. Only publicly accessible posts and reels can be downloaded."
                        )
                    }
                    val tags = parseOgTags(text)
                    if (!tags["og:video"].isNullOrBlank() || !tags["og:image"].isNullOrBlank()) {
                        return tags
                    }
                    val embedMatch = EMBED_IMG_REGEX.find(text)
                    if (embedMatch != null) {
                        val imgUrl = htmlUnescape(embedMatch.groupValues[1])
                        if (LocalValidators.isAllowedInstagramCdnUrl(imgUrl)) {
                            tags["og:image"] = imgUrl
                            EMBED_CAPTION_USER_REGEX.find(text)?.let { u ->
                                tags["og:title"] = "Post by ${htmlUnescape(u.groupValues[1])}"
                            }
                            return tags
                        }
                    }
                }
            } catch (e: SecurityException) {
                throw e
            } catch (e: IOException) {
                lastError = e.message
            }
        }

        if (lastError != null) {
            throw IOException("Could not read public Instagram post metadata ($lastError).")
        }
        throw SecurityException(
            "This Instagram post is private, unavailable, or requires login. Only publicly accessible posts and reels can be downloaded."
        )
    }

    fun buildInfoFromOg(url: String, tags: Map<String, String>): MediaSourceInfo {
        val shortcode = extractShortcode(url)
        val rawVideo = tags["og:video"]
        val hasVideo = !rawVideo.isNullOrBlank() && LocalValidators.isAllowedInstagramCdnUrl(rawVideo)
        val rawThumb = tags["og:image"]
        val thumb = if (!rawThumb.isNullOrBlank() && LocalValidators.isAllowedInstagramCdnUrl(rawThumb)) rawThumb else null
        var title = (tags["og:title"] ?: "Instagram Post $shortcode").trim()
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
            videoId = shortcode,
            title = title,
            thumbnail = thumb,
            webpageUrl = url,
            description = desc.ifBlank { null },
            qualityChoices = listOf("best"),
            formats = formats,
            platform = "instagram",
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
        if (!LocalValidators.isAllowedInstagramCdnUrl(assetUrl)) {
            throw SecurityException("Refusing to download from an unrecognized media host.")
        }
        val req = Request.Builder()
            .url(assetUrl)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("Instagram CDN returned HTTP ${resp.code}.")
            }
            val contentType = resp.header("Content-Type").orEmpty()
            val ext = if (expectedKind == "image") guessImageExt(contentType, assetUrl) else "mp4"
            val outFile = File(destDir, "$baseName.$ext")
            val body = resp.body ?: throw IOException("Instagram CDN returned an empty body.")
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
                val entryName = "${safeStem}_slide_%02d.%s".format(idx + 1, ext)
                zos.putNextEntry(ZipEntry(entryName))
                file.inputStream().use { input -> input.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }
}
