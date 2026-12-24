package com.tubeforge.studio.engine

import com.tubeforge.studio.data.ProfileDescriptor
import java.io.File

data class ConversionProfile(
    val key: String,
    val ext: String,
    val kind: String, // "video", "audio", "animation"
    val label: String,
    val description: String,
    val vcodec: String? = null,
    val acodec: String? = null,
    val crfMap: Map<String, Int> = emptyMap(),
    val extraArgs: List<String> = emptyList(),
    val supportsAudioBitrate: Boolean = false,
    val supportsResolution: Boolean = false,
) {
    fun toDescriptor(): ProfileDescriptor = ProfileDescriptor(
        key = key,
        ext = ext,
        kind = kind,
        label = label,
        description = description,
        supportsAudioBitrate = supportsAudioBitrate,
        supportsResolution = supportsResolution,
    )
}

object ConversionProfiles {

    val ALL: Map<String, ConversionProfile> = linkedMapOf(
        "mp4" to ConversionProfile(
            key = "mp4",
            ext = "mp4",
            kind = "video",
            label = "MP4 (H.264 / AAC)",
            description = "Universal playback across phones, browsers, and TVs.",
            vcodec = "libx264",
            acodec = "aac",
            crfMap = mapOf("high" to 18, "balanced" to 23, "compact" to 28),
            extraArgs = listOf("-pix_fmt", "yuv420p", "-movflags", "+faststart", "-preset", "veryfast"),
            supportsAudioBitrate = true,
            supportsResolution = true,
        ),
        "mp4_hevc" to ConversionProfile(
            key = "mp4_hevc",
            ext = "mp4",
            kind = "video",
            label = "MP4 (H.265 / HEVC)",
            description = "Higher compression efficiency for smaller 1080p/4K files.",
            vcodec = "libx265",
            acodec = "aac",
            crfMap = mapOf("high" to 22, "balanced" to 27, "compact" to 32),
            extraArgs = listOf("-pix_fmt", "yuv420p", "-movflags", "+faststart", "-tag:v", "hvc1", "-preset", "veryfast"),
            supportsAudioBitrate = true,
            supportsResolution = true,
        ),
        "mkv" to ConversionProfile(
            key = "mkv",
            ext = "mkv",
            kind = "video",
            label = "MKV (Matroska)",
            description = "Flexible archival container with H.264 + AAC.",
            vcodec = "libx264",
            acodec = "aac",
            crfMap = mapOf("high" to 18, "balanced" to 23, "compact" to 28),
            extraArgs = listOf("-pix_fmt", "yuv420p", "-preset", "veryfast"),
            supportsAudioBitrate = true,
            supportsResolution = true,
        ),
        "webm" to ConversionProfile(
            key = "webm",
            ext = "webm",
            kind = "video",
            label = "WebM (VP9 / Opus)",
            description = "Open web-optimized video container.",
            vcodec = "libvpx-vp9",
            acodec = "libopus",
            crfMap = mapOf("high" to 24, "balanced" to 31, "compact" to 37),
            extraArgs = listOf("-b:v", "0", "-row-mt", "1", "-deadline", "realtime", "-cpu-used", "4"),
            supportsAudioBitrate = true,
            supportsResolution = true,
        ),
        "mov" to ConversionProfile(
            key = "mov",
            ext = "mov",
            kind = "video",
            label = "MOV (QuickTime)",
            description = "Apple/editing-friendly H.264 QuickTime container.",
            vcodec = "libx264",
            acodec = "aac",
            crfMap = mapOf("high" to 18, "balanced" to 23, "compact" to 28),
            extraArgs = listOf("-pix_fmt", "yuv420p", "-movflags", "+faststart", "-preset", "veryfast"),
            supportsAudioBitrate = true,
            supportsResolution = true,
        ),
        "avi" to ConversionProfile(
            key = "avi",
            ext = "avi",
            kind = "video",
            label = "AVI (MPEG-4 / MP3)",
            description = "Legacy desktop player compatible container.",
            vcodec = "mpeg4",
            acodec = "libmp3lame",
            crfMap = mapOf("high" to 3, "balanced" to 5, "compact" to 8),
            supportsAudioBitrate = true,
            supportsResolution = true,
        ),
        "gif" to ConversionProfile(
            key = "gif",
            ext = "gif",
            kind = "animation",
            label = "GIF (Animated)",
            description = "Palette-optimized animated GIF clip.",
            vcodec = "gif",
            supportsResolution = true,
        ),
        "mp3" to ConversionProfile(
            key = "mp3",
            ext = "mp3",
            kind = "audio",
            label = "MP3 Audio",
            description = "Widely compatible lossy audio.",
            acodec = "libmp3lame",
            supportsAudioBitrate = true,
        ),
        "m4a" to ConversionProfile(
            key = "m4a",
            ext = "m4a",
            kind = "audio",
            label = "M4A (AAC Audio)",
            description = "Modern efficient AAC audio container.",
            acodec = "aac",
            extraArgs = listOf("-movflags", "+faststart"),
            supportsAudioBitrate = true,
        ),
        "wav" to ConversionProfile(
            key = "wav",
            ext = "wav",
            kind = "audio",
            label = "WAV (Uncompressed PCM)",
            description = "Lossless uncompressed studio audio.",
            acodec = "pcm_s16le",
        ),
        "flac" to ConversionProfile(
            key = "flac",
            ext = "flac",
            kind = "audio",
            label = "FLAC (Lossless)",
            description = "Compressed lossless archival audio.",
            acodec = "flac",
        ),
        "ogg" to ConversionProfile(
            key = "ogg",
            ext = "ogg",
            kind = "audio",
            label = "OGG (Vorbis)",
            description = "Open-source Vorbis audio container.",
            acodec = "libvorbis",
            supportsAudioBitrate = true,
        ),
        "opus" to ConversionProfile(
            key = "opus",
            ext = "opus",
            kind = "audio",
            label = "Opus Audio",
            description = "Ultra-efficient modern audio codec.",
            acodec = "libopus",
            supportsAudioBitrate = true,
        ),
    )

    val DESCRIPTORS: List<ProfileDescriptor> = ALL.values.map { it.toDescriptor() }

    private val ALLOWED_RESOLUTIONS = setOf("original", "2160", "1440", "1080", "720", "480", "360")
    private val ALLOWED_AUDIO_BITRATES = setOf("320k", "256k", "192k", "128k", "96k")
    private val ALLOWED_PRESETS = setOf("high", "balanced", "compact")

    fun buildFfmpegCommand(
        ffmpegExe: String,
        inputFile: File,
        outputFile: File,
        targetFormat: String,
        qualityPreset: String = "balanced",
        resolution: String = "original",
        audioBitrate: String = "192k",
        startSec: Double? = null,
        endSec: Double? = null,
        muteAudio: Boolean = false,
        fps: Int? = null,
    ): List<String> {
        val profile = ALL[targetFormat]
            ?: throw IllegalArgumentException("Unsupported target format: $targetFormat")
        if (qualityPreset !in ALLOWED_PRESETS) {
            throw IllegalArgumentException("Unsupported quality preset: $qualityPreset")
        }
        if (resolution !in ALLOWED_RESOLUTIONS) {
            throw IllegalArgumentException("Unsupported resolution: $resolution")
        }
        if (audioBitrate !in ALLOWED_AUDIO_BITRATES) {
            throw IllegalArgumentException("Unsupported audio bitrate: $audioBitrate")
        }

        val cmd = mutableListOf(ffmpegExe, "-hide_banner", "-loglevel", "error")

        if (startSec != null) {
            cmd.add("-ss")
            cmd.add("%.3f".format(startSec))
        }

        cmd.add("-i")
        cmd.add(inputFile.absolutePath)

        if (endSec != null) {
            val dur = endSec - (startSec ?: 0.0)
            if (dur <= 0.0) throw IllegalArgumentException("End time must be greater than start time.")
            cmd.add("-t")
            cmd.add("%.3f".format(dur))
        }

        cmd.add("-progress")
        cmd.add("pipe:1")
        cmd.add("-nostats")

        when (profile.kind) {
            "audio" -> {
                cmd.add("-vn")
                profile.acodec?.let {
                    cmd.add("-c:a")
                    cmd.add(it)
                }
                if (profile.supportsAudioBitrate) {
                    cmd.add("-b:a")
                    cmd.add(audioBitrate)
                }
                cmd.addAll(profile.extraArgs)
            }

            "animation" -> {
                val gifFps = fps ?: 15
                val scaleExpr = if (resolution != "original") {
                    "scale=-2:'min(ih,${resolution.toInt()})':flags=lanczos"
                } else {
                    "scale='min(iw,640)':-1:flags=lanczos"
                }
                val filterGraph =
                    "fps=$gifFps,$scaleExpr,split[s0][s1];[s0]palettegen=stats_mode=diff[p];[s1][p]paletteuse=dither=bayer:bayer_scale=5:diff_mode=rectangle"
                cmd.addAll(listOf("-an", "-vf", filterGraph, "-loop", "0"))
            }

            else -> {
                val vfParts = mutableListOf<String>()
                if (resolution != "original") {
                    vfParts.add("scale=-2:'min(ih,${resolution.toInt()})'")
                } else if (profile.vcodec == "libx264" || profile.vcodec == "libx265") {
                    vfParts.add("scale=trunc(iw/2)*2:trunc(ih/2)*2")
                }
                if (fps != null) {
                    vfParts.add("fps=$fps")
                }
                if (vfParts.isNotEmpty()) {
                    cmd.add("-vf")
                    cmd.add(vfParts.joinToString(","))
                }
                profile.vcodec?.let {
                    cmd.add("-c:v")
                    cmd.add(it)
                }
                val crf = profile.crfMap[qualityPreset]
                if (crf != null) {
                    val flag = if (profile.vcodec == "mpeg4") "-q:v" else "-crf"
                    cmd.add(flag)
                    cmd.add(crf.toString())
                }
                cmd.addAll(profile.extraArgs)
                if (muteAudio || profile.acodec == null) {
                    cmd.add("-an")
                } else {
                    cmd.add("-c:a")
                    cmd.add(profile.acodec)
                    if (profile.supportsAudioBitrate) {
                        cmd.add("-b:a")
                        cmd.add(audioBitrate)
                    }
                }
            }
        }

        cmd.add("-y")
        cmd.add(outputFile.absolutePath)
        return cmd
    }
}
