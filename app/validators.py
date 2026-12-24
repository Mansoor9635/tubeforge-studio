"""Input validation and filesystem sanitization helpers."""

from __future__ import annotations

import re
from urllib.parse import parse_qs, urlparse

ALLOWED_YOUTUBE_HOSTS = {
    "youtube.com",
    "www.youtube.com",
    "m.youtube.com",
    "music.youtube.com",
    "youtu.be",
    "www.youtu.be",
    "youtube-nocookie.com",
    "www.youtube-nocookie.com",
}

ALLOWED_INSTAGRAM_HOSTS = {
    "instagram.com",
    "www.instagram.com",
    "m.instagram.com",
    "instagr.am",
    "www.instagr.am",
}

ALLOWED_INSTAGRAM_CDN_SUFFIXES = (
    ".cdninstagram.com",
    ".fbcdn.net",
    ".instagram.com",
)

ALLOWED_FACEBOOK_HOSTS = {
    "facebook.com",
    "www.facebook.com",
    "m.facebook.com",
    "web.facebook.com",
    "mbasic.facebook.com",
    "fb.watch",
    "www.fb.watch",
}

ALLOWED_FACEBOOK_CDN_SUFFIXES = (
    ".fbcdn.net",
    ".facebook.com",
    ".fbsbx.com",
    ".cdninstagram.com",
)

WINDOWS_RESERVED_NAMES = {
    "CON", "PRN", "AUX", "NUL",
    *(f"COM{i}" for i in range(1, 10)),
    *(f"LPT{i}" for i in range(1, 10)),
}

_TIMESTAMP_PATTERN = re.compile(
    r"^(?:(\d{1,3}):)?([0-5]?\d):([0-5]?\d(?:\.\d{1,3})?)$|^(\d+(?:\.\d{1,3})?)$"
)


def validate_youtube_url(raw_url: str) -> str:
    """Validate that a user-supplied URL is a safe, single-video-capable YouTube URL."""
    url = raw_url.strip()
    if not url or any(ch in url for ch in ("\n", "\r", "\0", "\t")):
        raise ValueError("Invalid URL characters.")

    parsed = urlparse(url)
    if parsed.scheme not in {"http", "https"}:
        raise ValueError("URL must start with http:// or https://.")

    host = (parsed.hostname or "").lower()
    if host not in ALLOWED_YOUTUBE_HOSTS:
        raise ValueError("Please enter a valid YouTube URL (youtube.com, youtu.be, or music.youtube.com).")

    path = parsed.path.strip("/")
    if host in {"youtu.be", "www.youtu.be"}:
        if not path:
            raise ValueError("Short youtu.be URL must include a video ID.")
        return url

    if path == "watch":
        qs = parse_qs(parsed.query)
        video_ids = qs.get("v", [])
        if not video_ids or not video_ids[0].strip():
            raise ValueError("YouTube watch URL must include a video ID (?v=...).")
        return url

    if any(path.startswith(prefix) for prefix in ("shorts/", "live/", "embed/", "v/")):
        parts = path.split("/", 1)
        if len(parts) < 2 or not parts[1].strip():
            raise ValueError("YouTube URL is missing a video ID.")
        return url

    raise ValueError("Please provide a direct YouTube video, Shorts, or Music track URL.")


def validate_instagram_url(raw_url: str) -> str:
    """Validate that a user-supplied URL is a direct Instagram post, reel, TV, or story URL."""
    url = raw_url.strip()
    if not url or any(ch in url for ch in ("\n", "\r", "\0", "\t")):
        raise ValueError("Invalid URL characters.")

    parsed = urlparse(url)
    if parsed.scheme not in {"http", "https"}:
        raise ValueError("URL must start with http:// or https://.")

    host = (parsed.hostname or "").lower()
    if host not in ALLOWED_INSTAGRAM_HOSTS:
        raise ValueError("Please enter a valid Instagram URL (instagram.com/p/..., /reel/..., or /tv/...).")

    segments = [seg for seg in parsed.path.split("/") if seg]
    if not segments:
        raise ValueError("Instagram URL must point to a specific post, reel, or video.")

    # Match /p/<code>, /reel/<code>, /reels/<code>, /tv/<code>, /share/<code>, /share/reel/<code>
    if segments[0] in {"p", "reel", "reels", "tv", "share"}:
        if len(segments) >= 2 and segments[1].strip():
            return url
        raise ValueError("Instagram URL is missing a post or reel ID.")

    # Match /<username>/p/<code>, /<username>/reel/<code>, /<username>/tv/<code>
    if len(segments) >= 3 and segments[1] in {"p", "reel", "reels", "tv"} and segments[2].strip():
        return url

    # Match /stories/<username>/<story_id>
    if segments[0] == "stories" and len(segments) >= 3 and segments[2].strip():
        return url

    raise ValueError("Please provide a direct Instagram post (/p/), reel (/reel/), TV (/tv/), or story URL.")


def validate_facebook_url(raw_url: str) -> str:
    """Validate that a user-supplied URL is a direct public Facebook video, reel, post, or story URL."""
    url = raw_url.strip()
    if not url or any(ch in url for ch in ("\n", "\r", "\0", "\t")):
        raise ValueError("Invalid URL characters.")

    parsed = urlparse(url)
    if parsed.scheme not in {"http", "https"}:
        raise ValueError("URL must start with http:// or https://.")

    host = (parsed.hostname or "").lower()
    if host not in ALLOWED_FACEBOOK_HOSTS:
        raise ValueError(
            "Please enter a valid Facebook URL (facebook.com/reel/..., /watch, /posts/..., /stories/..., or fb.watch/...)."
        )

    segments = [seg for seg in parsed.path.split("/") if seg]
    if host in {"fb.watch", "www.fb.watch"}:
        if not segments:
            raise ValueError("Short fb.watch URL must include a video ID.")
        return url

    if not segments:
        raise ValueError("Facebook URL must point to a specific video, reel, post, or story.")

    qs = parse_qs(parsed.query)
    first = segments[0].lower()

    # /watch?v=... or /watch/?v=...
    if first == "watch":
        if qs.get("v") and qs["v"][0].strip():
            return url
        if len(segments) >= 2 and segments[1].strip():
            return url
        raise ValueError("Facebook watch URL must include a video ID (?v=...).")

    # /reel/ID, /reels/ID, /videos/ID, /stories/USER/ID, /share/v|r|p/ID, /photo/?fbid=...
    if first in {"reel", "reels", "videos", "share", "stories", "posts"}:
        if len(segments) >= 2 and segments[1].strip():
            return url
        raise ValueError("Facebook URL is missing a post, video, or story ID.")

    if first in {"photo", "photo.php", "permalink.php", "story.php", "video.php"}:
        if any(qs.get(k) for k in ("fbid", "story_fbid", "v", "id")):
            return url
        raise ValueError("Facebook link is missing its post or video identifier.")

    # /<page_or_user>/videos|posts|reels|reel|photos/...
    if len(segments) >= 3 and segments[1].lower() in {"videos", "posts", "reel", "reels", "photos", "stories"}:
        return url

    raise ValueError(
        "Please provide a direct Facebook video, reel (/reel/), post (/posts/), watch (fb.watch), or story (/stories/) URL."
    )


def detect_media_platform(raw_url: str) -> str:
    """Identify whether a URL belongs to YouTube, Instagram, or Facebook."""
    url = raw_url.strip()
    parsed = urlparse(url)
    host = (parsed.hostname or "").lower()
    if host in ALLOWED_YOUTUBE_HOSTS:
        return "youtube"
    if host in ALLOWED_INSTAGRAM_HOSTS:
        return "instagram"
    if host in ALLOWED_FACEBOOK_HOSTS:
        return "facebook"
    raise ValueError(
        "Unsupported URL. Paste a valid YouTube, Instagram, or Facebook link."
    )


def validate_media_url(raw_url: str) -> tuple[str, str]:
    """Validate a YouTube, Instagram, or Facebook URL and return (cleaned_url, platform)."""
    platform = detect_media_platform(raw_url)
    if platform == "youtube":
        return validate_youtube_url(raw_url), "youtube"
    if platform == "facebook":
        return validate_facebook_url(raw_url), "facebook"
    return validate_instagram_url(raw_url), "instagram"


def is_allowed_instagram_cdn_url(raw_url: str) -> bool:
    """Allow only HTTPS URLs from official Instagram/Meta media CDN hosts."""
    parsed = urlparse(raw_url.strip())
    if parsed.scheme != "https":
        return False
    host = (parsed.hostname or "").lower()
    return any(host == suffix.lstrip(".") or host.endswith(suffix) for suffix in ALLOWED_INSTAGRAM_CDN_SUFFIXES)


def is_allowed_facebook_cdn_url(raw_url: str) -> bool:
    """Allow only HTTPS URLs from official Facebook/Meta media CDN hosts."""
    parsed = urlparse(raw_url.strip())
    if parsed.scheme != "https":
        return False
    host = (parsed.hostname or "").lower()
    return any(host == suffix.lstrip(".") or host.endswith(suffix) for suffix in ALLOWED_FACEBOOK_CDN_SUFFIXES)


def parse_timestamp(value: str | None) -> float | None:
    """Parse seconds, MM:SS, or HH:MM:SS(.ms) into seconds."""
    if value is None:
        return None
    cleaned = value.strip()
    if not cleaned:
        return None

    match = _TIMESTAMP_PATTERN.match(cleaned)
    if not match:
        raise ValueError(
            f"Invalid timestamp '{value}'. Use seconds (e.g. 90), MM:SS (01:30), or HH:MM:SS (01:02:03)."
        )

    hours_s, mins_s, secs_s, plain_secs_s = match.groups()
    if plain_secs_s is not None:
        total = float(plain_secs_s)
    else:
        hours = int(hours_s) if hours_s is not None else 0
        mins = int(mins_s)
        secs = float(secs_s)
        total = hours * 3600 + mins * 60 + secs

    if total < 0:
        raise ValueError("Timestamp cannot be negative.")
    return round(total, 3)


def validate_trim_range(start_time: str | None, end_time: str | None) -> tuple[float | None, float | None]:
    """Parse and validate optional start and end trim timestamps."""
    start_sec = parse_timestamp(start_time)
    end_sec = parse_timestamp(end_time)
    if start_sec is not None and end_sec is not None and end_sec <= start_sec:
        raise ValueError("End time must be greater than start time.")
    return start_sec, end_sec


def sanitize_filename(name: str, fallback: str = "media", max_len: int = 110) -> str:
    """Produce a safe cross-platform filename stem without path traversal or reserved chars."""
    # Strip directory components first
    leaf = name.replace("\\", "/").split("/")[-1]
    # Remove Windows-illegal & control chars
    cleaned = re.sub(r'[<>:"/\\|?*\x00-\x1f]+', " ", leaf)
    cleaned = re.sub(r"\s+", " ", cleaned).strip(" .")
    if not cleaned:
        cleaned = fallback

    if len(cleaned) > max_len:
        cleaned = cleaned[:max_len].rstrip(" .")

    if cleaned.upper() in WINDOWS_RESERVED_NAMES:
        cleaned = f"{cleaned}_file"

    return cleaned or fallback


def format_duration(seconds: float | None) -> str | None:
    """Format duration in seconds into HH:MM:SS or MM:SS."""
    if seconds is None or seconds < 0:
        return None
    whole = int(round(seconds))
    hrs, rem = divmod(whole, 3600)
    mins, secs = divmod(rem, 60)
    if hrs > 0:
        return f"{hrs:d}:{mins:02d}:{secs:02d}"
    return f"{mins:d}:{secs:02d}"
