"""Application configuration, workspace paths, and media conversion profiles."""

from __future__ import annotations

import os
import shutil
import sys
from dataclasses import dataclass, field
from pathlib import Path

APP_VERSION = "3.2.0"
GITHUB_REPO = "Mansoor9635/tubeforge-studio"


def is_frozen() -> bool:
    """Return True when running from a PyInstaller frozen bundle."""
    return bool(getattr(sys, "frozen", False))


def get_bundle_root() -> Path:
    """Return the root directory containing static/ and bundled assets."""
    if is_frozen() and hasattr(sys, "_MEIPASS"):
        return Path(sys._MEIPASS)  # type: ignore[attr-defined]
    return Path(__file__).resolve().parent.parent


PROJECT_ROOT = get_bundle_root()


def get_app_home() -> Path:
    """Return writable per-user app directory when frozen, else dev project root."""
    override = os.environ.get("YTMS_DATA_DIR")
    if override:
        base = Path(override).parent
        base.mkdir(parents=True, exist_ok=True)
        return base
    if is_frozen():
        local_app_data = os.environ.get("LOCALAPPDATA")
        base = Path(local_app_data) if local_app_data else (Path.home() / "AppData" / "Local")
        path = base / "TubeForgeStudio"
        path.mkdir(parents=True, exist_ok=True)
        return path
    return Path(__file__).resolve().parent.parent


def get_data_dir() -> Path:
    """Return the runtime data directory, honoring YTMS_DATA_DIR for tests/overrides."""
    override = os.environ.get("YTMS_DATA_DIR")
    if override:
        base = Path(override)
    elif is_frozen():
        base = get_app_home() / "data"
    else:
        base = PROJECT_ROOT / "data"
    base.mkdir(parents=True, exist_ok=True)
    return base


def get_subdir(name: str) -> Path:
    path = get_data_dir() / name
    path.mkdir(parents=True, exist_ok=True)
    return path


def get_ytdlp_cache_dir() -> Path:
    """Return a writable persistent yt-dlp cache dir (reuses player/n-sig data across runs)."""
    return get_subdir("ytdlp_cache")


def resolve_ffmpeg_executable() -> str | None:
    """Locate ffmpeg from env override, bundled binary, PATH, or imageio-ffmpeg."""
    env_override = os.environ.get("YTMS_FFMPEG_PATH")
    if env_override and Path(env_override).is_file():
        return env_override

    for candidate in (
        PROJECT_ROOT / "bin" / "ffmpeg.exe",
        Path(sys.executable).resolve().parent / "ffmpeg.exe",
    ):
        if candidate.is_file():
            return str(candidate)

    system_ffmpeg = shutil.which("ffmpeg")
    if system_ffmpeg:
        return system_ffmpeg

    try:
        import imageio_ffmpeg  # type: ignore

        bundled = imageio_ffmpeg.get_ffmpeg_exe()
        if bundled and Path(bundled).is_file():
            return bundled
    except Exception:
        return None
    return None


@dataclass(frozen=True)
class ConversionProfile:
    """Declarative FFmpeg encoding profile for an output format."""

    key: str
    ext: str
    kind: str  # "video", "audio", "animation"
    label: str
    description: str
    vcodec: str | None = None
    acodec: str | None = None
    crf_map: dict[str, int] = field(default_factory=dict)
    extra_args: tuple[str, ...] = ()
    supports_audio_bitrate: bool = False
    supports_resolution: bool = False


CONVERSION_PROFILES: dict[str, ConversionProfile] = {
    "mp4": ConversionProfile(
        key="mp4",
        ext="mp4",
        kind="video",
        label="MP4 (H.264 / AAC)",
        description="Universal playback across browsers, mobile, and TVs.",
        vcodec="libx264",
        acodec="aac",
        crf_map={"high": 18, "balanced": 23, "compact": 28},
        extra_args=("-pix_fmt", "yuv420p", "-movflags", "+faststart", "-preset", "medium"),
        supports_audio_bitrate=True,
        supports_resolution=True,
    ),
    "mp4_hevc": ConversionProfile(
        key="mp4_hevc",
        ext="mp4",
        kind="video",
        label="MP4 (H.265 / HEVC)",
        description="Higher compression efficiency for smaller 1080p/4K files.",
        vcodec="libx265",
        acodec="aac",
        crf_map={"high": 22, "balanced": 27, "compact": 32},
        extra_args=("-pix_fmt", "yuv420p", "-movflags", "+faststart", "-tag:v", "hvc1", "-preset", "medium"),
        supports_audio_bitrate=True,
        supports_resolution=True,
    ),
    "mkv": ConversionProfile(
        key="mkv",
        ext="mkv",
        kind="video",
        label="MKV (Matroska)",
        description="Flexible archival container with H.264 + AAC.",
        vcodec="libx264",
        acodec="aac",
        crf_map={"high": 18, "balanced": 23, "compact": 28},
        extra_args=("-pix_fmt", "yuv420p", "-preset", "medium"),
        supports_audio_bitrate=True,
        supports_resolution=True,
    ),
    "webm": ConversionProfile(
        key="webm",
        ext="webm",
        kind="video",
        label="WebM (VP9 / Opus)",
        description="Open web-optimized video container.",
        vcodec="libvpx-vp9",
        acodec="libopus",
        crf_map={"high": 24, "balanced": 31, "compact": 37},
        extra_args=("-b:v", "0", "-row-mt", "1", "-deadline", "good", "-cpu-used", "2"),
        supports_audio_bitrate=True,
        supports_resolution=True,
    ),
    "mov": ConversionProfile(
        key="mov",
        ext="mov",
        kind="video",
        label="MOV (QuickTime)",
        description="Apple/editing-friendly H.264 QuickTime container.",
        vcodec="libx264",
        acodec="aac",
        crf_map={"high": 18, "balanced": 23, "compact": 28},
        extra_args=("-pix_fmt", "yuv420p", "-movflags", "+faststart", "-preset", "medium"),
        supports_audio_bitrate=True,
        supports_resolution=True,
    ),
    "avi": ConversionProfile(
        key="avi",
        ext="avi",
        kind="video",
        label="AVI (MPEG-4 / MP3)",
        description="Legacy desktop player compatible container.",
        vcodec="mpeg4",
        acodec="libmp3lame",
        crf_map={"high": 3, "balanced": 5, "compact": 8},
        extra_args=(),
        supports_audio_bitrate=True,
        supports_resolution=True,
    ),
    "gif": ConversionProfile(
        key="gif",
        ext="gif",
        kind="animation",
        label="GIF (Animated)",
        description="High-quality palette-optimized animated GIF clip.",
        vcodec="gif",
        acodec=None,
        extra_args=(),
        supports_audio_bitrate=False,
        supports_resolution=True,
    ),
    "mp3": ConversionProfile(
        key="mp3",
        ext="mp3",
        kind="audio",
        label="MP3 Audio",
        description="Widely compatible lossy audio.",
        acodec="libmp3lame",
        supports_audio_bitrate=True,
    ),
    "m4a": ConversionProfile(
        key="m4a",
        ext="m4a",
        kind="audio",
        label="M4A (AAC Audio)",
        description="Modern efficient AAC audio container.",
        acodec="aac",
        extra_args=("-movflags", "+faststart"),
        supports_audio_bitrate=True,
    ),
    "wav": ConversionProfile(
        key="wav",
        ext="wav",
        kind="audio",
        label="WAV (Uncompressed PCM)",
        description="Lossless uncompressed studio audio.",
        acodec="pcm_s16le",
        supports_audio_bitrate=False,
    ),
    "flac": ConversionProfile(
        key="flac",
        ext="flac",
        kind="audio",
        label="FLAC (Lossless)",
        description="Compressed lossless archival audio.",
        acodec="flac",
        supports_audio_bitrate=False,
    ),
    "ogg": ConversionProfile(
        key="ogg",
        ext="ogg",
        kind="audio",
        label="OGG (Vorbis)",
        description="Open-source Vorbis audio container.",
        acodec="libvorbis",
        supports_audio_bitrate=True,
    ),
    "opus": ConversionProfile(
        key="opus",
        ext="opus",
        kind="audio",
        label="Opus Audio",
        description="Ultra-efficient low-latency modern audio codec.",
        acodec="libopus",
        supports_audio_bitrate=True,
    ),
}

ALLOWED_QUALITIES = ("best", "2160", "1440", "1080", "720", "480", "360")
ALLOWED_RESOLUTIONS = ("original", "2160", "1440", "1080", "720", "480", "360")
ALLOWED_AUDIO_BITRATES = ("320k", "256k", "192k", "128k", "96k")
ALLOWED_QUALITY_PRESETS = ("high", "balanced", "compact")

ALLOWED_UPLOAD_EXTENSIONS = {
    ".mp4", ".mkv", ".webm", ".mov", ".avi", ".flv", ".m4v", ".wmv", ".ts",
    ".mp3", ".m4a", ".aac", ".wav", ".flac", ".ogg", ".opus", ".wma",
}

MAX_UPLOAD_BYTES = int(os.environ.get("YTMS_MAX_UPLOAD_BYTES", str(2 * 1024 * 1024 * 1024)))
