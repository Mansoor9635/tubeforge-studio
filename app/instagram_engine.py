"""Instagram metadata inspection and download engine powered by yt-dlp and public OpenGraph tags."""

from __future__ import annotations

import html
import re
import shutil
import threading
import time
import uuid
import zipfile
from pathlib import Path
from typing import Callable
from urllib.parse import urlparse

import httpx

from app.config import CONVERSION_PROFILES, get_subdir, get_ytdlp_cache_dir
from app.media_engine import build_ffmpeg_command, probe_media, run_ffmpeg_conversion
from app.models import FormatOption, MediaCarouselItem, YouTubeDownloadRequest, YouTubeVideoInfo
from app.validators import (
    format_duration,
    is_allowed_instagram_cdn_url,
    sanitize_filename,
    validate_instagram_url,
    validate_trim_range,
)

_OG_META_RE = re.compile(
    r'<meta\s+[^>]*?(?:property|name)=["\'](og:[a-z:]+)["\'][^>]*?content=["\']([^"\']+)["\']',
    re.IGNORECASE,
)
_OG_META_REV_RE = re.compile(
    r'<meta\s+[^>]*?content=["\']([^"\']+)["\'][^>]*?(?:property|name)=["\'](og:[a-z:]+)["\']',
    re.IGNORECASE,
)
_SHORTCODE_RE = re.compile(r"/(?:p|reel|reels|tv|share(?:/(?:p|reel))?)/([A-Za-z0-9_-]+)")
_HTTP_USER_AGENT = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
)


def _format_speed(bytes_per_sec: float | None) -> str | None:
    if not bytes_per_sec or bytes_per_sec <= 0:
        return None
    mb_s = bytes_per_sec / (1024 * 1024)
    if mb_s >= 1.0:
        return f"{mb_s:.2f} MB/s"
    return f"{bytes_per_sec / 1024:.0f} KB/s"


def _extract_shortcode(url: str) -> str:
    match = _SHORTCODE_RE.search(urlparse(url).path)
    return match.group(1) if match else uuid.uuid4().hex[:8]


def _normalize_friendly_error(exc: Exception) -> str:
    msg = str(exc).lower()
    if any(tok in msg for tok in ("login", "sign in", "private", "cookies", "empty media response", "401")):
        return (
            "This Instagram post is private, unavailable, or requires login. "
            "Only publicly accessible posts and reels can be downloaded."
        )
    if "rate-limit" in msg or "429" in msg:
        return "Instagram temporarily rate-limited this request. Please wait a minute and try again."
    return f"Could not fetch Instagram media: {exc}"


def _parse_og_tags(page_html: str) -> dict[str, str]:
    tags: dict[str, str] = {}
    for prop, value in _OG_META_RE.findall(page_html):
        tags.setdefault(prop.lower(), html.unescape(value))
    for value, prop in _OG_META_REV_RE.findall(page_html):
        tags.setdefault(prop.lower(), html.unescape(value))
    return tags


def _fetch_public_og_info(url: str) -> dict[str, str]:
    """Read public OpenGraph tags from an Instagram post page without bypassing auth/gates."""
    shortcode = _extract_shortcode(url)
    candidates = [url]
    if "/p/" in url or "/reel/" in url or "/reels/" in url:
        candidates.append(f"https://www.instagram.com/p/{shortcode}/embed/captioned/")

    headers = {"User-Agent": _HTTP_USER_AGENT, "Accept-Language": "en-US,en;q=0.9"}
    last_error: str | None = None

    with httpx.Client(headers=headers, timeout=15.0, follow_redirects=False) as client:
        for candidate in candidates:
            try:
                resp = client.get(candidate)
            except httpx.HTTPError as exc:
                last_error = str(exc)
                continue

            if resp.status_code in {301, 302, 303, 307, 308}:
                loc = (resp.headers.get("location") or "").lower()
                if "login" in loc or "challenge" in loc or "checkpoint" in loc:
                    raise PermissionError(
                        "This Instagram post is private or requires login. "
                        "Only publicly accessible posts and reels can be downloaded."
                    )
                continue

            if resp.status_code in {401, 403}:
                raise PermissionError(
                    "Instagram restricted access to this post. Only public posts and reels can be downloaded."
                )

            if resp.status_code != 200:
                last_error = f"HTTP {resp.status_code}"
                continue

            text = resp.text
            if "accounts/login" in text and "og:image" not in text and "og:video" not in text:
                raise PermissionError(
                    "This Instagram post requires login. Only publicly accessible posts and reels can be downloaded."
                )

            tags = _parse_og_tags(text)
            if tags.get("og:video") or tags.get("og:image"):
                return tags

            # Embed page fallback: look for EmbeddedMediaImage src inside public embed HTML
            embed_img_match = re.search(
                r'class="EmbeddedMediaImage"[^>]+src="(https://[^"]+)"',
                text,
            )
            if embed_img_match:
                img_url = html.unescape(embed_img_match.group(1))
                if is_allowed_instagram_cdn_url(img_url):
                    tags["og:image"] = img_url
                    caption_match = re.search(r'class="CaptionUsername"[^>]*>([^<]+)<', text)
                    if caption_match:
                        tags["og:title"] = f"Post by {html.unescape(caption_match.group(1))}"
                    return tags

    if last_error:
        raise RuntimeError(f"Could not read public Instagram post metadata ({last_error}).")
    raise PermissionError(
        "This Instagram post is private, unavailable, or requires login. "
        "Only publicly accessible posts and reels can be downloaded."
    )


def _guess_image_ext(content_type: str, url: str) -> str:
    ct = content_type.split(";", 1)[0].strip().lower()
    if ct == "image/png":
        return "png"
    if ct == "image/webp":
        return "webp"
    if ct == "image/gif":
        return "gif"
    path_ext = Path(urlparse(url).path).suffix.lstrip(".").lower()
    if path_ext in {"jpg", "jpeg", "png", "webp", "gif"}:
        return "jpg" if path_ext == "jpeg" else path_ext
    return "jpg"


def _download_cdn_asset(asset_url: str, dest_stem: Path, expected_kind: str = "image") -> Path:
    """Download a verified Instagram CDN media asset safely into dest_stem.<ext>."""
    if not is_allowed_instagram_cdn_url(asset_url):
        raise ValueError("Refusing to download from an unrecognized media host.")

    headers = {"User-Agent": _HTTP_USER_AGENT}
    with httpx.Client(headers=headers, timeout=30.0, follow_redirects=False) as client:
        with client.stream("GET", asset_url) as resp:
            if resp.status_code != 200:
                raise RuntimeError(f"Instagram CDN returned HTTP {resp.status_code}.")
            content_type = resp.headers.get("content-type", "")
            if expected_kind == "image":
                ext = _guess_image_ext(content_type, asset_url)
            else:
                ext = "mp4"
            out_path = dest_stem.with_suffix(f".{ext}")
            with out_path.open("wb") as fh:
                for chunk in resp.iter_bytes(chunk_size=65536):
                    fh.write(chunk)
    if not out_path.is_file() or out_path.stat().st_size == 0:
        out_path.unlink(missing_ok=True)
        raise RuntimeError("Downloaded media file was empty.")
    return out_path


def _build_info_from_og(url: str, tags: dict[str, str]) -> YouTubeVideoInfo:
    shortcode = _extract_shortcode(url)
    has_video = bool(tags.get("og:video") and is_allowed_instagram_cdn_url(tags["og:video"]))
    thumb = tags.get("og:image") if tags.get("og:image") and is_allowed_instagram_cdn_url(tags["og:image"]) else None
    title = (tags.get("og:title") or f"Instagram Post {shortcode}").strip()
    if len(title) > 140:
        title = title[:137].rstrip() + "..."
    desc = (tags.get("og:description") or "").strip()
    if len(desc) > 320:
        desc = desc[:317].rstrip() + "..."

    item = MediaCarouselItem(index=1, kind="video" if has_video else "image", thumbnail=thumb)
    formats = (
        [FormatOption(format_id="og_video", label="Original Video (MP4)", ext="mp4", has_video=True, has_audio=True)]
        if has_video
        else [FormatOption(format_id="og_image", label="Original Image (JPG)", ext="jpg", has_video=False, has_audio=False)]
    )
    return YouTubeVideoInfo(
        video_id=shortcode,
        title=title,
        uploader=None,
        duration=None,
        duration_string=None,
        view_count=None,
        upload_date=None,
        thumbnail=thumb,
        webpage_url=url,
        description=desc or None,
        quality_choices=["best"],
        formats=formats,
        platform="instagram",
        media_type="video" if has_video else "image",
        item_count=1,
        items=[item],
    )


def _entry_is_video(entry: dict) -> bool:
    vcodec = entry.get("vcodec")
    ext = str(entry.get("ext") or "").lower()
    if vcodec and vcodec != "none":
        return True
    if ext in {"mp4", "mov", "webm", "mkv"}:
        return True
    formats = entry.get("formats") or []
    return any((f.get("vcodec") or "none") != "none" for f in formats)


def inspect_instagram_url(raw_url: str) -> YouTubeVideoInfo:
    """Inspect a public Instagram post, reel, TV video, or multi-slide carousel."""
    url = validate_instagram_url(raw_url)
    import yt_dlp  # type: ignore

    ydl_opts = {
        "quiet": True,
        "no_warnings": True,
        "skip_download": True,
        "noplaylist": False,
        "check_formats": False,
        "socket_timeout": 15,
        "extractor_retries": 3,
    }

    try:
        with yt_dlp.YoutubeDL(ydl_opts) as ydl:
            info = ydl.extract_info(url, download=False)
    except Exception as exc:
        msg = str(exc).lower()
        if "no video" in msg or "unable to extract" in msg or "unsupported url" in msg:
            tags = _fetch_public_og_info(url)
            return _build_info_from_og(url, tags)
        raise ValueError(_normalize_friendly_error(exc)) from exc

    if not info:
        tags = _fetch_public_og_info(url)
        return _build_info_from_og(url, tags)

    raw_entries = info.get("entries")
    entries = [e for e in raw_entries if isinstance(e, dict)] if raw_entries else []

    if len(entries) > 1:
        items: list[MediaCarouselItem] = []
        heights_seen: set[int] = set()
        for idx, entry in enumerate(entries, start=1):
            is_vid = _entry_is_video(entry)
            h = entry.get("height")
            if isinstance(h, int) and h >= 144:
                heights_seen.add(h)
            items.append(
                MediaCarouselItem(
                    index=idx,
                    kind="video" if is_vid else "image",
                    thumbnail=entry.get("thumbnail"),
                    width=entry.get("width") if isinstance(entry.get("width"), int) else None,
                    height=h if isinstance(h, int) else None,
                    duration=float(entry["duration"]) if isinstance(entry.get("duration"), (int, float)) else None,
                )
            )
        standard_tiers = [1080, 720, 480, 360]
        available = [str(t) for t in standard_tiers if any(h >= t for h in heights_seen)]
        title = str(info.get("title") or f"Instagram Carousel ({len(entries)} items)")
        desc = str(info.get("description") or "")
        if len(desc) > 320:
            desc = desc[:317].rstrip() + "..."
        return YouTubeVideoInfo(
            video_id=str(info.get("id") or _extract_shortcode(url)),
            title=title,
            uploader=info.get("uploader") or info.get("channel"),
            duration=None,
            duration_string=f"{len(entries)} items",
            view_count=info.get("view_count") or info.get("like_count"),
            upload_date=info.get("upload_date"),
            thumbnail=items[0].thumbnail or info.get("thumbnail"),
            webpage_url=str(info.get("webpage_url") or url),
            description=desc or None,
            quality_choices=["best", *available] if available else ["best"],
            formats=[
                FormatOption(
                    format_id="carousel_zip",
                    label=f"All {len(entries)} Slides (ZIP)",
                    ext="zip",
                    has_video=any(i.kind == "video" for i in items),
                    has_audio=any(i.kind == "video" for i in items),
                )
            ],
            platform="instagram",
            media_type="carousel",
            item_count=len(entries),
            items=items,
        )

    single = entries[0] if len(entries) == 1 else info
    is_vid = _entry_is_video(single)
    raw_formats = single.get("formats") or []
    heights_seen = set()
    selected_formats: list[FormatOption] = []

    for fmt in raw_formats:
        vcodec = fmt.get("vcodec")
        acodec = fmt.get("acodec")
        has_v = bool(vcodec and vcodec != "none")
        has_a = bool(acodec and acodec != "none")
        h = fmt.get("height")
        if has_v and isinstance(h, int) and h >= 144:
            heights_seen.add(h)
        ext = str(fmt.get("ext") or "")
        if not ext or ext == "mhtml":
            continue
        selected_formats.append(
            FormatOption(
                format_id=str(fmt.get("format_id") or ""),
                label=f"{h}p ({ext.upper()})" if (has_v and h) else f"Media ({ext.upper()})",
                ext=ext,
                height=h if isinstance(h, int) else None,
                fps=float(fmt["fps"]) if isinstance(fmt.get("fps"), (int, float)) else None,
                filesize=int(fmt["filesize"]) if isinstance(fmt.get("filesize"), (int, float)) else None,
                has_video=has_v,
                has_audio=has_a,
                vcodec=None if vcodec == "none" else vcodec,
                acodec=None if acodec == "none" else acodec,
            )
        )

    standard_tiers = [1080, 720, 480, 360]
    available = [str(t) for t in standard_tiers if any(h >= t for h in heights_seen)]
    duration = single.get("duration")
    duration_float = float(duration) if isinstance(duration, (int, float)) else None
    desc = str(single.get("description") or info.get("description") or "")
    if len(desc) > 320:
        desc = desc[:317].rstrip() + "..."
    thumb = single.get("thumbnail") or info.get("thumbnail")

    return YouTubeVideoInfo(
        video_id=str(single.get("id") or _extract_shortcode(url)),
        title=str(single.get("title") or info.get("title") or f"Instagram Post {_extract_shortcode(url)}"),
        uploader=single.get("uploader") or info.get("uploader") or info.get("channel"),
        duration=duration_float,
        duration_string=single.get("duration_string") or format_duration(duration_float),
        view_count=single.get("view_count") or single.get("like_count"),
        upload_date=single.get("upload_date"),
        thumbnail=thumb,
        webpage_url=str(single.get("webpage_url") or url),
        description=desc or None,
        quality_choices=["best", *available] if available else ["best"],
        formats=selected_formats[:16],
        platform="instagram",
        media_type="video" if is_vid else "image",
        item_count=1,
        items=[
            MediaCarouselItem(
                index=1,
                kind="video" if is_vid else "image",
                thumbnail=thumb,
                width=single.get("width") if isinstance(single.get("width"), int) else None,
                height=single.get("height") if isinstance(single.get("height"), int) else None,
                duration=duration_float,
            )
        ],
    )


def download_instagram_media(
    req: YouTubeDownloadRequest,
    ffmpeg_exe: str | None,
    on_state: Callable[[str, str, float, str | None, str | None, str | None], None],
    cancel_event: threading.Event,
    register_process: Callable[[object], None],
) -> tuple[Path, str, str | None]:
    """
    Download a public Instagram video, reel, photo post, or multi-slide carousel.

    Carousels with multiple items are bundled into a single ZIP archive.
    Returns (final_output_path, title, thumbnail_url).
    """
    import yt_dlp  # type: ignore

    url = validate_instagram_url(req.url)
    start_sec, end_sec = validate_trim_range(req.start_time, req.end_time)

    if req.target_format != "original" and req.target_format not in CONVERSION_PROFILES:
        raise ValueError(f"Unsupported output format: {req.target_format}")

    job_tmp = get_subdir("downloads") / f"_ig_{uuid.uuid4().hex[:12]}"
    job_tmp.mkdir(parents=True, exist_ok=True)
    downloads_dir = get_subdir("downloads")

    title_holder = {
        "title": f"Instagram Post {_extract_shortcode(url)}",
        "thumb": None,
        "last_emit": 0.0,
    }

    def progress_hook(d: dict) -> None:
        if cancel_event.is_set():
            raise yt_dlp.utils.DownloadCancelled("Download cancelled by user.")
        info_dict = d.get("info_dict") or {}
        if info_dict.get("title") and title_holder["title"].startswith("Instagram Post "):
            title_holder["title"] = str(info_dict["title"])
        if not title_holder["thumb"] and info_dict.get("thumbnail"):
            title_holder["thumb"] = info_dict["thumbnail"]

        status = d.get("status")
        if status == "downloading":
            now_mono = time.monotonic()
            if now_mono - title_holder["last_emit"] < 0.25:
                return
            title_holder["last_emit"] = now_mono
            total = d.get("total_bytes") or d.get("total_bytes_estimate") or 0
            downloaded = d.get("downloaded_bytes") or 0
            raw_pct = (downloaded / total * 100.0) if total > 0 else 10.0
            on_state(
                "downloading",
                f"Downloading: {title_holder['title']}",
                round(min(90.0, raw_pct * 0.70), 1),
                _format_speed(d.get("speed")),
                None,
                title_holder["thumb"],
            )
        elif status == "finished":
            title_holder["last_emit"] = time.monotonic()
            on_state(
                "downloading",
                "Downloaded, preparing output...",
                72.0,
                None,
                None,
                title_holder["thumb"],
            )

    height_filter = "" if req.quality in {"best", "original"} else f"[height<={int(req.quality)}]"
    ydl_opts: dict = {
        "quiet": True,
        "no_warnings": True,
        "noplaylist": False,
        "format": f"bestvideo{height_filter}+bestaudio/best{height_filter}/best",
        "outtmpl": str(job_tmp / "slide_%(autonumber)02d.%(ext)s"),
        "progress_hooks": [progress_hook],
        "check_formats": False,
        "cachedir": str(get_ytdlp_cache_dir()),
        "concurrent_fragment_downloads": 6,
        "buffer_size": 256 * 1024,
        "retries": 5,
        "fragment_retries": 5,
        "extractor_retries": 3,
        "socket_timeout": 15,
        "updatetime": False,
    }
    if ffmpeg_exe:
        ydl_opts["ffmpeg_location"] = ffmpeg_exe

    try:
        on_state("downloading", f"Downloading: {title_holder['title']}", 4.0, None, None, None)

        used_og_fallback = False
        try:
            # Single-pass extraction + download avoids fetching Instagram post metadata twice
            with yt_dlp.YoutubeDL(ydl_opts) as ydl:
                info = ydl.extract_info(url, download=True)
            if cancel_event.is_set():
                raise InterruptedError("Download cancelled by user.")
            if info:
                title_holder["title"] = str(info.get("title") or title_holder["title"])
                title_holder["thumb"] = info.get("thumbnail") or title_holder["thumb"]
        except yt_dlp.utils.DownloadCancelled:
            raise
        except Exception as exc:
            msg = str(exc).lower()
            if "no video" in msg or "unable to extract" in msg or "unsupported url" in msg:
                used_og_fallback = True
            else:
                raise ValueError(_normalize_friendly_error(exc)) from exc

        if used_og_fallback:
            tags = _fetch_public_og_info(url)
            title_holder["title"] = (tags.get("og:title") or title_holder["title"]).strip()
            og_image = tags.get("og:image")
            og_video = tags.get("og:video")
            if og_image and is_allowed_instagram_cdn_url(og_image):
                title_holder["thumb"] = og_image

            if og_video and is_allowed_instagram_cdn_url(og_video):
                on_state("downloading", f"Downloading: {title_holder['title']}", 35.0, None, None, title_holder["thumb"])
                _download_cdn_asset(og_video, job_tmp / "slide_01", expected_kind="video")
            elif og_image and is_allowed_instagram_cdn_url(og_image):
                if req.mode == "audio":
                    raise ValueError("This Instagram post is an image — select Original format instead of Audio Only.")
                on_state("downloading", f"Downloading: {title_holder['title']}", 45.0, None, None, title_holder["thumb"])
                _download_cdn_asset(og_image, job_tmp / "slide_01", expected_kind="image")
            else:
                raise ValueError("No downloadable public photo or video was found in this Instagram post.")

        if cancel_event.is_set():
            raise InterruptedError("Download cancelled by user.")

        files = sorted(
            [p for p in job_tmp.iterdir() if p.is_file() and not p.name.endswith(".part")],
            key=lambda p: p.name,
        )
        if not files:
            raise RuntimeError("No media files were downloaded from this Instagram post.")

        safe_stem = sanitize_filename(title_holder["title"], fallback="instagram_media")
        unique_suffix = uuid.uuid4().hex[:6]

        # Multi-slide carousel -> package all slides cleanly in a ZIP archive
        if len(files) > 1:
            zip_path = downloads_dir / f"{safe_stem}_{unique_suffix}.zip"
            on_state("converting", f"Packaging {len(files)} carousel items into ZIP...", 88.0, None, None, title_holder["thumb"])
            with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_STORED) as zf:
                for idx, item_path in enumerate(files, start=1):
                    ext = item_path.suffix.lower() or ".bin"
                    zf.write(item_path, arcname=f"{safe_stem}_slide_{idx:02d}{ext}")
            return zip_path, title_holder["title"], title_holder["thumb"]

        source_path = files[0]
        actual_ext = source_path.suffix.lstrip(".").lower()

        # Image posts keep native image format without FFmpeg video/audio transcoding
        if actual_ext in {"jpg", "jpeg", "png", "webp"}:
            if req.mode == "audio":
                raise ValueError("This Instagram post is an image — choose Original format instead of Audio Only.")
            final_img_path = downloads_dir / f"{safe_stem}_{unique_suffix}.{actual_ext}"
            shutil.move(str(source_path), str(final_img_path))
            return final_img_path, title_holder["title"], title_holder["thumb"]

        # Single video/reel post
        if req.target_format == "original":
            final_path = downloads_dir / f"{safe_stem}_{unique_suffix}.{actual_ext or 'mp4'}"
            shutil.move(str(source_path), str(final_path))
            return final_path, title_holder["title"], title_holder["thumb"]

        profile = CONVERSION_PROFILES[req.target_format]
        needs_conversion = (
            req.mode == "audio"
            or req.reencode_for_compatibility
            or start_sec is not None
            or end_sec is not None
            or actual_ext != profile.ext
            or req.target_format not in {"mp4", "mkv", "webm"}
        )

        final_path = downloads_dir / f"{safe_stem}_{unique_suffix}.{profile.ext}"
        if not needs_conversion:
            shutil.move(str(source_path), str(final_path))
            return final_path, title_holder["title"], title_holder["thumb"]

        if not ffmpeg_exe:
            raise RuntimeError("FFmpeg is required to convert this Instagram video, but was not found.")

        probe_info = probe_media(source_path, ffmpeg_exe)
        expected_dur = probe_info.duration
        if start_sec is not None or end_sec is not None:
            eff_start = start_sec or 0.0
            eff_end = end_sec if end_sec is not None else (probe_info.duration or eff_start)
            if eff_end > eff_start:
                expected_dur = eff_end - eff_start

        cmd = build_ffmpeg_command(
            ffmpeg_exe=ffmpeg_exe,
            input_path=source_path,
            output_path=final_path,
            target_format=req.target_format,
            quality_preset=req.quality_preset,
            resolution="original",
            audio_bitrate=req.audio_bitrate,
            start_sec=start_sec,
            end_sec=end_sec,
        )

        on_state("converting", f"Converting to {profile.label}...", 75.0, None, None, title_holder["thumb"])

        def on_conv_progress(pct: float, speed: str | None) -> None:
            on_state(
                "converting",
                f"Converting to {profile.label}...",
                round(min(99.0, 75.0 + pct * 0.24), 1),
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
