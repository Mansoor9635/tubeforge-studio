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
