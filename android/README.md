# TubeForge Studio — Android App

Native Android application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **OkHttp + SSE**, **DataStore**, and **Coil**.

## Features

- **YouTube & Instagram Downloader**: Inspect and download YouTube videos/shorts/music and public Instagram posts, reels, TV videos, and multi-slide carousels (saved as ZIP).
- **Android Share Sheet Integration**: Tap **Share → TubeForge Studio** directly inside the YouTube or Instagram app to auto-fill and inspect the link.
- **Media Converter**: Pick any video/audio file from your phone to upload with live progress, inspect codecs/streams, and convert across all 13 TubeForge Studio formats.
- **Queue & Library**: Monitor active jobs via real-time SSE updates (with automatic polling fallback), cancel running jobs, filter stored files (`All`, `Downloads`, `Converted`, `Uploads`), and save outputs straight to **`Downloads/TubeForgeStudio`** via Android `DownloadManager`.
- **Configurable Backend**: Point the app to your PC over Wi-Fi (`http://<LAN-IP>:8000`), Android Emulator (`http://10.0.2.2:8000`), or a deployed Railway HTTPS server.

## How to Build the APK

### Option 1 — Android Studio
1. Open the `android/` folder in **Android Studio** (Ladybug or newer).
2. Let Gradle sync (uses AGP `8.7.3`, Kotlin `2.0.21`, compileSdk `35`, JDK `17`).
3. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Find the generated APK at `android/app/build/outputs/apk/debug/app-debug.apk`.

### Option 2 — GitHub Actions (No Local Android SDK Required)
Push this repository to GitHub (the workflow [.github/workflows/android-apk.yml](../.github/workflows/android-apk.yml) runs automatically or manually via **Actions → Build Android APK → Run workflow**) and download the **`TubeForgeStudio-debug-apk`** artifact.

### Option 3 — Install Web App Directly (PWA)
Open your running TubeForge Studio server URL in **Chrome for Android**, tap the menu (`⋮`), and select **Add to Home screen / Install app**.

## Connecting Your Phone to Your PC

Start TubeForge Studio on your Windows PC binding to all LAN interfaces:

```powershell
$env:YTMS_HOST = "0.0.0.0"
$env:YTMS_PORT = "8000"
.\.venv\Scripts\python.exe run.py
```

In the Android app's **Settings** tab, set the **Server Base URL** to `http://<your-pc-lan-ip>:8000` (find your IP with `ipconfig`) and tap **Save & Test Connection**.
