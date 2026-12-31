package com.a2z.studio.engine

import android.content.Context
import android.os.StatFs
import com.a2z.studio.model.EstimateResult
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.SmartPreset
import com.a2z.studio.model.TaskConfig
import com.a2z.studio.model.ToolId
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Transparent pre-flight size, time, and free-storage estimator.
 * Always surfaced in UI clearly marked as ESTIMATED.
 */
object SizeEstimator {

    fun freeStorageBytes(context: Context): Long = runCatching {
        val stat = StatFs(context.cacheDir.absolutePath)
        stat.availableBytes
    }.getOrDefault(0L)

    fun estimate(
        context: Context,
        files: List<InputFileInfo>,
        config: TaskConfig
    ): EstimateResult {
        val totalBytes = files.sumOf { it.sizeBytes.coerceAtLeast(1024L) }.coerceAtLeast(1024L)
        val first = files.firstOrNull()
        val durationSec = ((first?.durationMs ?: 0L) / 1000.0).coerceAtLeast(1.0)
        val avail = freeStorageBytes(context)

        val caps = CapabilityRegistry.cachedOrNull()
        val engineBadge = when {
            config.toolId in setOf(ToolId.PDF_COMPRESS, ToolId.PDF_MERGE, ToolId.PDF_SPLIT, ToolId.PDF_ROTATE, ToolId.PDF_SECURITY) -> "PDFBox"
            config.toolId == ToolId.PDF_TO_IMAGES -> "PdfRenderer"
            config.toolId == ToolId.IMAGES_TO_PDF -> "PdfDocument"
            config.toolId in setOf(ToolId.ARCHIVE_CREATE, ToolId.ARCHIVE_EXTRACT, ToolId.CHECKSUM_HASH, ToolId.TEXT_UTILITY) -> "Streaming"
            config.toolId in setOf(ToolId.IMAGE_COMPRESS, ToolId.IMAGE_CONVERT, ToolId.IMAGE_RESIZE, ToolId.IMAGE_TRANSFORM) -> "Native Codec"
            config.outputFormat.usesFfmpeg || config.toolId in setOf(ToolId.VIDEO_TO_GIF, ToolId.AUDIO_CONVERT, ToolId.AUDIO_COMPRESS, ToolId.AUDIO_TRIM) -> "FFmpeg LGPL"
            config.outputFormat == OutputFormat.MP4_H264 && caps?.hasHwH264 == true -> "HW Media3"
            config.outputFormat == OutputFormat.MP4_HEVC && caps?.hasHwHevc == true -> "HW Media3"
            else -> "Media3"
        }

        val (estBytes, summary, estSec) = when (config.toolId) {
            ToolId.IMAGE_COMPRESS, ToolId.IMAGE_CONVERT, ToolId.IMAGE_RESIZE, ToolId.IMAGE_TRANSFORM -> {
                val factor = when (config.outputFormat) {
                    OutputFormat.PNG, OutputFormat.WEBP_LOSSLESS -> when (config.preset) {
                        SmartPreset.SMALLEST -> 0.58
                        SmartPreset.BALANCED -> 0.85
                        SmartPreset.BEST_QUALITY -> 1.05
                        SmartPreset.TARGET_SIZE -> 0.50
                    }
                    OutputFormat.BMP, OutputFormat.TGA, OutputFormat.PPM, OutputFormat.SGI, OutputFormat.PCX -> 2.1
                    OutputFormat.PGM -> 0.72
                    OutputFormat.PBM -> 0.12
                    OutputFormat.QOI, OutputFormat.JP2 -> 0.65
                    OutputFormat.HDR -> 1.8
                    OutputFormat.TIFF -> 1.15
                    OutputFormat.ICO -> 0.08
                    OutputFormat.GIF -> 0.45
                    OutputFormat.AVIF -> when (config.preset) {
                        SmartPreset.SMALLEST -> 0.12
                        SmartPreset.BALANCED -> 0.22
                        SmartPreset.BEST_QUALITY -> 0.42
                        SmartPreset.TARGET_SIZE -> 0.20
                    }
                    OutputFormat.WEBP -> when (config.preset) {
                        SmartPreset.SMALLEST -> 0.16
                        SmartPreset.BALANCED -> 0.28
                        SmartPreset.BEST_QUALITY -> 0.52
                        SmartPreset.TARGET_SIZE -> 0.24
                    }
                    else -> when (config.preset) {
                        SmartPreset.SMALLEST -> 0.22
                        SmartPreset.BALANCED -> 0.36
                        SmartPreset.BEST_QUALITY -> 0.65
                        SmartPreset.TARGET_SIZE -> 0.30
                    }
                }
                val isLosslessFmt = config.outputFormat in setOf(
                    OutputFormat.PNG, OutputFormat.WEBP_LOSSLESS, OutputFormat.BMP,
                    OutputFormat.TIFF, OutputFormat.ICO, OutputFormat.TGA, OutputFormat.PPM,
                    OutputFormat.PGM, OutputFormat.PBM, OutputFormat.QOI, OutputFormat.SGI, OutputFormat.PCX
                )
                val qLabel = if (isLosslessFmt) "Lossless" else if (config.outputFormat == OutputFormat.GIF) "256-color"
                else config.advanced.customQuality?.let { "Q$it" } ?: when (config.preset) {
                    SmartPreset.SMALLEST -> "Q52"
                    SmartPreset.BALANCED -> "Q76"
                    SmartPreset.BEST_QUALITY -> "Q90"
                    SmartPreset.TARGET_SIZE -> "Auto Q"
                }
                val target = if (config.toolId == ToolId.IMAGE_COMPRESS && config.preset == SmartPreset.TARGET_SIZE && !isLosslessFmt && config.outputFormat != OutputFormat.GIF) {
                    (config.advanced.targetSizeKb.coerceAtLeast(5L) * 1024L * files.size.coerceAtLeast(1))
                } else (totalBytes * factor).toLong()
                Triple(target.coerceAtLeast(5_120L), "$qLabel · ${config.outputFormat.simpleLabel}", max(1, files.size))
            }

            ToolId.IMAGES_TO_PDF -> Triple(
                (totalBytes * when (config.preset) {
                    SmartPreset.SMALLEST -> 0.65
                    SmartPreset.BALANCED -> 0.98
                    SmartPreset.BEST_QUALITY -> 1.15
                    SmartPreset.TARGET_SIZE -> 0.90
                }).toLong().coerceAtLeast(16_384L),
                "${files.size} page${if (files.size == 1) "" else "s"} · PDF",
                max(2, files.size)
            )

            ToolId.VIDEO_COMPRESS, ToolId.VIDEO_CONVERT, ToolId.VIDEO_TRIM -> {
                val targetKbps = config.advanced.videoBitrateKbps ?: when (config.preset) {
                    SmartPreset.SMALLEST -> 1_600
                    SmartPreset.BALANCED -> 4_000
                    SmartPreset.BEST_QUALITY -> 8_500
                    SmartPreset.TARGET_SIZE -> {
                        val bytesTarget = config.advanced.targetSizeKb.coerceAtLeast(32L) * 1024.0
                        ((bytesTarget * 8.0) / durationSec / 1000.0).toInt().coerceIn(200, 20_000)
                    }
                }
                val audioKbps = if (config.advanced.muteAudio) 0 else 128
                val trimSec = if (config.advanced.trimEndMs > config.advanced.trimStartMs && config.advanced.trimStartMs >= 0) {
                    ((config.advanced.trimEndMs - config.advanced.trimStartMs) / 1000.0).coerceAtLeast(1.0)
                } else durationSec
                val est = if (first != null && first.durationMs > 0L) {
                    (((targetKbps + audioKbps) * 1000.0 / 8.0) * trimSec).toLong() * files.size.coerceAtLeast(1)
                } else {
                    (totalBytes * when (config.preset) {
                        SmartPreset.SMALLEST -> 0.22
                        SmartPreset.BALANCED -> 0.42
                        SmartPreset.BEST_QUALITY -> 0.72
                        SmartPreset.TARGET_SIZE -> 0.35
                    }).toLong()
                }
                val resLabel = config.advanced.maxWidthOrEdge?.let { "${it}p" } ?: when (config.preset) {
                    SmartPreset.SMALLEST -> "720p"
                    SmartPreset.BALANCED -> "1080p"
                    SmartPreset.BEST_QUALITY -> "Original"
                    SmartPreset.TARGET_SIZE -> "Auto"
                }
                val sec = ((trimSec * 0.35) + 4).roundToInt().coerceAtLeast(3) * files.size.coerceAtLeast(1)
                Triple(est.coerceAtLeast(64_000L), "$resLabel · ${"%.1f".format(targetKbps / 1000.0)} Mbps", sec)
            }

            ToolId.VIDEO_EXTRACT_AUDIO, ToolId.AUDIO_COMPRESS, ToolId.AUDIO_CONVERT, ToolId.AUDIO_TRIM -> {
                val kbps = config.advanced.audioBitrateKbps ?: when (config.outputFormat) {
                    OutputFormat.FLAC -> 850
                    OutputFormat.WAV -> 1_411
                    else -> when (config.preset) {
                        SmartPreset.SMALLEST -> 64
                        SmartPreset.BALANCED -> 128
                        SmartPreset.BEST_QUALITY -> 256
                        SmartPreset.TARGET_SIZE -> {
                        val bytesTarget = config.advanced.targetSizeKb.coerceAtLeast(16L) * 1024.0
                        ((bytesTarget * 8.0) / durationSec / 1000.0).toInt().coerceIn(32, 320)
                    }
                    }
                }
                val est = if (first != null && first.durationMs > 0L) {
                    ((kbps * 1000.0 / 8.0) * durationSec).toLong() * files.size.coerceAtLeast(1)
                } else {
                    (totalBytes * if (config.outputFormat == OutputFormat.FLAC) 0.65 else 0.35).toLong()
                }
                val desc = if (config.outputFormat == OutputFormat.FLAC) "Lossless FLAC" else "$kbps kbps · ${config.outputFormat.label}"
                Triple(est.coerceAtLeast(16_384L), desc, max(2, (durationSec * 0.12).roundToInt()))
            }

            ToolId.VIDEO_TO_GIF -> {
                val clipSec = if (config.advanced.trimEndMs > config.advanced.trimStartMs) {
                    ((config.advanced.trimEndMs - config.advanced.trimStartMs) / 1000.0).coerceAtMost(15.0)
                } else durationSec.coerceAtMost(10.0)
                val est = (clipSec * config.advanced.gifFps * (config.advanced.gifWidth * 110.0)).toLong()
                Triple(est.coerceAtLeast(128_000L), "${config.advanced.gifWidth}px · ${config.advanced.gifFps} fps", max(3, (clipSec * 1.1).roundToInt()))
            }

            ToolId.VIDEO_FRAME_GRAB -> Triple(
                when (config.outputFormat) {
                    OutputFormat.PNG -> 1_200_000L
                    OutputFormat.WEBP -> 320_000L
                    else -> 420_000L
                },
                "Single frame · ${config.outputFormat.label}",
                2
            )

            ToolId.PDF_COMPRESS -> {
                val f = when (config.preset) {
                    SmartPreset.SMALLEST -> 0.45
                    SmartPreset.BALANCED -> 0.72
                    SmartPreset.BEST_QUALITY -> 0.90
                    SmartPreset.TARGET_SIZE -> 0.55
                }
                Triple((totalBytes * f).toLong().coerceAtLeast(8_192L), if (config.advanced.pdfDownsample) "Stream + image opt" else "Lossless deflate", max(2, (first?.pageCount ?: 5) / 4))
            }

            ToolId.PDF_MERGE -> Triple(totalBytes, "${files.size} PDFs · lossless", max(2, files.size))
            ToolId.PDF_SPLIT, ToolId.PDF_ROTATE, ToolId.PDF_SECURITY -> Triple(totalBytes, "Lossless PDFBox", 2)
            ToolId.PDF_TO_IMAGES -> {
                val pages = (first?.pageCount ?: 4).coerceAtLeast(1)
                val perPage = when (config.advanced.pdfDpi) {
                    in 0..100 -> 180_000L
                    in 101..180 -> 420_000L
                    else -> 950_000L
                }
                Triple(pages * perPage, "$pages pages · ${config.advanced.pdfDpi} DPI", max(2, pages / 2))
            }

            ToolId.TEXT_UTILITY -> Triple(
                if (config.advanced.textAction == "Minify") (totalBytes * 0.78).toLong() else totalBytes,
                config.advanced.textAction,
                1
            )

            ToolId.ARCHIVE_CREATE -> {
                val f = when (config.outputFormat) {
                    OutputFormat.TAR_XZ -> 0.62
                    OutputFormat.TAR_GZ -> 0.72
                    else -> 0.78
                }
                Triple((totalBytes * f).toLong().coerceAtLeast(1024L), "${files.size} items · ${config.outputFormat.label}", max(2, (totalBytes / 40_000_000L).toInt()))
            }

            ToolId.ARCHIVE_EXTRACT -> Triple((totalBytes * 1.35).toLong(), "Safe Zip-Slip guard", max(2, (totalBytes / 30_000_000L).toInt()))
            ToolId.CHECKSUM_HASH -> Triple(256L, config.advanced.hashAlgorithm, max(1, (totalBytes / 120_000_000L).toInt()))
        }

        // Low storage check includes 64 MB safety headroom + staging copy
        val required = estBytes + (64L * 1024L * 1024L)
        val lowStorage = avail > 0L && required > avail

        return EstimateResult(
            estimatedBytes = estBytes,
            deltaPercent = Formatters.deltaPercent(totalBytes, estBytes),
            estimatedSeconds = estSec,
            summary = summary,
            engineBadge = engineBadge,
            isLowStorage = lowStorage,
            availableBytes = avail
        )
    }
}
