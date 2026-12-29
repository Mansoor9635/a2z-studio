package com.a2z.studio.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@Serializable
enum class FileCategory(val label: String, val plural: String) {
    IMAGE("Image", "Images"),
    VIDEO("Video", "Videos"),
    AUDIO("Audio", "Audio"),
    DOCUMENT("Document", "Documents"),
    ARCHIVE("Archive", "Archives")
}

@Serializable
enum class SmartPreset(val label: String, val subtitle: String) {
    SMALLEST("Smallest", "Max space saved"),
    BALANCED("Balanced", "Recommended mix"),
    BEST_QUALITY("Best Quality", "Minimal loss"),
    TARGET_SIZE("Target Size", "Set exact KB limit")
}

@Serializable
enum class ToolId(
    val title: String,
    val shortTitle: String,
    val category: FileCategory,
    val description: String,
    val supportsBatch: Boolean = true,
    val requiresMultiple: Boolean = false
) {
    // Image
    IMAGE_COMPRESS("Compress Image", "Compress", FileCategory.IMAGE, "Shrink photos while keeping them sharp and clear."),
    IMAGE_CONVERT("Convert Image", "Convert", FileCategory.IMAGE, "Convert between JPG, PNG, WebP, AVIF, BMP, TIFF, GIF, ICO, TGA & PPM."),
    IMAGE_RESIZE("Resize / Crop", "Resize", FileCategory.IMAGE, "Change dimensions or crop to square, portrait, or wide."),
    IMAGE_TRANSFORM("Rotate & Strip Info", "Rotate", FileCategory.IMAGE, "Rotate or flip photos and remove location details."),
    IMAGES_TO_PDF("Images to PDF", "To PDF", FileCategory.IMAGE, "Combine photos into one clean PDF document.", supportsBatch = true),

    // Video
    VIDEO_COMPRESS("Compress Video", "Compress", FileCategory.VIDEO, "Make videos smaller for sharing and saving space."),
    VIDEO_CONVERT("Convert Video", "Convert", FileCategory.VIDEO, "Save videos as MP4, MKV, or WebM."),
    VIDEO_TRIM("Trim / Mute Video", "Trim", FileCategory.VIDEO, "Shorten clips or remove their sound.", supportsBatch = false),
    VIDEO_EXTRACT_AUDIO("Extract Audio", "Audio", FileCategory.VIDEO, "Save the audio track as MP3, M4A, or more."),
    VIDEO_TO_GIF("Video to GIF", "To GIF", FileCategory.VIDEO, "Turn short clips into smooth animated GIFs.", supportsBatch = false),
    VIDEO_FRAME_GRAB("Grab Frame", "Frame", FileCategory.VIDEO, "Save any moment from a video as a photo.", supportsBatch = false),

    // Audio
    AUDIO_COMPRESS("Compress Audio", "Compress", FileCategory.AUDIO, "Make audio files smaller for easy sharing."),
    AUDIO_CONVERT("Convert Audio", "Convert", FileCategory.AUDIO, "Convert between MP3, M4A, FLAC, OGG, and WAV."),
    AUDIO_TRIM("Trim Audio", "Trim", FileCategory.AUDIO, "Keep just the part of an audio clip you need.", supportsBatch = false),

    // Documents
    PDF_COMPRESS("Compress PDF", "Compress", FileCategory.DOCUMENT, "Shrink PDF file size while keeping text crisp."),
    PDF_MERGE("PDF Merge", "Merge", FileCategory.DOCUMENT, "Combine multiple PDFs into one file.", supportsBatch = true, requiresMultiple = true),
    PDF_SPLIT("Split / Extract PDF", "Split", FileCategory.DOCUMENT, "Pull out specific pages or split every page.", supportsBatch = false),
    PDF_ROTATE("Rotate PDF", "Rotate", FileCategory.DOCUMENT, "Fix sideways or upside-down PDF pages."),
    PDF_TO_IMAGES("PDF to Images", "To Images", FileCategory.DOCUMENT, "Save PDF pages as sharp photos.", supportsBatch = false),
    PDF_SECURITY("Lock / Unlock PDF", "Security", FileCategory.DOCUMENT, "Add or remove a password on a PDF.", supportsBatch = false),
    TEXT_UTILITY("Text / JSON Utility", "Text", FileCategory.DOCUMENT, "Tidy text or JSON files, or save text as PDF."),

    // Archives & Utilities
    ARCHIVE_CREATE("Create Archive", "Archive", FileCategory.ARCHIVE, "Pack multiple files into one ZIP or archive.", supportsBatch = true),
    ARCHIVE_EXTRACT("Extract Archive", "Extract", FileCategory.ARCHIVE, "Unpack ZIP, TAR, GZ, BZ2, XZ, and 7z safely.", supportsBatch = false),
    CHECKSUM_HASH("Verify / Inspect", "Verify", FileCategory.ARCHIVE, "Check file fingerprint and details.")
}

@Serializable
enum class OutputFormat(
    val ext: String,
    val label: String,
    val mime: String,
    val usesFfmpeg: Boolean = false,
    val simpleLabel: String = ext.uppercase()
) {
    // Images
    JPG("jpg", "JPG", "image/jpeg", simpleLabel = "JPG"),
    PNG("png", "PNG", "image/png", simpleLabel = "PNG"),
    WEBP("webp", "WebP", "image/webp", simpleLabel = "WebP"),
    WEBP_LOSSLESS("webp", "WebP · Lossless", "image/webp", simpleLabel = "WebP Lossless"),
    AVIF("avif", "AVIF · Next-Gen", "image/avif", usesFfmpeg = true, simpleLabel = "AVIF"),
    BMP("bmp", "BMP · Uncompressed", "image/bmp", simpleLabel = "BMP"),
    TIFF("tiff", "TIFF · Lossless", "image/tiff", usesFfmpeg = true, simpleLabel = "TIFF"),
    ICO("ico", "ICO · Icon", "image/x-icon", simpleLabel = "ICO"),
    TGA("tga", "TGA · Targa", "image/x-tga", simpleLabel = "TGA"),
    PPM("ppm", "PPM · Netpbm", "image/x-portable-pixmap", simpleLabel = "PPM"),
    // Video
    MP4_H264("mp4", "MP4 · H.264", "video/mp4", usesFfmpeg = false, simpleLabel = "MP4"),
    MP4_HEVC("mp4", "MP4 · HEVC", "video/mp4", usesFfmpeg = false, simpleLabel = "MP4 (Smaller)"),
    MKV("mkv", "MKV · FFmpeg", "video/x-matroska", usesFfmpeg = true, simpleLabel = "MKV"),
    WEBM("webm", "WebM · VP9/VP8", "video/webm", usesFfmpeg = true, simpleLabel = "WebM"),
    GIF("gif", "GIF · Animated", "image/gif", usesFfmpeg = true, simpleLabel = "GIF"),
    // Audio
    M4A("m4a", "M4A · AAC", "audio/mp4", usesFfmpeg = false, simpleLabel = "M4A"),
    MP3("mp3", "MP3 · LAME", "audio/mpeg", usesFfmpeg = true, simpleLabel = "MP3"),
    FLAC("flac", "FLAC · Lossless", "audio/flac", usesFfmpeg = true, simpleLabel = "FLAC"),
    OGG("ogg", "OGG · Vorbis", "audio/ogg", usesFfmpeg = true, simpleLabel = "OGG"),
    OPUS("opus", "Opus · WebM/Ogg", "audio/ogg", usesFfmpeg = true, simpleLabel = "Opus"),
    WAV("wav", "WAV · PCM", "audio/wav", usesFfmpeg = true, simpleLabel = "WAV"),
    // Documents
    PDF("pdf", "PDF", "application/pdf", simpleLabel = "PDF"),
    TXT("txt", "TXT · UTF-8", "text/plain", simpleLabel = "Text"),
    JSON("json", "JSON", "application/json", simpleLabel = "JSON"),
    // Archives
    ZIP("zip", "ZIP", "application/zip", simpleLabel = "ZIP"),
    TAR_GZ("tar.gz", "TAR.GZ", "application/gzip", simpleLabel = "TAR.GZ"),
    TAR_XZ("tar.xz", "TAR.XZ", "application/x-xz", simpleLabel = "TAR.XZ"),
    HASH("txt", "Hash Report", "text/plain", simpleLabel = "Report")
}

@Immutable
@Serializable
data class InputFileInfo(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val detectedExt: String,
    val category: FileCategory,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val pageCount: Int = 0,
    val archiveEntries: Int = 0,
    val bitrateBps: Long = 0L,
    val frameRate: Float = 0f,
    val codecHint: String = "",
    val isPasswordProtected: Boolean = false,
    val isCorrupt: Boolean = false,
    val isUnsupported: Boolean = false,
    val magicDescription: String = ""
)

@Immutable
@Serializable
data class AdvancedOptions(
    val customQuality: Int? = null,          // 10..100 for image / CRF-like
    val maxWidthOrEdge: Int? = null,         // px for image/video
    val videoFps: Int? = null,               // 15/24/30/60
    val videoBitrateKbps: Int? = null,
    val audioBitrateKbps: Int? = null,
    val cropRatio: String = "Original",      // Original, 1:1, 4:5, 16:9
    val rotateDegrees: Int = 0,              // 0, 90, 180, 270
    val flipHorizontal: Boolean = false,
    val stripMetadata: Boolean = true,
    val muteAudio: Boolean = false,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val frameGrabMs: Long = 0L,
    val gifFps: Int = 12,
    val gifWidth: Int = 480,
    val pageRange: String = "",              // e.g. "1-3,5"
    val splitEveryPage: Boolean = false,
    val pdfDpi: Int = 150,
    val pdfDownsample: Boolean = false,
    val protectPdf: Boolean = false,         // false = unlock, true = lock
    val textAction: String = "Format",       // Format, Minify, Clean UTF-8, To PDF
    val hashAlgorithm: String = "SHA-256",   // SHA-256, SHA-1, MD5
    val renamePrefix: String = "",
    val targetSizeKb: Long = 500L
)

@Immutable
@Serializable
data class TaskConfig(
    val toolId: ToolId,
    val preset: SmartPreset = SmartPreset.BALANCED,
    val outputFormat: OutputFormat,
    val advanced: AdvancedOptions = AdvancedOptions(),
    val saveLabel: String = ""
)

@Immutable
@Serializable
data class EstimateResult(
    val estimatedBytes: Long,
    val deltaPercent: Int,           // negative means smaller
    val estimatedSeconds: Int,
    val summary: String,
    val engineBadge: String,         // "HW Media3", "FFmpeg LGPL", "PDFBox", "Stream"
    val isLowStorage: Boolean = false,
    val availableBytes: Long = 0L
)

@Serializable
enum class JobStatus {
    QUEUED,
    RUNNING,
    PAUSED,
    COMPLETED,
    PARTIAL_FAILURE,
    CANCELLED,
    FAILED,
    OUTPUT_LARGER
}

@Serializable
enum class UiErrorKind {
    NONE,
    UNSUPPORTED,
    CORRUPT,
    PASSWORD_REQUIRED,
    LOW_STORAGE,
    PARTIAL_BATCH,
    CANCELLED,
    OUTPUT_LARGER,
    GENERIC
}

@Immutable
@Serializable
data class OutputItem(
    val filePath: String,
    val contentUri: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val originalSizeBytes: Long,
    val originalUri: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val extraSummary: String = "",
    val previewBeforePath: String = "",
    val previewAfterPath: String = ""
)

@Immutable
@Serializable
data class BatchFailureItem(
    val uriString: String,
    val displayName: String,
    val reason: String,
    val nextStep: String
)

@Immutable
@Serializable
data class JobRecord(
    val id: String,
    val createdAtMs: Long,
    val finishedAtMs: Long = 0L,
    val title: String,
    val toolId: ToolId,
    val category: FileCategory,
    val preset: SmartPreset,
    val outputFormat: OutputFormat,
    val configJson: String,
    val inputUris: List<String>,
    val inputNames: List<String>,
    val totalInputBytes: Long,
    val totalOutputBytes: Long = 0L,
    val status: JobStatus = JobStatus.QUEUED,
    val progress: Float = 0f,
    val etaSeconds: Int = 0,
    val engineLabel: String = "",
    val statusMessage: String = "",
    val errorKind: UiErrorKind = UiErrorKind.NONE,
    val errorNextStep: String = "",
    val outputs: List<OutputItem> = emptyList(),
    val failedItems: List<BatchFailureItem> = emptyList(),
    val isHardwareAccelerated: Boolean = false
)

@Immutable
@Serializable
data class SavedPreset(
    val id: String,
    val name: String,
    val toolId: ToolId,
    val preset: SmartPreset,
    val outputFormat: OutputFormat,
    val advanced: AdvancedOptions
)

@Immutable
@Serializable
data class CodecCapabilities(
    val hasHwH264: Boolean,
    val hasHwHevc: Boolean,
    val hasHwVp9: Boolean,
    val hasHwAac: Boolean,
    val hasSwOpus: Boolean,
    val ffmpegAvailable: Boolean,
    val ffmpegSummary: String,
    val encoderDetails: List<String>
)

@Immutable
@Serializable
data class DeviceStatus(
    val availableRamMb: Long,
    val totalRamMb: Long,
    val isLowRamDevice: Boolean,
    val thermalStatusLabel: String,
    val isThermallyThrottled: Boolean,
    val maxHeavyConcurrency: Int,
    val freeStorageBytes: Long
)
