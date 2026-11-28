# TubeForge Studio

A local web application for downloading YouTube videos/audio and converting media files across video, audio, and animated GIF formats.

## Features

- **YouTube Video & Audio Downloader**
  - Paste any YouTube URL (`youtube.com/watch`, `youtu.be`, `youtube.com/shorts`, `music.youtube.com`) to preview thumbnail, duration, channel, and available resolution tiers.
  - Download video up to 4K (2160p) or extract audio directly to MP3, M4A, WAV, FLAC, OGG, or Opus.
  - Optional trim start/end timestamps (`MM:SS` or `HH:MM:SS`) and universal H.264 compatibility transcode toggle.
- **Media Conversion Studio**
  - Upload local media files via drag-and-drop or select any previously downloaded file from your library.
  - Inspect media streams (video/audio codecs, resolution, FPS, sample rate, duration, bitrate).
  - Convert between **MP4 (H.264)**, **MP4 (H.265/HEVC)**, **MKV**, **WebM (VP9/Opus)**, **MOV**, **AVI**, **Animated GIF** (palette-optimized), **MP3**, **M4A (AAC)**, **WAV**, **FLAC**, **OGG**, and **Opus**.
  - Configure quality preset, resolution scaling, audio bitrate, FPS, mute audio, and clip trimming.
- **Real-time Progress & Library**
  - Live SSE progress streaming with speed, ETA, and job cancellation.
  - Managed local file library for re-downloading, sending to the converter, or deleting files.

## Quick Start

```powershell
# 1. Activate virtual environment
.\.venv\Scripts\Activate.ps1

# 2. Run the web app
python run.py
```

Then open http://127.0.0.1:8000 in your browser.

## Running Tests

```powershell
.\.venv\Scripts\python.exe -m pytest -v
```
