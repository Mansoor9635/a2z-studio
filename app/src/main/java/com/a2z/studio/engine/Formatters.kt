package com.a2z.studio.engine

import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.ToolId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object Formatters {
    fun bytes(size: Long): String {
        val v = size.coerceAtLeast(0L).toDouble()
        return when {
            v >= 1_073_741_824.0 -> String.format(Locale.US, "%.2f GB", v / 1_073_741_824.0)
            v >= 1_048_576.0 -> String.format(Locale.US, "%.1f MB", v / 1_048_576.0)
            v >= 1024.0 -> String.format(Locale.US, "%.0f KB", v / 1024.0)
            else -> "${size.coerceAtLeast(0L)} B"
        }
    }

    fun deltaPercent(originalBytes: Long, outputBytes: Long): Int {
        if (originalBytes <= 0L) return 0
        return (((outputBytes - originalBytes).toDouble() / originalBytes.toDouble()) * 100.0).roundToInt()
    }

    fun deltaBadge(originalBytes: Long, outputBytes: Long): String {
        val pct = deltaPercent(originalBytes, outputBytes)
        return when {
            pct < 0 -> "\u2212${abs(pct)}%"
            pct > 0 -> "+$pct%"
            else -> "0%"
        }
    }

    fun savingsLine(originalBytes: Long, outputBytes: Long): String {
        val diff = originalBytes - outputBytes
        return if (diff >= 0L) "${bytes(diff)} saved" else "${bytes(abs(diff))} larger"
    }

    fun duration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun eta(seconds: Int): String = when {
        seconds <= 0 -> "Almost done"
        seconds < 60 -> "~${seconds}s"
        else -> {
            val m = seconds / 60
            val s = seconds % 60
            if (s == 0) "~${m}m" else "~${m}m ${s}s"
        }
    }

    fun kbWithHint(kb: Long): String {
        val safe = kb.coerceAtLeast(1L)
        val formatted = String.format(Locale.US, "%,d KB", safe)
        return if (safe >= 1024L) {
            "$formatted (${String.format(Locale.US, "%.1f MB", safe / 1024.0)})"
        } else formatted
    }

    fun baseNameWithoutExt(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0) name.substring(0, dot) else name
    }

    fun extensionOf(name: String): String {
        val lower = name.lowercase(Locale.US)
        return when {
            lower.endsWith(".tar.gz") -> "tar.gz"
            lower.endsWith(".tar.bz2") -> "tar.bz2"
            lower.endsWith(".tar.xz") -> "tar.xz"
            lower.contains('.') -> lower.substringAfterLast('.')
            else -> ""
        }
    }
}

object ToolCatalog {
    val all: List<ToolId> = ToolId.entries

    fun forCategory(category: FileCategory): List<ToolId> =
        all.filter { it.category == category }

    fun applicableTools(category: FileCategory, fileCount: Int): List<ToolId> = when (category) {
        FileCategory.IMAGE -> buildList {
            add(ToolId.IMAGE_COMPRESS)
            add(ToolId.IMAGE_CONVERT)
            add(ToolId.IMAGE_RESIZE)
            add(ToolId.IMAGE_TRANSFORM)
            add(ToolId.IMAGES_TO_PDF)
            add(ToolId.ARCHIVE_CREATE)
            add(ToolId.CHECKSUM_HASH)
        }
        FileCategory.VIDEO -> buildList {
            add(ToolId.VIDEO_COMPRESS)
            add(ToolId.VIDEO_CONVERT)
            if (fileCount == 1) add(ToolId.VIDEO_TRIM)
            add(ToolId.VIDEO_EXTRACT_AUDIO)
            if (fileCount == 1) {
                add(ToolId.VIDEO_TO_GIF)
                add(ToolId.VIDEO_FRAME_GRAB)
            }
            add(ToolId.ARCHIVE_CREATE)
            add(ToolId.CHECKSUM_HASH)
        }
        FileCategory.AUDIO -> buildList {
            add(ToolId.AUDIO_COMPRESS)
            add(ToolId.AUDIO_CONVERT)
            if (fileCount == 1) add(ToolId.AUDIO_TRIM)
            add(ToolId.ARCHIVE_CREATE)
            add(ToolId.CHECKSUM_HASH)
        }
        FileCategory.DOCUMENT -> buildList {
            add(ToolId.PDF_COMPRESS)
            if (fileCount > 1) add(ToolId.PDF_MERGE)
            if (fileCount == 1) {
                add(ToolId.PDF_SPLIT)
                add(ToolId.PDF_TO_IMAGES)
                add(ToolId.PDF_SECURITY)
            }
            add(ToolId.PDF_ROTATE)
            add(ToolId.TEXT_UTILITY)
            add(ToolId.ARCHIVE_CREATE)
            add(ToolId.CHECKSUM_HASH)
        }
        FileCategory.ARCHIVE -> buildList {
            if (fileCount == 1) add(ToolId.ARCHIVE_EXTRACT)
            add(ToolId.ARCHIVE_CREATE)
            add(ToolId.CHECKSUM_HASH)
        }
    }

    fun defaultToolFor(category: FileCategory, ext: String, fileCount: Int): ToolId = when (category) {
        FileCategory.IMAGE -> ToolId.IMAGE_COMPRESS
        FileCategory.VIDEO -> ToolId.VIDEO_COMPRESS
        FileCategory.AUDIO -> ToolId.AUDIO_COMPRESS
        FileCategory.DOCUMENT -> when {
            ext in setOf("txt", "json", "csv", "md") -> ToolId.TEXT_UTILITY
            fileCount > 1 && ext == "pdf" -> ToolId.PDF_MERGE
            else -> ToolId.PDF_COMPRESS
        }
        FileCategory.ARCHIVE -> if (fileCount == 1 && ext in setOf("zip", "tar", "gz", "tgz", "bz2", "xz", "7z")) {
            ToolId.ARCHIVE_EXTRACT
        } else {
            ToolId.ARCHIVE_CREATE
        }
    }

    fun formatsFor(toolId: ToolId): List<OutputFormat> = when (toolId) {
        ToolId.IMAGE_COMPRESS ->
            listOf(OutputFormat.WEBP, OutputFormat.JPG, OutputFormat.PNG, OutputFormat.AVIF)
        ToolId.IMAGE_CONVERT ->
            listOf(
                OutputFormat.WEBP, OutputFormat.WEBP_LOSSLESS, OutputFormat.JPG, OutputFormat.PNG,
                OutputFormat.AVIF, OutputFormat.BMP, OutputFormat.TIFF, OutputFormat.GIF,
                OutputFormat.ICO, OutputFormat.TGA, OutputFormat.PPM, OutputFormat.PGM,
                OutputFormat.PBM, OutputFormat.PCX, OutputFormat.QOI, OutputFormat.JP2,
                OutputFormat.SGI, OutputFormat.HDR
            )
        ToolId.IMAGE_RESIZE, ToolId.IMAGE_TRANSFORM ->
            listOf(OutputFormat.WEBP, OutputFormat.JPG, OutputFormat.PNG, OutputFormat.AVIF)
        ToolId.IMAGES_TO_PDF -> listOf(OutputFormat.PDF)
        ToolId.VIDEO_COMPRESS ->
            listOf(OutputFormat.MP4_H264, OutputFormat.MP4_HEVC, OutputFormat.WEBM, OutputFormat.MKV)
        ToolId.VIDEO_CONVERT ->
            listOf(
                OutputFormat.MP4_H264, OutputFormat.MP4_HEVC, OutputFormat.M4V, OutputFormat.MOV,
                OutputFormat.MKV, OutputFormat.WEBM, OutputFormat.AVI, OutputFormat.FLV,
                OutputFormat.THREE_GP, OutputFormat.WMV, OutputFormat.MPG, OutputFormat.TS,
                OutputFormat.OGV, OutputFormat.GIF
            )
        ToolId.VIDEO_TRIM -> listOf(OutputFormat.MP4_H264, OutputFormat.MOV, OutputFormat.MKV, OutputFormat.WEBM)
        ToolId.VIDEO_EXTRACT_AUDIO, ToolId.AUDIO_CONVERT ->
            listOf(
                OutputFormat.MP3, OutputFormat.M4A, OutputFormat.AAC, OutputFormat.FLAC,
                OutputFormat.ALAC, OutputFormat.OGG, OutputFormat.OPUS, OutputFormat.WAV,
                OutputFormat.AIFF, OutputFormat.AC3, OutputFormat.EAC3, OutputFormat.WMA,
                OutputFormat.MP2, OutputFormat.WV, OutputFormat.TTA, OutputFormat.AU,
                OutputFormat.CAF, OutputFormat.AMR, OutputFormat.SPX, OutputFormat.W64
            )
        ToolId.AUDIO_COMPRESS ->
            listOf(OutputFormat.M4A, OutputFormat.MP3, OutputFormat.OPUS, OutputFormat.OGG, OutputFormat.AAC, OutputFormat.AMR)
        ToolId.VIDEO_TO_GIF -> listOf(OutputFormat.GIF)
        ToolId.VIDEO_FRAME_GRAB ->
            listOf(OutputFormat.PNG, OutputFormat.JPG, OutputFormat.WEBP, OutputFormat.AVIF, OutputFormat.BMP, OutputFormat.TIFF)
        ToolId.AUDIO_TRIM ->
            listOf(OutputFormat.M4A, OutputFormat.MP3, OutputFormat.FLAC, OutputFormat.OGG, OutputFormat.OPUS, OutputFormat.WAV, OutputFormat.AIFF)
        ToolId.PDF_COMPRESS, ToolId.PDF_MERGE, ToolId.PDF_SPLIT, ToolId.PDF_ROTATE, ToolId.PDF_SECURITY ->
            listOf(OutputFormat.PDF)
        ToolId.PDF_TO_IMAGES ->
            listOf(OutputFormat.PNG, OutputFormat.JPG, OutputFormat.WEBP, OutputFormat.AVIF, OutputFormat.BMP, OutputFormat.TIFF)
        ToolId.TEXT_UTILITY ->
            listOf(
                OutputFormat.JSON, OutputFormat.TXT, OutputFormat.CSV, OutputFormat.TSV,
                OutputFormat.XML, OutputFormat.HTML, OutputFormat.MD, OutputFormat.BASE64, OutputFormat.PDF
            )
        ToolId.ARCHIVE_CREATE ->
            listOf(
                OutputFormat.ZIP, OutputFormat.SEVEN_Z, OutputFormat.TAR, OutputFormat.TAR_GZ,
                OutputFormat.TAR_BZ2, OutputFormat.TAR_XZ, OutputFormat.JAR, OutputFormat.CPIO, OutputFormat.AR
            )
        ToolId.ARCHIVE_EXTRACT -> listOf(OutputFormat.ZIP)
        ToolId.CHECKSUM_HASH -> listOf(OutputFormat.HASH)
    }

    fun defaultFormatFor(toolId: ToolId): OutputFormat = formatsFor(toolId).first()
}
