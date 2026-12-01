<div align="center">

<img src="https://raw.githubusercontent.com/Mansoor9635/tubeforge-studio/main/static/icon.svg" alt="TubeForge Studio" width="80" height="80">

# TubeForge Studio

**YouTube Video Downloader & Media Conversion Workbench**

A powerful, fully local web application for downloading YouTube videos and audio, then converting them (or any uploaded media file) across 13 professional formats — all running on your own machine, with no cloud uploads, no subscriptions, and no data leaving your device.

[![Python](https://img.shields.io/badge/Python-3.10%2B-blue?logo=python&logoColor=white)](https://python.org)
[![FastAPI](https://img.shields.io/badge/FastAPI-0.115%2B-009688?logo=fastapi&logoColor=white)](https://fastapi.tiangolo.com)
[![yt-dlp](https://img.shields.io/badge/yt--dlp-latest-red?logo=youtube&logoColor=white)](https://github.com/yt-dlp/yt-dlp)
[![FFmpeg](https://img.shields.io/badge/FFmpeg-bundled-green?logo=ffmpeg&logoColor=white)](https://ffmpeg.org)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

![TubeForge Studio Screenshot](https://raw.githubusercontent.com/Mansoor9635/tubeforge-studio/main/docs/screenshot.png)

</div>

---

## Table of Contents

- [About the Project](#about-the-project)
- [Key Features](#key-features)
- [Supported Formats](#supported-formats)
- [System Requirements](#system-requirements)
- [Installation](#installation)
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

TubeForge Studio is a self-hosted web application that brings together two powerful open-source tools — **yt-dlp** (the best YouTube downloader) and **FFmpeg** (the industry-standard media processing engine) — in a clean, modern browser interface.

It is designed for:
- **Content creators** who need to archive or re-edit YouTube videos
- **Students and researchers** who download lectures, tutorials, or reference material for offline study
- **Audio enthusiasts** who want to extract studio-quality audio from music videos
- **Video editors** who need to transcode, downscale, trim, or convert media to specific formats
- **Privacy-conscious users** who want all processing done locally without sending files to third-party cloud services

Everything runs on `localhost` — your files never leave your machine.

> **⚠️ Legal Notice:** This tool is intended for personal, educational, and legally authorized use only. Always respect YouTube's Terms of Service and applicable copyright laws. Download only content you own or have explicit permission to download.

---

## Key Features

| Feature | Details |
|---|---|
| 🎬 **YouTube Inspector** | Preview thumbnail, duration, channel, view count, and available stream resolutions before downloading anything |
| 📥 **High-Quality Download** | Up to 4K (2160p) video or lossless audio extraction via yt-dlp |
| 🔄 **13-Format Conversion** | MP4 (H.264), MP4 (HEVC), MKV, WebM, MOV, AVI, GIF, MP3, M4A, WAV, FLAC, OGG, Opus |
| ✂️ **Clip Trimming** | Start/end timestamp trimming during both download and local conversion |
| 📤 **Local File Upload** | Drag-and-drop any video or audio file for conversion |
| 🔍 **Stream Inspector** | Inspect codec, resolution, FPS, sample rate, bitrate, and channel info of any media file |
| 📊 **Live Progress** | Real-time progress bars with download speed and ETA via Server-Sent Events |
| ❌ **Job Cancellation** | Cancel any active download or conversion mid-flight |
| 📚 **Media Library** | Persistent local library to manage, re-download, or chain conversions on stored files |
| 🌐 **Fully Local** | No cloud services, no account required, no telemetry |
| 🔒 **Input Validation** | Strict YouTube URL allowlist, path traversal protection, Windows reserved filename guards |

---

## Supported Formats

### Video Output Formats

| Format | Codec | Container | Best For |
|--------|-------|-----------|----------|
| **MP4 (H.264 / AAC)** | libx264 + AAC | .mp4 | Universal playback: TVs, phones, browsers, social media |
| **MP4 (H.265 / HEVC)** | libx265 + AAC | .mp4 | Smaller 1080p/4K files for modern devices |
| **MKV (Matroska)** | H.264 + AAC | .mkv | Archival with chapter/subtitle support |
| **WebM (VP9 / Opus)** | libvpx-vp9 + Opus | .webm | Web embedding, open formats |
| **MOV (QuickTime)** | H.264 + AAC | .mov | Apple ecosystem, Final Cut Pro |
| **AVI (MPEG-4 / MP3)** | mpeg4 + libmp3lame | .avi | Legacy Windows compatibility |

### Animation Output

| Format | Details | Best For |
|--------|---------|----------|
| **GIF (Animated)** | Palette-optimized via `palettegen` + `paletteuse` filters | Reaction clips, social media, documentation |

### Audio Extraction / Output Formats

| Format | Codec | Best For |
|--------|-------|---------|
| **MP3** | libmp3lame | Universal compatibility, music players |
| **M4A (AAC)** | AAC in MP4 container | iTunes, Apple devices |
| **WAV (PCM)** | pcm_s16le | Uncompressed lossless, DAW import |
| **FLAC** | FLAC | Lossless archival |
| **OGG (Vorbis)** | libvorbis | Linux/open-source workflows |
| **Opus** | libopus | Streaming, low-bitrate podcasts |

---

## System Requirements

| Component | Minimum | Recommended |
|-----------|---------|-------------|
| **OS** | Windows 10, macOS 12, Ubuntu 20.04 | Windows 11 / macOS 14 / Ubuntu 22.04 |
| **Python** | 3.10 | 3.12+ |
| **RAM** | 2 GB free | 4 GB+ |
| **Disk** | 500 MB (venv + bundled FFmpeg) | 10 GB+ for media library |
| **Network** | Required for YouTube downloads | Broadband for 4K |
| **Browser** | Chrome 90+, Edge 90+, Firefox 88+, Safari 15+ | Latest stable |

> FFmpeg is **bundled automatically** via `imageio-ffmpeg` — no manual installation needed. If you already have FFmpeg on your `PATH`, it will be used instead.

---

## Installation

### Option A — Windows Installer (No Python or FFmpeg Required)

1. Download **`TubeForgeStudioSetup.exe`** from the [GitHub Releases](https://github.com/Mansoor9635/tubeforge-studio/releases) page.
2. Run the installer and follow the setup wizard (supports both per-user and system-wide installation, Start Menu/Desktop shortcuts, and standard Windows uninstall).
3. Launch **TubeForge Studio** from the Start Menu or Desktop — it opens as a standalone desktop window with Python, `yt-dlp`, and FFmpeg built in.

To build the Windows `.exe` and installer from source yourself (requires `requirements-desktop.txt` and Inno Setup 6):

```powershell
pip install -r requirements-desktop.txt
powershell -ExecutionPolicy Bypass -File .\scripts\build_windows.ps1
```

### Option B — Run from Source (Windows / macOS / Linux)

### 1. Clone the Repository

```bash
git clone https://github.com/Mansoor9635/tubeforge-studio.git
cd tubeforge-studio
```

### 2. Create a Virtual Environment

```bash
# Windows
python -m venv .venv
.\.venv\Scripts\Activate.ps1

# macOS / Linux
python3 -m venv .venv
source .venv/bin/activate
```

### 3. Install Dependencies

```bash
pip install -r requirements.txt
```

This installs:
- `fastapi` — Web framework and REST API
- `uvicorn` — ASGI server
- `yt-dlp` — YouTube download engine
- `imageio-ffmpeg` — Bundled FFmpeg binary
- `python-multipart` — File upload handling
- `httpx` — HTTP client for tests
- `pytest` — Test runner

### 4. Run the Application

```bash
python run.py
```

Open your browser and navigate to: **http://127.0.0.1:8000**

---

## Quick Start

```
1. Open http://127.0.0.1:8000
2. Paste a YouTube URL and click "Inspect Video"
3. Choose format (e.g. MP4 or MP3), quality, and click "Start Download & Convert"
4. Watch the live progress bar in "Recent Activity"
5. Click "Save File" when done to download to your device
```

---

## User Manual

### 🎬 YouTube Downloader Tab

The YouTube Downloader tab is your primary interface for fetching content from YouTube.

#### Step 1 — Paste and Inspect

1. **Paste** a YouTube URL into the URL box. Supported URL formats:
   - `https://www.youtube.com/watch?v=VIDEO_ID`
   - `https://youtu.be/VIDEO_ID`
   - `https://www.youtube.com/shorts/VIDEO_ID`
   - `https://music.youtube.com/watch?v=VIDEO_ID`

2. Click **Inspect Video** (or press Enter). The app fetches metadata and shows:
   - Thumbnail preview with duration badge
   - Video title and channel name
   - View count and maximum available resolution

> 💡 Click the **Paste** button to auto-fill from your clipboard.

#### Step 2 — Configure Output

| Setting | Description |
|---------|-------------|
| **Mode** | `Video + Audio` — downloads and merges the best video and audio streams. `Audio Only` — extracts audio track only. |
| **Max Video Resolution** | Caps the video height. Automatically updated to show tiers actually available for the inspected video. |
| **Target Format** | The output container/codec. Changes dynamically based on selected mode. |
| **Encoding Quality** | `High` = lower CRF (larger, sharper file). `Balanced` = recommended default. `Compact` = smallest file, slightly lower quality. |
| **Audio Bitrate** | Affects the audio track quality in video outputs and all audio-only formats. |
| **Trim Start / Trim End** | Optional. Enter `MM:SS`, `HH:MM:SS`, or plain seconds (e.g. `90`). The downloaded media will be clipped to this range. |
| **Transcode to H.264 / AAC** | Forces a full H.264 + AAC re-encode for maximum device compatibility (slower than a direct remux, but ensures the file plays on all devices). |

#### Step 3 — Start Download

Click **Start Download & Convert**. The job appears immediately in the **Recent Activity** strip at the bottom of the page. Watch the:
- **Progress bar** — combined download + conversion progress
- **Speed indicator** — current download speed
- **ETA** — estimated time remaining

When complete, a **Save File** button appears. Click it to save to your device via your browser's normal download dialog.

---

### 🔄 Media Converter Tab

The Media Converter tab lets you convert **any local media file** — whether it was downloaded from YouTube or is an existing file on your device.

#### Step 1 — Select Source File

**Option A — Upload from your device:**
- Drag and drop a file onto the upload zone, or
- Click inside the zone (or press Enter/Space when focused) to open a file picker.
- Supported input formats: `.mp4 .mkv .webm .mov .avi .flv .m4v .wmv .ts .mp3 .m4a .aac .wav .flac .ogg .opus .wma`
- Maximum upload size: **2 GB** by default (configurable via `YTMS_MAX_UPLOAD_BYTES`).
- After upload, the **Media Inspector** card shows full stream details.

**Option B — Pick from Workspace Library:**
- Use the **"Or pick from Workspace Library"** dropdown to select any file previously downloaded or converted.

#### Step 2 — Review Stream Info

The **Media Inspector** card shows:
- **Duration** — total media length
- **Video Stream** — codec, resolution (W×H), and frame rate
- **Audio Stream** — codec, sample rate, and channel layout
- **Bitrate** — overall file bitrate in kb/s

If the source has no video stream, video output formats are automatically disabled. If there is no audio stream, audio-only formats are disabled.

#### Step 3 — Configure Conversion Settings

| Setting | Description |
|---------|-------------|
| **Output Format** | Grouped into Video, Animation, and Audio sections. Incompatible options are automatically greyed out. |
| **Target Resolution** | Scale video down to a specific height. `Keep Original` preserves source dimensions. |
| **Quality / Compression** | CRF-based quality preset for video codecs. |
| **Audio Bitrate** | For formats with variable audio bitrate encoding. |
| **Frame Rate (FPS)** | Optionally force output FPS (useful for GIF file size control). |
| **Trim Start / Trim End** | Clip the output to a specific time range. |
| **Strip audio track** | Remove audio entirely and produce a silent video file. |

#### Step 4 — Convert

Click **Convert Media**. The job appears in Recent Activity. When finished, the output file is saved to the workspace library and you can download it via **Save File**.

---

### 📚 Queue & Library Tab

This tab gives you a full overview of all activity and stored files.

#### All Jobs

A chronological list of every download and conversion job. Each job card shows:
- **Status badge** — `queued`, `downloading`, `converting`, `completed`, `failed`, or `cancelled`
- **Progress bar** — live progress (auto-updates via SSE)
- **Speed and ETA** — for active jobs
- **Size change** — for completed jobs (e.g. `45.2 MB → 8.3 MB (-82%)`)
- **Actions:**
  - `Cancel` — safely stops an active job and cleans up temporary files
  - `Save File` — browser-downloads the output of a completed job
  - `Convert` — sends a completed file straight to the Media Converter tab
  - `Dismiss` — removes a finished/failed job from the list

#### Media Library

All files stored in the local workspace (uploads, downloads, and converted outputs). Filter by **All**, **Downloads**, **Converted**, or **Uploads** using the pill buttons.

Each file entry shows:
- Filename, source type, duration, resolution, codecs, and file size
- **Download** — save to your device
- **Convert** — open directly in Media Converter
- **Delete** — permanently remove from the workspace

---

## Configuration

TubeForge Studio is configured via **environment variables**:

| Variable | Default | Description |
|----------|---------|-------------|
| `YTMS_HOST` | `127.0.0.1` | Server bind address. Set to `0.0.0.0` to expose on your local network. |
| `YTMS_PORT` | `8000` | Server port. |
| `YTMS_DATA_DIR` | `./data` | Base directory for all stored files (`uploads/`, `downloads/`, `converted/`, `state.json`). |
| `YTMS_FFMPEG_PATH` | auto-detect | Path to a specific `ffmpeg` executable. Overrides bundled FFmpeg and system PATH. |
| `YTMS_MAX_UPLOAD_BYTES` | `2147483648` (2 GB) | Maximum file upload size in bytes. |

**Example — expose on local network at port 8080:**

```bash
set YTMS_HOST=0.0.0.0
set YTMS_PORT=8080
python run.py
```

---

## Project Structure

```
tubeforge-studio/
│
├── app/                        # Backend Python package
│   ├── __init__.py
│   ├── main.py                 # FastAPI application factory + all API routes
│   ├── config.py               # Conversion profiles, paths, and env config
│   ├── models.py               # Pydantic request/response models
│   ├── validators.py           # URL validation, timestamp parsing, filename sanitization
│   ├── media_engine.py         # FFmpeg probe, command builder, and streaming runner
│   ├── youtube_engine.py       # yt-dlp wrapper for inspect and download
│   └── job_manager.py          # Thread-safe job queue, file registry, and SSE events
│
├── static/                     # Frontend web assets (served by FastAPI)
│   ├── index.html              # Single-page HTML shell
│   ├── styles.css              # Dark theme stylesheet
│   └── app.js                  # Vanilla JS client (tabs, SSE, upload, forms)
│
├── tests/                      # Automated test suite
│   ├── test_validators.py      # Unit tests for URL/timestamp/filename validation
│   ├── test_media_engine.py    # Integration tests: real FFmpeg probe + conversion
│   └── test_api.py             # End-to-end FastAPI tests with upload, convert, SSE, mock YouTube
│
├── data/                       # Runtime data directory (auto-created, git-ignored)
│   ├── uploads/                # Uploaded source files
│   ├── downloads/              # Downloaded YouTube media
│   ├── converted/              # Converted output files
│   └── state.json              # Persisted job and file registry
│
├── requirements.txt            # Python dependencies
├── run.py                      # Development server entry point
├── .gitignore                  # Excludes .venv, data/, __pycache__, etc.
└── README.md                   # This file
```

---

## API Reference

TubeForge Studio exposes a REST + SSE API at `/api/`. Interactive docs are available at **http://127.0.0.1:8000/docs** while the server is running.

| Method | Endpoint | Description |
|--------|----------|-------------|
| `GET` | `/api/health` | Server status, engine availability, and format profiles |
| `POST` | `/api/youtube/inspect` | Fetch YouTube video metadata and available resolutions |
| `POST` | `/api/youtube/download` | Queue a YouTube download+conversion job |
| `POST` | `/api/media/upload` | Upload a local media file and probe its streams |
| `GET` | `/api/media/files` | List all files in the workspace library |
| `GET` | `/api/media/files/{id}/probe` | Get detailed stream info for a stored file |
| `GET` | `/api/media/files/{id}/download` | Download a stored file |
| `DELETE` | `/api/media/files/{id}` | Delete a stored file |
| `POST` | `/api/media/convert` | Queue a media conversion job |
| `GET` | `/api/jobs` | List all jobs |
| `GET` | `/api/jobs/{id}` | Get a single job |
| `GET` | `/api/jobs/{id}/events` | Server-Sent Events stream for live job progress |
| `POST` | `/api/jobs/{id}/cancel` | Cancel an active job |
| `DELETE` | `/api/jobs/{id}` | Delete a completed/failed/cancelled job |

---

## Running Tests

Activate the virtual environment and run:

```bash
# Run all 25 tests
python -m pytest -v

# Run only validator unit tests
python -m pytest tests/test_validators.py -v

# Run only FFmpeg integration tests
python -m pytest tests/test_media_engine.py -v

# Run only API end-to-end tests
python -m pytest tests/test_api.py -v
```

The test suite includes:
- **25 tests** across 3 files
- **Real FFmpeg calls** that synthesize test video (`testsrc`) and audio (`sine`) and perform actual encode/decode operations
- **Mocked `yt-dlp`** in API tests for deterministic offline YouTube download testing
- **FastAPI `TestClient`** end-to-end HTTP tests including multipart file upload, SSE event streaming, job cancellation, and guardrail checks (e.g., blocking audio-only → video conversion)

---

## Troubleshooting

### App says "FFmpeg: missing" in the status bar
The bundled `imageio-ffmpeg` binary may have failed to extract. Try:
```bash
python -c "import imageio_ffmpeg; print(imageio_ffmpeg.get_ffmpeg_exe())"
```
If this fails, install FFmpeg manually and set `YTMS_FFMPEG_PATH`:
- Windows: Download from https://www.gstatic.com/ffmpeg/ and set `set YTMS_FFMPEG_PATH=C:\ffmpeg\bin\ffmpeg.exe`
- macOS: `brew install ffmpeg`
- Ubuntu: `sudo apt install ffmpeg`

### App says "yt-dlp: missing"
Reinstall yt-dlp inside the virtual environment:
```bash
pip install -U yt-dlp
```

### YouTube download fails with "Video unavailable" or "Sign in required"
Some videos require a YouTube account to access (age-restricted, members-only, region-locked). These cannot be downloaded without additional authentication configuration.

### YouTube download fails with "HTTP Error 403"
YouTube occasionally rate-limits or blocks downloads. Wait a few minutes and try again. Keeping yt-dlp updated usually resolves this:
```bash
pip install -U yt-dlp
```

### Upload fails with "413 Request Entity Too Large"
The file exceeds the 2 GB default limit. Increase it via:
```bash
set YTMS_MAX_UPLOAD_BYTES=5368709120   # 5 GB
python run.py
```

### Progress bar stays at 0% for a long time
For the first download/conversion, FFmpeg may be extracting the bundled binary in the background. Wait up to 30 seconds. Subsequent operations are faster.

### Port 8000 is already in use
```bash
set YTMS_PORT=8080
python run.py
```

---

## FAQ

**Q: Does this store my downloads in the cloud?**
No. All files are stored in the `data/` directory on your local machine. Nothing is uploaded to external servers.

**Q: Can I access TubeForge Studio from other devices on my network?**
Yes. Set `YTMS_HOST=0.0.0.0` and open `http://YOUR_LOCAL_IP:8000` from another device on the same Wi-Fi network.

**Q: Can I convert files larger than 2 GB?**
Yes for conversion (no limit for locally-stored files). The 2 GB limit applies only to the HTTP file upload endpoint. Use the library to chain operations on large files already in the workspace.

**Q: Does it support playlists?**
Not currently. Only single-video URLs are supported (`noplaylist=True` is enforced). Playlist support is planned for a future release.

**Q: How do I update yt-dlp when YouTube changes its format?**
```bash
.\.venv\Scripts\Activate.ps1   # Windows
pip install -U yt-dlp
```
Run this periodically, especially if downloads start failing.

**Q: What happens to my files if I restart the server?**
The job and file registry is persisted to `data/state.json`. All previously stored files are reloaded on startup. Any jobs that were actively running when the server stopped will show as `failed` with the message "Server restarted before job completed."

---

## License

This project is licensed under the **MIT License**.

```
MIT License

Copyright (c) 2026 Mansoor9635

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

---

<div align="center">

Built with ❤️ using [FastAPI](https://fastapi.tiangolo.com) · [yt-dlp](https://github.com/yt-dlp/yt-dlp) · [FFmpeg](https://ffmpeg.org)

</div>
