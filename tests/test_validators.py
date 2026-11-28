"""Unit tests for URL validation, timestamp parsing, and filename sanitization."""

import pytest

from app.validators import (
    format_duration,
    parse_timestamp,
    sanitize_filename,
    validate_trim_range,
    validate_youtube_url,
)


@pytest.mark.parametrize(
    "url",
    [
        "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        "https://youtube.com/watch?v=dQw4w9WgXcQ&t=42s",
        "https://youtu.be/dQw4w9WgXcQ",
        "https://www.youtube.com/shorts/abc123XYZ",
        "https://music.youtube.com/watch?v=dQw4w9WgXcQ",
        "http://m.youtube.com/watch?v=dQw4w9WgXcQ",
    ],
)
def test_validate_youtube_url_accepts_valid_urls(url: str) -> None:
    assert validate_youtube_url(url) == url


@pytest.mark.parametrize(
    "bad_url",
    [
        "",
        "https://vimeo.com/12345",
        "file:///C:/Windows/System32/calc.exe",
        "javascript:alert(1)",
        "https://www.youtube.com/watch",
        "https://youtu.be/",
        "https://www.youtube.com/shorts/",
        "https://www.youtube.com/watch?v=abc\nrm -rf /",
    ],
)
def test_validate_youtube_url_rejects_invalid_urls(bad_url: str) -> None:
    with pytest.raises(ValueError):
        validate_youtube_url(bad_url)


def test_parse_timestamp_formats() -> None:
    assert parse_timestamp(None) is None
    assert parse_timestamp("  ") is None
    assert parse_timestamp("45") == 45.0
    assert parse_timestamp("12.5") == 12.5
    assert parse_timestamp("01:30") == 90.0
    assert parse_timestamp("1:02:03.25") == 3723.25


def test_parse_timestamp_rejects_bad_values() -> None:
    with pytest.raises(ValueError):
        parse_timestamp("01:75")
    with pytest.raises(ValueError):
        parse_timestamp("-10")
    with pytest.raises(ValueError):
        parse_timestamp("abc")


def test_validate_trim_range() -> None:
    assert validate_trim_range("00:10", "00:25") == (10.0, 25.0)
    with pytest.raises(ValueError):
        validate_trim_range("00:30", "00:20")
    with pytest.raises(ValueError):
        validate_trim_range("15", "15")


def test_sanitize_filename_guards_windows_and_traversal() -> None:
    assert sanitize_filename("../../etc/passwd") == "passwd"
    assert sanitize_filename('My <Video>: "Test" | 2026?') == "My Video Test 2026"
    assert sanitize_filename("CON") == "CON_file"
    assert sanitize_filename("...", fallback="clip") == "clip"


def test_format_duration() -> None:
    assert format_duration(None) is None
    assert format_duration(65) == "1:05"
    assert format_duration(3661) == "1:01:01"
