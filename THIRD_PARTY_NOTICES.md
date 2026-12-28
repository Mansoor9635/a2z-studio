# Third-Party Open-Source Notices

A2Z Studio uses the following open-source libraries on device:

| Library | Coordinates | License |
|---|---|---|
| AndroidX / Jetpack (Compose, Navigation, Room, WorkManager, DataStore, ExifInterface) | `androidx.*` | Apache License 2.0 |
| AndroidX Media3 (Transformer, Effect, Common) | `androidx.media3:media3-*` | Apache License 2.0 |
| FFmpegKit Maintained (full, non-GPL) | `dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.9` | **LGPL v3.0** |
| PDFBox-Android | `com.tom-roush:pdfbox-android:2.0.27.0` | Apache License 2.0 |
| Apache Commons Compress | `org.apache.commons:commons-compress:1.28.0` | Apache License 2.0 |
| XZ for Java | `org.tukaani:xz:1.13` | Public Domain / BSD-0 |
| Kotlinx Coroutines & Serialization | `org.jetbrains.kotlinx:*` | Apache License 2.0 |

## LGPL v3.0 Compliance Note (FFmpegKit)
A2Z Studio links dynamically against the **non-GPL / LGPL v3.0** build of `dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.9` (`.so` shared libraries packaged without GPL-only encoders such as `libx264` or `libx265`). Users and distributors may review the upstream LGPL source code corresponding to the bundled native build version via the `dev.ffmpegkit-maintained` project releases.
