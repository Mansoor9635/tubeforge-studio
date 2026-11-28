"""FFmpeg media probing, command construction, and streaming progress conversion."""

from __future__ import annotations

import re
import subprocess
import threading
from collections import deque
from pathlib import Path
from typing import Callable

from app.config import (
    ALLOWED_AUDIO_BITRATES,
    ALLOWED_QUALITY_PRESETS,
    ALLOWED_RESOLUTIONS,
    CONVERSION_PROFILES,
)
from app.models import MediaProbeInfo
from app.validators import format_duration

_DURATION_RE = re.compile(r"Duration:\s*(\d+):(\d+):(\d+(?:\.\d+)?)")
_BITRATE_RE = re.compile(r"bitrate:\s*(\d+)\s*kb/s")
_VIDEO_LINE_RE = re.compile(r"Stream\s+#\d+:\d+.*?:\s*Video:\s*([^\s,(]+)")
_DIMENSIONS_RE = re.compile(r",\s*(\d{2,5})x(\d{2,5})(?:[\s,\[]|$)")
_FPS_RE = re.compile(r"(\d+(?:\.\d+)?)\s*(?:fps|tbr)\b")
_AUDIO_LINE_RE = re.compile(r"Stream\s+#\d+:\d+.*?:\s*Audio:\s*([^\s,(]+).*?(\d+)\s*Hz,\s*([^,\s]+)")


def probe_media(
    file_path: Path,
    ffmpeg_exe: str,
    file_id: str = "",
    source: str = "upload",
) -> MediaProbeInfo:
    """Inspect a local media file using ffmpeg -i and parse stream metadata."""
    if not file_path.is_file():
        raise FileNotFoundError(f"Media file not found: {file_path}")

    result = subprocess.run(
        [ffmpeg_exe, "-hide_banner", "-i", str(file_path)],
        stdin=subprocess.DEVNULL,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        encoding="utf-8",
        errors="replace",
        timeout=30,
    )
    output = (result.stderr or "") + "\n" + (result.stdout or "")

    duration_sec: float | None = None
    dur_match = _DURATION_RE.search(output)
    if dur_match:
        hrs, mins, secs = dur_match.groups()
        duration_sec = round(int(hrs) * 3600 + int(mins) * 60 + float(secs), 3)

    bitrate_kbps: int | None = None
    br_match = _BITRATE_RE.search(output)
    if br_match:
        bitrate_kbps = int(br_match.group(1))

    video_codec: str | None = None
    width: int | None = None
    height: int | None = None
    fps: float | None = None

    audio_codec: str | None = None
    sample_rate: int | None = None
    channels: str | None = None

    for line in output.splitlines():
        if video_codec is None and ": Video:" in line:
            v_match = _VIDEO_LINE_RE.search(line)
            if v_match:
                video_codec = v_match.group(1)
            dim_match = _DIMENSIONS_RE.search(line)
            if dim_match:
                width = int(dim_match.group(1))
                height = int(dim_match.group(2))
            fps_match = _FPS_RE.search(line)
            if fps_match:
                fps = float(fps_match.group(1))
        elif audio_codec is None and ": Audio:" in line:
            a_match = _AUDIO_LINE_RE.search(line)
            if a_match:
                audio_codec = a_match.group(1)
                sample_rate = int(a_match.group(2))
                channels = a_match.group(3)

    return MediaProbeInfo(
        file_id=file_id,
        filename=file_path.name,
        size_bytes=file_path.stat().st_size,
        duration=duration_sec,
        duration_string=format_duration(duration_sec),
        bitrate_kbps=bitrate_kbps,
        video_codec=video_codec,
        width=width,
        height=height,
        fps=fps,
        audio_codec=audio_codec,
        sample_rate=sample_rate,
        channels=channels,
        source=source,  # type: ignore[arg-type]
    )


def build_ffmpeg_command(
    ffmpeg_exe: str,
    input_path: Path,
    output_path: Path,
    target_format: str,
    quality_preset: str = "balanced",
    resolution: str = "original",
    audio_bitrate: str = "192k",
    start_sec: float | None = None,
    end_sec: float | None = None,
    mute_audio: bool = False,
    fps: int | None = None,
) -> list[str]:
    """Construct a safe, deterministic FFmpeg argument vector from validated options."""
    if target_format not in CONVERSION_PROFILES:
        raise ValueError(f"Unsupported target format: {target_format}")
    if quality_preset not in ALLOWED_QUALITY_PRESETS:
        raise ValueError(f"Unsupported quality preset: {quality_preset}")
    if resolution not in ALLOWED_RESOLUTIONS:
        raise ValueError(f"Unsupported resolution: {resolution}")
    if audio_bitrate not in ALLOWED_AUDIO_BITRATES:
        raise ValueError(f"Unsupported audio bitrate: {audio_bitrate}")

    profile = CONVERSION_PROFILES[target_format]
    cmd: list[str] = [ffmpeg_exe, "-hide_banner", "-loglevel", "error"]

    if start_sec is not None:
        cmd.extend(["-ss", f"{start_sec:.3f}"])

    cmd.extend(["-i", str(input_path)])

    if end_sec is not None:
        duration_limit = end_sec - (start_sec or 0.0)
        if duration_limit <= 0:
            raise ValueError("End time must be greater than start time.")
        cmd.extend(["-t", f"{duration_limit:.3f}"])

    cmd.extend(["-progress", "pipe:1", "-nostats"])

    if profile.kind == "audio":
        cmd.append("-vn")
        if profile.acodec:
            cmd.extend(["-c:a", profile.acodec])
        if profile.supports_audio_bitrate:
            cmd.extend(["-b:a", audio_bitrate])
        cmd.extend(profile.extra_args)
    elif profile.kind == "animation":
        gif_fps = fps or 15
        scale_expr = (
            f"scale=-2:'min(ih,{int(resolution)})':flags=lanczos"
            if resolution != "original"
            else "scale='min(iw,640)':-1:flags=lanczos"
        )
        filter_graph = (
            f"fps={gif_fps},{scale_expr},"
            "split[s0][s1];[s0]palettegen=stats_mode=diff[p];"
            "[s1][p]paletteuse=dither=bayer:bayer_scale=5:diff_mode=rectangle"
        )
        cmd.extend(["-an", "-vf", filter_graph, "-loop", "0"])
    else:
        vf_parts: list[str] = []
        if resolution != "original":
            vf_parts.append(f"scale=-2:'min(ih,{int(resolution)})'")
        elif profile.vcodec in {"libx264", "libx265"}:
            vf_parts.append("scale=trunc(iw/2)*2:trunc(ih/2)*2")
        if fps is not None:
            vf_parts.append(f"fps={fps}")
        if vf_parts:
            cmd.extend(["-vf", ",".join(vf_parts)])

        if profile.vcodec:
            cmd.extend(["-c:v", profile.vcodec])
        if profile.crf_map:
            crf_val = profile.crf_map[quality_preset]
            quality_flag = "-q:v" if profile.vcodec == "mpeg4" else "-crf"
            cmd.extend([quality_flag, str(crf_val)])

        cmd.extend(profile.extra_args)

        if mute_audio or not profile.acodec:
            cmd.append("-an")
        else:
            cmd.extend(["-c:a", profile.acodec])
            if profile.supports_audio_bitrate:
                cmd.extend(["-b:a", audio_bitrate])

    cmd.extend(["-y", str(output_path)])
    return cmd


def _drain_stream(stream, sink: deque[str]) -> None:
    try:
        for line in stream:
            stripped = line.strip()
            if stripped:
                sink.append(stripped)
    finally:
        stream.close()


def run_ffmpeg_conversion(
    cmd: list[str],
    output_path: Path,
    expected_duration_sec: float | None = None,
    on_progress: Callable[[float, str | None], None] | None = None,
    cancel_event: threading.Event | None = None,
    register_process: Callable[[subprocess.Popen[str] | None], None] | None = None,
) -> None:
    """Execute FFmpeg while streaming progress updates and supporting safe cancellation."""
    proc = subprocess.Popen(
        cmd,
        stdin=subprocess.DEVNULL,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        encoding="utf-8",
        errors="replace",
        bufsize=1,
    )
    if register_process:
        register_process(proc)

    stderr_tail: deque[str] = deque(maxlen=60)
    stderr_thread = threading.Thread(target=_drain_stream, args=(proc.stderr, stderr_tail), daemon=True)
    stderr_thread.start()

    current_speed: str | None = None
    last_pct = 0.0

    try:
        assert proc.stdout is not None
        for raw_line in proc.stdout:
            if cancel_event and cancel_event.is_set():
                proc.terminate()
                break

            line = raw_line.strip()
            if "=" not in line:
                continue
            key, value = line.split("=", 1)
            if key == "speed" and value != "N/A":
                current_speed = value.strip()
            elif key in {"out_time_us", "out_time_ms"} and value not in {"N/A", ""}:
                try:
                    raw_num = int(value)
                    # ffmpeg progress pipe reports out_time_us in microseconds (out_time_ms is actually us too)
                    out_sec = max(0.0, raw_num / 1_000_000.0)
                    if expected_duration_sec and expected_duration_sec > 0:
                        pct = min(99.0, (out_sec / expected_duration_sec) * 100.0)
                        if pct >= last_pct:
                            last_pct = pct
                            if on_progress:
                                on_progress(round(pct, 1), current_speed)
                except ValueError:
                    continue
            elif key == "progress" and value == "end":
                if on_progress:
                    on_progress(100.0, current_speed)

        return_code = proc.wait()
        stderr_thread.join(timeout=2.0)

        if cancel_event and cancel_event.is_set():
            if output_path.exists():
                output_path.unlink(missing_ok=True)
            raise InterruptedError("Conversion cancelled by user.")

        if return_code != 0 or not output_path.is_file() or output_path.stat().st_size == 0:
            if output_path.exists():
                output_path.unlink(missing_ok=True)
            err_msg = " | ".join(stderr_tail) if stderr_tail else f"FFmpeg exited with status {return_code}."
            raise RuntimeError(f"Media conversion failed: {err_msg}")
    finally:
        if register_process:
            register_process(None)
        if proc.poll() is None:
            proc.kill()
