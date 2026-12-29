package com.a2z.studio.engine

import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.ToolId
import java.util.Locale

/**
 * Plain-English copy for every supported tool while keeping technical names as secondary
 * descriptions and searchable aliases.
 */
data class HumanToolCopy(
    val title: String,
    val subtitle: String,
    val actionTitle: String = title,
    val pastTenseTitle: String
)

object HumanLabels {
    fun forTool(toolId: ToolId): HumanToolCopy = when (toolId) {
        ToolId.IMAGE_COMPRESS -> HumanToolCopy(
            title = "Make image smaller",
            subtitle = "Compress image",
            pastTenseTitle = "Compressed image"
        )
        ToolId.IMAGE_CONVERT -> HumanToolCopy(
            title = "Change image format",
            subtitle = "JPG, PNG, WebP, AVIF & more",
            pastTenseTitle = "Changed image format"
        )
        ToolId.IMAGE_RESIZE -> HumanToolCopy(
            title = "Resize or crop",
            subtitle = "Adjust dimensions or framing",
            pastTenseTitle = "Resized image"
        )
        ToolId.IMAGE_TRANSFORM -> HumanToolCopy(
            title = "Rotate or clean details",
            subtitle = "Fix orientation & remove location info",
            pastTenseTitle = "Updated image"
        )
        ToolId.IMAGES_TO_PDF -> HumanToolCopy(
            title = "Create a PDF",
            subtitle = "Turn photos into a PDF",
            pastTenseTitle = "Created PDF"
        )
        ToolId.VIDEO_COMPRESS -> HumanToolCopy(
            title = "Make video smaller",
            subtitle = "Compress video",
            pastTenseTitle = "Compressed video"
        )
        ToolId.VIDEO_CONVERT -> HumanToolCopy(
            title = "Change video format",
            subtitle = "MP4, MOV, MKV, WebM & more",
            pastTenseTitle = "Changed video format"
        )
        ToolId.VIDEO_TRIM -> HumanToolCopy(
            title = "Trim or remove sound",
            subtitle = "Shorten clip or mute audio",
            pastTenseTitle = "Trimmed video"
        )
        ToolId.VIDEO_EXTRACT_AUDIO -> HumanToolCopy(
            title = "Save audio from video",
            subtitle = "Extract MP3, M4A & more",
            pastTenseTitle = "Saved audio"
        )
        ToolId.VIDEO_TO_GIF -> HumanToolCopy(
            title = "Turn into a GIF",
            subtitle = "Video to animated GIF",
            pastTenseTitle = "Created GIF"
        )
        ToolId.VIDEO_FRAME_GRAB -> HumanToolCopy(
            title = "Save a photo frame",
            subtitle = "Capture one still image",
            pastTenseTitle = "Saved video frame"
        )
        ToolId.AUDIO_COMPRESS -> HumanToolCopy(
            title = "Make audio smaller",
            subtitle = "Compress audio",
            pastTenseTitle = "Compressed audio"
        )
        ToolId.AUDIO_CONVERT -> HumanToolCopy(
            title = "Change audio format",
            subtitle = "MP3, M4A, FLAC, WAV & more",
            pastTenseTitle = "Changed audio format"
        )
        ToolId.AUDIO_TRIM -> HumanToolCopy(
            title = "Trim audio",
            subtitle = "Keep the part you need",
            pastTenseTitle = "Trimmed audio"
        )
        ToolId.PDF_COMPRESS -> HumanToolCopy(
            title = "Reduce PDF size",
            subtitle = "Compress PDF",
            pastTenseTitle = "Compressed PDF"
        )
        ToolId.PDF_MERGE -> HumanToolCopy(
            title = "Combine PDF files",
            subtitle = "Merge PDFs into one",
            pastTenseTitle = "Combined PDFs"
        )
        ToolId.PDF_SPLIT -> HumanToolCopy(
            title = "Split or extract pages",
            subtitle = "Separate PDF pages",
            pastTenseTitle = "Split PDF"
        )
        ToolId.PDF_ROTATE -> HumanToolCopy(
            title = "Rotate PDF pages",
            subtitle = "Fix sideways pages",
            pastTenseTitle = "Rotated PDF"
        )
        ToolId.PDF_TO_IMAGES -> HumanToolCopy(
            title = "Convert PDF to images",
            subtitle = "Save pages as photos",
            pastTenseTitle = "Exported PDF pages"
        )
        ToolId.PDF_SECURITY -> HumanToolCopy(
            title = "Lock or unlock PDF",
            subtitle = "Add or remove a password",
            pastTenseTitle = "Updated PDF security"
        )
        ToolId.TEXT_UTILITY -> HumanToolCopy(
            title = "Convert text or data",
            subtitle = "JSON, CSV, TXT or save as PDF",
            pastTenseTitle = "Converted document"
        )
        ToolId.ARCHIVE_CREATE -> HumanToolCopy(
            title = "Pack files into a ZIP",
            subtitle = "Create ZIP, 7z, TAR & more",
            pastTenseTitle = "Packed archive"
        )
        ToolId.ARCHIVE_EXTRACT -> HumanToolCopy(
            title = "Extract files",
            subtitle = "Unzip ZIP, 7z, TAR & more",
            pastTenseTitle = "Extracted files"
        )
        ToolId.CHECKSUM_HASH -> HumanToolCopy(
            title = "Check file details",
            subtitle = "Verify fingerprint (hash)",
            pastTenseTitle = "Verified file"
        )
    }

    fun relativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return ""
        val diff = (nowMs - timestampMs).coerceAtLeast(0L)
        val min = diff / 60_000L
        val hr = diff / 3_600_000L
        val day = diff / 86_400_000L
        return when {
            min < 1L -> "Just now"
            min < 60L -> "${min}m ago"
            hr < 24L -> "${hr}h ago"
            day == 1L -> "Yesterday"
            day < 7L -> "${day}d ago"
            else -> java.text.SimpleDateFormat("MMM d", Locale.US).format(java.util.Date(timestampMs))
        }
    }

    fun presetLabel(preset: com.a2z.studio.model.SmartPreset): String = when (preset) {
        com.a2z.studio.model.SmartPreset.SMALLEST -> "Smaller file"
        com.a2z.studio.model.SmartPreset.BALANCED -> "Balanced"
        com.a2z.studio.model.SmartPreset.BEST_QUALITY -> "Higher quality"
        com.a2z.studio.model.SmartPreset.TARGET_SIZE -> "Custom size"
    }

    fun presetSubtitle(preset: com.a2z.studio.model.SmartPreset): String = when (preset) {
        com.a2z.studio.model.SmartPreset.SMALLEST -> "Saves the most space"
        com.a2z.studio.model.SmartPreset.BALANCED -> "Recommended mix"
        com.a2z.studio.model.SmartPreset.BEST_QUALITY -> "Looks nearly identical"
        com.a2z.studio.model.SmartPreset.TARGET_SIZE -> "Set an exact KB limit"
    }

    fun dateBucket(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return "Earlier"
        val dayMs = 86_400_000L
        val calNow = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val startOfToday = calNow.timeInMillis
        return when {
            timestampMs >= startOfToday -> "Today"
            timestampMs >= startOfToday - dayMs -> "Yesterday"
            timestampMs >= startOfToday - 6L * dayMs -> "This week"
            else -> "Earlier"
        }
    }

    /** Formats a short human-readable summary of a selected file's key attributes. */
    fun fileMetadataLine(file: InputFileInfo): String {
        val parts = mutableListOf<String>()
        if (file.sizeBytes > 0L) parts += Formatters.bytes(file.sizeBytes)
        if (file.detectedExt.isNotBlank()) parts += file.detectedExt.uppercase(Locale.US)
        if (file.width > 0 && file.height > 0) parts += "${file.width}\u00D7${file.height}"
        if (file.durationMs > 0L) parts += Formatters.duration(file.durationMs)
        if (file.pageCount > 0) parts += if (file.pageCount == 1) "1 page" else "${file.pageCount} pages"
        if (file.archiveEntries > 0) parts += if (file.archiveEntries == 1) "1 item" else "${file.archiveEntries} items"
        return parts.joinToString(" \u00B7 ").ifBlank { file.category.label }
    }
}

data class RecommendedAction(
    val toolId: ToolId,
    val title: String,
    val subtitle: String,
    val suggestedFormat: OutputFormat? = null,
    val isPrimary: Boolean = false
)

data class FileRecommendationResult(
    val headline: String,
    val subtitle: String,
    val badge: String,
    val isUnsupported: Boolean = false,
    val isCorrupt: Boolean = false,
    val isPasswordProtected: Boolean = false,
    val isMixedBatch: Boolean = false,
    val warningTitle: String? = null,
    val warningMessage: String? = null,
    val nextStep: String? = null,
    val primaryActions: List<RecommendedAction> = emptyList(),
    val moreActions: List<RecommendedAction> = emptyList()
)

/**
 * Pure-Kotlin context-aware action resolver.
 * Maps inspected single or multiple files strictly to real, supported A2Z Studio actions.
 */
object ContextualActionResolver {
    private val extractableArchiveExts = setOf(
        "zip", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "7z",
        "tar.gz", "tar.bz2", "tar.xz", "jar"
    )
    private val textDocExts = setOf("txt", "json", "csv", "tsv", "xml", "html", "htm", "md", "log")

    fun resolve(files: List<InputFileInfo>): FileRecommendationResult {
        if (files.isEmpty()) {
            return FileRecommendationResult(
                headline = "Choose a file",
                subtitle = "We'll find the right tools for it.",
                badge = ""
            )
        }

        if (files.size == 1) return resolveSingle(files.first())
        return resolveMultiple(files)
    }

    private fun resolveSingle(file: InputFileInfo): FileRecommendationResult {
        val ext = file.detectedExt.lowercase(Locale.US)
        val meta = HumanLabels.fileMetadataLine(file)

        if (file.isCorrupt) {
            return FileRecommendationResult(
                headline = file.displayName,
                subtitle = meta,
                badge = "Unreadable",
                isCorrupt = true,
                warningTitle = "This file could not be read",
                warningMessage = "It looks empty, damaged, or temporarily unavailable. Your original file is untouched.",
                nextStep = "Try choosing another copy, or check the file details below.",
                primaryActions = listOf(
                    RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Inspect size and fingerprint")
                )
            )
        }

        if (file.isPasswordProtected) {
            val isPdf = file.category == FileCategory.DOCUMENT && ext == "pdf"
            return FileRecommendationResult(
                headline = file.displayName,
                subtitle = meta,
                badge = "Locked",
                isPasswordProtected = true,
                warningTitle = "Password needed",
                warningMessage = "This file is protected with a password. Your original file stays safe and untouched.",
                nextStep = if (isPdf) "Open Lock or unlock PDF to enter the password in memory only." else "Choose Extract files and enter the password when prompted.",
                primaryActions = if (isPdf) {
                    listOf(
                        RecommendedAction(ToolId.PDF_SECURITY, "Unlock PDF", "Remove password protection", isPrimary = true),
                        RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Keep as a zipped copy")
                    )
                } else {
                    listOf(
                        RecommendedAction(ToolId.ARCHIVE_EXTRACT, "Extract files", "Unpack with password", isPrimary = true),
                        RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Verify fingerprint")
                    )
                }
            )
        }

        return when (file.category) {
            FileCategory.IMAGE -> FileRecommendationResult(
                headline = file.displayName,
                subtitle = meta,
                badge = "Image",
                primaryActions = listOf(
                    RecommendedAction(ToolId.IMAGE_COMPRESS, "Make image smaller", "Compress image", isPrimary = true),
                    RecommendedAction(ToolId.IMAGE_CONVERT, "Change format", "JPG, PNG, WebP, AVIF & more"),
                    RecommendedAction(ToolId.IMAGE_RESIZE, "Resize or crop", "Adjust image dimensions"),
                    RecommendedAction(ToolId.IMAGES_TO_PDF, "Create a PDF", "Save photo as a PDF")
                ),
                moreActions = listOf(
                    RecommendedAction(ToolId.IMAGE_TRANSFORM, "Rotate or clean details", "Fix rotation & remove location info"),
                    RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Create a compressed archive"),
                    RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Verify fingerprint")
                )
            )

            FileCategory.VIDEO -> FileRecommendationResult(
                headline = file.displayName,
                subtitle = meta,
                badge = "Video",
                primaryActions = listOf(
                    RecommendedAction(ToolId.VIDEO_COMPRESS, "Make video smaller", "Compress video", isPrimary = true),
                    RecommendedAction(ToolId.VIDEO_EXTRACT_AUDIO, "Save audio from video", "Extract MP3, M4A & more"),
                    RecommendedAction(ToolId.VIDEO_CONVERT, "Change video format", "MP4, MOV, MKV, WebM & more"),
                    RecommendedAction(ToolId.VIDEO_TRIM, "Trim or remove sound", "Shorten clip or mute audio")
                ),
                moreActions = listOf(
                    RecommendedAction(ToolId.VIDEO_TO_GIF, "Turn into a GIF", "Create an animated clip"),
                    RecommendedAction(ToolId.VIDEO_FRAME_GRAB, "Save a photo frame", "Grab a still image"),
                    RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Create a compressed archive"),
                    RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Verify fingerprint")
                )
            )

            FileCategory.AUDIO -> FileRecommendationResult(
                headline = file.displayName,
                subtitle = meta,
                badge = "Audio",
                primaryActions = listOf(
                    RecommendedAction(ToolId.AUDIO_CONVERT, "Change audio format", "MP3, M4A, FLAC, WAV & more", isPrimary = true),
                    RecommendedAction(ToolId.AUDIO_COMPRESS, "Make audio smaller", "Compress audio"),
                    RecommendedAction(ToolId.AUDIO_TRIM, "Trim audio", "Keep only the part you need")
                ),
                moreActions = listOf(
                    RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Create a compressed archive"),
                    RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Verify fingerprint")
                )
            )

            FileCategory.DOCUMENT -> {
                if (ext == "pdf") {
                    FileRecommendationResult(
                        headline = file.displayName,
                        subtitle = meta,
                        badge = "PDF",
                        primaryActions = listOf(
                            RecommendedAction(ToolId.PDF_COMPRESS, "Reduce file size", "Compress PDF", isPrimary = true),
                            RecommendedAction(ToolId.PDF_SPLIT, "Split or extract pages", "Pull out specific pages"),
                            RecommendedAction(ToolId.PDF_TO_IMAGES, "Convert PDF to images", "Save pages as photos"),
                            RecommendedAction(ToolId.PDF_SECURITY, "Lock or unlock PDF", "Add or remove a password")
                        ),
                        moreActions = listOf(
                            RecommendedAction(ToolId.PDF_ROTATE, "Rotate PDF pages", "Fix sideways pages"),
                            RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Create a compressed archive"),
                            RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Verify fingerprint")
                        )
                    )
                } else if (ext in textDocExts || file.mimeType.startsWith("text/")) {
                    FileRecommendationResult(
                        headline = file.displayName,
                        subtitle = meta,
                        badge = ext.uppercase(Locale.US).ifBlank { "Text" },
                        primaryActions = listOf(
                            RecommendedAction(ToolId.TEXT_UTILITY, "Convert to PDF or format", "TXT, JSON, CSV, HTML, MD & PDF", isPrimary = true),
                            RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Create a compressed archive"),
                            RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Verify fingerprint")
                        )
                    )
                } else {
                    unsupportedFallback(file, meta)
                }
            }

            FileCategory.ARCHIVE -> {
                if (ext in extractableArchiveExts) {
                    FileRecommendationResult(
                        headline = file.displayName,
                        subtitle = meta,
                        badge = ext.uppercase(Locale.US),
                        primaryActions = listOf(
                            RecommendedAction(ToolId.ARCHIVE_EXTRACT, "Extract files", "Unpack contents safely", isPrimary = true),
                            RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into another format", "ZIP, 7z, TAR & more"),
                            RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Verify fingerprint")
                        )
                    )
                } else {
                    unsupportedFallback(file, meta)
                }
            }
        }
    }

    private fun unsupportedFallback(file: InputFileInfo, meta: String): FileRecommendationResult {
        val extLabel = file.detectedExt.uppercase(Locale.US).ifBlank { "This" }
        return FileRecommendationResult(
            headline = file.displayName,
            subtitle = meta,
            badge = "Unsupported",
            isUnsupported = true,
            warningTitle = "$extLabel files aren't editable yet",
            warningMessage = "A2Z Studio can't convert or edit this format directly. Your original file is completely safe and untouched.",
            nextStep = "You can still pack it into a ZIP archive, verify its fingerprint, or choose a different file.",
            primaryActions = listOf(
                RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Create a compressed archive", isPrimary = true),
                RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Inspect size and fingerprint")
            )
        )
    }

    private fun resolveMultiple(files: List<InputFileInfo>): FileRecommendationResult {
        val totalBytes = files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val sizeLine = if (totalBytes > 0L) "${files.size} files \u00B7 ${Formatters.bytes(totalBytes)}" else "${files.size} files selected"
        val categories = files.map { it.category }.toSet()
        val hasCorrupt = files.any { it.isCorrupt }

        if (categories.size > 1) {
            return FileRecommendationResult(
                headline = "${files.size} mixed files",
                subtitle = "$sizeLine \u00B7 ${categories.joinToString(", ") { it.plural }}",
                badge = "Batch",
                isMixedBatch = true,
                warningTitle = if (hasCorrupt) "One or more files couldn't be read" else null,
                warningMessage = if (hasCorrupt) "Some files may be skipped during processing. Originals stay untouched." else "These files are different types, so packing or checking them together works best.",
                nextStep = "To compress or convert together, choose files of the same type.",
                primaryActions = listOf(
                    RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack all into a ZIP", "Combine into one archive", isPrimary = true),
                    RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Verify fingerprints for all")
                )
            )
        }

        return when (categories.first()) {
            FileCategory.IMAGE -> FileRecommendationResult(
                headline = "${files.size} images selected",
                subtitle = sizeLine,
                badge = "Batch",
                primaryActions = listOf(
                    RecommendedAction(ToolId.IMAGE_COMPRESS, "Make all images smaller", "Compress ${files.size} images", isPrimary = true),
                    RecommendedAction(ToolId.IMAGES_TO_PDF, "Combine into one PDF", "Turn all photos into a PDF"),
                    RecommendedAction(ToolId.IMAGE_CONVERT, "Change format for all", "JPG, PNG, WebP, AVIF & more"),
                    RecommendedAction(ToolId.IMAGE_RESIZE, "Resize all images", "Apply matching size")
                ),
                moreActions = listOf(
                    RecommendedAction(ToolId.IMAGE_TRANSFORM, "Rotate or clean all", "Remove location details"),
                    RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Create one archive")
                )
            )

            FileCategory.DOCUMENT -> {
                val allPdf = files.all { it.detectedExt.equals("pdf", ignoreCase = true) }
                if (allPdf) {
                    FileRecommendationResult(
                        headline = "${files.size} PDFs selected",
                        subtitle = sizeLine,
                        badge = "Batch",
                        primaryActions = listOf(
                            RecommendedAction(ToolId.PDF_MERGE, "Combine selected PDFs", "Merge into one PDF file", isPrimary = true),
                            RecommendedAction(ToolId.PDF_COMPRESS, "Reduce PDF sizes", "Compress each PDF"),
                            RecommendedAction(ToolId.PDF_ROTATE, "Rotate PDF pages", "Fix orientation across files"),
                            RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Create one archive")
                        )
                    )
                } else {
                    FileRecommendationResult(
                        headline = "${files.size} documents selected",
                        subtitle = sizeLine,
                        badge = "Batch",
                        primaryActions = listOf(
                            RecommendedAction(ToolId.TEXT_UTILITY, "Convert all documents", "Format or save as PDF", isPrimary = true),
                            RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Create one archive"),
                            RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Verify fingerprints")
                        )
                    )
                }
            }

            FileCategory.VIDEO -> FileRecommendationResult(
                headline = "${files.size} videos selected",
                subtitle = sizeLine,
                badge = "Batch",
                primaryActions = listOf(
                    RecommendedAction(ToolId.VIDEO_COMPRESS, "Make all videos smaller", "Compress ${files.size} clips", isPrimary = true),
                    RecommendedAction(ToolId.VIDEO_EXTRACT_AUDIO, "Save audio from all", "Extract soundtracks"),
                    RecommendedAction(ToolId.VIDEO_CONVERT, "Change video format", "MP4, MOV, MKV, WebM & more"),
                    RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Create one archive")
                )
            )

            FileCategory.AUDIO -> FileRecommendationResult(
                headline = "${files.size} audio files selected",
                subtitle = sizeLine,
                badge = "Batch",
                primaryActions = listOf(
                    RecommendedAction(ToolId.AUDIO_CONVERT, "Change format for all", "MP3, M4A, FLAC & more", isPrimary = true),
                    RecommendedAction(ToolId.AUDIO_COMPRESS, "Make all audio smaller", "Compress ${files.size} clips"),
                    RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack into a ZIP", "Create one archive")
                )
            )

            FileCategory.ARCHIVE -> FileRecommendationResult(
                headline = "${files.size} files selected",
                subtitle = sizeLine,
                badge = "Batch",
                primaryActions = listOf(
                    RecommendedAction(ToolId.ARCHIVE_CREATE, "Pack all into a ZIP", "Create ZIP, 7z, TAR & more", isPrimary = true),
                    RecommendedAction(ToolId.CHECKSUM_HASH, "Check file details", "Verify fingerprints")
                )
            )
        }
    }
}
