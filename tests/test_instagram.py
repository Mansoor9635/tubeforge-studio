"""Unit and API tests for Instagram validation, reels, photo posts, carousels, and PWA routes."""

from __future__ import annotations

import io
import shutil
import subprocess
import time
import zipfile
from pathlib import Path

import httpx
import pytest
from fastapi.testclient import TestClient

from app.config import resolve_ffmpeg_executable
from app.main import create_app
from app.validators import (
    detect_media_platform,
    is_allowed_instagram_cdn_url,
    validate_instagram_url,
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
        "https://www.instagram.com/p/C8AbCdEf123/",
        "https://instagram.com/reel/C8ReelCode99/",
        "https://www.instagram.com/reels/C8ReelCode99/",
        "https://www.instagram.com/tv/C8TvVideo12/",
        "https://www.instagram.com/natgeo/p/C8AbCdEf123/",
        "https://www.instagram.com/share/reel/abc123/",
        "https://instagr.am/p/C8AbCdEf123/",
    ],
)
def test_validate_instagram_url_accepts_valid(url: str) -> None:
    assert validate_instagram_url(url) == url
    assert detect_media_platform(url) == "instagram"
    assert validate_media_url(url) == (url, "instagram")


@pytest.mark.parametrize(
    "bad_url",
    [
        "",
        "https://www.instagram.com/",
        "https://www.instagram.com/natgeo/",
        "https://www.instagram.com/p/",
        "https://www.tiktok.com/@user/video/12345",
        "file:///C:/secret.mp4",
        "https://www.instagram.com/p/abc\nwhoami",
    ],
)
def test_validate_instagram_url_rejects_invalid(bad_url: str) -> None:
    with pytest.raises(ValueError):
        validate_instagram_url(bad_url)


def test_cdn_host_allowlist() -> None:
    assert is_allowed_instagram_cdn_url("https://scontent.cdninstagram.com/v/t51.jpg") is True
    assert is_allowed_instagram_cdn_url("https://instagram.fbom1-1.fna.fbcdn.net/pic.jpg") is True
    assert is_allowed_instagram_cdn_url("http://scontent.cdninstagram.com/v/t51.jpg") is False
    assert is_allowed_instagram_cdn_url("https://evil.example.com/pic.jpg") is False


def test_pwa_manifest_and_icons(client: TestClient) -> None:
    manifest = client.get("/manifest.json")
    assert manifest.status_code == 200
    data = manifest.json()
    assert data["name"] == "TubeForge Studio"
    assert data["display"] == "standalone"
    assert client.get("/static/icon-192.png").status_code == 200
    assert client.get("/static/icon-512.png").status_code == 200


def test_instagram_reel_inspect_and_download_to_mp3(
    client: TestClient,
    tmp_path: Path,
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    class FakeReelYDL:
        def __init__(self, opts: dict) -> None:
            self.opts = opts

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def extract_info(self, url: str, download: bool = False):
            if download:
                self.download([url])
            return {
                "id": "C8ReelTest",
                "title": "Demo Instagram Reel",
                "uploader": "demo_creator",
                "duration": 2,
                "like_count": 4200,
                "thumbnail": "https://scontent.cdninstagram.com/thumb.jpg",
                "webpage_url": url,
                "description": "Cool reel clip",
                "vcodec": "avc1",
                "acodec": "mp4a",
                "ext": "mp4",
                "formats": [
                    {"format_id": "1", "ext": "mp4", "height": 1080, "vcodec": "avc1", "acodec": "mp4a"},
                ],
            }

        def download(self, urls):
            out = Path(self.opts["outtmpl"].replace("%(autonumber)02d", "01").replace("%(ext)s", "mp4"))
            src = _make_sample_mp4(tmp_path / "ig_reel_src.mp4")
            shutil.copy2(src, out)

    import yt_dlp

    monkeypatch.setattr(yt_dlp, "YoutubeDL", FakeReelYDL)

    inspect_res = client.post(
        "/api/media/inspect",
        json={"url": "https://www.instagram.com/reel/C8ReelTest/"},
    )
    assert inspect_res.status_code == 200
    info = inspect_res.json()
    assert info["platform"] == "instagram"
    assert info["media_type"] == "video"
    assert info["title"] == "Demo Instagram Reel"

    dl_res = client.post(
        "/api/media/download",
        json={
            "url": "https://www.instagram.com/reel/C8ReelTest/",
            "mode": "audio",
            "target_format": "mp3",
            "audio_bitrate": "192k",
        },
    )
    assert dl_res.status_code == 202
    assert dl_res.json()["kind"] == "instagram_download"
    done = _wait_for_job(client, dl_res.json()["job_id"])
    assert done["status"] == "completed", done.get("error")
    assert done["output_filename"] == "Demo Instagram Reel.mp3"


def test_instagram_photo_post_og_fallback_and_convert_guard(
    client: TestClient,
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    import yt_dlp

    class NoVideoYDL:
        def __init__(self, opts: dict) -> None:
            pass

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def extract_info(self, url: str, download: bool = False):
            raise yt_dlp.utils.DownloadError("ERROR: [Instagram] C8Photo1: There is no video in this post")

        def download(self, urls):
            raise yt_dlp.utils.DownloadError("ERROR: [Instagram] C8Photo1: There is no video in this post")

    monkeypatch.setattr(yt_dlp, "YoutubeDL", NoVideoYDL)

    fake_html = """
    <html><head>
      <meta property="og:title" content="Sunset Photo Post" />
      <meta property="og:description" content="Public landscape shot" />
      <meta property="og:image" content="https://scontent.cdninstagram.com/v/sunset.jpg" />
    </head></html>
    """
    fake_jpeg = b"\xff\xd8\xff\xe0" + b"0" * 512

    class FakeStreamResponse:
        def __init__(self):
            self.status_code = 200
            self.headers = {"content-type": "image/jpeg"}

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def iter_bytes(self, chunk_size: int = 65536):
            yield fake_jpeg

    class FakeClient:
        def __init__(self, **_kwargs):
            pass

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def get(self, url: str):
            return httpx.Response(200, text=fake_html)

        def stream(self, method: str, url: str):
            return FakeStreamResponse()

    import app.instagram_engine as ig_mod

    monkeypatch.setattr(ig_mod.httpx, "Client", FakeClient)

    insp = client.post("/api/instagram/inspect", json={"url": "https://www.instagram.com/p/C8Photo1/"})
    assert insp.status_code == 200
    assert insp.json()["media_type"] == "image"
    assert insp.json()["title"] == "Sunset Photo Post"

    dl = client.post(
        "/api/instagram/download",
        json={"url": "https://www.instagram.com/p/C8Photo1/", "mode": "video", "target_format": "original"},
    )
    assert dl.status_code == 202
    done = _wait_for_job(client, dl.json()["job_id"])
    assert done["status"] == "completed", done.get("error")
    assert done["output_filename"] == "Sunset Photo Post.jpg"

    # Guardrail: images cannot be passed to FFmpeg video/audio converter
    conv = client.post(
        "/api/media/convert",
        json={"source_file_id": done["output_file_id"], "target_format": "mp4"},
    )
    assert conv.status_code == 400


def test_instagram_carousel_bundles_into_zip(
    client: TestClient,
    tmp_path: Path,
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    import yt_dlp

    class FakeCarouselYDL:
        def __init__(self, opts: dict) -> None:
            self.opts = opts

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def extract_info(self, url: str, download: bool = False):
            if download:
                self.download([url])
            return {
                "id": "C8Carousel",
                "title": "Trip Highlights",
                "uploader": "traveler",
                "entries": [
                    {"id": "slide1", "ext": "jpg", "thumbnail": "https://scontent.cdninstagram.com/1.jpg"},
                    {"id": "slide2", "ext": "mp4", "vcodec": "avc1", "height": 1080, "thumbnail": "https://scontent.cdninstagram.com/2.jpg"},
                ],
            }

        def download(self, urls):
            out1 = Path(self.opts["outtmpl"].replace("%(autonumber)02d", "01").replace("%(ext)s", "jpg"))
            out2 = Path(self.opts["outtmpl"].replace("%(autonumber)02d", "02").replace("%(ext)s", "mp4"))
            out1.write_bytes(b"\xff\xd8\xff\xe0" + b"a" * 200)
            shutil.copy2(_make_sample_mp4(tmp_path / "slide2.mp4", duration=1), out2)

    monkeypatch.setattr(yt_dlp, "YoutubeDL", FakeCarouselYDL)

    insp = client.post("/api/media/inspect", json={"url": "https://www.instagram.com/p/C8Carousel/"})
    assert insp.status_code == 200
    assert insp.json()["media_type"] == "carousel"
    assert insp.json()["item_count"] == 2

    dl = client.post(
        "/api/media/download",
        json={"url": "https://www.instagram.com/p/C8Carousel/", "mode": "video", "target_format": "original"},
    )
    assert dl.status_code == 202
    done = _wait_for_job(client, dl.json()["job_id"])
    assert done["status"] == "completed", done.get("error")
    assert done["output_filename"] == "Trip Highlights.zip"

    resp = client.get(f"/api/media/files/{done['output_file_id']}/download")
    assert resp.status_code == 200
    with zipfile.ZipFile(io.BytesIO(resp.content)) as zf:
        assert len(zf.namelist()) == 2


def test_instagram_private_post_returns_clean_error(
    client: TestClient,
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    import yt_dlp

    class PrivateYDL:
        def __init__(self, opts: dict) -> None:
            pass

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def extract_info(self, url: str, download: bool = False):
            raise yt_dlp.utils.DownloadError("ERROR: Login required / private post")

    monkeypatch.setattr(yt_dlp, "YoutubeDL", PrivateYDL)

    resp = client.post("/api/instagram/inspect", json={"url": "https://www.instagram.com/p/Private123/"})
    assert resp.status_code == 400
    assert "login" in resp.json()["detail"].lower() or "private" in resp.json()["detail"].lower()
