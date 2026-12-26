"""GitHub Releases self-update checker and Windows installer runner."""

from __future__ import annotations

import hashlib
import os
import re
import subprocess
import threading
import time
from pathlib import Path
from urllib.parse import urlparse

import httpx

from app.config import APP_VERSION, GITHUB_REPO, get_app_home, is_frozen
from app.models import UpdateCheckResponse, UpdateInstallStatus
from app.validators import sanitize_filename

ALLOWED_UPDATE_HOSTS = {
    "api.github.com",
    "github.com",
    "objects.githubusercontent.com",
    "release-assets.githubusercontent.com",
}

_VERSION_NUM_RE = re.compile(r"\d+")
_SHA256_RE = re.compile(r"SHA-?256[:\s`]*([0-9a-fA-F]{64})")
_DETACHED_PROCESS = 0x00000008
_CREATE_NEW_PROCESS_GROUP = 0x00000200


def parse_version_tuple(version: str) -> tuple[int, ...]:
    """Parse a semantic version string (e.g. 'v1.10.2') into a numeric tuple."""
    cleaned = version.strip().lstrip("vV")
    nums = [int(m) for m in _VERSION_NUM_RE.findall(cleaned)]
    return tuple(nums[:4]) if nums else (0,)


def is_newer_version(latest: str, current: str) -> bool:
    """Return True when latest is strictly greater than current."""
    a = list(parse_version_tuple(latest))
    b = list(parse_version_tuple(current))
    width = max(len(a), len(b), 3)
    a.extend([0] * (width - len(a)))
    b.extend([0] * (width - len(b)))
    return tuple(a) > tuple(b)


def is_allowed_update_url(raw_url: str) -> bool:
    """Allow HTTPS URLs only from official GitHub release/API hosts."""
    parsed = urlparse(raw_url.strip())
    if parsed.scheme != "https":
        return False
    host = (parsed.hostname or "").lower()
    return host in ALLOWED_UPDATE_HOSTS


def extract_sha256_for_asset(asset: dict, release_body: str, asset_name: str) -> str | None:
    """Prefer GitHub API asset.digest, falling back to release notes near asset_name."""
    digest = str(asset.get("digest") or "").strip()
    if digest.lower().startswith("sha256:"):
        candidate = digest.split(":", 1)[1].strip().lower()
        if len(candidate) == 64 and all(ch in "0123456789abcdef" for ch in candidate):
            return candidate

    if release_body:
        # Look for SHA-256 within ~400 chars after the asset name mention
        idx = release_body.lower().find(asset_name.lower())
        if idx >= 0:
            snippet = release_body[idx : idx + 400]
            match = _SHA256_RE.search(snippet)
            if match:
                return match.group(1).lower()
    return None


def _compute_file_sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        while True:
            chunk = fh.read(256 * 1024)
            if not chunk:
                break
            h.update(chunk)
    return h.hexdigest().lower()


def _select_windows_asset(assets: list[dict]) -> dict | None:
    for asset in assets:
        name = str(asset.get("name") or "")
        url = str(asset.get("browser_download_url") or "")
        if name.lower().endswith("setup.exe") and is_allowed_update_url(url):
            return asset
    for asset in assets:
        name = str(asset.get("name") or "")
        url = str(asset.get("browser_download_url") or "")
        if name.lower().endswith(".exe") and is_allowed_update_url(url):
            return asset
    return None


def check_for_app_update(
    current_version: str = APP_VERSION,
    repo: str = GITHUB_REPO,
) -> UpdateCheckResponse:
    """Query GitHub Releases latest endpoint for a newer Windows installer release."""
    api_url = f"https://api.github.com/repos/{repo}/releases/latest"
    headers = {
        "Accept": "application/vnd.github+json",
        "User-Agent": f"TubeForgeStudio/{current_version}",
    }
    with httpx.Client(headers=headers, timeout=12.0, follow_redirects=True) as client:
        resp = client.get(api_url)
        if resp.status_code == 404:
            raise RuntimeError("No published GitHub releases were found yet.")
        if resp.status_code != 200:
            raise RuntimeError(f"GitHub update check returned HTTP {resp.status_code}.")
        payload = resp.json()

    tag_name = str(payload.get("tag_name") or "").strip()
    if not tag_name:
        raise RuntimeError("Latest GitHub release is missing a tag_name.")

    latest_version = tag_name.lstrip("vV")
    html_url = str(payload.get("html_url") or f"https://github.com/{repo}/releases/latest")
    if not is_allowed_update_url(html_url):
        html_url = f"https://github.com/{repo}/releases/latest"

    release_body = str(payload.get("body") or "")
    notes_preview = release_body.strip()
    if len(notes_preview) > 800:
        notes_preview = notes_preview[:797].rstrip() + "..."

    assets = payload.get("assets") or []
    asset = _select_windows_asset(assets if isinstance(assets, list) else [])

    asset_name = str(asset.get("name")) if asset else None
    asset_size = int(asset["size"]) if asset and isinstance(asset.get("size"), int) else None
    download_url = str(asset.get("browser_download_url")) if asset else None
    asset_sha256 = (
        extract_sha256_for_asset(asset, release_body, asset_name)
        if asset and asset_name
        else None
    )

    update_available = is_newer_version(latest_version, current_version)
    can_auto_install = bool(update_available and is_frozen() and download_url)

    return UpdateCheckResponse(
        current_version=current_version,
        latest_version=latest_version,
        update_available=update_available,
        release_url=html_url,
        release_name=str(payload.get("name") or tag_name),
        release_notes=notes_preview,
        asset_name=asset_name,
        asset_size_bytes=asset_size,
        asset_sha256=asset_sha256,
        download_url=download_url,
        can_auto_install=can_auto_install,
    )


class AppUpdateCoordinator:
    """Thread-safe download, SHA-256 verification, and detached Windows installer launcher."""

    def __init__(self) -> None:
        self._lock = threading.Lock()
        self._status = UpdateInstallStatus()
        self._worker: threading.Thread | None = None

    def get_status(self) -> UpdateInstallStatus:
        with self._lock:
            return self._status.model_copy()

    def _set_status(self, **changes) -> UpdateInstallStatus:
        with self._lock:
            self._status = self._status.model_copy(update=changes)
            return self._status.model_copy()

    def start_windows_update(self, target: UpdateCheckResponse | None = None) -> UpdateInstallStatus:
        if not is_frozen():
            raise RuntimeError(
                "Automatic in-app install is available in the installed Windows desktop app. "
                "Download the latest release directly from GitHub."
            )

        with self._lock:
            if self._worker and self._worker.is_alive():
                return self._status.model_copy()
            self._status = UpdateInstallStatus(
                status="downloading",
                progress=0.0,
                message="Preparing update download...",
                target_version=target.latest_version if target else None,
            )
            worker = threading.Thread(
                target=self._run_update_worker,
                args=(target,),
                name="tf-self-update",
                daemon=True,
            )
            self._worker = worker
            worker.start()
            return self._status.model_copy()

    def _run_update_worker(self, prefetched: UpdateCheckResponse | None) -> None:
        part_path: Path | None = None
        try:
            info = prefetched or check_for_app_update()
            if not info.update_available:
                self._set_status(
                    status="idle",
                    progress=0.0,
                    message=f"Already on the latest version (v{info.current_version}).",
                    error=None,
                )
                return
            if not info.download_url or not is_allowed_update_url(info.download_url):
                raise RuntimeError("No valid Windows installer URL was found in the latest GitHub release.")

            updates_dir = get_app_home() / "updates"
            updates_dir.mkdir(parents=True, exist_ok=True)
            safe_name = sanitize_filename(
                info.asset_name or f"TubeForgeStudioSetup-{info.latest_version}.exe",
                fallback="TubeForgeStudioSetup.exe",
            )
            if not safe_name.lower().endswith(".exe"):
                safe_name = f"{safe_name}.exe"
            final_path = updates_dir / safe_name
            part_path = updates_dir / f"{safe_name}.part"
            part_path.unlink(missing_ok=True)

            self._set_status(
                status="downloading",
                progress=1.0,
                target_version=info.latest_version,
                message=f"Downloading {safe_name}...",
                error=None,
            )

            headers = {"User-Agent": f"TubeForgeStudio/{APP_VERSION}"}
            last_emit = 0.0
            downloaded = 0
            with httpx.Client(headers=headers, timeout=60.0, follow_redirects=True) as client:
                with client.stream("GET", info.download_url) as resp:
                    if not is_allowed_update_url(str(resp.url)):
                        raise RuntimeError("Update redirect pointed to an untrusted host.")
                    if resp.status_code != 200:
                        raise RuntimeError(f"Installer download returned HTTP {resp.status_code}.")
                    total = int(resp.headers.get("content-length") or info.asset_size_bytes or 0)
                    with part_path.open("wb") as fh:
                        for chunk in resp.iter_bytes(chunk_size=128 * 1024):
                            fh.write(chunk)
                            downloaded += len(chunk)
                            now = time.monotonic()
                            if total > 0 and now - last_emit >= 0.2:
                                last_emit = now
                                pct = round(min(94.0, (downloaded / total) * 94.0), 1)
                                self._set_status(
                                    status="downloading",
                                    progress=pct,
                                    message=f"Downloading v{info.latest_version} ({pct:.0f}%)...",
                                )

            if not part_path.is_file() or part_path.stat().st_size < 1024:
                raise RuntimeError("Downloaded installer was empty or incomplete.")

            with part_path.open("rb") as fh:
                magic = fh.read(2)
            if magic != b"MZ":
                raise RuntimeError("Downloaded file is not a valid Windows executable.")

            self._set_status(
                status="verifying",
                progress=96.0,
                message="Verifying installer integrity...",
            )
            if info.asset_sha256:
                actual_sha = _compute_file_sha256(part_path)
                if actual_sha != info.asset_sha256.lower():
                    raise RuntimeError(
                        "Installer checksum mismatch — download aborted for safety."
                    )

            part_path.replace(final_path)
            part_path = None

            self._set_status(
                status="launching",
                progress=100.0,
                message=f"Launching installer for v{info.latest_version}...",
            )
            time.sleep(0.5)

            creationflags = _DETACHED_PROCESS | _CREATE_NEW_PROCESS_GROUP if os.name == "nt" else 0
            subprocess.Popen(
                [
                    str(final_path),
                    "/SILENT",
                    "/CLOSEAPPLICATIONS",
                    "/SUPPRESSMSGBOXES",
                    "/RESTARTAPPLICATIONS",
                    "/RELAUNCH=1",
                ],
                stdin=subprocess.DEVNULL,
                stdout=subprocess.DEVNULL,
                stderr=subprocess.DEVNULL,
                close_fds=True,
                creationflags=creationflags,
            )
            # Let the final 'launching' status poll return before exiting so the installer
            # never hits a locked executable; the installer relaunches the app on completion.
            time.sleep(0.9)
            os._exit(0)
        except Exception as exc:
            if part_path is not None:
                part_path.unlink(missing_ok=True)
            self._set_status(
                status="error",
                progress=0.0,
                message="Update failed",
                error=str(exc),
            )


update_coordinator = AppUpdateCoordinator()
