package com.tubeforge.studio.engine

import java.net.SocketTimeoutException
import java.net.UnknownHostException

enum class FriendlyErrorKind {
    OFFLINE,
    INVALID_LINK,
    UNSUPPORTED_SITE,
    PRIVATE_CONTENT,
    LOW_STORAGE,
    WIFI_ONLY,
    RATE_LIMITED,
    PERMISSION_DENIED,
    FAILED,
}

data class FriendlyError(
    val kind: FriendlyErrorKind,
    val title: String,
    val message: String,
    val actionLabel: String = "Try again",
)

object ErrorMapper {

    fun map(raw: Throwable?): FriendlyError {
        val msg = raw?.message.orEmpty()
        return mapMessage(msg, raw)
    }

    fun mapMessage(rawMessage: String, throwable: Throwable? = null): FriendlyError {
        val lower = rawMessage.lowercase()
        return when {
            throwable is UnknownHostException ||
                "unable to resolve host" in lower ||
                "no address associated" in lower ||
                "network is unreachable" in lower ||
                "offline" in lower ||
                "failed to connect" in lower ->
                FriendlyError(
                    kind = FriendlyErrorKind.OFFLINE,
                    title = "You're offline",
                    message = "Check your connection and try again.",
                    actionLabel = "Try again",
                )

            "wi-fi only" in lower || "wifi only" in lower ->
                FriendlyError(
                    kind = FriendlyErrorKind.WIFI_ONLY,
                    title = "Waiting for Wi-Fi",
                    message = "Wi-Fi only is turned on in Settings. Connect to Wi-Fi or turn it off to download on mobile data.",
                    actionLabel = "Open Settings",
                )

            "not enough space" in lower || "low storage" in lower || "no space left" in lower || "enospc" in lower ->
                FriendlyError(
                    kind = FriendlyErrorKind.LOW_STORAGE,
                    title = "Not enough storage",
                    message = rawMessage.ifBlank { "Free up some space on your phone, then try again." },
                    actionLabel = "Open Library",
                )

            "malformed url" in lower ||
                "invalid url" in lower ||
                "must start with http" in lower ||
                "missing a video id" in lower ||
                "missing a post" in lower ||
                "doesn't look like a link" in lower ||
                "doesn't look like a valid" in lower ||
                "please enter a valid" in lower ||
                "not a valid" in lower ->
                FriendlyError(
                    kind = FriendlyErrorKind.INVALID_LINK,
                    title = "This link doesn't look right",
                    message = "Copy the full share link from the app or browser and paste it again.",
                    actionLabel = "Paste again",
                )

            "unsupported url" in lower ||
                "no suitable extractor" in lower ||
                "not supported" in lower ||
                "site isn't supported" in lower ->
                FriendlyError(
                    kind = FriendlyErrorKind.UNSUPPORTED_SITE,
                    title = "This link isn't supported yet",
                    message = "Try a public YouTube, Instagram, Facebook, or direct media page link.",
                    actionLabel = "Close",
                )

            listOf("private", "login", "sign in", "cookies", "members-only", "requires authentication", "401", "checkpoint", "account is private")
                .any { it in lower } ->
                FriendlyError(
                    kind = FriendlyErrorKind.PRIVATE_CONTENT,
                    title = "This post is private",
                    message = "Only public links can be saved. Posts that require sign-in aren't accessible.",
                    actionLabel = "Close",
                )

            "429" in lower || "rate-limit" in lower || "rate limit" in lower || "too many requests" in lower ->
                FriendlyError(
                    kind = FriendlyErrorKind.RATE_LIMITED,
                    title = "Too many requests",
                    message = "This site asked us to slow down. Wait a minute and try again.",
                    actionLabel = "Try again",
                )

            "permission" in lower || "access denied" in lower ->
                FriendlyError(
                    kind = FriendlyErrorKind.PERMISSION_DENIED,
                    title = "Access needed",
                    message = "Grant permission so TubeForge can read or save this item.",
                    actionLabel = "Allow access",
                )

            throwable is SocketTimeoutException || "timed out" in lower || "timeout" in lower ->
                FriendlyError(
                    kind = FriendlyErrorKind.FAILED,
                    title = "Connection timed out",
                    message = "The site took too long to respond. Try again on a stronger connection.",
                    actionLabel = "Try again",
                )

            "audio mode requires" in lower || "is an image" in lower || "no audio stream" in lower ->
                FriendlyError(
                    kind = FriendlyErrorKind.FAILED,
                    title = "Format unavailable",
                    message = rawMessage,
                    actionLabel = "Choose format",
                )

            else ->
                FriendlyError(
                    kind = FriendlyErrorKind.FAILED,
                    title = "Couldn't load this media",
                    message = cleanSummary(rawMessage),
                    actionLabel = "Try again",
                )
        }
    }

    private fun cleanSummary(raw: String): String {
        val cleaned = raw
            .replace(Regex("""ERROR:\s*\[[^\]]+]\s*[^:]*:\s*"""), "")
            .replace(Regex("""https?://\S+"""), "the source link")
            .lineSequence()
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            .orEmpty()
        return when {
            cleaned.isBlank() -> "Something went wrong while fetching this link. Try again in a moment."
            cleaned.length > 150 -> cleaned.take(147).trimEnd() + "..."
            else -> cleaned
        }
    }
}
