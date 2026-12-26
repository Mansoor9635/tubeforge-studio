"""YouTube metadata extraction and download orchestration powered by yt-dlp."""

from __future__ import annotations

import shutil
import threading
import time
import uuid
from pathlib import Path
from typing import Callable

from app.config import CONVERSION_PROFILES, get_subdir, get_ytdlp_cache_dir
from app.media_engine import build_ffmpeg_command, probe_media, run_ffmpeg_conversion
from app.models import FormatOption, YouTubeDownloadRequest, YouTubeVideoInfo
from app.validators import format_duration, sanitize_filename, validate_trim_range, validate_youtube_url

_INSPECT_CACHE_TTL_SEC = 600.0
_INSPECT_CACHE_MAX_ENTRIES = 64
_INSPECT_CACHE_LOCK = threading.Lock()
_INSPECT_CACHE: dict[str, tuple[float, YouTubeVideoInfo]] = {}


def clear_inspect_cache() -> None:
    """Clear the in-memory YouTube inspect metadata cache."""
    with _INSPECT_CACHE_LOCK:
        _INSPECT_CACHE.clear()


def _get_cached_inspect(url: str) -> YouTubeVideoInfo | None:
    now = time.monotonic()
    with _INSPECT_CACHE_LOCK:
        entry = _INSPECT_CACHE.get(url)
        if not entry:
            return None
        cached_at, info = entry
        if now - cached_at > _INSPECT_CACHE_TTL_SEC:
            _INSPECT_CACHE.pop(url, None)
            return None
        return info


def _set_cached_inspect(url: str, info: YouTubeVideoInfo) -> None:
    now = time.monotonic()
    with _INSPECT_CACHE_LOCK:
        expired = [k for k, (ts, _) in _INSPECT_CACHE.items() if now - ts > _INSPECT_CACHE_TTL_SEC]
        for k in expired:
            _INSPECT_CACHE.pop(k, None)
        while len(_INSPECT_CACHE) >= _INSPECT_CACHE_MAX_ENTRIES:
            oldest_key = min(_INSPECT_CACHE, key=lambda k: _INSPECT_CACHE[k][0])
            _INSPECT_CACHE.pop(oldest_key, None)
        _INSPECT_CACHE[url] = (now, info)


def _detect_js_runtimes() -> dict[str, dict[str, str | None]]:
    """Detect installed JS runtimes (deno, node, bun, qjs) for yt-dlp EJS challenges."""
    runtimes: dict[str, dict[str, str | None]] = {}
    for binary, key in (("deno", "deno"), ("node", "node"), ("bun", "bun"), ("qjs", "quickjs")):
        found = shutil.which(binary)
        if found:
            runtimes[key] = {"path": found}
    return runtimes


def _base_youtube_opts() -> dict:
    """Safe latency and reliability options (avoids http_chunk_size/dash-skip 403s)."""
    opts: dict = {
        "quiet": True,
        "no_warnings": True,
        "noplaylist": True,
        "socket_timeout": 15,
        "retries": 10,
        "fragment_retries": 10,
        "extractor_retries": 3,
        "file_access_retries": 3,
        "check_formats": False,
        "cachedir": str(get_ytdlp_cache_dir()),
        "extractor_args": {"youtube": {"skip": ["translated_subs"]}},
    }
    runtimes = _detect_js_runtimes()
    if runtimes:
        opts["js_runtimes"] = runtimes
    return opts


def _format_speed(bytes_per_sec: float | None) -> str | None:
    if not bytes_per_sec or bytes_per_sec <= 0:
        return None
    mb_s = bytes_per_sec / (1024 * 1024)
    if mb_s >= 1.0:
        return f"{mb_s:.2f} MB/s"
    kb_s = bytes_per_sec / 1024
    return f"{kb_s:.0f} KB/s"


def _format_eta(seconds: float | int | None) -> str | None:
    if seconds is None or seconds < 0:
        return None
    return format_duration(float(seconds))


def get_yt_dlp_version() -> tuple[bool, str | None]:
    try:
        import yt_dlp  # type: ignore

        return True, getattr(yt_dlp.version, "__version__", "installed")
    except Exception:
        return False, None


def inspect_youtube_url(raw_url: str) -> YouTubeVideoInfo:
    """Fetch video metadata and available resolutions without downloading media."""
    url = validate_youtube_url(raw_url)
    cached = _get_cached_inspect(url)
    if cached is not None:
        return cached

    import yt_dlp  # type: ignore

    ydl_opts = {
        **_base_youtube_opts(),
        "skip_download": True,
    }
    with yt_dlp.YoutubeDL(ydl_opts) as ydl:
        info = ydl.extract_info(url, download=False)

    if not info:
        raise ValueError("Unable to extract video information from the provided URL.")

    raw_formats = info.get("formats") or []
    heights_seen: set[int] = set()
    selected_formats: list[FormatOption] = []

    for fmt in raw_formats:
        vcodec = fmt.get("vcodec")
        acodec = fmt.get("acodec")
        has_video = bool(vcodec and vcodec != "none")
        has_audio = bool(acodec and acodec != "none")
        height = fmt.get("height")
        if has_video and isinstance(height, int) and height >= 144:
            heights_seen.add(height)

        if not (has_video or has_audio):
            continue

        ext = str(fmt.get("ext") or "")
        if ext == "mhtml":
            continue

        filesize = fmt.get("filesize") or fmt.get("filesize_approx")
        fps = fmt.get("fps")
        if has_video and height:
            label = f"{height}p{f' {int(fps)}fps' if fps else ''} ({ext.upper()})"
        elif has_audio and not has_video:
            abr = fmt.get("abr")
            label = f"Audio {int(abr)}kbps ({ext.upper()})" if abr else f"Audio ({ext.upper()})"
        else:
            label = f"{fmt.get('format_note') or ext.upper()}"

        selected_formats.append(
            FormatOption(
                format_id=str(fmt.get("format_id") or ""),
                label=label,
                ext=ext,
                height=height if isinstance(height, int) else None,
                fps=float(fps) if isinstance(fps, (int, float)) else None,
                filesize=int(filesize) if isinstance(filesize, (int, float)) else None,
                has_video=has_video,
                has_audio=has_audio,
                vcodec=None if vcodec == "none" else vcodec,
                acodec=None if acodec == "none" else acodec,
            )
        )

    standard_tiers = [2160, 1440, 1080, 720, 480, 360]
    available_tiers = [str(tier) for tier in standard_tiers if any(h >= tier for h in heights_seen)]
    quality_choices = ["best", *available_tiers] if available_tiers else ["best", "1080", "720", "480", "360"]

    description = info.get("description") or ""
    if len(description) > 320:
        description = description[:317].rstrip() + "..."

    duration = info.get("duration")
    duration_float = float(duration) if isinstance(duration, (int, float)) else None

    # Sort concise format preview: highest video first, then audio
    selected_formats.sort(
        key=lambda f: (1 if f.has_video else 0, f.height or 0, f.filesize or 0),
        reverse=True,
    )

    result = YouTubeVideoInfo(
        video_id=str(info.get("id") or ""),
        title=str(info.get("title") or "Untitled Video"),
        uploader=info.get("uploader") or info.get("channel"),
        duration=duration_float,
        duration_string=info.get("duration_string") or format_duration(duration_float),
        view_count=info.get("view_count"),
        upload_date=info.get("upload_date"),
        thumbnail=info.get("thumbnail"),
        webpage_url=str(info.get("webpage_url") or url),
        description=description or None,
        quality_choices=quality_choices,
        formats=selected_formats[:24],
    )
    _set_cached_inspect(url, result)
    return result


def download_youtube_media(
    req: YouTubeDownloadRequest,
    ffmpeg_exe: str | None,
    on_state: Callable[[str, str, float, str | None, str | None, str | None], None],
    cancel_event: threading.Event,
    register_process: Callable[[object], None],
) -> tuple[Path, str, str | None]:
    """
    Download YouTube video or audio and optionally convert/trim it with FFmpeg.

    Returns (final_output_path, title, thumbnail_url).
    """
    import yt_dlp  # type: ignore

    url = validate_youtube_url(req.url)
    start_sec, end_sec = validate_trim_range(req.start_time, req.end_time)

    if req.target_format not in CONVERSION_PROFILES:
        raise ValueError(f"Unsupported output format: {req.target_format}")

    profile = CONVERSION_PROFILES[req.target_format]
    if req.mode == "audio" and profile.kind != "audio":
        raise ValueError("Audio mode requires an audio target format (mp3, m4a, wav, flac, ogg, opus).")

    if not ffmpeg_exe:
        raise RuntimeError("FFmpeg is required for merging streams and media conversion, but was not found.")

    job_tmp = get_subdir("downloads") / f"_tmp_{uuid.uuid4().hex[:12]}"
    job_tmp.mkdir(parents=True, exist_ok=True)

    needs_conversion = (
        req.mode == "audio"
        or req.reencode_for_compatibility
        or start_sec is not None
        or end_sec is not None
        or req.target_format not in {"mp4", "mkv", "webm"}
    )

    # Progress scaling: if conversion follows download, download takes 0..60%, convert takes 60..100%
    dl_weight = 0.60 if needs_conversion else 0.98

    cached_info = _get_cached_inspect(url)
    title_holder = {
        "title": cached_info.title if cached_info else "YouTube Media",
        "thumb": cached_info.thumbnail if cached_info else None,
        "last_emit": 0.0,
    }

    def progress_hook(d: dict) -> None:
        if cancel_event.is_set():
            raise yt_dlp.utils.DownloadCancelled("Download cancelled by user.")

        info_dict = d.get("info_dict") or {}
        discovered_new_title = False
        if title_holder["title"] == "YouTube Media" and info_dict.get("title"):
            title_holder["title"] = str(info_dict["title"])
            discovered_new_title = True
        if not title_holder["thumb"] and info_dict.get("thumbnail"):
            title_holder["thumb"] = info_dict["thumbnail"]

        status = d.get("status")
        if status == "downloading":
            now_mono = time.monotonic()
            if not discovered_new_title and (now_mono - title_holder["last_emit"] < 0.25):
                return
            title_holder["last_emit"] = now_mono
            total = d.get("total_bytes") or d.get("total_bytes_estimate") or 0
            downloaded = d.get("downloaded_bytes") or 0
            raw_pct = (downloaded / total * 100.0) if total > 0 else 0.0
            scaled_pct = round(min(99.0, raw_pct * dl_weight), 1)
            on_state(
                "downloading",
                f"Downloading: {title_holder['title']}",
                scaled_pct,
                _format_speed(d.get("speed")),
                _format_eta(d.get("eta")),
                title_holder["thumb"],
            )
        elif status == "finished":
            title_holder["last_emit"] = time.monotonic()
            on_state(
                "downloading",
                "Stream downloaded, finalizing...",
                round(dl_weight * 100.0, 1),
                None,
                None,
                title_holder["thumb"],
            )

    if req.mode == "audio":
        format_selector = "bestaudio/best"
        merge_fmt = None
    else:
        height_filter = "" if req.quality == "best" else f"[height<={int(req.quality)}]"
        if req.target_format == "mp4" and not needs_conversion:
            # Prefer H.264/MP4 + M4A first for fast remux, fallback to any best streams
            format_selector = (
                f"bestvideo{height_filter}[ext=mp4]+bestaudio[ext=m4a]/"
                f"bestvideo{height_filter}+bestaudio/best{height_filter}/best"
            )
            merge_fmt = "mp4"
        elif req.target_format in {"mkv", "webm"} and not needs_conversion:
            format_selector = f"bestvideo{height_filter}+bestaudio/best{height_filter}/best"
            merge_fmt = req.target_format
        else:
            format_selector = f"bestvideo{height_filter}+bestaudio/best{height_filter}/best"
            merge_fmt = "mkv"

    ydl_opts: dict = {
        **_base_youtube_opts(),
        "format": format_selector,
        "ffmpeg_location": ffmpeg_exe,
        "outtmpl": str(job_tmp / "source.%(ext)s"),
        "progress_hooks": [progress_hook],
        "concurrent_fragment_downloads": 12,
        "buffer_size": 512 * 1024,
        "updatetime": False,
    }
    if merge_fmt:
        ydl_opts["merge_output_format"] = merge_fmt

    try:
        on_state(
            "downloading",
            f"Downloading: {title_holder['title']}",
            3.0,
            None,
            None,
            title_holder["thumb"],
        )
        info = None
        for attempt in range(2):
            try:
                # Single-pass extraction + download avoids fetching/decrypting YouTube player data twice
                with yt_dlp.YoutubeDL(ydl_opts) as ydl:
                    info = ydl.extract_info(url, download=True)
                break
            except yt_dlp.utils.DownloadCancelled:
                raise
            except Exception as exc:
                is_transient_403 = "403" in str(exc) or "forbidden" in str(exc).lower()
                if attempt == 0 and is_transient_403 and not cancel_event.is_set():
                    for partial in job_tmp.glob("*.part"):
                        partial.unlink(missing_ok=True)
                    on_state(
                        "downloading",
                        f"Retrying stream download: {title_holder['title']}",
                        4.0,
                        None,
                        None,
                        title_holder["thumb"],
                    )
                    if cancel_event.wait(1.0):
                        raise InterruptedError("Download cancelled by user.") from exc
                    continue
                raise

        if cancel_event.is_set():
            raise InterruptedError("Download cancelled by user.")

        if info:
            title_holder["title"] = str(info.get("title") or title_holder["title"])
            title_holder["thumb"] = info.get("thumbnail") or title_holder["thumb"]

        downloaded_files = [
            p
            for p in job_tmp.iterdir()
            if p.is_file() and not p.name.endswith((".part", ".ytdl", ".temp"))
        ]
        if not downloaded_files:
            raise RuntimeError("yt-dlp finished without producing an output file.")

        source_path = max(downloaded_files, key=lambda p: p.stat().st_size)
        safe_stem = sanitize_filename(title_holder["title"], fallback="youtube_media")
        unique_suffix = uuid.uuid4().hex[:6]
        downloads_dir = get_subdir("downloads")
        final_path = downloads_dir / f"{safe_stem}_{unique_suffix}.{profile.ext}"

        actual_ext = source_path.suffix.lstrip(".").lower()
        if not needs_conversion and actual_ext == profile.ext:
            shutil.move(str(source_path), str(final_path))
            on_state("completed", "Download ready", 100.0, None, None, title_holder["thumb"])
            return final_path, title_holder["title"], title_holder["thumb"]

        # Stage 2: Convert / trim / transcode via FFmpeg with real-time progress
        probe_info = probe_media(source_path, ffmpeg_exe)
        expected_dur = probe_info.duration
        if start_sec is not None or end_sec is not None:
            eff_start = start_sec or 0.0
            eff_end = end_sec if end_sec is not None else (probe_info.duration or eff_start)
            if eff_end > eff_start:
                expected_dur = eff_end - eff_start

        resolution_arg = "original"
        if req.mode == "video" and req.quality in {"2160", "1440", "1080", "720", "480", "360"}:
            # Keep original unless user specifically wants transcoding capped
            resolution_arg = "original"

        cmd = build_ffmpeg_command(
            ffmpeg_exe=ffmpeg_exe,
            input_path=source_path,
            output_path=final_path,
            target_format=req.target_format,
            quality_preset=req.quality_preset,
            resolution=resolution_arg,
            audio_bitrate=req.audio_bitrate,
            start_sec=start_sec,
            end_sec=end_sec,
        )

        on_state(
            "converting",
            f"Converting to {profile.label}...",
            62.0 if needs_conversion else 50.0,
            None,
            None,
            title_holder["thumb"],
        )

        def on_conv_progress(pct: float, speed: str | None) -> None:
            scaled = 60.0 + (pct * 0.40) if needs_conversion else pct
            on_state(
                "converting",
                f"Converting to {profile.label}...",
                round(min(99.0, scaled), 1),
                speed,
                None,
                title_holder["thumb"],
            )

        run_ffmpeg_conversion(
            cmd=cmd,
            output_path=final_path,
            expected_duration_sec=expected_dur,
            on_progress=on_conv_progress,
            cancel_event=cancel_event,
            register_process=register_process,
        )
        return final_path, title_holder["title"], title_holder["thumb"]

    except yt_dlp.utils.DownloadCancelled as exc:
        raise InterruptedError("Download cancelled by user.") from exc
    finally:
        shutil.rmtree(job_tmp, ignore_errors=True)
