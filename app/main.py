"""FastAPI application and REST/SSE endpoints for TubeForge Studio."""

from __future__ import annotations

import asyncio
import uuid
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI, File, HTTPException, Request, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse, HTMLResponse, StreamingResponse
from fastapi.staticfiles import StaticFiles

from app.config import (
    ALLOWED_UPLOAD_EXTENSIONS,
    APP_VERSION,
    CONVERSION_PROFILES,
    MAX_UPLOAD_BYTES,
    PROJECT_ROOT,
    get_subdir,
    is_frozen,
    resolve_ffmpeg_executable,
)
from app.facebook_engine import inspect_facebook_url
from app.instagram_engine import inspect_instagram_url
from app.job_manager import NON_CONVERTIBLE_EXTENSIONS, JobManager
from app.media_engine import probe_media
from app.models import (
    ConvertRequest,
    HealthStatus,
    JobRecord,
    MediaDownloadRequest,
    MediaFileRecord,
    MediaInspectRequest,
    MediaProbeInfo,
    ProfileDescriptor,
    RenameFileRequest,
    StorageInfo,
    UpdateCheckResponse,
    UpdateInstallStatus,
    YouTubeDownloadRequest,
    YouTubeInspectRequest,
    YouTubeVideoInfo,
)
from app.update_engine import check_for_app_update, update_coordinator
from app.validators import sanitize_filename, validate_media_url
from app.youtube_engine import get_yt_dlp_version, inspect_youtube_url


def create_app() -> FastAPI:
    """Application factory ensuring clean per-instance JobManager lifecycle."""

    @asynccontextmanager
    async def lifespan(application: FastAPI):
        manager = JobManager()
        application.state.job_manager = manager
        try:
            yield
        finally:
            manager.shutdown()

    application = FastAPI(
        title="TubeForge Studio",
        description="YouTube & Instagram Media Downloader & Local Conversion Studio",
        version=APP_VERSION,
        lifespan=lifespan,
    )

    application.add_middleware(
        CORSMiddleware,
        allow_origins=["*"],
        allow_credentials=False,
        allow_methods=["*"],
        allow_headers=["*"],
    )

    @application.middleware("http")
    async def disable_ui_cache(request: Request, call_next):
        response = await call_next(request)
        path = request.url.path
        if path == "/" or path == "/manifest.json" or path.startswith("/static/"):
            response.headers["Cache-Control"] = "no-store, no-cache, must-revalidate, max-age=0"
            response.headers["Pragma"] = "no-cache"
            response.headers["Expires"] = "0"
        return response

    static_dir = PROJECT_ROOT / "static"
    if static_dir.is_dir():
        application.mount("/static", StaticFiles(directory=str(static_dir)), name="static")

    def _manager(request: Request) -> JobManager:
        return request.app.state.job_manager

    @application.get("/", response_class=HTMLResponse)
    async def serve_index():
        index_path = PROJECT_ROOT / "static" / "index.html"
        if not index_path.is_file():
            raise HTTPException(status_code=404, detail="Frontend assets not found.")
        return FileResponse(index_path)

    @application.get("/manifest.json")
    async def serve_manifest():
        manifest_path = PROJECT_ROOT / "static" / "manifest.json"
        if not manifest_path.is_file():
            raise HTTPException(status_code=404, detail="Manifest not found.")
        return FileResponse(manifest_path, media_type="application/manifest+json")

    @application.get("/api/health", response_model=HealthStatus)
    async def health():
        yt_ok, yt_ver = get_yt_dlp_version()
        ffmpeg_exe = resolve_ffmpeg_executable()
        profiles = [
            ProfileDescriptor(
                key=p.key,
                ext=p.ext,
                kind=p.kind,
                label=p.label,
                description=p.description,
                supports_audio_bitrate=p.supports_audio_bitrate,
                supports_resolution=p.supports_resolution,
            )
            for p in CONVERSION_PROFILES.values()
        ]
        return HealthStatus(
            status="ok" if (yt_ok and ffmpeg_exe) else "degraded",
            app_version=APP_VERSION,
            is_desktop=is_frozen(),
            yt_dlp_available=yt_ok,
            yt_dlp_version=yt_ver,
            ffmpeg_available=bool(ffmpeg_exe),
            ffmpeg_path=ffmpeg_exe,
            profiles=profiles,
        )

    @application.get("/api/update/check", response_model=UpdateCheckResponse)
    async def check_update():
        try:
            return await asyncio.to_thread(check_for_app_update)
        except Exception as exc:
            raise HTTPException(status_code=502, detail=f"Could not check for updates: {exc}") from exc

    @application.get("/api/update/status", response_model=UpdateInstallStatus)
    async def update_status():
        return update_coordinator.get_status()

    @application.post("/api/update/install", response_model=UpdateInstallStatus, status_code=202)
    async def install_update():
        try:
            info = await asyncio.to_thread(check_for_app_update)
        except Exception as exc:
            raise HTTPException(status_code=502, detail=f"Could not check for updates: {exc}") from exc
        if not info.update_available:
            raise HTTPException(status_code=409, detail=f"Already running latest version (v{APP_VERSION}).")
        try:
            return update_coordinator.start_windows_update(info)
        except RuntimeError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc

    @application.post("/api/youtube/inspect", response_model=YouTubeVideoInfo)
    async def youtube_inspect(payload: YouTubeInspectRequest):
        try:
            return await asyncio.to_thread(inspect_youtube_url, payload.url)
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        except Exception as exc:
            raise HTTPException(
                status_code=502,
                detail=f"Could not inspect YouTube video: {exc}",
            ) from exc

    @application.post("/api/youtube/download", response_model=JobRecord, status_code=202)
    async def youtube_download(payload: YouTubeDownloadRequest, request: Request):
        try:
            return _manager(request).start_youtube_job(payload)
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        except RuntimeError as exc:
            raise HTTPException(status_code=503, detail=str(exc)) from exc

    @application.post("/api/instagram/inspect", response_model=YouTubeVideoInfo)
    async def instagram_inspect(payload: MediaInspectRequest):
        try:
            return await asyncio.to_thread(inspect_instagram_url, payload.url)
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        except PermissionError as exc:
            raise HTTPException(status_code=403, detail=str(exc)) from exc
        except Exception as exc:
            raise HTTPException(status_code=502, detail=f"Could not inspect Instagram post: {exc}") from exc

    @application.post("/api/instagram/download", response_model=JobRecord, status_code=202)
    async def instagram_download(payload: MediaDownloadRequest, request: Request):
        try:
            return _manager(request).start_instagram_job(payload)
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        except RuntimeError as exc:
            raise HTTPException(status_code=503, detail=str(exc)) from exc

    @application.post("/api/facebook/inspect", response_model=YouTubeVideoInfo)
    async def facebook_inspect(payload: MediaInspectRequest):
        try:
            return await asyncio.to_thread(inspect_facebook_url, payload.url)
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        except PermissionError as exc:
            raise HTTPException(status_code=403, detail=str(exc)) from exc
        except Exception as exc:
            raise HTTPException(status_code=502, detail=f"Could not inspect Facebook link: {exc}") from exc

    @application.post("/api/facebook/download", response_model=JobRecord, status_code=202)
    async def facebook_download(payload: MediaDownloadRequest, request: Request):
        try:
            return _manager(request).start_facebook_job(payload)
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        except RuntimeError as exc:
            raise HTTPException(status_code=503, detail=str(exc)) from exc

    @application.post("/api/media/inspect", response_model=YouTubeVideoInfo)
    async def media_inspect(payload: MediaInspectRequest):
        try:
            _, platform = validate_media_url(payload.url)
            if platform == "instagram":
                return await asyncio.to_thread(inspect_instagram_url, payload.url)
            if platform == "facebook":
                return await asyncio.to_thread(inspect_facebook_url, payload.url)
            return await asyncio.to_thread(inspect_youtube_url, payload.url)
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        except PermissionError as exc:
            raise HTTPException(status_code=403, detail=str(exc)) from exc
        except Exception as exc:
            raise HTTPException(status_code=502, detail=f"Could not inspect media URL: {exc}") from exc

    @application.post("/api/media/download", response_model=JobRecord, status_code=202)
    async def media_download(payload: MediaDownloadRequest, request: Request):
        try:
            return _manager(request).start_media_download_job(payload)
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        except RuntimeError as exc:
            raise HTTPException(status_code=503, detail=str(exc)) from exc

    @application.post("/api/media/upload", response_model=MediaFileRecord, status_code=201)
    async def media_upload(request: Request, file: UploadFile = File(...)):
        ffmpeg_exe = resolve_ffmpeg_executable()
        if not ffmpeg_exe:
            raise HTTPException(status_code=503, detail="FFmpeg is required to inspect uploaded media.")

        original_name = file.filename or "upload.bin"
        ext = Path(original_name).suffix.lower()
        if ext not in ALLOWED_UPLOAD_EXTENSIONS:
            raise HTTPException(
                status_code=400,
                detail=f"Unsupported file extension '{ext}'. Allowed: {', '.join(sorted(ALLOWED_UPLOAD_EXTENSIONS))}",
            )

        safe_stem = sanitize_filename(Path(original_name).stem, fallback="uploaded_media")
        display_name = f"{safe_stem}{ext}"
        stored_path = get_subdir("uploads") / f"{safe_stem}_{uuid.uuid4().hex[:8]}{ext}"

        total_bytes = 0
        try:
            with stored_path.open("wb") as out_f:
                while True:
                    chunk = await file.read(1024 * 1024)
                    if not chunk:
                        break
                    total_bytes += len(chunk)
                    if total_bytes > MAX_UPLOAD_BYTES:
                        raise HTTPException(
                            status_code=413,
                            detail=f"File exceeds maximum allowed size ({MAX_UPLOAD_BYTES // (1024 * 1024)} MB).",
                        )
                    out_f.write(chunk)
        except HTTPException:
            stored_path.unlink(missing_ok=True)
            raise
        except Exception as exc:
            stored_path.unlink(missing_ok=True)
            raise HTTPException(status_code=500, detail=f"Failed to save upload: {exc}") from exc
        finally:
            await file.close()

        if total_bytes == 0:
            stored_path.unlink(missing_ok=True)
            raise HTTPException(status_code=400, detail="Uploaded file is empty.")

        try:
            probe = await asyncio.to_thread(probe_media, stored_path, ffmpeg_exe)
        except Exception as exc:
            stored_path.unlink(missing_ok=True)
            raise HTTPException(status_code=400, detail=f"Could not inspect uploaded file: {exc}") from exc

        if probe.video_codec is None and probe.audio_codec is None:
            stored_path.unlink(missing_ok=True)
            raise HTTPException(status_code=400, detail="No valid audio or video streams detected in uploaded file.")

        return _manager(request).register_file(
            actual_path=stored_path,
            source="upload",
            display_filename=display_name,
            probe=probe,
        )

    @application.get("/api/media/files", response_model=list[MediaFileRecord])
    async def list_media_files(request: Request):
        return _manager(request).list_files()

    @application.get("/api/media/files/{file_id}/probe", response_model=MediaProbeInfo)
    async def probe_media_file(file_id: str, request: Request):
        mgr = _manager(request)
        entry = mgr.get_file(file_id)
        if not entry:
            raise HTTPException(status_code=404, detail="Media file not found.")
        rec, path = entry
        if path.suffix.lower() in NON_CONVERTIBLE_EXTENSIONS:
            raise HTTPException(
                status_code=400,
                detail=f"Stream probing is only supported for video/audio files, not '{path.suffix}'.",
            )
        if rec.probe:
            return rec.probe

        ffmpeg_exe = resolve_ffmpeg_executable()
        if not ffmpeg_exe:
            raise HTTPException(status_code=503, detail="FFmpeg is not available.")
        probe = await asyncio.to_thread(probe_media, path, ffmpeg_exe, rec.file_id, rec.source)
        mgr.update_file_probe(file_id, probe)
        return probe

    @application.get("/api/media/files/{file_id}/download")
    async def download_media_file(file_id: str, request: Request):
        entry = _manager(request).get_file(file_id)
        if not entry:
            raise HTTPException(status_code=404, detail="Media file not found.")
        rec, path = entry
        return FileResponse(path=path, filename=rec.filename, media_type=rec.mime_type)

    @application.delete("/api/media/files/{file_id}")
    async def delete_media_file(file_id: str, request: Request):
        deleted = _manager(request).delete_file(file_id)
        if not deleted:
            raise HTTPException(status_code=404, detail="Media file not found.")
        return {"deleted": True, "file_id": file_id}

    @application.patch("/api/media/files/{file_id}", response_model=MediaFileRecord)
    async def rename_media_file(file_id: str, payload: RenameFileRequest, request: Request):
        updated = _manager(request).rename_file(file_id, payload.filename)
        if not updated:
            raise HTTPException(status_code=404, detail="Media file not found.")
        return updated

    @application.get("/api/storage", response_model=StorageInfo)
    async def storage_info(request: Request):
        return _manager(request).get_storage_info()

    @application.post("/api/media/convert", response_model=JobRecord, status_code=202)
    async def convert_media(payload: ConvertRequest, request: Request):
        try:
            return _manager(request).start_conversion_job(payload)
        except FileNotFoundError as exc:
            raise HTTPException(status_code=404, detail=str(exc)) from exc
        except ValueError as exc:
            raise HTTPException(status_code=400, detail=str(exc)) from exc
        except RuntimeError as exc:
            raise HTTPException(status_code=503, detail=str(exc)) from exc

    @application.get("/api/jobs", response_model=list[JobRecord])
    async def list_jobs(request: Request):
        return _manager(request).list_jobs()

    @application.get("/api/jobs/{job_id}", response_model=JobRecord)
    async def get_job(job_id: str, request: Request):
        job = _manager(request).get_job(job_id)
        if not job:
            raise HTTPException(status_code=404, detail="Job not found.")
        return job

    @application.get("/api/jobs/{job_id}/events")
    async def stream_job_events(job_id: str, request: Request):
        mgr = _manager(request)
        if not mgr.get_job(job_id):
            raise HTTPException(status_code=404, detail="Job not found.")
        return StreamingResponse(
            mgr.subscribe(job_id),
            media_type="text/event-stream",
            headers={
                "Cache-Control": "no-cache",
                "Connection": "keep-alive",
                "X-Accel-Buffering": "no",
            },
        )

    @application.post("/api/jobs/{job_id}/cancel", response_model=JobRecord)
    async def cancel_job(job_id: str, request: Request):
        job = _manager(request).cancel_job(job_id)
        if not job:
            raise HTTPException(status_code=404, detail="Job not found.")
        return job

    @application.delete("/api/jobs/{job_id}")
    async def delete_job(job_id: str, request: Request):
        try:
            deleted = _manager(request).delete_job(job_id)
        except ValueError as exc:
            raise HTTPException(status_code=409, detail=str(exc)) from exc
        if not deleted:
            raise HTTPException(status_code=404, detail="Job not found.")
        return {"deleted": True, "job_id": job_id}

    return application


app = create_app()
