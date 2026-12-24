<div align="center">

# TubeForge Studio

**YouTube & Instagram Downloader & Media Conversion Workbench**

A local-first desktop, web, and Android application for downloading YouTube videos/audio and public Instagram posts, reels, and carousels, trimming clips, and converting media across 13 video, audio, and animated GIF formats — with no cloud uploads and no subscriptions.

[![Download Windows Installer](https://img.shields.io/badge/Download-Windows_Installer_v2.0.0-ff5a36?style=for-the-badge&logo=windows&logoColor=white)](https://github.com/Mansoor9635/tubeforge-studio/releases/download/v2.0.0/TubeForgeStudioSetup.exe)
[![Download Android APK](https://img.shields.io/badge/Download-Standalone_Android_APK_v2.0.0-5e6ad2?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Mansoor9635/tubeforge-studio/releases/download/v2.0.0/TubeForgeStudio-v2.0.0.apk)

[![Python](https://img.shields.io/badge/Python-3.10%2B-blue?logo=python&logoColor=white)](https://python.org)
[![FastAPI](https://img.shields.io/badge/FastAPI-0.115%2B-009688?logo=fastapi&logoColor=white)](https://fastapi.tiangolo.com)
[![yt-dlp](https://img.shields.io/badge/yt--dlp-latest-red?logo=youtube&logoColor=white)](https://github.com/yt-dlp/yt-dlp)
[![FFmpeg](https://img.shields.io/badge/FFmpeg-bundled-green?logo=ffmpeg&logoColor=white)](https://ffmpeg.org)
[![Android](https://img.shields.io/badge/Android-Kotlin_%7C_Compose-3DDC84?logo=android&logoColor=white)](android/README.md)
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
  - [Option B — Android App (.apk) & PWA](#option-b--android-app-apk--pwa)
  - [Option C — Run from Source](#option-c--run-from-source-windows--macos--linux)
  - [Option D — Deploy via Docker / Railway](#option-d--deploy-via-docker--railway)
- [Building from Source](#building-from-source)
  - [Windows Installer (.exe)](#windows-installer-exe)
  - [Android APK (.apk)](#android-apk-apk)
- [Quick Start](#quick-start)
- [User Manual](#user-manual)
  - [YouTube & Instagram Tab](#-youtube--instagram-tab)
  - [Media Converter Tab](#-media-converter-tab)
  - [Queue & Library Tab](#-queue--library-tab)
  - [Android App Guide](#-android-app-guide)
- [Configuration](#configuration)
- [Project Structure](#project-structure)
- [API Reference](#api-reference)
- [Running Tests](#running-tests)
- [Troubleshooting](#troubleshooting)
- [FAQ](#faq)
- [License](#license)

---

## About the Project

TubeForge Studio pairs two battle-tested open-source engines — **[yt-dlp](https://github.com/yt-dlp/yt-dlp)** for YouTube/Instagram media extraction and **[FFmpeg](https://ffmpeg.org)** for transcoding — behind a unified FastAPI backend, modern web UI, native Windows desktop wrapper, and native Kotlin/Jetpack Compose Android client.

Use it in whichever mode fits your workflow:
- **Windows Desktop App (`TubeForgeStudioSetup.exe`):** One-click Windows installer featuring the **`v2.0.0` desktop sidebar shell** (`Home`, `Downloader`, `Converter`, `Download Queue`, `History`, `Settings`), Dark & Light themes, keyboard shortcuts, and bundled Python, FastAPI, `yt-dlp`, FFmpeg, and Edge WebView2 — zero developer setup required.
- **Standalone Android App (`TubeForgeStudio-v2.0.0.apk`) & PWA:** 100% independent native Kotlin + Jetpack Compose Material 3 app with the **`v2.0.0` cohesive mobile design system** (Dark, Light, and System themes), dedicated **Home** screen, 5-tab bottom navigation (`Home`, `Download`, `Convert`, `History`, `Settings`), History search & rename, real `StatFs` storage overview, YouTube/Instagram/Facebook downloader, WhatsApp Status Saver, embedded Python, `yt-dlp` (auto-updating), FFmpeg `7.1.1`, and built-in GitHub Releases self-updater.
- **Local Web App (`run.py`):** Self-hosted browser workbench on `http://127.0.0.1:8000` (or LAN).
- **Containerized Web Service (`Dockerfile` / `railway.toml`):** Ready to deploy on Docker or Railway.

It is built for:
- **Content creators & editors** transcoding, downscaling, muting, or trimming clips into editing-ready formats
- **Students & researchers** archiving lectures, reels, and tutorials for offline viewing
- **Audio enthusiasts** extracting MP3, M4A, WAV, FLAC, OGG, or Opus tracks
- **Privacy-conscious users** who want local processing rather than ad-heavy third-party downloader websites

> **Legal Notice:** TubeForge Studio is intended for personal, educational, and legally authorized use only. Always respect YouTube's and Instagram's Terms of Service and applicable copyright laws, and download only content you own or have explicit permission to use. Only publicly accessible Instagram posts and reels are supported — private/login-gated content is never bypassed.

---

## Key Features

| Feature | Details |
|---|---|
| **Cohesive `v2.0.0` Design System** | Shared visual identity across Windows and Android: warm obsidian-charcoal dark mode (`#111114`) and crafted light mode (`#F6F6F4`), vermilion-coral (`#FF5A36`) and indigo (`#5E6AD2`) accents, solid surfaces with hairline borders, tabular numerals, and subtle purposeful transitions |
| **Windows Setup Installer** | Standalone `TubeForgeStudioSetup.exe` (`58.57 MB`) with persistent desktop sidebar (`Home`, `Downloader`, `Converter`, `Download Queue`, `History`, `Settings`), keyboard shortcuts (`Ctrl+1–6`, `Ctrl+L`, `Esc`), file rename, live disk storage meter, bundled runtime, and in-app GitHub Releases auto-updater |
| **Standalone Android App + PWA** | Independent Kotlin/Jetpack Compose APK (`TubeForgeStudio-v2.0.0.apk`, `162.59 MB`) with 5-tab bottom navigation, dedicated Home screen, Dark/Light/System theme, History search & rename, **WhatsApp Status Saver** (SAF `.Statuses`), Facebook/IG/YouTube downloads, embedded `yt-dlp` & FFmpeg `7.1.1`, and in-app APK updater |
| **Facebook Videos, Posts & Stories** | Public Facebook `fb.watch`, `/watch?v=`, `/reel/`, `/videos/`, `/posts/`, `/share/`, and public `/stories/` via `yt-dlp` + HTTPS Meta CDN OpenGraph fallback |
| **WhatsApp Status Saver (Android)** | Reads viewed WhatsApp & WhatsApp Business `.Statuses` photos/videos via official Android Scoped Storage (SAF), with thumbnails, Save, Share, and Convert |
| **In-App GitHub Updates** | Both Windows and Android check GitHub Releases automatically, verify SHA-256 checksums, and download + launch the new installer/APK directly inside the app |
| **Fast YouTube Inspect & Download** | Single-pass extraction/download (no double fetch), 10-minute inspect cache, instant YouTube oEmbed preview on Android, concurrent fragment downloads (`-N 8`), 64 KB buffers, throttled `state.json` I/O, and transient HTTP 403 retry |
| **YouTube Inspector & Downloader** | Preview thumbnail, duration, channel, view count, and stream resolutions up to 4K (2160p) or audio-only extraction (`noplaylist=True`) |
| **Instagram Downloads** | Public Instagram posts (`/p/`), reels (`/reel/`, `/reels/`), TV (`/tv/`), photo posts (OpenGraph fallback), and multi-slide carousels (packaged as `.zip`) |
| **13 Output Formats** | MP4 (H.264), MP4 (HEVC), MKV, WebM, MOV, AVI, Animated GIF, MP3, M4A, WAV, FLAC, OGG, Opus — plus `Original` native output for Instagram |
| **Clip Trimming** | Optional start/end timestamps (`MM:SS`, `HH:MM:SS`, or seconds) for both downloads and conversions |
| **Drag-and-Drop Converter** | Upload any local video or audio file (up to 2 GB default) or convert files already in your library |
| **Media Stream Inspector** | Displays container duration, resolution, FPS, video/audio codecs, sample rate, channels, and bitrate |
| **Live Progress & Cancel** | Real-time progress bars, speed, and ETA streamed via Server-Sent Events (SSE), with polling fallback and mid-flight cancellation |
| **Managed Media Library** | Searchable and filterable local library (`All`, `Downloads`, `Converted`, `Uploads`) with direct save, rename, convert, and delete |
| **Input & Safety Guards** | Strict YouTube/Instagram URL allowlists, HTTPS Meta CDN host checks, filename sanitization, path-traversal protection, and stream compatibility checks |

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

> **Instagram Photo & Carousel Outputs:** Single public photos keep their native image format (`.jpg` / `.png` / `.webp`), and multi-slide carousels are bundled into a single `.zip` archive. Image and ZIP files are protected from being sent to FFmpeg video/audio conversion.

---

## System Requirements

| Component | Windows Installer (`.exe`) | Android App (`.apk`) | Running from Source |
|---|---|---|---|
| **OS** | Windows 10 / 11 (x64) | Android 8.0+ (`minSdk 26`, `targetSdk 35`) | Windows 10+, macOS 12+, Linux (Ubuntu 20.04+) |
| **Python / Backend** | Bundled (no install needed) | Embedded Python + `yt-dlp` + QuickJS (no PC required) | Python 3.10+ (tested on 3.14) |
| **FFmpeg** | Bundled (no install needed) | Bundled FFmpeg `7.1.1` (`arm64-v8a`, `armeabi-v7a`, `x86_64`) | Auto-bundled via `imageio-ffmpeg` or system `PATH` |
| **RAM / Disk** | 2 GB RAM, ~200 MB installed | ~162.6 MB APK + extracted libs & media | 2 GB RAM, ~500 MB venv + workspace storage |
| **UI Runtime** | Microsoft Edge WebView2 (fallback to browser) | Native Jetpack Compose (Material 3) | Chrome 90+, Edge 90+, Firefox 88+, Safari 15+ |

---

## Installation

### Option A — Windows Installer (`.exe`) — No Python or FFmpeg Required

1. Download **`TubeForgeStudioSetup.exe`** (`58.57 MB`) from [GitHub Releases v2.0.0](https://github.com/Mansoor9635/tubeforge-studio/releases/tag/v2.0.0) ([direct download](https://github.com/Mansoor9635/tubeforge-studio/releases/download/v2.0.0/TubeForgeStudioSetup.exe)).
   - SHA-256: `67abe5be6c1be71fd3803fdcecf1b02f61a0f6354e9e19f302f319f54a07541b`
2. Run `TubeForgeStudioSetup.exe` and follow the setup wizard (supports per-user install without admin rights or system-wide install with UAC, optional Desktop icon, and Start Menu shortcuts).
3. Launch **TubeForge Studio** — it opens in a dedicated desktop window with Python, `yt-dlp`, `httpx`, and FFmpeg built in.

> Downloaded/converted files and logs for the installed Windows app are stored in `%LOCALAPPDATA%\TubeForgeStudio\data` and `%LOCALAPPDATA%\TubeForgeStudio\logs\desktop.log`.

---

### Option B — Android App (`.apk`) & PWA

#### Native Standalone Android APK (`v2.0.0` — No PC or Server Required)
1. Download **`TubeForgeStudio-v2.0.0.apk`** (`162.59 MB`) from [GitHub Releases v2.0.0](https://github.com/Mansoor9635/tubeforge-studio/releases/tag/v2.0.0) ([direct download](https://github.com/Mansoor9635/tubeforge-studio/releases/download/v2.0.0/TubeForgeStudio-v2.0.0.apk)).
   - SHA-256: `9ce65217309c7156f1b1f14e225054fc61311bc9adca9579eb68be53751bb071`
   - Universal APK covering `arm64-v8a`, `armeabi-v7a`, and `x86_64` (`com.tubeforge.studio`, `minSdk 26`, `targetSdk 35`, debug-signed). Allow **Install unknown apps** when prompted by Android.
2. Open **TubeForge Studio** — on first launch it unpacks the embedded Python, `yt-dlp`, and FFmpeg `7.1.1` runtime automatically (takes a few seconds; the top-bar badge switches from `Loading...` to green **`On-Device`**).
3. Start downloading YouTube videos, public Instagram posts/reels/carousels, or converting local phone files immediately — no Windows app or server needed. Use **Settings → Update yt-dlp Engine** anytime to stay up to date.

#### Chrome PWA (No APK Needed)
Open your running TubeForge Studio URL in **Chrome for Android**, tap the menu (`⋮`), and select **Install app / Add to Home screen**.

---

### Option C — Run from Source (Windows / macOS / Linux)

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

### Option D — Deploy via Docker / Railway

The repository includes a multi-stage [Dockerfile](Dockerfile), [.dockerignore](.dockerignore), and [railway.toml](railway.toml) with system `ffmpeg` installed.

```bash
# Local Docker build & run
docker build -t tubeforge-studio .
docker run -p 8000:8000 tubeforge-studio
```

On **Railway**, connect the GitHub repository — Railway detects `Dockerfile` and `railway.toml`, injects `PORT`, health-checks `/api/health`, and exposes a public HTTPS URL automatically.

---

## Building from Source

### Windows Installer (`.exe`)

Prerequisites on Windows:
1. Install desktop dependencies: `pip install -r requirements-desktop.txt`
2. Install **Inno Setup 6**: `winget install --id JRSoftware.InnoSetup -e`

Run the build script:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\build_windows.ps1
```

This generates:
- `assets/tubeforge.ico`, `static/icon-192.png`, `static/icon-512.png`, and `android/app/src/main/res/mipmap-*/ic_launcher.png`
- `dist/TubeForgeStudio/TubeForgeStudio.exe` (PyInstaller `--onedir` standalone bundle)
- `dist/installer/TubeForgeStudioSetup.exe` (Inno Setup 6 installer)

### Android APK (`.apk`)

The `android/` project includes a committed **Gradle `8.10.2` wrapper** (`gradlew` / `gradlew.bat`).

- **Android Studio:** Open `android/` in Android Studio (Ladybug or newer), let Gradle sync (AGP `8.7.3`, Kotlin `2.0.21`, `compileSdk 35`, JDK `17`), then run **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
- **Command line (Windows):**
  ```powershell
  $env:JAVA_HOME = "C:\path\to\jdk-17"
  $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
  cd android
  .\gradlew.bat assembleDebug
  ```
  The APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`. See [android/README.md](android/README.md) for more details.

---

## Quick Start

1. Open **TubeForge Studio** (Windows app, Android app, or `http://127.0.0.1:8000`).
2. Paste a **YouTube** or public **Instagram** URL and click **Inspect Link** to preview metadata, resolutions, or carousel slide count.
3. Choose **Video + Audio** (`Video / Post` on Android) or **Audio Only**, select your target format (e.g. `Original`, `MP4`, or `MP3`), and click **Start Download & Convert**.
4. Monitor live progress in **Recent Activity**, then click **Save File** when finished (or click **Convert** on video/audio outputs to transcode further).

---

## User Manual

### 🎬 YouTube & Instagram Tab

#### Step 1 — Paste and Inspect

Paste a supported link (or click **Paste** to fill from your clipboard). TubeForge Studio automatically detects the platform and displays a **YouTube Detected** or **Instagram Detected** badge:

- **YouTube:**
  - `https://www.youtube.com/watch?v=VIDEO_ID`
  - `https://youtu.be/VIDEO_ID`
  - `https://www.youtube.com/shorts/VIDEO_ID`
  - `https://music.youtube.com/watch?v=VIDEO_ID`
- **Instagram (public posts only):**
  - `https://www.instagram.com/p/POST_CODE/` (photos, videos, and multi-slide carousels)
  - `https://www.instagram.com/reel/REEL_CODE/` (and `/reels/...`)
  - `https://www.instagram.com/tv/VIDEO_CODE/`
  - `https://www.instagram.com/<username>/p|reel|tv/CODE/` and `instagr.am/...`

Click **Inspect Link** to preview the thumbnail, duration / `Photo` / slide count badge, title, creator, views/likes, and available quality tiers.

#### Step 2 — Configure Output

| Setting | Description |
|---|---|
| **Mode** | `Video + Audio` downloads and merges streams (or keeps native photo/carousel); `Audio Only` extracts and encodes only the audio track. |
| **Max Video Resolution** | Caps resolution (`Best Available`, `2160p`, `1440p`, `1080p`, `720p`, `480p`, `360p`). Automatically updated from inspected formats and hidden for Instagram photos/carousels. |
| **Target Format** | Output container/codec. For Instagram, an **`Original (Keep Native Photo / Video / ZIP)`** option is provided; carousels always download as a `.zip` containing every slide. |
| **Encoding Quality** | `High Quality`, `Balanced`, or `Compact (Smaller)` CRF preset when transcoding video. |
| **Audio Bitrate** | `320 kbps`, `256 kbps`, `192 kbps`, `128 kbps`, or `96 kbps` (hidden for `Original`, lossless WAV/FLAC, and GIF). |
| **Trim Start / Trim End** | Optional clip range in `MM:SS`, `HH:MM:SS`, or seconds (e.g. `00:30` to `02:15`). |
| **Transcode to H.264 / AAC** | Forces full H.264/AAC re-encoding for universal playback across older players and TVs. |

#### Step 3 — Start Download

Click **Start Download & Convert**. Progress, speed, and ETA appear live in **Recent Activity**. Once complete, click **Save File** to save it locally, or **Convert** (for video/audio files) to send it to the Media Converter tab.

---

### 🔄 Media Converter Tab

#### Step 1 — Select Source File

- **Upload a local file:** Drag and drop onto the upload zone or click/press Enter to browse. Supported extensions: `.mp4`, `.mkv`, `.webm`, `.mov`, `.avi`, `.flv`, `.m4v`, `.wmv`, `.ts`, `.mp3`, `.m4a`, `.aac`, `.wav`, `.flac`, `.ogg`, `.opus`, `.wma` (2 GB default upload limit).
- **Pick from Workspace Library:** Choose any previously uploaded, downloaded, or converted video/audio file from the dropdown (non-convertible image and ZIP files are automatically excluded).

#### Step 2 — Review Stream Inspector

The **Media Inspector** automatically probes the file via FFmpeg and displays:
- **Duration**, **File Size**, **Video Stream** (codec, dimensions, FPS), **Audio Stream** (codec, sample rate, channels), and **Bitrate**.
- Incompatible target formats are automatically disabled (for example, audio-only files cannot be converted to video formats, and silent videos cannot be extracted to audio).

#### Step 3 — Configure Conversion & Run

Configure **Output Format**, **Target Resolution**, **Quality / Compression**, **Audio Bitrate**, **Frame Rate (FPS)**, **Trim Start / End**, and **Strip audio track**, then click **Convert Media**. Completed jobs report the file size change (e.g. `45.2 MB -> 8.3 MB (-82%)`).

---

### 📚 Queue & Library Tab

- **All Jobs:** View every download and conversion job, cancel running jobs (`Cancel`), download finished files (`Save File`), load video/audio outputs into the converter (`Convert`), or remove finished entries (`Dismiss`).
- **Media Library:** Browse all stored files with filter chips (**All**, **Downloads**, **Converted**, **Uploads**) to **Download**, **Convert**, or **Delete** files to reclaim disk space.

---

### 📱 Android App Guide

The standalone native Android app runs entirely on-device across 5 bottom-navigation tabs:
1. **Home:** Focused URL bar with paste/clear/platform detection, quick platform cards (YouTube, Instagram, Facebook, and WhatsApp Status Saver), recent downloads, and live `StatFs` storage overview.
2. **Download:** Paste links or share directly from YouTube/Instagram/Facebook (**Share → TubeForge Studio**) to inspect streams, pick resolution chips, and download on-device.
3. **Convert:** Pick any video/audio file from Android storage, inspect codecs with bundled FFmpeg `7.1.1`, trim, mute, adjust resolution/FPS/bitrate, and convert across all 13 formats.
4. **History:** Track active jobs, filter stored files, search by name/format, **Rename**, **Open**, **Share** via `FileProvider`, or **Save** straight to **`Downloads/TubeForgeStudio`** via `MediaStore.Downloads`.
5. **Settings:** Choose **Dark / Light / System** theme, default quality/format, open WhatsApp Status Saver, view on-device `yt-dlp`/FFmpeg status, check/install **App Updates (GitHub Releases)** with SHA-256 verification, run **Update yt-dlp Engine**, check storage usage, and clear temporary files.

---

## Configuration

| Variable | Default | Description |
|---|---|---|
| `YTMS_HOST` | `127.0.0.1` | Bind address (`0.0.0.0` in Docker / LAN for Android phone access). |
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
│   ├── instagram_engine.py      # yt-dlp + public OpenGraph Instagram post/reel/carousel engine
│   ├── job_manager.py           # Thread-safe job queue, file registry, cancellation, SSE events
│   ├── main.py                  # FastAPI app factory, CORS, PWA manifest, and REST/SSE endpoints
│   ├── media_engine.py          # FFmpeg probe, command builder, and progress parser
│   ├── models.py                # Pydantic request/response schemas
│   ├── validators.py            # YouTube/Instagram URL allowlists, CDN checks, timestamps, filenames
│   └── youtube_engine.py        # yt-dlp metadata inspection and download orchestration
├── android/                     # Fully standalone Kotlin + Jetpack Compose Android app
│   ├── app/src/main/
│   │   ├── AndroidManifest.xml  # Permissions, Share Sheet intent filter, FileProvider, extractNativeLibs
│   │   ├── java/com/tubeforge/studio/
│   │   │   ├── MainActivity.kt & TubeForgeApp.kt
│   │   │   ├── data/            # Models, LocalStorageStore (state.json), DownloadHelper (MediaStore/Share)
│   │   │   ├── engine/          # LocalTubeForgeEngine, LocalFfmpegEngine, LocalInstagramHelper, ConversionProfiles, LocalValidators
│   │   │   └── ui/              # TubeForgeRoot, ViewModel, Theme (Dark/Light/System), Components, and 6 screens (incl. Home & Status Saver)
│   │   └── res/                 # Launcher mipmaps, strings, themes, file_paths.xml
│   ├── gradle/                  # Version catalog (libs.versions.toml, youtubedl-android 0.18.1) & Gradle 8.10.2 wrapper
│   ├── gradlew & gradlew.bat    # Gradle wrapper scripts
│   ├── build.gradle.kts & settings.gradle.kts
│   └── README.md                # Android build & LAN setup guide
├── assets/
│   └── tubeforge.ico            # Multi-size Windows application icon
├── installer/
│   └── TubeForgeStudio.iss      # Inno Setup 6 Windows installer script (v2.0.0)
├── scripts/
│   ├── build_windows.ps1        # Builds TubeForgeStudio.exe and TubeForgeStudioSetup.exe
│   └── generate_assets.py       # Generates Windows .ico, PWA icons, and Android mipmaps
├── static/
│   ├── index.html               # Accessible 6-view desktop sidebar shell & rename dialog
│   ├── styles.css               # v2.0.0 Dark + Light editorial design system
│   ├── app.js                   # Modular ES client (shortcuts, search, SSE streaming, uploads)
│   ├── manifest.json            # PWA web app manifest
│   └── icon-192.png / icon-512.png
├── tests/
│   ├── test_validators.py       # Unit tests for YouTube URLs, timestamps, and filenames
│   ├── test_media_engine.py     # Integration tests using real FFmpeg probing & conversions
│   ├── test_api.py              # FastAPI TestClient end-to-end tests (with mocked yt-dlp)
│   └── test_instagram.py        # Instagram validation, CDN allowlist, reel/photo/carousel & PWA tests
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

Interactive Swagger docs are available at `http://127.0.0.1:8000/docs` when running the web server. CORS is enabled so mobile and LAN clients can connect directly.

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/manifest.json` | Progressive Web App manifest |
| `GET` | `/api/health` | Toolchain availability (`yt-dlp`, `ffmpeg`), app version, desktop flag, and conversion profiles |
| `GET` | `/api/update/check` | Check GitHub Releases (`releases/latest`) for a newer TubeForge Studio release |
| `GET` | `/api/update/status` | Poll Windows in-app installer download/verification progress |
| `POST` | `/api/update/install` | Download, verify SHA-256, and launch the Windows installer (desktop `.exe` only) |
| `POST` | `/api/media/inspect` | Auto-detect and inspect a YouTube or public Instagram URL |
| `POST` | `/api/media/download` | Auto-detect and queue a YouTube or Instagram download job |
| `POST` | `/api/youtube/inspect` | Inspect YouTube video metadata and resolution tiers |
| `POST` | `/api/youtube/download` | Queue a YouTube download & optional conversion job |
| `POST` | `/api/instagram/inspect` | Inspect a public Instagram post, reel, TV video, or carousel |
| `POST` | `/api/instagram/download` | Queue an Instagram download (photos, videos, or carousel `.zip`) |
| `POST` | `/api/facebook/inspect` | Inspect a public Facebook video, reel, watch clip, post, or public story |
| `POST` | `/api/facebook/download` | Queue a Facebook download job |
| `POST` | `/api/media/upload` | Upload a local media file and probe its streams |
| `GET` | `/api/media/files` | List stored workspace files |
| `GET` | `/api/media/files/{id}/probe` | Return cached or freshly probed stream metadata (video/audio only) |
| `GET` | `/api/media/files/{id}/download` | Download a stored media file |
| `GET` | `/api/storage` | Return workspace usage, file count, data directory, and disk free/total bytes |
| `PATCH` | `/api/media/files/{id}` | Safely rename a stored media file display name while preserving extension |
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
# Run all 67 automated tests
.\.venv\Scripts\python.exe -m pytest -v
```

Test coverage across the 6 test modules:
- [tests/test_validators.py](tests/test_validators.py): YouTube URL validation, timestamp parsing, trim-range checks, and Windows filename sanitization.
- [tests/test_media_engine.py](tests/test_media_engine.py): Real FFmpeg stream probing and conversions (synthetic MP4 -> MP3, WAV, trimmed/downscaled muted MP4, and animated GIF).
- [tests/test_api.py](tests/test_api.py): FastAPI `TestClient` tests for `/`, `/api/health`, `/api/storage`, `PATCH /api/media/files/{id}` rename sanitization, upload/probe, real FFmpeg conversion + SSE event streaming + download/delete, invalid conversion guards, and YouTube inspect/download (using mocked `yt_dlp.YoutubeDL`).
- [tests/test_instagram.py](tests/test_instagram.py): Instagram URL validation, Meta CDN host allowlist, PWA manifest & icons, mocked reel -> real FFmpeg MP3 conversion, OpenGraph photo fallback + convert guardrail, multi-slide carousel `.zip` bundling, and private-post error handling.
- [tests/test_facebook.py](tests/test_facebook.py): Facebook URL validation, CDN allowlist, reel inspection/download, and private story error handling.
- [tests/test_update.py](tests/test_update.py): Version parsing/comparison, allowed update URL hosts, SHA-256 digest extraction, and mocked update endpoints.

---

## Troubleshooting

- **"FFmpeg: missing" in status bar:** Reinstall `imageio-ffmpeg` (`pip install -U imageio-ffmpeg`) or install FFmpeg from https://ffmpeg.org/download.html and set `YTMS_FFMPEG_PATH` to `ffmpeg.exe`.
- **Instagram post fails with "private, unavailable, or requires login":** Only publicly accessible Instagram posts and reels are supported; private accounts and login-gated posts cannot be downloaded.
- **YouTube/Instagram `HTTP 403` or `429` rate-limit errors:** Wait briefly and retry, or update `yt-dlp` via `pip install -U yt-dlp` (or grab the latest Windows release).
- **Android app says "Loading..." on first launch:** First launch unpacks embedded Python and FFmpeg `7.1.1` (takes several seconds depending on phone speed). Subsequent launches are instant. If first-launch extraction is ever interrupted, the app self-heals automatically on the next launch.
- **Android YouTube/Instagram extraction errors:** Open **Settings → Update yt-dlp Engine** to pull the latest `yt-dlp` directly on your phone.
- **Windows SmartScreen warning on `TubeForgeStudioSetup.exe`:** Unsigned personal builds trigger SmartScreen on first launch. Click **More info → Run anyway** if downloading from GitHub Releases.
- **Desktop app diagnostics:** Check `%LOCALAPPDATA%\TubeForgeStudio\logs\desktop.log` for startup or WebView2 logs.
- **Port already in use:** Override with `YTMS_PORT=8080` before starting `run.py` or `TubeForgeStudio.exe`.

---

## FAQ

**Q: Where are my downloaded and converted files stored?**
- **Installed Windows App (`.exe`):** `%LOCALAPPDATA%\TubeForgeStudio\data` (`uploads`, `downloads`, `converted`, `state.json`).
- **Source / Web Server:** `./data` inside the project folder (or `YTMS_DATA_DIR` if set).
- **Android App:** Saved outputs go to **`Downloads/TubeForgeStudio`** on your phone (server-side library lives on the connected backend host).

**Q: Does the Android app run `yt-dlp` and FFmpeg locally on the phone?**
Yes — starting with **`v1.2.0`**, the Android APK is **100% standalone**. It embeds Python, `yt-dlp`, QuickJS, and FFmpeg `7.1.1` via `youtubedl-android:0.18.1` and requires no Windows app, PC, or external server. Exports are saved directly to **`Downloads/TubeForgeStudio`** via `MediaStore.Downloads`.

**Q: Does this support YouTube playlists or Instagram carousels?**
- **YouTube:** Single video, Shorts, and Music track URLs only (`noplaylist=True`).
- **Instagram:** Multi-slide carousels **are** supported and packaged into a single `.zip` file.

**Q: What happens to running jobs if the app closes or restarts?**
The registry in `state.json` persists finished files across restarts; any job that was mid-download or mid-conversion when the server stopped is marked `failed` (`"Server restarted before job completed."`).

---

## License

Licensed under the [MIT License](LICENSE) © 2026 Mansoor9635.

<div align="center">

Built with [FastAPI](https://fastapi.tiangolo.com) · [yt-dlp](https://github.com/yt-dlp/yt-dlp) · [FFmpeg](https://ffmpeg.org) · [PyWebView](https://pywebview.flowrl.com) · [Jetpack Compose](https://developer.android.com/compose)

</div>
