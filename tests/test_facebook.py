"""Unit and API tests for Facebook URL validation, Meta CDN allowlist, video/post/story handling."""

from __future__ import annotations

import shutil
import subprocess
import time
from pathlib import Path

import httpx
import pytest
from fastapi.testclient import TestClient

from app.config import resolve_ffmpeg_executable
from app.main import create_app
from app.validators import (
    detect_media_platform,
    is_allowed_facebook_cdn_url,
    validate_facebook_url,
    validate_media_url,
)


def _make_sample_mp4(dest: Path, duration: int = 2) -> Path:
    ffmpeg_exe = resolve_ffmpeg_executable()
    assert ffmpeg_exe is not None
    subprocess.run(
        [
            ffmpeg_exe,
            "-hide_banner",
            "-loglevel",
            "error",
            "-f",
            "lavfi",
            "-i",
            f"testsrc=duration={duration}:size=320x240:rate=24",
            "-f",
            "lavfi",
            "-i",
            f"sine=frequency=440:duration={duration}",
            "-c:v",
            "libx264",
            "-pix_fmt",
            "yuv420p",
            "-c:a",
            "aac",
            "-shortest",
            "-y",
            str(dest),
        ],
        check=True,
    )
    return dest


@pytest.fixture()
def client(tmp_path: Path, monkeypatch: pytest.MonkeyPatch):
    monkeypatch.setenv("YTMS_DATA_DIR", str(tmp_path / "studio_data"))
    app = create_app()
    with TestClient(app) as tc:
        yield tc


def _wait_for_job(client: TestClient, job_id: str, timeout_sec: float = 20.0) -> dict:
    deadline = time.monotonic() + timeout_sec
    while time.monotonic() < deadline:
        res = client.get(f"/api/jobs/{job_id}")
        assert res.status_code == 200
        job = res.json()
        if job["status"] in {"completed", "failed", "cancelled"}:
            return job
        time.sleep(0.15)
    raise AssertionError(f"Job {job_id} did not finish within {timeout_sec}s")


@pytest.mark.parametrize(
    "url",
    [
        "https://www.facebook.com/watch?v=1234567890",
        "https://fb.watch/abc123XYZ/",
        "https://www.facebook.com/reel/9876543210/",
        "https://www.facebook.com/natgeo/videos/123456789/",
        "https://www.facebook.com/natgeo/posts/pfbid023456/",
        "https://www.facebook.com/stories/100012345678/UzpfSVNDOjEyMw==/",
        "https://www.facebook.com/share/r/xyz123/",
        "https://www.facebook.com/photo/?fbid=123456789",
    ],
)
def test_validate_facebook_url_accepts_valid(url: str) -> None:
    assert validate_facebook_url(url) == url
    assert detect_media_platform(url) == "facebook"
    assert validate_media_url(url) == (url, "facebook")


@pytest.mark.parametrize(
    "bad_url",
    [
        "",
        "https://www.facebook.com/",
        "https://www.facebook.com/watch",
        "https://fb.watch/",
        "https://www.tiktok.com/@u/video/123",
        "https://www.facebook.com/reel/123\nwhoami",
    ],
)
def test_validate_facebook_url_rejects_invalid(bad_url: str) -> None:
    with pytest.raises(ValueError):
        validate_facebook_url(bad_url)


def test_facebook_cdn_allowlist() -> None:
    assert is_allowed_facebook_cdn_url("https://video.fbom1-2.fna.fbcdn.net/v/clip.mp4") is True
    assert is_allowed_facebook_cdn_url("https://lookaside.fbsbx.com/pic.jpg") is True
    assert is_allowed_facebook_cdn_url("http://video.fbom1-2.fna.fbcdn.net/v/clip.mp4") is False
    assert is_allowed_facebook_cdn_url("https://evil.example.com/clip.mp4") is False


def test_facebook_reel_inspect_and_download_mp3(
    client: TestClient,
    tmp_path: Path,
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    class FakeFbYDL:
        def __init__(self, opts: dict) -> None:
            self.opts = opts

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def extract_info(self, url: str, download: bool = False):
            if download:
                out = Path(self.opts["outtmpl"].replace("%(autonumber)02d", "01").replace("%(ext)s", "mp4"))
                shutil.copy2(_make_sample_mp4(tmp_path / "fb_reel.mp4"), out)
            return {
                "id": "9876543210",
                "title": "Demo Facebook Reel",
                "uploader": "Demo Page",
                "duration": 2,
                "view_count": 9000,
                "thumbnail": "https://scontent.fna.fbcdn.net/thumb.jpg",
                "webpage_url": url,
                "vcodec": "avc1",
                "acodec": "mp4a",
                "ext": "mp4",
                "formats": [
                    {"format_id": "hd", "ext": "mp4", "height": 720, "vcodec": "avc1", "acodec": "mp4a"},
                ],
            }

    import yt_dlp

    monkeypatch.setattr(yt_dlp, "YoutubeDL", FakeFbYDL)

    insp = client.post("/api/media/inspect", json={"url": "https://www.facebook.com/reel/9876543210/"})
    assert insp.status_code == 200
    assert insp.json()["platform"] == "facebook"
    assert insp.json()["title"] == "Demo Facebook Reel"

    dl = client.post(
        "/api/media/download",
        json={
            "url": "https://www.facebook.com/reel/9876543210/",
            "mode": "audio",
            "target_format": "mp3",
            "audio_bitrate": "192k",
        },
    )
    assert dl.status_code == 202
    assert dl.json()["kind"] == "facebook_download"
    done = _wait_for_job(client, dl.json()["job_id"])
    assert done["status"] == "completed", done.get("error")
    assert done["output_filename"] == "Demo Facebook Reel.mp3"


def test_facebook_private_story_error(client: TestClient, monkeypatch: pytest.MonkeyPatch) -> None:
    import yt_dlp

    class PrivateFbYDL:
        def __init__(self, opts: dict) -> None:
            pass

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def extract_info(self, url: str, download: bool = False):
            raise yt_dlp.utils.DownloadError("ERROR: You must log in to continue")

    monkeypatch.setattr(yt_dlp, "YoutubeDL", PrivateFbYDL)

    resp = client.post(
        "/api/facebook/inspect",
        json={"url": "https://www.facebook.com/stories/100012345678/UzpfSVNDOjEyMw==/"},
    )
    assert resp.status_code == 400
    assert "login" in resp.json()["detail"].lower() or "private" in resp.json()["detail"].lower()
