"""Pydantic models for API payloads, media metadata, and job tracking."""

from __future__ import annotations

from enum import Enum
from typing import Literal

from pydantic import BaseModel, Field


class JobStatus(str, Enum):
    QUEUED = "queued"
    INSPECTING = "inspecting"
    DOWNLOADING = "downloading"
    CONVERTING = "converting"
    COMPLETED = "completed"
    FAILED = "failed"
    CANCELLED = "cancelled"


class JobKind(str, Enum):
    YOUTUBE_DOWNLOAD = "youtube_download"
    INSTAGRAM_DOWNLOAD = "instagram_download"
    FACEBOOK_DOWNLOAD = "facebook_download"
    MEDIA_CONVERSION = "media_conversion"


class YouTubeInspectRequest(BaseModel):
    url: str = Field(..., min_length=8, max_length=2048)


class MediaInspectRequest(BaseModel):
    url: str = Field(..., min_length=8, max_length=2048)


class MediaCarouselItem(BaseModel):
    index: int
    kind: Literal["video", "image"] = "video"
    thumbnail: str | None = None
    width: int | None = None
    height: int | None = None
    duration: float | None = None


class FormatOption(BaseModel):
    format_id: str
    label: str
    ext: str
    height: int | None = None
    fps: float | None = None
    filesize: int | None = None
    has_video: bool = True
    has_audio: bool = True
    vcodec: str | None = None
    acodec: str | None = None


class YouTubeVideoInfo(BaseModel):
    video_id: str
    title: str
    uploader: str | None = None
    duration: float | None = None
    duration_string: str | None = None
    view_count: int | None = None
    upload_date: str | None = None
    thumbnail: str | None = None
    webpage_url: str
    description: str | None = None
    quality_choices: list[str] = Field(default_factory=list)
    formats: list[FormatOption] = Field(default_factory=list)
    platform: Literal["youtube", "instagram", "facebook"] = "youtube"
    media_type: Literal["video", "image", "carousel"] = "video"
    item_count: int = 1
    items: list[MediaCarouselItem] = Field(default_factory=list)


class YouTubeDownloadRequest(BaseModel):
    url: str = Field(..., min_length=8, max_length=2048)
    mode: Literal["video", "audio"] = "video"
    target_format: str = "mp4"
    quality: str = "1080"
    audio_bitrate: str = "192k"
    quality_preset: Literal["high", "balanced", "compact"] = "balanced"
    start_time: str | None = None
    end_time: str | None = None
    reencode_for_compatibility: bool = False


class MediaDownloadRequest(YouTubeDownloadRequest):
    """Unified download request for YouTube and Instagram posts/reels/videos."""


class MediaProbeInfo(BaseModel):
    file_id: str
    filename: str
    size_bytes: int
    duration: float | None = None
    duration_string: str | None = None
    bitrate_kbps: int | None = None
    video_codec: str | None = None
    width: int | None = None
    height: int | None = None
    fps: float | None = None
    audio_codec: str | None = None
    sample_rate: int | None = None
    channels: str | None = None
    source: Literal["upload", "download", "converted"] = "upload"


class ConvertRequest(BaseModel):
    source_file_id: str = Field(..., min_length=4, max_length=128)
    target_format: str = "mp4"
    quality_preset: Literal["high", "balanced", "compact"] = "balanced"
    resolution: str = "original"
    audio_bitrate: str = "192k"
    start_time: str | None = None
    end_time: str | None = None
    mute_audio: bool = False
    fps: int | None = Field(default=None, ge=1, le=60)


class MediaFileRecord(BaseModel):
    file_id: str
    filename: str
    source: Literal["upload", "download", "converted"]
    size_bytes: int
    created_at: str
    ext: str
    mime_type: str
    probe: MediaProbeInfo | None = None


class JobRecord(BaseModel):
    job_id: str
    kind: JobKind
    status: JobStatus
    title: str
    stage_label: str
    progress: float = 0.0
    speed: str | None = None
    eta: str | None = None
    error: str | None = None
    created_at: str
    updated_at: str
    target_format: str
    output_file_id: str | None = None
    output_filename: str | None = None
    output_size_bytes: int | None = None
    source_size_bytes: int | None = None
    thumbnail: str | None = None
    source_url: str | None = None


class ProfileDescriptor(BaseModel):
    key: str
    ext: str
    kind: str
    label: str
    description: str
    supports_audio_bitrate: bool
    supports_resolution: bool


class HealthStatus(BaseModel):
    status: str
    app_version: str = ""
    is_desktop: bool = False
    yt_dlp_available: bool
    yt_dlp_version: str | None = None
    ffmpeg_available: bool
    ffmpeg_path: str | None = None
    profiles: list[ProfileDescriptor]


class UpdateCheckResponse(BaseModel):
    current_version: str
    latest_version: str
    update_available: bool
    release_url: str
    release_name: str = ""
    release_notes: str = ""
    asset_name: str | None = None
    asset_size_bytes: int | None = None
    asset_sha256: str | None = None
    download_url: str | None = None
    can_auto_install: bool = False


class UpdateInstallStatus(BaseModel):
    status: Literal["idle", "downloading", "verifying", "launching", "error"] = "idle"
    progress: float = 0.0
    message: str = ""
    target_version: str | None = None
    error: str | None = None


class RenameFileRequest(BaseModel):
    filename: str = Field(..., min_length=1, max_length=180)


class StorageInfo(BaseModel):
    workspace_bytes: int
    disk_total_bytes: int
    disk_free_bytes: int
    file_count: int
    data_dir: str
