"""Integration tests exercising FFmpeg media probing and real format conversions."""

from __future__ import annotations

import subprocess
from pathlib import Path

import pytest

from app.config import resolve_ffmpeg_executable
from app.media_engine import build_ffmpeg_command, probe_media, run_ffmpeg_conversion


@pytest.fixture(scope="module")
def ffmpeg_exe() -> str:
    exe = resolve_ffmpeg_executable()
    assert exe is not None, "Bundled FFmpeg executable must be available"
    return exe


@pytest.fixture()
def sample_video(tmp_path: Path, ffmpeg_exe: str) -> Path:
    """Synthesize a real 3-second 640x360 MP4 test video with 440Hz sine audio."""
    out = tmp_path / "sample.mp4"
    cmd = [
        ffmpeg_exe,
        "-hide_banner",
        "-loglevel",
        "error",
        "-f",
        "lavfi",
        "-i",
        "testsrc=duration=3:size=640x360:rate=30",
        "-f",
        "lavfi",
        "-i",
        "sine=frequency=440:duration=3",
        "-c:v",
        "libx264",
        "-pix_fmt",
        "yuv420p",
        "-c:a",
        "aac",
        "-shortest",
        "-y",
        str(out),
    ]
    subprocess.run(cmd, check=True)
    return out


def test_probe_media_parses_video_and_audio_streams(sample_video: Path, ffmpeg_exe: str) -> None:
    info = probe_media(sample_video, ffmpeg_exe, file_id="f1", source="upload")
    assert info.filename == "sample.mp4"
    assert info.size_bytes > 0
    assert info.duration is not None and 2.5 <= info.duration <= 3.5
    assert info.video_codec == "h264"
    assert info.width == 640
    assert info.height == 360
    assert info.audio_codec == "aac"
    assert info.sample_rate == 44100


def test_convert_video_to_mp3_and_wav(tmp_path: Path, sample_video: Path, ffmpeg_exe: str) -> None:
    mp3_path = tmp_path / "extracted.mp3"
    progress_events: list[float] = []

    cmd = build_ffmpeg_command(
        ffmpeg_exe=ffmpeg_exe,
        input_path=sample_video,
        output_path=mp3_path,
        target_format="mp3",
        audio_bitrate="192k",
    )
    run_ffmpeg_conversion(
        cmd=cmd,
        output_path=mp3_path,
        expected_duration_sec=3.0,
        on_progress=lambda pct, _spd: progress_events.append(pct),
    )

    assert mp3_path.is_file() and mp3_path.stat().st_size > 0
    assert progress_events and progress_events[-1] == 100.0
    mp3_probe = probe_media(mp3_path, ffmpeg_exe)
    assert mp3_probe.video_codec is None
    assert mp3_probe.audio_codec == "mp3"

    wav_path = tmp_path / "extracted.wav"
    wav_cmd = build_ffmpeg_command(
        ffmpeg_exe=ffmpeg_exe,
        input_path=sample_video,
        output_path=wav_path,
        target_format="wav",
    )
    run_ffmpeg_conversion(cmd=wav_cmd, output_path=wav_path, expected_duration_sec=3.0)
    wav_probe = probe_media(wav_path, ffmpeg_exe)
    assert wav_probe.audio_codec is not None and wav_probe.audio_codec.startswith("pcm_")


def test_convert_video_trim_downscale_and_gif(tmp_path: Path, sample_video: Path, ffmpeg_exe: str) -> None:
    trimmed_mp4 = tmp_path / "trimmed.mp4"
    cmd_trim = build_ffmpeg_command(
        ffmpeg_exe=ffmpeg_exe,
        input_path=sample_video,
        output_path=trimmed_mp4,
        target_format="mp4",
        quality_preset="compact",
        resolution="360",
        start_sec=0.5,
        end_sec=2.0,
        mute_audio=True,
    )
    run_ffmpeg_conversion(cmd=cmd_trim, output_path=trimmed_mp4, expected_duration_sec=1.5)
    trim_probe = probe_media(trimmed_mp4, ffmpeg_exe)
    assert trim_probe.duration is not None and 1.1 <= trim_probe.duration <= 1.9
    assert trim_probe.audio_codec is None
    assert trim_probe.height == 360

    gif_path = tmp_path / "clip.gif"
    cmd_gif = build_ffmpeg_command(
        ffmpeg_exe=ffmpeg_exe,
        input_path=sample_video,
        output_path=gif_path,
        target_format="gif",
        resolution="360",
        start_sec=0.0,
        end_sec=1.0,
        fps=10,
    )
    run_ffmpeg_conversion(cmd=cmd_gif, output_path=gif_path, expected_duration_sec=1.0)
    assert gif_path.is_file() and gif_path.stat().st_size > 1024
