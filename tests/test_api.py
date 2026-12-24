"""End-to-end FastAPI tests for health, upload, conversion, SSE events, and mocked YouTube flows."""

from __future__ import annotations

import json
import shutil
import subprocess
import time
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.config import resolve_ffmpeg_executable
from app.main import create_app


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
            f"sine=frequency=520:duration={duration}",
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
    data_dir = tmp_path / "studio_data"
    monkeypatch.setenv("YTMS_DATA_DIR", str(data_dir))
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


def test_index_and_health(client: TestClient) -> None:
    idx = client.get("/")
    assert idx.status_code == 200
    assert "TubeForge Studio" in idx.text

    health = client.get("/api/health")
    assert health.status_code == 200
    payload = health.json()
    assert payload["status"] == "ok"
    assert payload["yt_dlp_available"] is True
    assert payload["ffmpeg_available"] is True
    profile_keys = {p["key"] for p in payload["profiles"]}
    assert {"mp4", "mp4_hevc", "webm", "gif", "mp3", "wav", "flac", "opus"}.issubset(profile_keys)


def test_upload_probe_convert_download_and_delete(client: TestClient, tmp_path: Path) -> None:
    sample = _make_sample_mp4(tmp_path / "input_clip.mp4")

    # Reject disallowed extension
    bad_up = client.post(
        "/api/media/upload",
        files={"file": ("malware.exe", b"not-media", "application/octet-stream")},
    )
    assert bad_up.status_code == 400

    # Upload real MP4
    with sample.open("rb") as fh:
        up = client.post(
            "/api/media/upload",
            files={"file": ("input_clip.mp4", fh, "video/mp4")},
        )
    assert up.status_code == 201
    uploaded = up.json()
    assert uploaded["filename"] == "input_clip.mp4"
    assert uploaded["probe"]["video_codec"] == "h264"
    src_id = uploaded["file_id"]

    # Convert uploaded MP4 -> MP3
    conv_res = client.post(
        "/api/media/convert",
        json={
            "source_file_id": src_id,
            "target_format": "mp3",
            "audio_bitrate": "192k",
        },
    )
    assert conv_res.status_code == 202
    job_id = conv_res.json()["job_id"]
    done = _wait_for_job(client, job_id)
    assert done["status"] == "completed", done.get("error")
    assert done["progress"] == 100.0
    out_id = done["output_file_id"]
    assert out_id is not None

    # Verify SSE endpoint emits completion payload cleanly
    with client.stream("GET", f"/api/jobs/{job_id}/events") as sse_resp:
        assert sse_resp.status_code == 200
        lines = [ln for ln in sse_resp.iter_lines() if ln.startswith("data: ")]
        assert lines
        sse_job = json.loads(lines[-1].removeprefix("data: "))
        assert sse_job["status"] == "completed"

    # Guardrail: attempting to convert audio-only MP3 to MP4 video must return 400
    invalid_conv = client.post(
        "/api/media/convert",
        json={"source_file_id": out_id, "target_format": "mp4"},
    )
    assert invalid_conv.status_code == 400

    # Download converted MP3
    dl = client.get(f"/api/media/files/{out_id}/download")
    assert dl.status_code == 200
    assert len(dl.content) > 1000
    assert "attachment" in dl.headers.get("content-disposition", "").lower()

    # Delete files and verify cleanup
    assert client.delete(f"/api/media/files/{src_id}").status_code == 200
    assert client.delete(f"/api/media/files/{out_id}").status_code == 200
    assert client.get(f"/api/media/files/{out_id}/download").status_code == 404


def test_youtube_inspect_and_download_mocked(
    client: TestClient,
    tmp_path: Path,
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    # Invalid non-YouTube URL should fail validation immediately
    bad = client.post("/api/youtube/inspect", json={"url": "https://example.com/video"})
    assert bad.status_code == 400

    from app.youtube_engine import clear_inspect_cache

    clear_inspect_cache()
    calls = {"extract_inspect": 0, "extract_download": 0, "separate_download": 0}
    sample_info = {
        "id": "dQw4w9WgXcQ",
        "title": "Sample Studio Video",
        "uploader": "Test Channel",
        "duration": 2,
        "view_count": 12345,
        "thumbnail": "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
        "webpage_url": "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        "description": "Demo video description",
        "formats": [
            {
                "format_id": "137",
                "ext": "mp4",
                "height": 1080,
                "fps": 30,
                "vcodec": "avc1",
                "acodec": "none",
                "filesize": 102400,
            },
            {
                "format_id": "140",
                "ext": "m4a",
                "abr": 128,
                "vcodec": "none",
                "acodec": "mp4a",
                "filesize": 20480,
            },
        ],
    }

    class FakeYoutubeDL:
        def __init__(self, opts: dict) -> None:
            self.opts = opts
            assert "http_chunk_size" not in opts

        def __enter__(self):
            return self

        def __exit__(self, *_args):
            return False

        def extract_info(self, url: str, download: bool = False):
            if download:
                calls["extract_download"] += 1
                self._write_mock_file()
            else:
                calls["extract_inspect"] += 1
            return {**sample_info, "webpage_url": url}

        def _write_mock_file(self) -> None:
            outtmpl = self.opts["outtmpl"]
            target_mp4 = Path(outtmpl.replace("%(ext)s", "mp4"))
            source_fixture = _make_sample_mp4(tmp_path / "yt_mock_src.mp4")
            shutil.copy2(source_fixture, target_mp4)
            for hook in self.opts.get("progress_hooks", []):
                hook({
                    "status": "downloading",
                    "downloaded_bytes": 500,
                    "total_bytes": 1000,
                    "speed": 500000,
                    "eta": 1,
                    "info_dict": sample_info,
                })
                hook({"status": "finished", "info_dict": sample_info})

        def download(self, urls):
            calls["separate_download"] += 1
            self._write_mock_file()

    import yt_dlp

    monkeypatch.setattr(yt_dlp, "YoutubeDL", FakeYoutubeDL)

    inspect_res = client.post(
        "/api/youtube/inspect",
        json={"url": "https://www.youtube.com/watch?v=dQw4w9WgXcQ"},
    )
    assert inspect_res.status_code == 200
    info = inspect_res.json()
    assert info["title"] == "Sample Studio Video"
    assert "1080" in info["quality_choices"]
    assert calls["extract_inspect"] == 1

    # Second inspect should hit in-memory TTL cache without invoking yt-dlp again
    inspect_cached = client.post(
        "/api/youtube/inspect",
        json={"url": "https://www.youtube.com/watch?v=dQw4w9WgXcQ"},
    )
    assert inspect_cached.status_code == 200
    assert inspect_cached.json()["title"] == "Sample Studio Video"
    assert calls["extract_inspect"] == 1

    # Download and convert YouTube video directly to MP3 audio (single-pass extract_info(download=True))
    dl_res = client.post(
        "/api/youtube/download",
        json={
            "url": "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "mode": "audio",
            "target_format": "mp3",
            "audio_bitrate": "192k",
        },
    )
    assert dl_res.status_code == 202
    done = _wait_for_job(client, dl_res.json()["job_id"])
    assert done["status"] == "completed", done.get("error")
    assert done["output_filename"] == "Sample Studio Video.mp3"
    assert done["output_file_id"] is not None
    assert calls["extract_download"] == 1
    assert calls["separate_download"] == 0


def test_rename_file_and_storage_info(client: TestClient, tmp_path: Path) -> None:
    sample = _make_sample_mp4(tmp_path / "orig_clip.mp4")

    # Initial storage info works on empty workspace
    st0 = client.get("/api/storage")
    assert st0.status_code == 200
    data0 = st0.json()
    assert data0["file_count"] == 0
    assert data0["workspace_bytes"] == 0
    assert data0["disk_total_bytes"] > 0
    assert data0["disk_free_bytes"] >= 0
    assert data0["data_dir"]

    # Upload file
    with sample.open("rb") as fh:
        up = client.post(
            "/api/media/upload",
            files={"file": ("orig_clip.mp4", fh, "video/mp4")},
        )
    assert up.status_code == 201
    fid = up.json()["file_id"]
    orig_size = up.json()["size_bytes"]

    # Storage info reflects uploaded file
    st1 = client.get("/api/storage")
    assert st1.status_code == 200
    assert st1.json()["file_count"] == 1
    assert st1.json()["workspace_bytes"] == orig_size

    # Rename preserving extension and stripping path traversal characters
    ren = client.patch(
        f"/api/media/files/{fid}",
        json={"filename": "../../Studio Cut: Take 1"},
    )
    assert ren.status_code == 200
    renamed = ren.json()
    assert renamed["filename"].endswith(".mp4")
    assert "/" not in renamed["filename"] and "\\" not in renamed["filename"]
    assert ".." not in renamed["filename"]
    assert renamed["probe"]["filename"] == renamed["filename"]

    # Rename with explicit matching extension doesn't double-append .mp4
    ren2 = client.patch(
        f"/api/media/files/{fid}",
        json={"filename": "Final Master.mp4"},
    )
    assert ren2.status_code == 200
    assert ren2.json()["filename"] == "Final Master.mp4"

    # Unknown file returns 404
    assert client.patch("/api/media/files/doesnotexist", json={"filename": "x"}).status_code == 404

    # Cleanup
    assert client.delete(f"/api/media/files/{fid}").status_code == 200
