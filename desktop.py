"""Windows Desktop Application launcher for TubeForge Studio."""

from __future__ import annotations

import multiprocessing
import os
import shutil
import socket
import subprocess
import sys
import threading
import time
import urllib.request
import webbrowser
from pathlib import Path

import uvicorn

from app.config import APP_VERSION, PROJECT_ROOT, get_app_home, get_data_dir, is_frozen
from app.main import create_app


def _configure_windowed_stdio() -> None:
    """Redirect stdout/stderr to a log file when running GUI-only without console."""
    if sys.stdout is not None and sys.stderr is not None:
        return
    try:
        log_dir = get_app_home() / "logs"
        log_dir.mkdir(parents=True, exist_ok=True)
        log_file = (log_dir / "desktop.log").open("a", encoding="utf-8", buffering=1)
    except OSError:
        log_file = open(os.devnull, "w", encoding="utf-8")
    if sys.stdout is None:
        sys.stdout = log_file  # type: ignore[assignment]
    if sys.stderr is None:
        sys.stderr = log_file  # type: ignore[assignment]


def _pick_local_port(preferred: int = 8765) -> int:
    """Return preferred port if free on 127.0.0.1, otherwise an OS-assigned free port."""
    for candidate in (preferred, 0):
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
            try:
                sock.bind(("127.0.0.1", candidate))
                return int(sock.getsockname()[1])
            except OSError:
                continue
    return preferred


def _wait_for_server(url: str, timeout_sec: float = 15.0) -> bool:
    deadline = time.monotonic() + timeout_sec
    health_url = f"{url}/api/health"
    while time.monotonic() < deadline:
        try:
            with urllib.request.urlopen(health_url, timeout=1.0) as resp:
                if resp.status == 200:
                    return True
        except Exception:
            time.sleep(0.12)
    return False


def _launch_browser_fallback(url: str) -> None:
    """Fallback UI when Edge WebView2 is unavailable: Edge --app mode + small Tk control window."""
    edge_candidates = [
        Path(os.environ.get("ProgramFiles(x86)", "")) / "Microsoft" / "Edge" / "Application" / "msedge.exe",
        Path(os.environ.get("ProgramFiles", "")) / "Microsoft" / "Edge" / "Application" / "msedge.exe",
        shutil.which("msedge"),
    ]
    opened = False
    for cand in edge_candidates:
        if cand and Path(str(cand)).is_file():
            subprocess.Popen([str(cand), f"--app={url}"])
            opened = True
            break
    if not opened:
        webbrowser.open(url)

    import tkinter as tk

    root = tk.Tk()
    root.title("TubeForge Studio")
    root.geometry("400x200")
    root.resizable(False, False)
    root.configure(bg="#0E0F12")

    tk.Label(
        root,
        text="TubeForge Studio is Running",
        font=("Segoe UI", 13, "bold"),
        fg="#f3f4f6",
        bg="#0E0F12",
    ).pack(pady=(20, 6))
    tk.Label(
        root,
        text=f"Serving locally at {url}",
        font=("Segoe UI", 9),
        fg="#9ca3af",
        bg="#0E0F12",
    ).pack(pady=(0, 16))

    btn_frame = tk.Frame(root, bg="#0E0F12")
    btn_frame.pack()
    tk.Button(
        btn_frame,
        text="Open App",
        width=14,
        command=lambda: webbrowser.open(url),
    ).pack(side=tk.LEFT, padx=6)
    tk.Button(
        btn_frame,
        text="Open Data Folder",
        width=16,
        command=lambda: os.startfile(str(get_data_dir())),  # type: ignore[attr-defined]
    ).pack(side=tk.LEFT, padx=6)

    tk.Button(
        root,
        text="Quit TubeForge Studio",
        width=22,
        command=root.destroy,
    ).pack(pady=(16, 0))

    root.mainloop()


def _clear_stale_webview_cache(storage_dir: Path) -> None:
    """Wipe WebView2 HTTP/JS cache whenever app version changes so UI updates appear immediately."""
    marker = storage_dir / "last_app_version.txt"
    try:
        prev = marker.read_text(encoding="utf-8").strip() if marker.is_file() else ""
        if prev != APP_VERSION:
            default_profile = storage_dir / "EBWebView" / "Default"
            for sub in ("Cache", "Code Cache"):
                shutil.rmtree(default_profile / sub, ignore_errors=True)
            marker.write_text(APP_VERSION, encoding="utf-8")
    except OSError:
        pass


def main() -> None:
    _configure_windowed_stdio()

    port = int(os.environ.get("YTMS_PORT") or _pick_local_port(8765))
    url = f"http://127.0.0.1:{port}"

    app = create_app()
    config = uvicorn.Config(
        app,
        host="127.0.0.1",
        port=port,
        log_config=None,
        access_log=False,
    )
    server = uvicorn.Server(config)

    server_thread = threading.Thread(target=server.run, name="ytms-uvicorn", daemon=True)
    server_thread.start()

    if not _wait_for_server(url):
        server.should_exit = True
        server_thread.join(timeout=3.0)
        raise RuntimeError(f"TubeForge Studio backend failed to start on {url}")

    icon_path = PROJECT_ROOT / "assets" / "tubeforge.ico"
    icon_arg = str(icon_path) if icon_path.is_file() else None

    try:
        import webview

        webview.settings["ALLOW_DOWNLOADS"] = True
        webview.settings["OPEN_EXTERNAL_LINKS_IN_BROWSER"] = True

        storage_dir = get_app_home() / "webview"
        storage_dir.mkdir(parents=True, exist_ok=True)
        _clear_stale_webview_cache(storage_dir)

        webview.create_window(
            title="TubeForge Studio",
            url=url,
            width=1340,
            height=860,
            min_size=(980, 660),
            background_color="#0E0F12",
        )
        webview.start(
            gui="edgechromium",
            private_mode=False,
            storage_path=str(storage_dir),
            icon=icon_arg,
        )
    except Exception as exc:
        if is_frozen():
            print(f"WebView2 launch failed ({exc}); falling back to browser mode.")
        _launch_browser_fallback(url)
    finally:
        server.should_exit = True
        server_thread.join(timeout=5.0)


if __name__ == "__main__":
    multiprocessing.freeze_support()
    main()
