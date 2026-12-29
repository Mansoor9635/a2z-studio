# A2Z Studio

A native, privacy-first Android app for compressing, converting, and editing images, videos, audio, PDFs, text, and archives completely **on device**.

No uploads, no ads, no tracking, no broad storage permissions — original files are never overwritten or deleted without asking.

## Download APK (v1.0.3)
- **Android phones (recommended, `arm64-v8a`, 38.6 MB):** [Download `A2Z-Studio-v1.0.3-arm64-v8a.apk`](https://github.com/Mansoor9635/a2z-studio/releases/download/v1.0.3/A2Z-Studio-v1.0.3-arm64-v8a.apk)
- **Universal (`arm64-v8a` + `x86_64` / emulators, 75.2 MB):** [Download `A2Z-Studio-v1.0.3-universal.apk`](https://github.com/Mansoor9635/a2z-studio/releases/download/v1.0.3/A2Z-Studio-v1.0.3-universal.apk)
- **All releases:** [github.com/Mansoor9635/a2z-studio/releases](https://github.com/Mansoor9635/a2z-studio/releases)

> **Install note:** These preview builds are R8-minified and signed with the standard Android debug key for direct sideloading (Android may ask to allow installs from your browser/Files app). For Google Play or production distribution, rebuild and sign with your own private keystore.

### Verified Performance
- **Physical device (`vivo I2304`, Android 16, v1.0.2 R8 `arm64-v8a`):** cold start **`282 ms`**, idle `TOTAL PSS` **`45.3 MB`** (Java heap `3.6 MB`), lazy FFmpeg load **`8 ms` on demand** (`0 ms` at launch).
- **Emulator (`Medium_Phone_API_37.0`, v1.0.3 R8 `universal`):** cold start **`1,069 ms`**, idle `TOTAL PSS` **`24.2 MB`** (Java heap `3.2 MB`), **1 missed Vsync** across 356 frames of rapid tab/push/pop transitions.

## Highlights
- **Smart Target Size in KB:** Slide or type an exact kilobyte target (`%` and `KB` quick chips + MB hint above `1,024 KB`), backed by quality binary search + adaptive downscaling for images and exact bitrate budgets for audio/video.
- **File-first workflow:** Pick or share a file (`Share` / `Open with`), preview real image thumbnails, auto-detect type from file headers, and jump straight to applicable actions.
- **Adaptive Depth UI:** Solid Light and Dark tonal surfaces, optional Material You accent (Android 12+), single rounded stroke icon family, floating frosted dock, shape-morphing `Start → Progress → Done` action button, light haptics, reduced-motion respect, TalkBack labels, `≥ 48dp` targets, and `200%` font scaling.
- **Clean by default:** Technical codec and engine details are **hidden by default** so everyday users get plain language. Power users can turn on **Settings → Show technical details** to inspect codecs, hardware acceleration, RAM/thermal status, and engine names.
- **Low-end & older-device friendly:** Supports **Android 8.0+ (`minSdk 26`)**. Loads native FFmpeg libraries lazily, uses `RGB_565` bitmap decoding for opaque JPEG exports on low-RAM phones, caps FFmpeg threads and heavy parallel jobs dynamically by RAM and thermal state, streams large files with bounded buffers, and provides `ACTION_CREATE_DOCUMENT` ("Save as") fallback on Android 8–9.

## 24 On-Device Tools
- **Images:** Compress, Convert (`JPG`, `PNG`, `WebP`), Resize / Crop, Rotate & Strip Info, Images to PDF
- **Video:** Compress (`MP4`), Convert (`MP4`, `MKV`, `WebM`), Trim / Mute, Extract Audio, Video to GIF, Grab Frame
- **Audio:** Compress, Convert (`M4A`, `MP3`, `FLAC`, `OGG`, `Opus`, `WAV`), Trim
- **Documents:** PDF Compress, Merge, Split / Extract, Rotate, PDF to Images, Lock / Unlock (`AES-128`), Text / JSON Utility & Text to PDF
- **Archives & Utilities:** Create Archive (`ZIP`, `TAR.GZ`, `TAR.XZ`), Extract Archive (`ZIP`, `TAR`, `GZ`, `BZ2`, `XZ`, `7z` with path-traversal and zip-bomb guards), Verify / Inspect (`SHA-256`, `SHA-1`, `MD5`)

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
- **No `MANAGE_EXTERNAL_STORAGE` or broad `READ_MEDIA_*` permissions.**

## Open-Source Notices
See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for library licenses, including **LGPL v3.0** FFmpegKit details.
