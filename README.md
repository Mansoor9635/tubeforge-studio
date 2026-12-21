<div align="center">

# TubeForge Studio

**YouTube & Instagram Downloader & Media Conversion Workbench**

A local-first desktop, web, and Android application for downloading YouTube videos/audio and public Instagram posts, reels, and carousels, trimming clips, and converting media across 13 video, audio, and animated GIF formats — with no cloud uploads and no subscriptions.

[![Download Windows Installer](https://img.shields.io/badge/Download-Windows_Installer_v1.1.0-0284c7?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/Mansoor9635/tubeforge-studio/releases/download/v1.1.0/TubeForgeStudioSetup.exe)
[![Download Android APK](https://img.shields.io/badge/Download-Android_APK_v1.1.0-34d399?style=for-the-badge&logo=android&logoColor=0b0f19)](https://github.com/Mansoor9635/tubeforge-studio/releases/download/v1.1.0/TubeForgeStudio-v1.1.0.apk)

[![Python](https://img.shields.io/badge/Python-3.10%2B-blue?logo=python&logoColor=white)](https://python.org)
[![FastAPI](https://img.shields.io/badge/FastAPI-0.115%2B-009688?logo=fastapi&logoColor=white)](https://fastapi.tiangolo.com)
[![yt-dlp](https://img.shields.io/badge/yt--dlp-latest-red?logo=youtube&logoColor=white)](https://github.com/yt-dlp/yt-dlp)
[![FFmpeg](https://img.shields.io/badge/FFmpeg-bundled-green?logo=ffmpeg&logoColor=white)](https://ffmpeg.org)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

</div>

---

## Table of Contents

- [About the Project](#about-the-project)
- [Key Features](#key-features)
- [Supported Formats](#supported-formats)
- [System Requirements](#system-requirements)
- [Installation](#installation)
  - [Option A — Windows Installer (.exe)](#option-a--windows-installer-exe--no-python-or-ffmpeg-required)
  - [Option B — Run from Source](#option-b--run-from-source-windows--macos--linux)
  - [Option C — Deploy via Docker / Railway](#option-c--deploy-via-docker--railway)
- [Building the Windows Installer from Source](#building-the-windows-installer-from-source)
- [Quick Start](#quick-start)
- [User Manual](#user-manual)
  - [YouTube Downloader Tab](#-youtube-downloader-tab)
  - [Media Converter Tab](#-media-converter-tab)
  - [Queue & Library Tab](#-queue--library-tab)
- [Configuration](#configuration)
- [Project Structure](#project-structure)
- [API Reference](#api-reference)
- [Running Tests](#running-tests)
- [Troubleshooting](#troubleshooting)
- [FAQ](#faq)
- [License](#license)

---

## About the Project

TubeForge Studio pairs two battle-tested open-source engines — **[yt-dlp](https://github.com/yt-dlp/yt-dlp)** for YouTube extraction and **[FFmpeg](https://ffmpeg.org)** for media transcoding — behind a clean, modern FastAPI web UI and native Windows desktop wrapper.

Use it in whichever mode fits your workflow:
- **Windows Desktop App (`TubeForgeStudioSetup.exe`):** One-click Windows installer bundling Python, FastAPI, `yt-dlp`, FFmpeg, and an Edge WebView2 native window — zero developer setup required.
- **Local Web App (`run.py`):** Self-hosted browser workbench on `http://127.0.0.1:8000` (or LAN).
- **Containerized Web Service (`Dockerfile` / `railway.toml`):** Ready to deploy on Docker or Railway.

It is built for:
- **Content creators & editors** transcoding, downscaling, muting, or trimming clips into editing-ready formats
- **Students & researchers** archiving lectures and tutorials for offline viewing
- **Audio enthusiasts** extracting MP3, M4A, WAV, FLAC, OGG, or Opus tracks
- **Privacy-conscious users** who want 100% local processing rather than third-party downloader websites

> **Legal Notice:** TubeForge Studio is intended for personal, educational, and legally authorized use only. Always respect YouTube's Terms of Service and applicable copyright laws, and download only content you own or have explicit permission to use.

---

## Key Features

| Feature | Details |
|---|---|
| **Windows Setup Installer** | Standalone `TubeForgeStudioSetup.exe` with bundled runtime, shortcuts, and standard Windows uninstaller |
| **Android App + PWA** | Native Kotlin/Jetpack Compose Android project (`android/`) with Share-Sheet support & `DownloadManager`, plus Chrome PWA manifest |
| **Instagram Downloads** | Public Instagram posts (`/p/`), reels (`/reel/`), TV (`/tv/`), photo posts (OpenGraph fallback), and multi-slide carousels (bundled as `.zip`) |
| **YouTube Inspector** | Preview thumbnail, duration, channel, view count, and available stream resolutions before downloading |
| **High-Quality Download** | Single-video download up to 4K (2160p) or audio-only extraction via `yt-dlp` (`noplaylist=True`) |
| **13 Output Formats** | MP4 (H.264), MP4 (HEVC), MKV, WebM, MOV, AVI, Animated GIF, MP3, M4A, WAV, FLAC, OGG, Opus |
| **Clip Trimming** | Optional start/end timestamps (`MM:SS`, `HH:MM:SS`, or seconds) for both downloads and conversions |
| **Drag-and-Drop Converter** | Upload any local video or audio file (up to 2 GB default) or convert files already in your library |
| **Media Stream Inspector** | Displays container duration, resolution, FPS, video/audio codecs, sample rate, channels, and bitrate |
| **Live Progress & Cancel** | Real-time progress bars, speed, and ETA streamed via Server-Sent Events (SSE), with mid-flight cancellation |
| **Managed Media Library** | Filterable local library (`All`, `Downloads`, `Converted`, `Uploads`) with direct save, convert, and delete |
| **Input & Safety Guards** | Strict YouTube URL allowlist, filename sanitization, path-traversal protection, and stream compatibility checks |

---

## Supported Formats

### Video Output Formats

| Format | Codec | Container | Best For |
|---|---|---|---|
| **MP4 (H.264 / AAC)** | `libx264` + `aac` | `.mp4` | Universal playback across browsers, mobile devices, and TVs |
| **MP4 (H.265 / HEVC)** | `libx265` + `aac` | `.mp4` | Higher compression for smaller 1080p/4K files |
| **MKV (Matroska)** | `libx264` + `aac` | `.mkv` | Flexible archival container |
| **WebM (VP9 / Opus)** | `libvpx-vp9` + `libopus` | `.webm` | Open web-optimized video container |
| **MOV (QuickTime)** | `libx264` + `aac` | `.mov` | Apple / QuickTime & editing workflows |
| **AVI (MPEG-4 / MP3)** | `mpeg4` + `libmp3lame` | `.avi` | Legacy desktop media players |

### Animation Output

| Format | Details | Best For |
|---|---|---|
| **GIF (Animated)** | Two-stage filtergraph (`palettegen` + `paletteuse`), configurable FPS & scale | Clips, reactions, and documentation |

### Audio Extraction / Output Formats

| Format | Codec | Best For |
|---|---|---|
| **MP3** | `libmp3lame` | Universal lossy audio compatibility |
| **M4A (AAC)** | `aac` | Modern efficient AAC audio |
| **WAV (PCM)** | `pcm_s16le` | Uncompressed studio audio |
| **FLAC** | `flac` | Compressed lossless archival audio |
| **OGG (Vorbis)** | `libvorbis` | Open-source Vorbis audio |
| **Opus** | `libopus` | High-efficiency modern streaming/voice audio |

---

## System Requirements

| Component | Windows Installer (`.exe`) | Running from Source |
|---|---|---|
| **OS** | Windows 10 / 11 (x64) | Windows 10+, macOS 12+, Linux (Ubuntu 20.04+) |
| **Python** | Bundled (no install needed) | Python 3.10+ (tested on 3.14) |
| **FFmpeg** | Bundled (no install needed) | Auto-bundled via `imageio-ffmpeg` or system `PATH` |
| **RAM / Disk** | 2 GB RAM, ~200 MB installed | 2 GB RAM, ~500 MB venv + workspace storage |
| **Browser / WebView** | Built-in Microsoft Edge WebView2 (fallback to browser) | Chrome 90+, Edge 90+, Firefox 88+, Safari 15+ |

---

## Installation

### Option A — Windows Installer (`.exe`) — No Python or FFmpeg Required

1. Download **`TubeForgeStudioSetup.exe`** from [GitHub Releases v1.1.0](https://github.com/Mansoor9635/tubeforge-studio/releases/tag/v1.1.0) ([direct download](https://github.com/Mansoor9635/tubeforge-studio/releases/download/v1.1.0/TubeForgeStudioSetup.exe)).
2. Run `TubeForgeStudioSetup.exe` and follow the setup wizard (supports per-user install without admin rights or system-wide install with UAC, optional Desktop icon, and Start Menu shortcuts).
3. Launch **TubeForge Studio** — it opens in a dedicated desktop window with all dependencies bundled.

> Downloaded/converted files and app logs for the installed Windows app are stored in `%LOCALAPPDATA%\TubeForgeStudio\data` and `%LOCALAPPDATA%\TubeForgeStudio\logs\desktop.log`.

---

### Option B — Run from Source (Windows / macOS / Linux)

#### 1. Clone the Repository

```bash
git clone https://github.com/Mansoor9635/tubeforge-studio.git
cd tubeforge-studio
```

#### 2. Create a Virtual Environment

```powershell
# Windows (PowerShell)
python -m venv .venv
.\.venv\Scripts\Activate.ps1
```

```bash
# macOS / Linux
python3 -m venv .venv
source .venv/bin/activate
```

#### 3. Install Dependencies

For the web server:

```bash
pip install -r requirements.txt
```

Or to also include desktop window & Windows build dependencies (`pywebview`, `pillow`, `pystray`, `pyinstaller`):

```bash
pip install -r requirements-desktop.txt
```

#### 4. Launch

- **Web App mode:**
  ```bash
  python run.py
  ```
  Then open **http://127.0.0.1:8000** in your browser.

- **Desktop App mode:**
  ```bash
  python desktop.py
  ```

---

### Option C — Deploy via Docker / Railway

The repository includes a multi-stage [Dockerfile](Dockerfile), [.dockerignore](.dockerignore), and [railway.toml](railway.toml) with system `ffmpeg` installed.

```bash
# Local Docker build & run
docker build -t tubeforge-studio .
docker run -p 8000:8000 tubeforge-studio
```

On **Railway**, connect the GitHub repository — Railway detects `Dockerfile` and `railway.toml`, injects `PORT`, health-checks `/api/health`, and exposes a public HTTPS URL automatically.

---

## Building the Windows Installer from Source

Prerequisites on Windows:
1. Install desktop dependencies: `pip install -r requirements-desktop.txt`
2. Install **Inno Setup 6**: `winget install --id JRSoftware.InnoSetup -e`

Run the build script:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\build_windows.ps1
```

This generates:
- `assets/tubeforge.ico` (multi-resolution Windows icon)
- `dist/TubeForgeStudio/TubeForgeStudio.exe` (PyInstaller `--onedir` standalone bundle)
- `dist/installer/TubeForgeStudioSetup.exe` (Inno Setup 6 installer)

---

## Quick Start

1. Open **TubeForge Studio** (desktop window or `http://127.0.0.1:8000`).
2. Paste a YouTube URL and click **Inspect Video** to preview metadata and resolutions.
3. Select **Video + Audio** or **Audio Only**, pick your target format (e.g. `MP4` or `MP3`), and click **Start Download & Convert**.
4. Monitor live progress in **Recent Activity**, then click **Save File** when finished (or click **Convert** to transcode it further).

---

## User Manual

### 🎬 YouTube Downloader Tab

#### Step 1 — Paste and Inspect

1. Paste a supported YouTube URL into the URL input (or click **Paste** to fill from your clipboard):
   - `https://www.youtube.com/watch?v=VIDEO_ID`
   - `https://youtu.be/VIDEO_ID`
   - `https://www.youtube.com/shorts/VIDEO_ID`
   - `https://music.youtube.com/watch?v=VIDEO_ID`
2. Click **Inspect Video** to load the thumbnail, duration badge, title, channel, view count, and available resolution tiers.

#### Step 2 — Configure Output

| Setting | Description |
|---|---|
| **Mode** | `Video + Audio` downloads and merges video/audio streams; `Audio Only` extracts and encodes only the audio track. |
| **Max Video Resolution** | Caps resolution (`Best Available`, `2160p`, `1440p`, `1080p`, `720p`, `480p`, `360p`). Automatically updated from inspected formats. |
| **Target Format** | Output container/codec (updates automatically when switching between Video and Audio modes). |
| **Encoding Quality** | `High Quality`, `Balanced`, or `Compact (Smaller)` CRF preset when transcoding video. |
| **Audio Bitrate** | `320 kbps`, `256 kbps`, `192 kbps`, `128 kbps`, or `96 kbps` (hidden for lossless WAV/FLAC and GIF). |
| **Trim Start / Trim End** | Optional clip range in `MM:SS`, `HH:MM:SS`, or seconds (e.g. `00:30` to `02:15`). |
| **Transcode to H.264 / AAC** | Forces full H.264/AAC re-encoding for universal playback across older players and TVs. |

#### Step 3 — Start Download

Click **Start Download & Convert**. Progress, speed, and ETA appear live in **Recent Activity**. Once complete, click **Save File** to save it to your downloads folder, or **Convert** to send it to the Media Converter tab.

---

### 🔄 Media Converter Tab

#### Step 1 — Select Source File

- **Upload a local file:** Drag and drop onto the upload zone or click/press Enter to browse. Supported extensions: `.mp4`, `.mkv`, `.webm`, `.mov`, `.avi`, `.flv`, `.m4v`, `.wmv`, `.ts`, `.mp3`, `.m4a`, `.aac`, `.wav`, `.flac`, `.ogg`, `.opus`, `.wma` (2 GB default upload limit).
- **Pick from Workspace Library:** Choose any previously uploaded, downloaded, or converted file from the dropdown.

#### Step 2 — Review Stream Inspector

The **Media Inspector** automatically probes the file via FFmpeg and displays:
- **Duration**, **File Size**, **Video Stream** (codec, dimensions, FPS), **Audio Stream** (codec, sample rate, channels), and **Bitrate**.
- Incompatible target formats are automatically disabled (for example, audio-only files cannot be converted to video formats, and silent videos cannot be extracted to audio).

#### Step 3 — Configure Conversion & Run

Configure **Output Format**, **Target Resolution**, **Quality / Compression**, **Audio Bitrate**, **Frame Rate (FPS)**, **Trim Start / End**, and **Strip audio track**, then click **Convert Media**. Completed jobs report the file size change (e.g. `45.2 MB -> 8.3 MB (-82%)`).

---

### 📚 Queue & Library Tab

- **All Jobs:** View every download and conversion job, cancel running jobs (`Cancel`), download finished files (`Save File`), load outputs into the converter (`Convert`), or remove finished entries (`Dismiss`).
- **Media Library:** Browse all stored files with filter chips (**All**, **Downloads**, **Converted**, **Uploads**) to **Download**, **Convert**, or **Delete** files to reclaim disk space.

---

## Configuration

| Variable | Default | Description |
|---|---|---|
| `YTMS_HOST` | `127.0.0.1` | Bind address (`0.0.0.0` in Docker / LAN). |
| `YTMS_PORT` | `PORT` or `8000` (web) / `8765` (desktop) | Server port (`YTMS_PORT` overrides `PORT`). |
| `YTMS_DATA_DIR` | `./data` (source) / `%LOCALAPPDATA%\TubeForgeStudio\data` (frozen `.exe`) | Base directory for `uploads/`, `downloads/`, `converted/`, and `state.json`. |
| `YTMS_FFMPEG_PATH` | auto-detect | Explicit path to an `ffmpeg` binary (overrides bundled/PATH FFmpeg). |
| `YTMS_MAX_UPLOAD_BYTES` | `2147483648` (2 GB) | Maximum HTTP upload size in bytes. |

---

## Project Structure

```text
tubeforge-studio/
├── app/
│   ├── __init__.py
│   ├── config.py                # Conversion profiles, frozen/dev path resolution, FFmpeg discovery
│   ├── job_manager.py           # Thread-safe job queue, file registry, cancellation, SSE events
│   ├── main.py                  # FastAPI app factory and REST/SSE endpoints
│   ├── media_engine.py          # FFmpeg probe, command builder, and progress parser
│   ├── models.py                # Pydantic request/response schemas
│   ├── validators.py            # YouTube URL allowlist, timestamp parsing, filename sanitization
│   └── youtube_engine.py        # yt-dlp metadata inspection and download orchestration
├── assets/
│   └── tubeforge.ico            # Multi-size Windows application icon
├── installer/
│   └── TubeForgeStudio.iss      # Inno Setup 6 Windows installer script
├── scripts/
│   ├── build_windows.ps1        # Builds TubeForgeStudio.exe and TubeForgeStudioSetup.exe
│   └── generate_assets.py       # Generates assets/tubeforge.ico using Pillow
├── static/
│   ├── index.html               # Accessible 3-tab web interface
│   ├── styles.css               # Dark studio theme stylesheet
│   └── app.js                   # Modular ES client (SSE streaming, uploads, form logic)
├── tests/
│   ├── test_validators.py       # Unit tests for URLs, timestamps, and filenames
│   ├── test_media_engine.py     # Integration tests using real FFmpeg probing & conversions
│   └── test_api.py              # FastAPI TestClient end-to-end tests (with mocked yt-dlp)
├── desktop.py                   # Windows desktop entry point (Edge WebView2 + fallback UI)
├── run.py                       # Web server entry point
├── TubeForgeStudio.spec         # PyInstaller build specification
├── Dockerfile                   # Container image for cloud/self-hosted deployment
├── railway.toml                 # Railway deployment configuration
├── requirements.txt             # Core web/media dependencies
├── requirements-desktop.txt     # Desktop GUI & Windows packaging dependencies
├── LICENSE                      # MIT License
└── README.md                    # Documentation
```

---

## API Reference

Interactive Swagger docs are available at `http://127.0.0.1:8000/docs` when running the web server.

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/health` | Toolchain availability (`yt-dlp`, `ffmpeg`) and supported conversion profiles |
| `POST` | `/api/youtube/inspect` | Inspect YouTube video metadata and resolution tiers |
| `POST` | `/api/youtube/download` | Queue a YouTube download & optional conversion job |
| `POST` | `/api/media/upload` | Upload a local media file and probe its streams |
| `GET` | `/api/media/files` | List stored workspace files |
| `GET` | `/api/media/files/{id}/probe` | Return cached or freshly probed stream metadata |
| `GET` | `/api/media/files/{id}/download` | Download a stored media file |
| `DELETE` | `/api/media/files/{id}` | Delete a stored media file |
| `POST` | `/api/media/convert` | Queue a media conversion job |
| `GET` | `/api/jobs` | List all jobs |
| `GET` | `/api/jobs/{id}` | Get job status and progress |
| `GET` | `/api/jobs/{id}/events` | Server-Sent Events stream for live job progress |
| `POST` | `/api/jobs/{id}/cancel` | Cancel a running job |
| `DELETE` | `/api/jobs/{id}` | Dismiss a completed, failed, or cancelled job |

---

## Running Tests

```powershell
# Run all 25 automated tests
.\.venv\Scripts\python.exe -m pytest -v
```

Test coverage across the 3 test modules:
- [tests/test_validators.py](tests/test_validators.py): URL validation, timestamp parsing, trim-range checks, and Windows filename sanitization.
- [tests/test_media_engine.py](tests/test_media_engine.py): Real FFmpeg stream probing and conversions (synthetic MP4 -> MP3, WAV, trimmed/downscaled muted MP4, and animated GIF).
- [tests/test_api.py](tests/test_api.py): FastAPI `TestClient` tests for `/`, `/api/health`, upload/probe, real FFmpeg conversion + SSE event streaming + download/delete, invalid conversion guards, and YouTube inspect/download (using mocked `yt_dlp.YoutubeDL`).

---

## Troubleshooting

- **"FFmpeg: missing" in status bar:** Reinstall `imageio-ffmpeg` (`pip install -U imageio-ffmpeg`) or install FFmpeg from https://ffmpeg.org/download.html and set `YTMS_FFMPEG_PATH` to `ffmpeg.exe`.
- **YouTube download errors (`HTTP 403` / extractor errors):** YouTube periodically updates its player API; update `yt-dlp` via `pip install -U yt-dlp` (or download a newer release of the Windows installer).
- **Windows SmartScreen warning on `TubeForgeStudioSetup.exe`:** Unsigned personal builds trigger Windows SmartScreen on first launch. Click **More info → Run anyway** if downloading from GitHub Releases.
- **Desktop app diagnostics:** Check `%LOCALAPPDATA%\TubeForgeStudio\logs\desktop.log` for startup or WebView2 logs.
- **Port already in use:** Override with `YTMS_PORT=8080` before starting `run.py` or `TubeForgeStudio.exe`.

---

## FAQ

**Q: Where are my downloaded and converted files stored?**
- **Installed Windows App (`.exe`):** `%LOCALAPPDATA%\TubeForgeStudio\data` (`uploads`, `downloads`, `converted`, `state.json`).
- **Source / Web Server:** `./data` inside the project folder (or `YTMS_DATA_DIR` if set).

**Q: Does this support YouTube playlists?**
No — single video, Shorts, and Music track URLs are enforced (`noplaylist=True`) to avoid unintended multi-gigabyte downloads.

**Q: What happens to running jobs if the app closes or restarts?**
The registry in `state.json` persists finished files across restarts; any job that was mid-download or mid-conversion when the server stopped is marked `failed` (`"Server restarted before job completed."`).

---

## License

Licensed under the [MIT License](LICENSE) © 2026 Mansoor9635.

<div align="center">

Built with [FastAPI](https://fastapi.tiangolo.com) · [yt-dlp](https://github.com/yt-dlp/yt-dlp) · [FFmpeg](https://ffmpeg.org) · [PyWebView](https://pywebview.flowrl.com)

</div>
