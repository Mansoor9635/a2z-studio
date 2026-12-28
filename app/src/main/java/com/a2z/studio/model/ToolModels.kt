package com.a2z.studio.model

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
    TARGET_SIZE("Target Size", "Hit exact MB limit")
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
    IMAGE_COMPRESS("Compress Image", "Compress", FileCategory.IMAGE, "Shrink JPG, PNG, WebP, or HEIC while keeping crisp detail."),
    IMAGE_CONVERT("Convert Image", "Convert", FileCategory.IMAGE, "Switch between JPG, PNG, and WebP (lossy or lossless)."),
    IMAGE_RESIZE("Resize / Crop", "Resize", FileCategory.IMAGE, "Scale by max edge, percentage, or square/16:9 crop."),
    IMAGE_TRANSFORM("Rotate & Strip EXIF", "Rotate", FileCategory.IMAGE, "Rotate/flip pixels and remove GPS or camera metadata."),
    IMAGES_TO_PDF("Images to PDF", "To PDF", FileCategory.IMAGE, "Combine photos into a single clean PDF document.", supportsBatch = true),

    // Video
    VIDEO_COMPRESS("Compress Video", "Compress", FileCategory.VIDEO, "HW-accelerated MP4 compression with live size estimate."),
    VIDEO_CONVERT("Convert Video", "Convert", FileCategory.VIDEO, "Convert to MP4 (H.264/HEVC), MKV, or WebM."),
    VIDEO_TRIM("Trim / Mute Video", "Trim", FileCategory.VIDEO, "Cut start/end range and optionally remove audio.", supportsBatch = false),
    VIDEO_EXTRACT_AUDIO("Extract Audio", "Audio", FileCategory.VIDEO, "Pull M4A, MP3, FLAC, OGG, or Opus from any video."),
    VIDEO_TO_GIF("Video to GIF", "To GIF", FileCategory.VIDEO, "Create palette-tuned animated GIFs via FFmpeg.", supportsBatch = false),
    VIDEO_FRAME_GRAB("Grab Frame", "Frame", FileCategory.VIDEO, "Export a sharp PNG or JPG frame at any timestamp.", supportsBatch = false),

    // Audio
    AUDIO_COMPRESS("Compress Audio", "Compress", FileCategory.AUDIO, "Reduce bitrate cleanly across MP3, M4A, OGG, and Opus."),
    AUDIO_CONVERT("Convert Audio", "Convert", FileCategory.AUDIO, "Convert MP3, M4A, FLAC, OGG, Opus, and WAV via FFmpeg."),
    AUDIO_TRIM("Trim Audio", "Trim", FileCategory.AUDIO, "Cut start/end timestamps with clean fade options.", supportsBatch = false),

    // Documents
    PDF_COMPRESS("Compress PDF", "Compress", FileCategory.DOCUMENT, "Deflate PDF streams losslessly or downsample heavy pages."),
    PDF_MERGE("PDF Merge", "Merge", FileCategory.DOCUMENT, "Combine multiple PDFs losslessly without rasterizing text.", supportsBatch = true, requiresMultiple = true),
    PDF_SPLIT("Split / Extract PDF", "Split", FileCategory.DOCUMENT, "Extract page ranges or split every page into separate PDFs.", supportsBatch = false),
    PDF_ROTATE("Rotate / Reorder PDF", "Rotate", FileCategory.DOCUMENT, "Rotate pages 90/180/270 degrees or strip PDF metadata."),
    PDF_TO_IMAGES("PDF to Images", "To Images", FileCategory.DOCUMENT, "Render PDF pages to PNG, JPG, or WebP at chosen DPI.", supportsBatch = false),
    PDF_SECURITY("Lock / Unlock PDF", "Security", FileCategory.DOCUMENT, "Remove password protection or encrypt a PDF in memory.", supportsBatch = false),
    TEXT_UTILITY("Text / JSON Utility", "Text", FileCategory.DOCUMENT, "Format/minify JSON, clean UTF-8 lines, or export TXT to PDF."),

    // Archives & Utilities
    ARCHIVE_CREATE("Create Archive", "Archive", FileCategory.ARCHIVE, "Bundle files into ZIP, TAR.GZ, or TAR.XZ safely.", supportsBatch = true),
    ARCHIVE_EXTRACT("Extract Archive", "Extract", FileCategory.ARCHIVE, "Unpack ZIP, TAR, GZ, BZ2, XZ, and 7z with Zip Slip guard.", supportsBatch = false),
    CHECKSUM_HASH("Checksum / Inspect", "Checksum", FileCategory.ARCHIVE, "Compute SHA-256, SHA-1, or MD5 and inspect file metadata.")
}

@Serializable
enum class OutputFormat(val ext: String, val label: String, val mime: String, val usesFfmpeg: Boolean = false) {
    // Images
    JPG("jpg", "JPG", "image/jpeg"),
    PNG("png", "PNG", "image/png"),
    WEBP("webp", "WebP", "image/webp"),
    // Video
    MP4_H264("mp4", "MP4 · H.264", "video/mp4", usesFfmpeg = false),
    MP4_HEVC("mp4", "MP4 · HEVC", "video/mp4", usesFfmpeg = false),
    MKV("mkv", "MKV · FFmpeg", "video/x-matroska", usesFfmpeg = true),
    WEBM("webm", "WebM · VP9/VP8", "video/webm", usesFfmpeg = true),
    GIF("gif", "GIF · Animated", "image/gif", usesFfmpeg = true),
    // Audio
    M4A("m4a", "M4A · AAC", "audio/mp4", usesFfmpeg = false),
    MP3("mp3", "MP3 · LAME", "audio/mpeg", usesFfmpeg = true),
    FLAC("flac", "FLAC · Lossless", "audio/flac", usesFfmpeg = true),
    OGG("ogg", "OGG · Vorbis", "audio/ogg", usesFfmpeg = true),
    OPUS("opus", "Opus · WebM/Ogg", "audio/ogg", usesFfmpeg = true),
    WAV("wav", "WAV · PCM", "audio/wav", usesFfmpeg = true),
    // Documents
    PDF("pdf", "PDF", "application/pdf"),
    TXT("txt", "TXT · UTF-8", "text/plain"),
    JSON("json", "JSON", "application/json"),
    // Archives
    ZIP("zip", "ZIP", "application/zip"),
    TAR_GZ("tar.gz", "TAR.GZ", "application/gzip"),
    TAR_XZ("tar.xz", "TAR.XZ", "application/x-xz"),
    HASH("txt", "Hash Report", "text/plain")
}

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
    val targetSizeMb: Double = 25.0
)

@Serializable
data class TaskConfig(
    val toolId: ToolId,
    val preset: SmartPreset = SmartPreset.BALANCED,
    val outputFormat: OutputFormat,
    val advanced: AdvancedOptions = AdvancedOptions(),
    val saveLabel: String = ""
)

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

@Serializable
data class BatchFailureItem(
    val uriString: String,
    val displayName: String,
    val reason: String,
    val nextStep: String
)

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

@Serializable
data class SavedPreset(
    val id: String,
    val name: String,
    val toolId: ToolId,
    val preset: SmartPreset,
    val outputFormat: OutputFormat,
    val advanced: AdvancedOptions
)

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
