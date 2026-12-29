package com.tubeforge.studio.engine

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import kotlin.math.roundToInt

object LocalValidators {

    val ALLOWED_YOUTUBE_HOSTS = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
        "www.youtu.be",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com",
    )

    val ALLOWED_INSTAGRAM_HOSTS = setOf(
        "instagram.com",
        "www.instagram.com",
        "m.instagram.com",
        "instagr.am",
        "www.instagr.am",
    )

    private val ALLOWED_INSTAGRAM_CDN_SUFFIXES = listOf(
        ".cdninstagram.com",
        ".fbcdn.net",
        ".instagram.com",
    )

    val ALLOWED_FACEBOOK_HOSTS = setOf(
        "facebook.com",
        "www.facebook.com",
        "m.facebook.com",
        "web.facebook.com",
        "mbasic.facebook.com",
        "fb.watch",
        "www.fb.watch",
    )

    private val ALLOWED_FACEBOOK_CDN_SUFFIXES = listOf(
        ".fbcdn.net",
        ".facebook.com",
        ".fbsbx.com",
        ".cdninstagram.com",
    )

    private val WINDOWS_RESERVED_NAMES = setOf(
        "CON", "PRN", "AUX", "NUL",
        *(1..9).map { "COM$it" }.toTypedArray(),
        *(1..9).map { "LPT$it" }.toTypedArray(),
    )

    private val TIMESTAMP_REGEX = Regex(
        """^(?:(\d{1,3}):)?([0-5]?\d):([0-5]?\d(?:\.\d{1,3})?)$|^(\d+(?:\.\d{1,3})?)$"""
    )

    private val URL_EXTRACT_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

    /**
     * Safely extracts unique HTTP/HTTPS links from arbitrary pasted or shared text,
     * trimming trailing sentence punctuation while preserving balanced parentheses.
     */
    fun extractUrls(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        val results = LinkedHashSet<String>()
        for (match in URL_EXTRACT_REGEX.findAll(rawText)) {
            var candidate = match.value.trim()
            while (candidate.isNotEmpty()) {
                val last = candidate.last()
                val shouldTrim = last in charArrayOf('.', ',', ';', ':', '!', '?', '\'', '"', ']', '}') ||
                    (last == ')' && candidate.count { it == ')' } > candidate.count { it == '(' })
                if (shouldTrim) candidate = candidate.dropLast(1) else break
            }
            if (candidate.startsWith("http://", ignoreCase = true) ||
                candidate.startsWith("https://", ignoreCase = true)
            ) {
                results.add(candidate)
            }
        }
        return results.toList()
    }

    private fun parseSafeUri(rawUrl: String): Pair<String, URI> {
        val url = rawUrl.trim()
        if (url.isEmpty() || url.any { it == '\n' || it == '\r' || it == '\u0000' || it == '\t' }) {
            throw IllegalArgumentException("Invalid URL characters.")
        }
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            throw IllegalArgumentException("Malformed URL.")
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            throw IllegalArgumentException("URL must start with http:// or https://.")
        }
        return url to uri
    }

    private fun parseQueryParam(query: String?, key: String): String? {
        if (query.isNullOrBlank()) return null
        return query.split('&').firstNotNullOfOrNull { pair ->
            val parts = pair.split('=', limit = 2)
            if (parts.isNotEmpty() && parts[0] == key && parts.size == 2) {
                runCatching { URLDecoder.decode(parts[1], StandardCharsets.UTF_8.name()) }.getOrNull()
            } else {
                null
            }
        }
    }

    fun validateYouTubeUrl(rawUrl: String): String {
        val (url, uri) = parseSafeUri(rawUrl)
        val host = uri.host?.lowercase().orEmpty()
        if (host !in ALLOWED_YOUTUBE_HOSTS) {
            throw IllegalArgumentException("Please enter a valid YouTube URL (youtube.com, youtu.be, or music.youtube.com).")
        }
        val path = uri.rawPath.orEmpty().trim('/')
        if (host == "youtu.be" || host == "www.youtu.be") {
            if (path.isBlank()) throw IllegalArgumentException("Short youtu.be URL must include a video ID.")
            return url
        }
        if (path == "watch") {
            val videoId = parseQueryParam(uri.rawQuery, "v")
            if (videoId.isNullOrBlank()) {
                throw IllegalArgumentException("YouTube watch URL must include a video ID (?v=...).")
            }
            return url
        }
        val validPrefixes = listOf("shorts/", "live/", "embed/", "v/")
        if (validPrefixes.any { path.startsWith(it) }) {
            val parts = path.split('/', limit = 2)
            if (parts.size < 2 || parts[1].isBlank()) {
                throw IllegalArgumentException("YouTube URL is missing a video ID.")
            }
            return url
        }
        throw IllegalArgumentException("Please provide a direct YouTube video, Shorts, or Music track URL.")
    }

    fun validateInstagramUrl(rawUrl: String): String {
        val (url, uri) = parseSafeUri(rawUrl)
        val host = uri.host?.lowercase().orEmpty()
        if (host !in ALLOWED_INSTAGRAM_HOSTS) {
            throw IllegalArgumentException("Please enter a valid Instagram URL (instagram.com/p/..., /reel/..., or /tv/...).")
        }
        val segments = uri.rawPath.orEmpty().split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) {
            throw IllegalArgumentException("Instagram URL must point to a specific post, reel, or video.")
        }
        if (segments[0] in setOf("p", "reel", "reels", "tv", "share")) {
            if (segments.size >= 2 && segments[1].isNotBlank()) return url
            throw IllegalArgumentException("Instagram URL is missing a post or reel ID.")
        }
        if (segments.size >= 3 && segments[1] in setOf("p", "reel", "reels", "tv") && segments[2].isNotBlank()) {
            return url
        }
        if (segments[0] == "stories" && segments.size >= 3 && segments[2].isNotBlank()) {
            return url
        }
        throw IllegalArgumentException("Please provide a direct Instagram post (/p/), reel (/reel/), TV (/tv/), or story URL.")
    }

    fun validateFacebookUrl(rawUrl: String): String {
        val (url, uri) = parseSafeUri(rawUrl)
        val host = uri.host?.lowercase().orEmpty()
        if (host !in ALLOWED_FACEBOOK_HOSTS) {
            throw IllegalArgumentException(
                "Please enter a valid Facebook URL (facebook.com/reel/..., /watch, /posts/..., /stories/..., or fb.watch/...)."
            )
        }
        val segments = uri.rawPath.orEmpty().split('/').filter { it.isNotBlank() }
        if (host == "fb.watch" || host == "www.fb.watch") {
            if (segments.isEmpty()) throw IllegalArgumentException("Short fb.watch URL must include a video ID.")
            return url
        }
        if (segments.isEmpty()) {
            throw IllegalArgumentException("Facebook URL must point to a specific video, reel, post, or story.")
        }
        val first = segments[0].lowercase()
        if (first == "watch") {
            val v = parseQueryParam(uri.rawQuery, "v")
            if (!v.isNullOrBlank() || segments.size >= 2) return url
            throw IllegalArgumentException("Facebook watch URL must include a video ID (?v=...).")
        }
        if (first in setOf("reel", "reels", "videos", "share", "stories", "posts")) {
            if (segments.size >= 2 && segments[1].isNotBlank()) return url
            throw IllegalArgumentException("Facebook URL is missing a post, video, or story ID.")
        }
        if (first in setOf("photo", "photo.php", "permalink.php", "story.php", "video.php")) {
            if (listOf("fbid", "story_fbid", "v", "id").any { !parseQueryParam(uri.rawQuery, it).isNullOrBlank() }) {
                return url
            }
            throw IllegalArgumentException("Facebook link is missing its post or video identifier.")
        }
        if (segments.size >= 3 && segments[1].lowercase() in setOf("videos", "posts", "reel", "reels", "photos", "stories")) {
            return url
        }
        throw IllegalArgumentException(
            "Please provide a direct Facebook video, reel (/reel/), post (/posts/), watch (fb.watch), or story (/stories/) URL."
        )
    }

    private fun isPrivateOrLocalHost(host: String): Boolean {
        val h = host.lowercase().trim('[', ']')
        if (h == "localhost" || h.endsWith(".local") || h == "::1") return true
        val parts = h.split('.')
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 }) {
            val a = parts[0].toInt()
            val b = parts[1].toInt()
            return a == 127 || a == 10 || a == 0 || (a == 192 && b == 168) || (a == 172 && b in 16..31) || (a == 169 && b == 254)
        }
        return false
    }

    fun validateGenericWebUrl(rawUrl: String): String {
        val (url, uri) = parseSafeUri(rawUrl)
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank() || "." !in host || isPrivateOrLocalHost(host)) {
            throw IllegalArgumentException("That doesn't look like a valid public link.")
        }
        return url
    }

    fun detectMediaPlatform(rawUrl: String): String {
        val (_, uri) = parseSafeUri(rawUrl)
        val host = uri.host?.lowercase().orEmpty()
        return when {
            host in ALLOWED_YOUTUBE_HOSTS -> "youtube"
            host in ALLOWED_INSTAGRAM_HOSTS -> "instagram"
            host in ALLOWED_FACEBOOK_HOSTS -> "facebook"
            host.isNotBlank() && "." in host && !isPrivateOrLocalHost(host) -> "web"
            else -> throw IllegalArgumentException(
                "That doesn't look like a link. Copy a full URL and paste it again."
            )
        }
    }

    fun validateMediaUrl(rawUrl: String): Pair<String, String> {
        val platform = detectMediaPlatform(rawUrl)
        val cleaned = when (platform) {
            "youtube" -> validateYouTubeUrl(rawUrl)
            "facebook" -> validateFacebookUrl(rawUrl)
            "instagram" -> validateInstagramUrl(rawUrl)
            else -> validateGenericWebUrl(rawUrl)
        }
        return cleaned to platform
    }

    fun isAllowedInstagramCdnUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        if (uri.scheme?.lowercase() != "https") return false
        val host = uri.host?.lowercase().orEmpty()
        return ALLOWED_INSTAGRAM_CDN_SUFFIXES.any { suffix ->
            host == suffix.removePrefix(".") || host.endsWith(suffix)
        }
    }

    fun isAllowedFacebookCdnUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        if (uri.scheme?.lowercase() != "https") return false
        val host = uri.host?.lowercase().orEmpty()
        return ALLOWED_FACEBOOK_CDN_SUFFIXES.any { suffix ->
            host == suffix.removePrefix(".") || host.endsWith(suffix)
        }
    }

    fun parseTimestamp(value: String?): Double? {
        if (value == null) return null
        val cleaned = value.trim()
        if (cleaned.isEmpty()) return null
        val match = TIMESTAMP_REGEX.matchEntire(cleaned)
            ?: throw IllegalArgumentException(
                "Invalid timestamp '$value'. Use seconds (e.g. 90), MM:SS (01:30), or HH:MM:SS (01:02:03)."
            )
        val plainSecs = match.groupValues[4]
        val total = if (plainSecs.isNotEmpty()) {
            plainSecs.toDouble()
        } else {
            val hours = match.groupValues[1].toIntOrNull() ?: 0
            val mins = match.groupValues[2].toInt()
            val secs = match.groupValues[3].toDouble()
            hours * 3600.0 + mins * 60.0 + secs
        }
        if (total < 0.0) throw IllegalArgumentException("Timestamp cannot be negative.")
        return kotlin.math.round(total * 1000.0) / 1000.0
    }

    fun validateTrimRange(startTime: String?, endTime: String?): Pair<Double?, Double?> {
        val startSec = parseTimestamp(startTime)
        val endSec = parseTimestamp(endTime)
        if (startSec != null && endSec != null && endSec <= startSec) {
            throw IllegalArgumentException("End time must be greater than start time.")
        }
        return startSec to endSec
    }

    fun sanitizeFilename(name: String, fallback: String = "media", maxLen: Int = 100): String {
        val leaf = name.replace('\\', '/').substringAfterLast('/')
        var cleaned = leaf
            .replace(Regex("""[<>:"/\\|?*\u0000-\u001f]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '.')
        if (cleaned.isEmpty()) cleaned = fallback
        if (cleaned.length > maxLen) {
            cleaned = cleaned.take(maxLen).trimEnd(' ', '.')
        }
        if (cleaned.uppercase() in WINDOWS_RESERVED_NAMES) {
            cleaned = "${cleaned}_file"
        }
        return cleaned.ifEmpty { fallback }
    }

    fun formatDuration(seconds: Double?): String? {
        if (seconds == null || seconds < 0.0) return null
        val whole = seconds.roundToInt()
        val hrs = whole / 3600
        val rem = whole % 3600
        val mins = rem / 60
        val secs = rem % 60
        return if (hrs > 0) {
            "%d:%02d:%02d".format(hrs, mins, secs)
        } else {
            "%d:%02d".format(mins, secs)
        }
    }

    fun guessMimeType(filename: String): String {
        return when (filename.substringAfterLast('.', "").lowercase()) {
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"
            "gif" -> "image/gif"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "ogg" -> "audio/ogg"
            "opus" -> "audio/opus"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }
    }
}
