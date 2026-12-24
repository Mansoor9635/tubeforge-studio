"""Thread-safe job queue, file registry, cancellation control, and SSE event streaming."""

from __future__ import annotations

import asyncio
import json
import mimetypes
import shutil
import subprocess
import threading
import time
import uuid
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import AsyncIterator, Literal

from app.config import CONVERSION_PROFILES, get_data_dir, get_subdir, resolve_ffmpeg_executable
from app.facebook_engine import download_facebook_media
from app.instagram_engine import download_instagram_media
from app.media_engine import build_ffmpeg_command, probe_media, run_ffmpeg_conversion
from app.models import (
    ConvertRequest,
    JobKind,
    JobRecord,
    JobStatus,
    MediaFileRecord,
    MediaProbeInfo,
    YouTubeDownloadRequest,
)
from app.validators import (
    sanitize_filename,
    validate_facebook_url,
    validate_instagram_url,
    validate_media_url,
    validate_trim_range,
    validate_youtube_url,
)
from app.youtube_engine import download_youtube_media

TERMINAL_STATUSES = {JobStatus.COMPLETED, JobStatus.FAILED, JobStatus.CANCELLED}
NON_CONVERTIBLE_EXTENSIONS = {".zip", ".jpg", ".jpeg", ".png", ".webp"}


def _utc_now() -> str:
    return datetime.now(timezone.utc).isoformat()


def _guess_mime(filename: str) -> str:
    ext = Path(filename).suffix.lower()
    overrides = {
        ".mkv": "video/x-matroska",
        ".webm": "video/webm",
        ".opus": "audio/opus",
        ".flac": "audio/flac",
        ".m4a": "audio/mp4",
        ".mp4": "video/mp4",
        ".mp3": "audio/mpeg",
        ".wav": "audio/wav",
        ".ogg": "audio/ogg",
        ".mov": "video/quicktime",
        ".avi": "video/x-msvideo",
        ".gif": "image/gif",
        ".jpg": "image/jpeg",
        ".jpeg": "image/jpeg",
        ".png": "image/png",
        ".webp": "image/webp",
        ".zip": "application/zip",
    }
    if ext in overrides:
        return overrides[ext]
    guessed, _ = mimetypes.guess_type(filename)
    return guessed or "application/octet-stream"


@dataclass
class _StoredFile:
    record: MediaFileRecord
    stored_name: str

    def resolve_path(self) -> Path:
        return get_subdir(self._source_dir()) / self.stored_name

    def _source_dir(self) -> str:
        mapping = {
            "upload": "uploads",
            "download": "downloads",
            "converted": "converted",
        }
        return mapping[self.record.source]


class JobManager:
    """Coordinates download/conversion jobs, file persistence, and SSE subscribers."""

    def __init__(self, max_workers: int = 3) -> None:
        self._lock = threading.RLock()
        self._executor = ThreadPoolExecutor(max_workers=max_workers, thread_name_prefix="ytms-worker")
        self._jobs: dict[str, JobRecord] = {}
        self._files: dict[str, _StoredFile] = {}
        self._cancel_events: dict[str, threading.Event] = {}
        self._active_processes: dict[str, subprocess.Popen[str]] = {}
        self._subscribers: dict[str, list[tuple[asyncio.AbstractEventLoop, asyncio.Queue[str | None]]]] = {}
        self._last_state_save: dict[str, float] = {}
        self._state_path = get_data_dir() / "state.json"
        self._load_state()

    def shutdown(self) -> None:
        with self._lock:
            for ev in self._cancel_events.values():
                ev.set()
            for proc in list(self._active_processes.values()):
                if proc.poll() is None:
                    proc.terminate()
        self._executor.shutdown(wait=False, cancel_futures=True)

    def _load_state(self) -> None:
        if not self._state_path.is_file():
            return
        try:
            raw = json.loads(self._state_path.read_text(encoding="utf-8"))
        except Exception:
            return

        for f_item in raw.get("files", []):
            try:
                rec = MediaFileRecord(**f_item["record"])
                stored = _StoredFile(record=rec, stored_name=f_item["stored_name"])
                if stored.resolve_path().is_file():
                    self._files[rec.file_id] = stored
            except Exception:
                continue

        for j_item in raw.get("jobs", []):
            try:
                job = JobRecord(**j_item)
                if job.status not in TERMINAL_STATUSES:
                    job.status = JobStatus.FAILED
                    job.stage_label = "Interrupted"
                    job.error = "Server restarted before job completed."
                self._jobs[job.job_id] = job
            except Exception:
                continue

    def _save_state(self) -> None:
        payload = {
            "files": [
                {"record": entry.record.model_dump(), "stored_name": entry.stored_name}
                for entry in self._files.values()
            ],
            "jobs": [job.model_dump() for job in self._jobs.values()],
        }
        tmp_path = self._state_path.with_suffix(".tmp")
        tmp_path.write_text(json.dumps(payload, indent=2), encoding="utf-8")
        tmp_path.replace(self._state_path)

    def _notify_subscribers(self, job: JobRecord) -> None:
        payload = job.model_dump_json()
        with self._lock:
            subs = list(self._subscribers.get(job.job_id, []))
        for loop, queue in subs:
            if not loop.is_closed():
                loop.call_soon_threadsafe(queue.put_nowait, payload)
                if job.status in TERMINAL_STATUSES:
                    loop.call_soon_threadsafe(queue.put_nowait, None)

    def _update_job(self, job_id: str, **changes) -> JobRecord:
        with self._lock:
            job = self._jobs[job_id]
            updated = job.model_copy(update={**changes, "updated_at": _utc_now()})
            self._jobs[job_id] = updated
            now_mono = time.monotonic()
            status_changed = updated.status != job.status
            is_terminal = updated.status in TERMINAL_STATUSES
            must_save = (
                status_changed
                or is_terminal
                or "output_file_id" in changes
                or "error" in changes
                or (now_mono - self._last_state_save.get(job_id, 0.0) >= 2.0)
            )
            if must_save:
                self._save_state()
                if is_terminal:
                    self._last_state_save.pop(job_id, None)
                else:
                    self._last_state_save[job_id] = now_mono
        self._notify_subscribers(updated)
        return updated

    def register_file(
        self,
        actual_path: Path,
        source: Literal["upload", "download", "converted"],
        display_filename: str,
        probe: MediaProbeInfo | None = None,
    ) -> MediaFileRecord:
        file_id = uuid.uuid4().hex[:12]
        if probe is not None:
            probe = probe.model_copy(update={"file_id": file_id, "filename": display_filename, "source": source})
        record = MediaFileRecord(
            file_id=file_id,
            filename=display_filename,
            source=source,
            size_bytes=actual_path.stat().st_size,
            created_at=_utc_now(),
            ext=actual_path.suffix.lstrip(".").lower(),
            mime_type=_guess_mime(display_filename),
            probe=probe,
        )
        with self._lock:
            self._files[file_id] = _StoredFile(record=record, stored_name=actual_path.name)
            self._save_state()
        return record

    def get_file(self, file_id: str) -> tuple[MediaFileRecord, Path] | None:
        with self._lock:
            entry = self._files.get(file_id)
            if not entry:
                return None
            path = entry.resolve_path()
            if not path.is_file():
                return None
            return entry.record, path

    def update_file_probe(self, file_id: str, probe: MediaProbeInfo) -> MediaFileRecord | None:
        with self._lock:
            entry = self._files.get(file_id)
            if not entry:
                return None
            entry.record = entry.record.model_copy(update={"probe": probe})
            self._save_state()
            return entry.record

    def list_files(self) -> list[MediaFileRecord]:
        with self._lock:
            valid: list[MediaFileRecord] = []
            stale_ids: list[str] = []
            for fid, entry in self._files.items():
                if entry.resolve_path().is_file():
                    valid.append(entry.record)
                else:
                    stale_ids.append(fid)
            for fid in stale_ids:
                self._files.pop(fid, None)
            if stale_ids:
                self._save_state()
            valid.sort(key=lambda r: r.created_at, reverse=True)
            return valid

    def delete_file(self, file_id: str) -> bool:
        with self._lock:
            entry = self._files.pop(file_id, None)
            if not entry:
                return False
            path = entry.resolve_path()
            self._save_state()
        path.unlink(missing_ok=True)
        return True

    def rename_file(self, file_id: str, new_name: str) -> MediaFileRecord | None:
        with self._lock:
            entry = self._files.get(file_id)
            if not entry:
                return None
            ext = Path(entry.record.filename).suffix.lower() or (f".{entry.record.ext}" if entry.record.ext else "")
            raw_stem = Path(new_name).stem if ext and new_name.lower().endswith(ext) else new_name
            safe_stem = sanitize_filename(raw_stem, fallback="media")
            new_display = f"{safe_stem}{ext}"
            updated_probe = entry.record.probe.model_copy(update={"filename": new_display}) if entry.record.probe else None
            entry.record = entry.record.model_copy(update={"filename": new_display, "probe": updated_probe})
            self._save_state()
            return entry.record

    def get_storage_info(self) -> dict:
        with self._lock:
            workspace_bytes = 0
            count = 0
            for entry in self._files.values():
                p = entry.resolve_path()
                if p.is_file():
                    workspace_bytes += p.stat().st_size
                    count += 1
        data_dir = get_data_dir()
        usage = shutil.disk_usage(data_dir)
        return {
            "workspace_bytes": workspace_bytes,
            "disk_total_bytes": int(usage.total),
            "disk_free_bytes": int(usage.free),
            "file_count": count,
            "data_dir": str(data_dir),
        }

    def list_jobs(self) -> list[JobRecord]:
        with self._lock:
            items = list(self._jobs.values())
        items.sort(key=lambda j: j.created_at, reverse=True)
        return items

    def get_job(self, job_id: str) -> JobRecord | None:
        with self._lock:
            return self._jobs.get(job_id)

    def delete_job(self, job_id: str) -> bool:
        with self._lock:
            job = self._jobs.get(job_id)
            if not job:
                return False
            if job.status not in TERMINAL_STATUSES:
                raise ValueError("Cannot delete an active job. Cancel it first.")
            self._jobs.pop(job_id, None)
            self._cancel_events.pop(job_id, None)
            self._last_state_save.pop(job_id, None)
            self._save_state()
            return True

    def cancel_job(self, job_id: str) -> JobRecord | None:
        with self._lock:
            job = self._jobs.get(job_id)
            if not job:
                return None
            if job.status in TERMINAL_STATUSES:
                return job
            ev = self._cancel_events.get(job_id)
            if ev:
                ev.set()
            proc = self._active_processes.get(job_id)
            if proc and proc.poll() is None:
                proc.terminate()
            updated = self._update_job(
                job_id,
                status=JobStatus.CANCELLED,
                stage_label="Cancelled",
                error="Cancelled by user.",
            )
            return updated

    def start_youtube_job(self, req: YouTubeDownloadRequest) -> JobRecord:
        validate_youtube_url(req.url)
        validate_trim_range(req.start_time, req.end_time)
        if req.target_format not in CONVERSION_PROFILES:
            raise ValueError(f"Unsupported target format: {req.target_format}")
        profile = CONVERSION_PROFILES[req.target_format]
        if req.mode == "audio" and profile.kind != "audio":
            raise ValueError("Audio mode requires an audio format (mp3, m4a, wav, flac, ogg, opus).")

        ffmpeg_exe = resolve_ffmpeg_executable()
        if not ffmpeg_exe:
            raise RuntimeError("FFmpeg binary is not available on this server.")

        job_id = uuid.uuid4().hex[:12]
        now = _utc_now()
        job = JobRecord(
            job_id=job_id,
            kind=JobKind.YOUTUBE_DOWNLOAD,
            status=JobStatus.QUEUED,
            title="Queued YouTube Download",
            stage_label="Queued...",
            progress=0.0,
            created_at=now,
            updated_at=now,
            target_format=req.target_format,
            source_url=req.url,
        )
        cancel_ev = threading.Event()
        with self._lock:
            self._jobs[job_id] = job
            self._cancel_events[job_id] = cancel_ev
            self._save_state()

        self._executor.submit(self._run_youtube_worker, job_id, req, ffmpeg_exe, cancel_ev)
        return job

    def _run_youtube_worker(
        self,
        job_id: str,
        req: YouTubeDownloadRequest,
        ffmpeg_exe: str,
        cancel_ev: threading.Event,
    ) -> None:
        def on_state(
            status_str: str,
            stage_label: str,
            progress: float,
            speed: str | None,
            eta: str | None,
            thumbnail: str | None,
        ) -> None:
            if cancel_ev.is_set():
                return
            status_map = {
                "inspecting": JobStatus.INSPECTING,
                "downloading": JobStatus.DOWNLOADING,
                "converting": JobStatus.CONVERTING,
                "completed": JobStatus.DOWNLOADING,
            }
            changes: dict = {
                "status": status_map.get(status_str, JobStatus.DOWNLOADING),
                "stage_label": stage_label,
                "progress": progress,
                "speed": speed,
                "eta": eta,
            }
            if thumbnail:
                changes["thumbnail"] = thumbnail
            if stage_label.startswith("Downloading: "):
                changes["title"] = stage_label.removeprefix("Downloading: ")
            self._update_job(job_id, **changes)

        def register_proc(proc) -> None:
            with self._lock:
                if proc is None:
                    self._active_processes.pop(job_id, None)
                else:
                    self._active_processes[job_id] = proc

        try:
            final_path, title, thumb = download_youtube_media(
                req=req,
                ffmpeg_exe=ffmpeg_exe,
                on_state=on_state,
                cancel_event=cancel_ev,
                register_process=register_proc,
            )
            probe = probe_media(final_path, ffmpeg_exe)
            display_name = f"{sanitize_filename(title, 'youtube_media')}.{final_path.suffix.lstrip('.')}"
            file_rec = self.register_file(
                actual_path=final_path,
                source="download",
                display_filename=display_name,
                probe=probe,
            )
            self._update_job(
                job_id,
                status=JobStatus.COMPLETED,
                title=title,
                stage_label="Ready to download",
                progress=100.0,
                speed=None,
                eta=None,
                thumbnail=thumb,
                output_file_id=file_rec.file_id,
                output_filename=file_rec.filename,
                output_size_bytes=file_rec.size_bytes,
            )
        except InterruptedError:
            self._update_job(
                job_id,
                status=JobStatus.CANCELLED,
                stage_label="Cancelled",
                error="Cancelled by user.",
                speed=None,
                eta=None,
            )
        except Exception as exc:
            if not cancel_ev.is_set():
                self._update_job(
                    job_id,
                    status=JobStatus.FAILED,
                    stage_label="Failed",
                    error=str(exc),
                    speed=None,
                    eta=None,
                )

    def start_instagram_job(self, req: YouTubeDownloadRequest) -> JobRecord:
        validate_instagram_url(req.url)
        validate_trim_range(req.start_time, req.end_time)
        if req.target_format != "original" and req.target_format not in CONVERSION_PROFILES:
            raise ValueError(f"Unsupported target format: {req.target_format}")
        if req.target_format != "original":
            profile = CONVERSION_PROFILES[req.target_format]
            if req.mode == "audio" and profile.kind != "audio":
                raise ValueError("Audio mode requires an audio format (mp3, m4a, wav, flac, ogg, opus).")

        ffmpeg_exe = resolve_ffmpeg_executable()
        job_id = uuid.uuid4().hex[:12]
        now = _utc_now()
        job = JobRecord(
            job_id=job_id,
            kind=JobKind.INSTAGRAM_DOWNLOAD,
            status=JobStatus.QUEUED,
            title="Queued Instagram Download",
            stage_label="Queued...",
            progress=0.0,
            created_at=now,
            updated_at=now,
            target_format=req.target_format,
            source_url=req.url,
        )
        cancel_ev = threading.Event()
        with self._lock:
            self._jobs[job_id] = job
            self._cancel_events[job_id] = cancel_ev
            self._save_state()

        self._executor.submit(self._run_instagram_worker, job_id, req, ffmpeg_exe, cancel_ev)
        return job

    def start_media_download_job(self, req: YouTubeDownloadRequest) -> JobRecord:
        _, platform = validate_media_url(req.url)
        if platform == "instagram":
            return self.start_instagram_job(req)
        if platform == "facebook":
            return self.start_facebook_job(req)
        return self.start_youtube_job(req)

    def start_facebook_job(self, req: YouTubeDownloadRequest) -> JobRecord:
        validate_facebook_url(req.url)
        validate_trim_range(req.start_time, req.end_time)
        if req.target_format != "original" and req.target_format not in CONVERSION_PROFILES:
            raise ValueError(f"Unsupported target format: {req.target_format}")
        if req.target_format != "original":
            profile = CONVERSION_PROFILES[req.target_format]
            if req.mode == "audio" and profile.kind != "audio":
                raise ValueError("Audio mode requires an audio format (mp3, m4a, wav, flac, ogg, opus).")

        ffmpeg_exe = resolve_ffmpeg_executable()
        job_id = uuid.uuid4().hex[:12]
        now = _utc_now()
        job = JobRecord(
            job_id=job_id,
            kind=JobKind.FACEBOOK_DOWNLOAD,
            status=JobStatus.QUEUED,
            title="Queued Facebook Download",
            stage_label="Queued...",
            progress=0.0,
            created_at=now,
            updated_at=now,
            target_format=req.target_format,
            source_url=req.url,
        )
        cancel_ev = threading.Event()
        with self._lock:
            self._jobs[job_id] = job
            self._cancel_events[job_id] = cancel_ev
            self._save_state()

        self._executor.submit(self._run_facebook_worker, job_id, req, ffmpeg_exe, cancel_ev)
        return job

    def _run_facebook_worker(
        self,
        job_id: str,
        req: YouTubeDownloadRequest,
        ffmpeg_exe: str | None,
        cancel_ev: threading.Event,
    ) -> None:
        def on_state(
            status_str: str,
            stage_label: str,
            progress: float,
            speed: str | None,
            eta: str | None,
            thumbnail: str | None,
        ) -> None:
            if cancel_ev.is_set():
                return
            status_map = {
                "inspecting": JobStatus.INSPECTING,
                "downloading": JobStatus.DOWNLOADING,
                "converting": JobStatus.CONVERTING,
                "completed": JobStatus.DOWNLOADING,
            }
            changes: dict = {
                "status": status_map.get(status_str, JobStatus.DOWNLOADING),
                "stage_label": stage_label,
                "progress": progress,
                "speed": speed,
                "eta": eta,
            }
            if thumbnail:
                changes["thumbnail"] = thumbnail
            if stage_label.startswith("Downloading: "):
                changes["title"] = stage_label.removeprefix("Downloading: ")
            self._update_job(job_id, **changes)

        def register_proc(proc) -> None:
            with self._lock:
                if proc is None:
                    self._active_processes.pop(job_id, None)
                else:
                    self._active_processes[job_id] = proc

        try:
            final_path, title, thumb = download_facebook_media(
                req=req,
                ffmpeg_exe=ffmpeg_exe,
                on_state=on_state,
                cancel_event=cancel_ev,
                register_process=register_proc,
            )
            ext = final_path.suffix.lstrip(".").lower()
            probe = None
            if ffmpeg_exe and final_path.suffix.lower() not in NON_CONVERTIBLE_EXTENSIONS:
                try:
                    probe = probe_media(final_path, ffmpeg_exe)
                except Exception:
                    probe = None
            display_name = f"{sanitize_filename(title, 'facebook_media')}.{ext}"
            file_rec = self.register_file(
                actual_path=final_path,
                source="download",
                display_filename=display_name,
                probe=probe,
            )
            self._update_job(
                job_id,
                status=JobStatus.COMPLETED,
                title=title,
                stage_label="Ready to download",
                progress=100.0,
                speed=None,
                eta=None,
                thumbnail=thumb,
                target_format=ext or req.target_format,
                output_file_id=file_rec.file_id,
                output_filename=file_rec.filename,
                output_size_bytes=file_rec.size_bytes,
            )
        except InterruptedError:
            self._update_job(
                job_id,
                status=JobStatus.CANCELLED,
                stage_label="Cancelled",
                error="Cancelled by user.",
                speed=None,
                eta=None,
            )
        except Exception as exc:
            if not cancel_ev.is_set():
                self._update_job(
                    job_id,
                    status=JobStatus.FAILED,
                    stage_label="Failed",
                    error=str(exc),
                    speed=None,
                    eta=None,
                )

    def _run_instagram_worker(
        self,
        job_id: str,
        req: YouTubeDownloadRequest,
        ffmpeg_exe: str | None,
        cancel_ev: threading.Event,
    ) -> None:
        def on_state(
            status_str: str,
            stage_label: str,
            progress: float,
            speed: str | None,
            eta: str | None,
            thumbnail: str | None,
        ) -> None:
            if cancel_ev.is_set():
                return
            status_map = {
                "inspecting": JobStatus.INSPECTING,
                "downloading": JobStatus.DOWNLOADING,
                "converting": JobStatus.CONVERTING,
                "completed": JobStatus.DOWNLOADING,
            }
            changes: dict = {
                "status": status_map.get(status_str, JobStatus.DOWNLOADING),
                "stage_label": stage_label,
                "progress": progress,
                "speed": speed,
                "eta": eta,
            }
            if thumbnail:
                changes["thumbnail"] = thumbnail
            if stage_label.startswith("Downloading: "):
                changes["title"] = stage_label.removeprefix("Downloading: ")
            self._update_job(job_id, **changes)

        def register_proc(proc) -> None:
            with self._lock:
                if proc is None:
                    self._active_processes.pop(job_id, None)
                else:
                    self._active_processes[job_id] = proc

        try:
            final_path, title, thumb = download_instagram_media(
                req=req,
                ffmpeg_exe=ffmpeg_exe,
                on_state=on_state,
                cancel_event=cancel_ev,
                register_process=register_proc,
            )
            ext = final_path.suffix.lstrip(".").lower()
            probe = None
            if ffmpeg_exe and final_path.suffix.lower() not in NON_CONVERTIBLE_EXTENSIONS:
                try:
                    probe = probe_media(final_path, ffmpeg_exe)
                except Exception:
                    probe = None
            display_name = f"{sanitize_filename(title, 'instagram_media')}.{ext}"
            file_rec = self.register_file(
                actual_path=final_path,
                source="download",
                display_filename=display_name,
                probe=probe,
            )
            self._update_job(
                job_id,
                status=JobStatus.COMPLETED,
                title=title,
                stage_label="Ready to download",
                progress=100.0,
                speed=None,
                eta=None,
                thumbnail=thumb,
                target_format=ext or req.target_format,
                output_file_id=file_rec.file_id,
                output_filename=file_rec.filename,
                output_size_bytes=file_rec.size_bytes,
            )
        except InterruptedError:
            self._update_job(
                job_id,
                status=JobStatus.CANCELLED,
                stage_label="Cancelled",
                error="Cancelled by user.",
                speed=None,
                eta=None,
            )
        except Exception as exc:
            if not cancel_ev.is_set():
                self._update_job(
                    job_id,
                    status=JobStatus.FAILED,
                    stage_label="Failed",
                    error=str(exc),
                    speed=None,
                    eta=None,
                )

    def start_conversion_job(self, req: ConvertRequest) -> JobRecord:
        ffmpeg_exe = resolve_ffmpeg_executable()
        if not ffmpeg_exe:
            raise RuntimeError("FFmpeg binary is not available on this server.")

        file_entry = self.get_file(req.source_file_id)
        if not file_entry:
            raise FileNotFoundError("Source media file was not found.")
        source_record, source_path = file_entry
        if source_path.suffix.lower() in NON_CONVERTIBLE_EXTENSIONS:
            raise ValueError(
                f"Cannot convert '{source_record.filename}' — only audio and video files can be converted."
            )

        start_sec, end_sec = validate_trim_range(req.start_time, req.end_time)
        if req.target_format not in CONVERSION_PROFILES:
            raise ValueError(f"Unsupported target format: {req.target_format}")
        profile = CONVERSION_PROFILES[req.target_format]

        probe = source_record.probe or probe_media(source_path, ffmpeg_exe, source_record.file_id, source_record.source)
        if probe.video_codec is None and profile.kind != "audio":
            raise ValueError(
                "Source file has no video track. Choose an audio target (MP3, M4A, WAV, FLAC, OGG, or OPUS)."
            )
        if probe.audio_codec is None and profile.kind == "audio":
            raise ValueError("Source media has no audio stream to extract.")

        expected_dur = probe.duration
        if start_sec is not None or end_sec is not None:
            eff_start = start_sec or 0.0
            eff_end = end_sec if end_sec is not None else (probe.duration or eff_start)
            if eff_end > eff_start:
                expected_dur = eff_end - eff_start

        stem = sanitize_filename(Path(source_record.filename).stem, "converted_media")
        out_path = get_subdir("converted") / f"{stem}_{uuid.uuid4().hex[:6]}.{profile.ext}"
        cmd = build_ffmpeg_command(
            ffmpeg_exe=ffmpeg_exe,
            input_path=source_path,
            output_path=out_path,
            target_format=req.target_format,
            quality_preset=req.quality_preset,
            resolution=req.resolution,
            audio_bitrate=req.audio_bitrate,
            start_sec=start_sec,
            end_sec=end_sec,
            mute_audio=req.mute_audio,
            fps=req.fps,
        )

        job_id = uuid.uuid4().hex[:12]
        now = _utc_now()
        job = JobRecord(
            job_id=job_id,
            kind=JobKind.MEDIA_CONVERSION,
            status=JobStatus.QUEUED,
            title=f"Convert {source_record.filename}",
            stage_label="Queued for conversion...",
            progress=0.0,
            created_at=now,
            updated_at=now,
            target_format=req.target_format,
            source_size_bytes=source_record.size_bytes,
        )
        cancel_ev = threading.Event()
        with self._lock:
            self._jobs[job_id] = job
            self._cancel_events[job_id] = cancel_ev
            self._save_state()

        self._executor.submit(
            self._run_conversion_worker,
            job_id,
            cmd,
            out_path,
            f"{stem}.{profile.ext}",
            profile.label,
            expected_dur,
            ffmpeg_exe,
            cancel_ev,
        )
        return job

    def _run_conversion_worker(
        self,
        job_id: str,
        cmd: list[str],
        out_path: Path,
        display_name: str,
        profile_label: str,
        expected_dur: float | None,
        ffmpeg_exe: str,
        cancel_ev: threading.Event,
    ) -> None:
        def on_progress(pct: float, speed: str | None) -> None:
            if cancel_ev.is_set():
                return
            self._update_job(
                job_id,
                status=JobStatus.CONVERTING,
                stage_label=f"Converting to {profile_label}...",
                progress=pct,
                speed=speed,
            )

        def register_proc(proc) -> None:
            with self._lock:
                if proc is None:
                    self._active_processes.pop(job_id, None)
                else:
                    self._active_processes[job_id] = proc

        try:
            self._update_job(
                job_id,
                status=JobStatus.CONVERTING,
                stage_label=f"Converting to {profile_label}...",
                progress=1.0,
            )
            run_ffmpeg_conversion(
                cmd=cmd,
                output_path=out_path,
                expected_duration_sec=expected_dur,
                on_progress=on_progress,
                cancel_event=cancel_ev,
                register_process=register_proc,
            )
            out_probe = probe_media(out_path, ffmpeg_exe)
            file_rec = self.register_file(
                actual_path=out_path,
                source="converted",
                display_filename=display_name,
                probe=out_probe,
            )
            self._update_job(
                job_id,
                status=JobStatus.COMPLETED,
                stage_label="Conversion complete",
                progress=100.0,
                speed=None,
                output_file_id=file_rec.file_id,
                output_filename=file_rec.filename,
                output_size_bytes=file_rec.size_bytes,
            )
        except InterruptedError:
            self._update_job(
                job_id,
                status=JobStatus.CANCELLED,
                stage_label="Cancelled",
                error="Cancelled by user.",
                speed=None,
            )
        except Exception as exc:
            if not cancel_ev.is_set():
                self._update_job(
                    job_id,
                    status=JobStatus.FAILED,
                    stage_label="Failed",
                    error=str(exc),
                    speed=None,
                )

    async def subscribe(self, job_id: str) -> AsyncIterator[str]:
        loop = asyncio.get_running_loop()
        queue: asyncio.Queue[str | None] = asyncio.Queue()

        with self._lock:
            job = self._jobs.get(job_id)
            if not job:
                return
            initial_payload = job.model_dump_json()
            is_done = job.status in TERMINAL_STATUSES
            if not is_done:
                self._subscribers.setdefault(job_id, []).append((loop, queue))

        yield f"data: {initial_payload}\n\n"
        if is_done:
            return

        try:
            while True:
                try:
                    item = await asyncio.wait_for(queue.get(), timeout=15.0)
                except asyncio.TimeoutError:
                    yield ": keep-alive\n\n"
                    continue
                if item is None:
                    break
                yield f"data: {item}\n\n"
        finally:
            with self._lock:
                subs = self._subscribers.get(job_id, [])
                self._subscribers[job_id] = [(lp, q) for lp, q in subs if q is not queue]
