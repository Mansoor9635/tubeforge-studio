# TubeForge Studio — Standalone Android App

100% **independent native Android application** built with **Kotlin**, **Jetpack Compose**, **Material 3**, **youtubedl-android (`0.18.1`)**, **FFmpeg `7.1.1`**, **OkHttp**, and **Coil**.

**No PC, Windows app, or remote server is required.** Everything — Python, `yt-dlp`, QuickJS (`libqjs.so`), and FFmpeg — runs directly inside the Android app on your phone.

## Features

- **Fully Standalone On-Device Processing:** Bundles embedded Python, `yt-dlp`, QuickJS, and FFmpeg `7.1.1` (`libx264`, `libx265`, `libvpx-vp9`, `libmp3lame`, `libopus`, `libvorbis`, `libaom`, `libdav1d`, `aac`, `flac`, `pcm_s16le`, `gif`) for `arm64-v8a`, `armeabi-v7a`, and `x86_64`.
- **YouTube & Instagram Downloader:** Inspect and download YouTube videos/shorts/music and public Instagram posts, reels, TV videos, photos (OpenGraph fallback), and multi-slide carousels (packaged as `.zip`).
- **Android Share Sheet Integration:** Tap **Share → TubeForge Studio** inside the YouTube or Instagram app to auto-fill and inspect the link.
- **On-Device Media Converter:** Pick any video or audio file from your phone, inspect codecs/resolution/duration/bitrate with FFmpeg, trim clips, strip audio, adjust resolution/FPS/bitrate, and convert across all 13 TubeForge Studio formats.
- **Queue, History, Search & Rename:** Track live conversion/download progress, cancel active jobs, search and filter stored files (`All`, `Downloads`, `Converted`, `Uploads`), rename or open files, save straight to **`Downloads/TubeForgeStudio`** via `MediaStore.Downloads`, or share directly via `FileProvider`.
- **Cohesive `v2.0.0` Mobile Design System (Dark / Light / System):** Shared visual language with the Windows app — warm obsidian-charcoal dark mode (`#111114`) and crafted light mode (`#F6F6F4`), vermilion-coral (`#FF5A36`) and indigo (`#5E6AD2`) accents, solid hairline-bordered surfaces, crisp 5-tab bottom navigation (`Home`, `Download`, `Convert`, `History`, `Settings`), dedicated `HomeScreen` with URL focus bar and live `StatFs` storage overview, and smooth restrained screen transitions.
- **Facebook Videos, Posts & Public Stories:** Supports public `facebook.com` videos, reels, watch clips, posts, share links, and public stories via `yt-dlp` + HTTPS Meta CDN OpenGraph fallback.
- **WhatsApp Status Saver:** Reads viewed WhatsApp & WhatsApp Business `.Statuses` photos/videos via Android Storage Access Framework (SAF), with photo/video thumbnails, Save to `Downloads/TubeForgeStudio`, Share, and Convert.
- **In-App App Updates (GitHub Releases):** Automatically checks for newer published releases on launch (and manually in **Settings → Check for App Updates**), shows a top-bar update badge, downloads the new APK, verifies its SHA-256 checksum, and launches Android's package installer in-place.
- **Built-in & Automatic `yt-dlp` Updater:** Automatically checks and updates stale bundled `yt-dlp` in the background (at most once per 24h), and lets you manually run **Settings → Update yt-dlp Engine** anytime — no APK reinstall needed.
- **Fast Inspect & Downloads:** Instant YouTube oEmbed preview while full format tiers load, 10-minute in-memory inspect cache, zero duplicate `yt-dlp` inspect before download, concurrent fragment downloads (`-N 8`), 64 KB buffers, throttled `state.json` flash writes, and single transient HTTP 403 retry.
- **Self-Healing First Launch:** Automatically recovers if first-launch FFmpeg package extraction is ever interrupted.

## Requirements

- **Android 8.0+** (`minSdk 26`, `targetSdk 35`)
- Supported ABIs: `arm64-v8a`, `armeabi-v7a`, `x86_64`

## How to Build the APK

### Option 1 — Android Studio
1. Open the `android/` folder in **Android Studio** (Ladybug or newer).
2. Let Gradle sync (uses AGP `8.7.3`, Kotlin `2.0.21`, `compileSdk 35`, JDK `17`).
3. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Find the APK at `android/app/build/outputs/apk/debug/app-debug.apk`.

### Option 2 — Command Line (Gradle Wrapper)
```powershell
$env:JAVA_HOME = "C:\path\to\jdk-17"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
cd android
.\gradlew.bat assembleDebug
```

> `useLegacyPackaging = true` and `android:extractNativeLibs="true"` are enabled intentionally so Android unpacks the embedded Python and FFmpeg executables to `nativeLibraryDir` with execute permission.
