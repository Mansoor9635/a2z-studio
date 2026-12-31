# A2Z Studio

A native, privacy-first Android app for compressing, converting, and editing images, videos, audio, PDFs, text, and archives completely **on device**.

No uploads, no ads, no tracking, no broad storage permissions — original files are never overwritten or deleted without asking.

## Download APK (v1.0.8)
- **Android phones (recommended, `arm64-v8a`, 38.8 MB):** [Download `A2Z-Studio-v1.0.8-arm64-v8a.apk`](https://github.com/Mansoor9635/a2z-studio/releases/download/v1.0.8/A2Z-Studio-v1.0.8-arm64-v8a.apk)
- **Universal (`arm64-v8a` + `x86_64` / emulators, 75.4 MB):** [Download `A2Z-Studio-v1.0.8-universal.apk`](https://github.com/Mansoor9635/a2z-studio/releases/download/v1.0.8/A2Z-Studio-v1.0.8-universal.apk)
- **All releases:** [github.com/Mansoor9635/a2z-studio/releases](https://github.com/Mansoor9635/a2z-studio/releases)

> **Install note:** These preview builds are R8-minified and signed with the standard Android debug key for direct sideloading (Android may ask to allow installs from your browser/Files app). For Google Play or production distribution, rebuild and sign with your own private keystore.

### Verified Performance
- **Physical device (`vivo I2304`, Android 16, v1.0.8 R8 `arm64-v8a`):** cold start **`294 ms`**, **36/36** live tool & format checks passing with **0 crashes**.
- **Physical device (`vivo I2304`, Android 16, v1.0.2 R8 `arm64-v8a`):** idle `TOTAL PSS` **`45.3 MB`** (Java heap `3.6 MB`), lazy FFmpeg load **`8 ms` on demand** (`0 ms` at launch).
- **Emulator (`Medium_Phone_API_37.0`, v1.0.4 R8 `universal`):** cold start **`892 ms`**, idle `TOTAL PSS` **`25.5 MB`** (Java heap `3.3 MB`), **1 missed Vsync** (`9.21%` jank, `99th: 65 ms`) across 228 zero-recomposition tab-glide frames.

## Highlights
- **Full-app calm redesign (`Adaptive Depth`):** Cohesive dark (`#101114` / `#171A21` / `#B3C8FA`) and neutral light (`#F5F6F8` / `#FFFFFF` / `#2F54B8`) palettes, plain-English labels throughout, distinct geometric `Compress` / `Convert` icons, and `Home / Tools / Activity / History` navigation.
- **File-first workflow & intelligent offline search:** Tap **`Browse files`** for a clean source sheet (*Photos and videos*, *Documents and files*, *Select multiple files*). Picking or sharing a file transitions Home into a tailored action panel with real thumbnails. Inline natural-language search understands phrases like `"Make my photo smaller"`, `"Combine PDFs"`, and `"MP4 to MP3"` with typo tolerance — 100% offline.
- **Expanded media controls & history:** Video thumbnails, clip trim `RangeSlider` (video, audio, GIF), frame-grab timestamp slider, audio bitrate chips, accessible PDF merge reorder (`↑`/`↓`), `Activity` progress grouping, `History` date buckets & status filters, `Tools` `Pinned` filter & `Recently used` strip, and `Settings` default quality preset + `Reset preferences`.
- **In-app updates (opt-in):** Check for new GitHub Releases right inside **Settings → App Updates**, with skeleton loading, ABI-matched APK download progress, cancel support, and Android package-installer handoff.
- **Tactile Adaptive Depth motion:** Zero-recomposition gliding tab dock pill & segmented controls, squash-and-stretch switches, morphing `Start → Progress → Done` CTA with liquid fill & spinner arc, calm skeleton handoff on file inspection & update checks, expanding search bar with `Cancel` pill, and floating toast capsules with optional quick actions.
- **Clean by default:** Technical codec and engine details are **hidden by default** so everyday users get plain language. Power users can turn on **Settings → Show technical details** to inspect codecs, hardware acceleration, RAM/thermal status, and engine names.
- **Low-end & older-device friendly:** Supports **Android 8.0+ (`minSdk 26`)**. Loads native FFmpeg libraries lazily, uses `RGB_565` bitmap decoding for opaque JPEG exports on low-RAM phones, caps FFmpeg threads and heavy parallel jobs dynamically by RAM and thermal state, streams large files with bounded buffers, and provides `ACTION_CREATE_DOCUMENT` ("Save as") fallback on Android 8–9.

## 24 On-Device Tools · 70 Verified Output Formats
- **Images (18 formats):** `WebP`, `WebP Lossless`, `JPG`, `PNG`, `AVIF` (`libaom-av1`), `BMP`, `TIFF` (LZW), `GIF`, `ICO`, `TGA`, `PPM`, `PGM`, `PBM`, `PCX`, `QOI`, `JP2`, `SGI`, `HDR` + FFmpeg fallback decode for `HEIC`/`RAW`/`DNG`/exotic inputs; plus Compress, Resize / Crop, Rotate & Strip Info, Images to PDF.
- **Video (14 formats):** `MP4 (H.264)`, `MP4 (HEVC)`, `M4V`, `MOV`, `MKV`, `WebM` (`VP9`), `AVI`, `FLV`, `3GP`, `WMV`, `MPG`, `TS`, `OGV` (`Theora`), `GIF` (animated); plus Compress, Trim / Mute, Extract Audio, Grab Frame.
- **Audio (20 formats):** `MP3`, `M4A`, `AAC`, `FLAC`, `ALAC`, `OGG`, `Opus`, `WAV`, `AIFF`, `AC3`, `E-AC3`, `WMA`, `MP2`, `WV`, `TTA`, `AU`, `CAF`, `AMR`, `Speex`, `W64`; plus Compress & Trim.
- **Documents & Text (9 formats):** PDF Compress, Merge, Split / Extract, Rotate, PDF to Images, Lock / Unlock (`AES-128`), Text / Data conversions (`JSON`, `TXT`, `CSV`, `TSV`, `XML`, `HTML`, `Markdown`, `Base64`, `PDF`).
- **Archives & Utilities (9 writable formats):** Create `ZIP`, `7z`, `TAR`, `TAR.GZ`, `TAR.BZ2`, `TAR.XZ`, `JAR`, `CPIO`, `AR`; Extract `ZIP`, `TAR`, `GZ`, `BZ2`, `XZ`, `7z` (path-traversal & zip-bomb guards); Verify / Inspect (`SHA-256`, `SHA-1`, `MD5`).

## Architecture
- **UI:** Kotlin + Jetpack Compose + Navigation Compose
- **Persistence & Queue:** Room (job history, reusable presets, crash recovery), DataStore (settings, pinned tools, remembered last choices), Foreground Service (`mediaProcessing`) + WorkManager
- **Engines:**
  - Android `Media3 Transformer` (hardware-accelerated H.264 / HEVC / AAC where supported)
  - Maintained **LGPL v3.0** [`dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.9`](https://mvnrepository.com/artifact/dev.ffmpegkit-maintained/ffmpeg-kit-full) (`MP3`, `FLAC`, `OGG`, `Opus`, `WAV`, `GIF`, `MKV`, `WebM`)
  - `PDFBox-Android` + `PdfRenderer` / `PdfDocument`
  - `Apache Commons Compress` + `XZ for Java` + `java.util.zip`

## Build & Run
Requirements: Android Studio / JDK 17–25, Android SDK with `android-37.1` (`compileSdk 37.1`, `minSdk 26`, `targetSdk 37`).

```bash
# Run unit tests & build universal debug APK
./gradlew testDebugUnitTest assembleDebug

# Install on a connected device or emulator
./gradlew installDebug

# Build R8-minified per-ABI release APKs (arm64-v8a, x86_64 + universal)
./gradlew assembleRelease
```

### Release APK Split Sizes
`dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.9` bundles 64-bit native libraries (`arm64-v8a`, `x86_64`), so release builds split by ABI:
- `arm64-v8a`: ~38 MB (unsigned release, R8 shrunk)
- `x86_64`: ~45 MB (unsigned release, R8 shrunk)
- `universal`: ~75 MB (unsigned release, R8 shrunk)

> Note: Configure your own signing keystore outside git (never commit `.jks` or `.keystore` files) before publishing.

## Permissions
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PROCESSING` — keeps conversions alive with live progress notification
- `POST_NOTIFICATIONS` — requested only when starting your first background job (Android 13+)
- `VIBRATE` — subtle optional haptic feedback
- `INTERNET` — used **only** when you manually check or download in-app updates (your files never leave your phone)
- `REQUEST_INSTALL_PACKAGES` — hands downloaded APK updates to Android's package installer only after you tap **Install**
- **No `MANAGE_EXTERNAL_STORAGE` or broad `READ_MEDIA_*` permissions.**

## Open-Source Notices
See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for library licenses, including **LGPL v3.0** FFmpegKit details.
