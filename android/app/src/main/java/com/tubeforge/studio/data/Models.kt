package com.tubeforge.studio.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileDescriptor(
    val key: String,
    val ext: String,
    val kind: String,
    val label: String,
    val description: String,
    @SerialName("supports_audio_bitrate") val supportsAudioBitrate: Boolean = false,
    @SerialName("supports_resolution") val supportsResolution: Boolean = false,
)

@Serializable
data class HealthStatus(
    val status: String,
    @SerialName("yt_dlp_available") val ytDlpAvailable: Boolean = false,
    @SerialName("yt_dlp_version") val ytDlpVersion: String? = null,
    @SerialName("ffmpeg_available") val ffmpegAvailable: Boolean = false,
    @SerialName("ffmpeg_path") val ffmpegPath: String? = null,
    val profiles: List<ProfileDescriptor> = emptyList(),
)

@Serializable
data class MediaInspectRequest(
    val url: String,
)

@Serializable
data class MediaCarouselItem(
    val index: Int,
    val kind: String = "video",
    val thumbnail: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val duration: Double? = null,
)

@Serializable
data class FormatOption(
    @SerialName("format_id") val formatId: String = "",
    val label: String = "",
    val ext: String = "",
    val height: Int? = null,
    val fps: Double? = null,
    val filesize: Long? = null,
    @SerialName("has_video") val hasVideo: Boolean = true,
    @SerialName("has_audio") val hasAudio: Boolean = true,
    val vcodec: String? = null,
    val acodec: String? = null,
)

@Serializable
data class MediaSourceInfo(
    @SerialName("video_id") val videoId: String = "",
    val title: String = "",
    val uploader: String? = null,
    val duration: Double? = null,
    @SerialName("duration_string") val durationString: String? = null,
    @SerialName("view_count") val viewCount: Long? = null,
    @SerialName("upload_date") val uploadDate: String? = null,
    val thumbnail: String? = null,
    @SerialName("webpage_url") val webpageUrl: String = "",
    val description: String? = null,
    @SerialName("quality_choices") val qualityChoices: List<String> = emptyList(),
    val formats: List<FormatOption> = emptyList(),
    val platform: String = "youtube",
    @SerialName("media_type") val mediaType: String = "video",
    @SerialName("item_count") val itemCount: Int = 1,
    val items: List<MediaCarouselItem> = emptyList(),
)

@Serializable
data class MediaDownloadRequest(
    val url: String,
    val mode: String = "video",
    @SerialName("target_format") val targetFormat: String = "mp4",
    val quality: String = "1080",
    @SerialName("audio_bitrate") val audioBitrate: String = "192k",
    @SerialName("quality_preset") val qualityPreset: String = "balanced",
    @SerialName("start_time") val startTime: String? = null,
    @SerialName("end_time") val endTime: String? = null,
    @SerialName("reencode_for_compatibility") val reencodeForCompatibility: Boolean = false,
)

@Serializable
data class MediaProbeInfo(
    @SerialName("file_id") val fileId: String = "",
    val filename: String = "",
    @SerialName("size_bytes") val sizeBytes: Long = 0L,
    val duration: Double? = null,
    @SerialName("duration_string") val durationString: String? = null,
    @SerialName("bitrate_kbps") val bitrateKbps: Int? = null,
    @SerialName("video_codec") val videoCodec: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val fps: Double? = null,
    @SerialName("audio_codec") val audioCodec: String? = null,
    @SerialName("sample_rate") val sampleRate: Int? = null,
    val channels: String? = null,
    val source: String = "upload",
)

@Serializable
data class MediaFileRecord(
    @SerialName("file_id") val fileId: String,
    val filename: String,
    val source: String,
    @SerialName("size_bytes") val sizeBytes: Long,
    @SerialName("created_at") val createdAt: String,
    val ext: String,
    @SerialName("mime_type") val mimeType: String,
    val probe: MediaProbeInfo? = null,
)

@Serializable
data class ConvertRequest(
    @SerialName("source_file_id") val sourceFileId: String,
    @SerialName("target_format") val targetFormat: String = "mp4",
    @SerialName("quality_preset") val qualityPreset: String = "balanced",
    val resolution: String = "original",
    @SerialName("audio_bitrate") val audioBitrate: String = "192k",
    @SerialName("start_time") val startTime: String? = null,
    @SerialName("end_time") val endTime: String? = null,
    @SerialName("mute_audio") val muteAudio: Boolean = false,
    val fps: Int? = null,
)

@Serializable
data class JobRecord(
    @SerialName("job_id") val jobId: String,
    val kind: String,
    val status: String,
    val title: String,
    @SerialName("stage_label") val stageLabel: String,
    val progress: Double = 0.0,
    val speed: String? = null,
    val eta: String? = null,
    val error: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("target_format") val targetFormat: String,
    @SerialName("output_file_id") val outputFileId: String? = null,
    @SerialName("output_filename") val outputFilename: String? = null,
    @SerialName("output_size_bytes") val outputSizeBytes: Long? = null,
    @SerialName("source_size_bytes") val sourceSizeBytes: Long? = null,
    val thumbnail: String? = null,
    @SerialName("source_url") val sourceUrl: String? = null,
    val mode: String = "video",
    val quality: String = "1080",
    @SerialName("audio_bitrate") val audioBitrate: String = "192k",
    @SerialName("quality_preset") val qualityPreset: String = "balanced",
    @SerialName("start_time") val startTime: String? = null,
    @SerialName("end_time") val endTime: String? = null,
    @SerialName("reencode_compat") val reencodeCompat: Boolean = false,
    val platform: String = "youtube",
) {
    val isTerminal: Boolean
        get() = status == "completed" || status == "failed" || status == "cancelled"

    val isActive: Boolean
        get() = status == "queued" || status == "inspecting" || status == "downloading" || status == "converting"

    val isPaused: Boolean
        get() = status == "paused"
}

/** Pure helper returning an active or paused matching download job to prevent duplicate submissions. */
fun findMatchingActiveJob(jobs: List<JobRecord>, req: MediaDownloadRequest): JobRecord? {
    val target = req.url.trim()
    return jobs.firstOrNull { job ->
        (job.isActive || job.isPaused) &&
            job.sourceUrl?.trim() == target &&
            job.mode == req.mode &&
            job.quality == req.quality &&
            job.targetFormat == req.targetFormat &&
            job.startTime == req.startTime &&
            job.endTime == req.endTime
    }
}

@Serializable
data class ApiErrorDetail(
    val detail: String = "Request failed",
)

val NON_CONVERTIBLE_EXTS = setOf("zip", "jpg", "jpeg", "png", "webp")

fun formatBytes(bytes: Long?): String {
    if (bytes == null || bytes < 0L) return "-"
    if (bytes < 1024L) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB")
    var value = bytes.toDouble() / 1024.0
    var idx = 0
    while (value >= 1024.0 && idx < units.lastIndex) {
        value /= 1024.0
        idx++
    }
    return if (value >= 100.0) "%.0f %s".format(value, units[idx]) else "%.1f %s".format(value, units[idx])
}

data class WhatsAppStatusItem(
    val id: String,
    val name: String,
    val uriString: String,
    val isVideo: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val mimeType: String,
    val sourceLabel: String = "WhatsApp",
)

fun detectPlatform(url: String): String? {
    val trimmed = url.trim()
    val lower = trimmed.lowercase()
    return when {
        "instagram.com" in lower || "instagr.am" in lower -> "instagram"
        "facebook.com" in lower || "fb.watch" in lower -> "facebook"
        "youtube.com" in lower || "youtu.be" in lower -> "youtube"
        lower.startsWith("http://") || lower.startsWith("https://") -> {
            val host = runCatching { java.net.URI(trimmed).host }.getOrNull()
            if (!host.isNullOrBlank() && "." in host) "web" else null
        }
        else -> null
    }
}

/** Rough human-readable file size estimate for a selected quality & mode. */
fun MediaSourceInfo.estimatedBytesFor(quality: String, mode: String): Long? {
    if (mode == "audio") {
        val audioFmt = formats.firstOrNull { !it.hasVideo && it.hasAudio && it.filesize != null }
        if (audioFmt?.filesize != null) return audioFmt.filesize
        return duration?.let { (it * 24_000L).toLong() } // ~192 kbps
    }
    val targetH = quality.toIntOrNull()
    val videoMatch = if (targetH != null) {
        formats.filter { it.hasVideo && (it.height ?: 0) <= targetH && it.filesize != null }
            .maxByOrNull { it.height ?: 0 }
    } else {
        formats.filter { it.hasVideo && it.filesize != null }.maxByOrNull { it.height ?: 0 }
    }
    val audioSize = formats.firstOrNull { !it.hasVideo && it.hasAudio && it.filesize != null }?.filesize ?: 0L
    if (videoMatch?.filesize != null) {
        return videoMatch.filesize + if (videoMatch.hasAudio) 0L else audioSize
    }
    val dur = duration ?: return null
    val bytesPerSec = when (targetH) {
        2160 -> 1_600_000L
        1440 -> 900_000L
        1080 -> 450_000L
        720 -> 240_000L
        480 -> 130_000L
        360 -> 80_000L
        else -> 400_000L
    }
    return (dur * bytesPerSec).toLong()
}
