package com.a2z.studio.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.OutputItem
import com.a2z.studio.model.SmartPreset
import com.a2z.studio.model.TaskConfig
import com.a2z.studio.model.ToolId
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Dual-engine media pipeline:
 * 1) Hardware-accelerated Media3 Transformer for MP4 (H.264/HEVC) & AAC fast paths
 * 2) Maintained LGPL FFmpegKit 8.1.9 for MP3, FLAC, OGG, Opus, WAV, GIF, MKV, WebM, and fallback decode
 */
object MediaProcessor {

    suspend fun process(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        index: Int,
        onProgress: (Float, String, Boolean) -> Unit
    ): OutputItem {
        return when (config.toolId) {
            ToolId.VIDEO_FRAME_GRAB -> grabVideoFrame(context, input, config, onProgress)
            ToolId.VIDEO_TO_GIF -> convertToGifFfmpeg(context, input, config, onProgress)
            ToolId.VIDEO_EXTRACT_AUDIO, ToolId.AUDIO_COMPRESS, ToolId.AUDIO_CONVERT, ToolId.AUDIO_TRIM -> {
                val hasTrim = config.advanced.trimEndMs > config.advanced.trimStartMs && config.advanced.trimStartMs >= 0L
                if (config.outputFormat == OutputFormat.M4A && config.toolId == ToolId.VIDEO_EXTRACT_AUDIO && !hasTrim) {
                    runCatching { transcodeMedia3AudioOnly(context, input, config, onProgress) }
                        .getOrElse { transcodeWithFfmpeg(context, input, config, index, onProgress) }
                } else {
                    transcodeWithFfmpeg(context, input, config, index, onProgress)
                }
            }
            else -> {
                if (config.outputFormat == OutputFormat.GIF) {
                    convertToGifFfmpeg(context, input, config, onProgress)
                } else {
                    val useFfmpeg = config.outputFormat.usesFfmpeg ||
                        input.detectedExt in setOf("mkv", "avi", "flv", "wmv", "mpg", "mpeg", "ogv", "ts") ||
                        config.advanced.videoBitrateKbps != null ||
                        config.preset == SmartPreset.TARGET_SIZE
                    if (useFfmpeg) {
                        transcodeWithFfmpeg(context, input, config, index, onProgress)
                    } else {
                        runCatching { transcodeMedia3Video(context, input, config, index, onProgress) }
                            .getOrElse {
                                onProgress(0.05f, "Switching encoder\u2026", false)
                                transcodeWithFfmpeg(context, input, config, index, onProgress)
                            }
                    }
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun transcodeMedia3Video(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        index: Int,
        onProgress: (Float, String, Boolean) -> Unit
    ): OutputItem {
        val uri = Uri.parse(input.uriString)
        val outFmt = config.outputFormat
        val staged = SafeFileStore.newTempFile(context, "m3v", outFmt.ext)
        val targetHeight = config.advanced.maxWidthOrEdge ?: when (config.preset) {
            SmartPreset.SMALLEST -> 720
            SmartPreset.BALANCED -> 1080
            SmartPreset.BEST_QUALITY -> if (input.height > 0) input.height else 1080
            SmartPreset.TARGET_SIZE -> 720
        }
        val fps = config.advanced.videoFps ?: when (config.preset) {
            SmartPreset.SMALLEST -> 24
            SmartPreset.BALANCED -> 30
            else -> null
        }

        val videoEffects = buildList {
            if (input.height == 0 || targetHeight < input.height) {
                add(Presentation.createForHeight(targetHeight))
            }
            if (fps != null) {
                add(FrameDropEffect.createDefaultFrameDropEffect(fps.toFloat()))
            }
        }

        val mediaItemBuilder = MediaItem.Builder().setUri(uri)
        if (config.advanced.trimEndMs > config.advanced.trimStartMs && config.advanced.trimStartMs >= 0L) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(config.advanced.trimStartMs)
                    .setEndPositionMs(config.advanced.trimEndMs)
                    .build()
            )
        }

        val edited = EditedMediaItem.Builder(mediaItemBuilder.build())
            .setRemoveAudio(config.advanced.muteAudio)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val videoMime = if (outFmt == OutputFormat.MP4_HEVC) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264
        val beforePreview = withContext(Dispatchers.IO) { extractFramePreview(context, uri, 500L, "vprev_b") }

        val transformer = withContext(Dispatchers.Main) {
            Transformer.Builder(context)
                .setVideoMimeType(videoMime)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .build()
        }

        onProgress(0.02f, "Starting HW Media3 encode", true)
        runTransformerSuspend(transformer, edited, staged.absolutePath) { p ->
            onProgress(p, "HW encoding ${(p * 100).toInt()}%", true)
        }

        val afterPreview = withContext(Dispatchers.IO) { extractFramePreview(context, Uri.fromFile(staged), 500L, "vprev_a") }
        val prefix = config.advanced.renamePrefix.trim()
        val outName = if (prefix.isNotEmpty()) "${prefix}_${index + 1}.${outFmt.ext}"
        else "${Formatters.baseNameWithoutExt(input.displayName)}_a2z.${outFmt.ext}"
        val (savedFile, shareUri) = SafeFileStore.promoteToPersistentOutput(
            context, staged, outName, outFmt.mime, FileCategory.VIDEO
        )
        onProgress(1f, "Completed", true)

        return OutputItem(
            filePath = savedFile.absolutePath,
            contentUri = shareUri.toString(),
            displayName = savedFile.name,
            mimeType = outFmt.mime,
            sizeBytes = savedFile.length(),
            originalSizeBytes = input.sizeBytes,
            originalUri = input.uriString,
            durationMs = input.durationMs,
            extraSummary = "${outFmt.label} · HW Media3",
            previewBeforePath = beforePreview,
            previewAfterPath = afterPreview
        )
    }

    @OptIn(UnstableApi::class)
    private suspend fun transcodeMedia3AudioOnly(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        onProgress: (Float, String, Boolean) -> Unit
    ): OutputItem {
        val staged = SafeFileStore.newTempFile(context, "m3a", "m4a")
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(input.uriString)))
            .setRemoveVideo(true)
            .build()
        val transformer = withContext(Dispatchers.Main) {
            Transformer.Builder(context)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .build()
        }
        onProgress(0.05f, "Extracting AAC audio", true)
        runTransformerSuspend(transformer, edited, staged.absolutePath) { p ->
            onProgress(p, "Extracting ${(p * 100).toInt()}%", true)
        }
        val outName = "${Formatters.baseNameWithoutExt(input.displayName)}_audio.m4a"
        val (savedFile, shareUri) = SafeFileStore.promoteToPersistentOutput(
            context, staged, outName, OutputFormat.M4A.mime, FileCategory.AUDIO
        )
        return OutputItem(
            filePath = savedFile.absolutePath,
            contentUri = shareUri.toString(),
            displayName = savedFile.name,
            mimeType = OutputFormat.M4A.mime,
            sizeBytes = savedFile.length(),
            originalSizeBytes = input.sizeBytes,
            originalUri = input.uriString,
            durationMs = input.durationMs,
            extraSummary = "M4A · AAC · HW Media3"
        )
    }

    @OptIn(UnstableApi::class)
    private suspend fun runTransformerSuspend(
        transformer: Transformer,
        edited: EditedMediaItem,
        outputPath: String,
        onProgress: (Float) -> Unit
    ) {
        val done = kotlinx.coroutines.CompletableDeferred<Unit>()
        withContext(Dispatchers.Main) {
            transformer.addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    done.complete(Unit)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    done.completeExceptionally(exportException)
                }
            })
            transformer.start(edited, outputPath)
        }
        val holder = ProgressHolder()
        try {
            while (!done.isCompleted) {
                coroutineContext.ensureActive()
                val p = withContext(Dispatchers.Main) {
                    val state = transformer.getProgress(holder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) holder.progress / 100f else -1f
                }
                if (p >= 0f) onProgress(p.coerceIn(0f, 0.99f))
                delay(200L)
            }
            done.await()
        } finally {
            if (!done.isCompleted) {
                withContext(Dispatchers.Main) { runCatching { transformer.cancel() } }
            }
        }
    }

    private suspend fun transcodeWithFfmpeg(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        index: Int,
        onProgress: (Float, String, Boolean) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        val uri = Uri.parse(input.uriString)
        val outFmt = config.outputFormat
        val staged = SafeFileStore.newTempFile(context, "ffout", outFmt.ext)
        // Use FFmpegKit SAF parameter for streaming large files directly without duplicating whole video into cache
        val safInput = runCatching { FFmpegKitConfig.getSafParameterForRead(context, uri) }.getOrNull()
        val tempCopy = if (safInput == null) SafeFileStore.copyUriToTemp(context, uri, input.detectedExt) else null
        val inputArg = safInput ?: tempCopy!!.absolutePath

        val args = buildFfmpegArgs(context, inputArg, staged.absolutePath, input, config)
        onProgress(0.02f, "Processing\u2026", false)

        try {
            executeFfmpegAsync(
                args = args,
                durationMs = if (config.advanced.trimEndMs > config.advanced.trimStartMs) {
                    config.advanced.trimEndMs - config.advanced.trimStartMs
                } else input.durationMs,
                onProgress = { pct -> onProgress(pct, "Processing ${(pct * 100).toInt()}%", false) }
            )
        } finally {
            tempCopy?.let { runCatching { it.delete() } }
        }

        if (!staged.exists() || staged.length() == 0L) {
            throw IllegalStateException("FFmpeg produced an empty file for ${outFmt.label}.")
        }

        val category = if (outFmt in setOf(
                OutputFormat.MP3, OutputFormat.M4A, OutputFormat.AAC, OutputFormat.FLAC,
                OutputFormat.ALAC, OutputFormat.OGG, OutputFormat.OPUS, OutputFormat.WAV,
                OutputFormat.AIFF, OutputFormat.AC3, OutputFormat.EAC3, OutputFormat.WMA,
                OutputFormat.MP2, OutputFormat.WV, OutputFormat.TTA, OutputFormat.AU,
                OutputFormat.CAF, OutputFormat.AMR, OutputFormat.SPX, OutputFormat.W64
            )
        ) {
            FileCategory.AUDIO
        } else FileCategory.VIDEO

        val prefix = config.advanced.renamePrefix.trim()
        val outName = if (prefix.isNotEmpty()) "${prefix}_${index + 1}.${outFmt.ext}"
        else "${Formatters.baseNameWithoutExt(input.displayName)}_a2z.${outFmt.ext}"

        val (savedFile, shareUri) = SafeFileStore.promoteToPersistentOutput(
            context, staged, outName, outFmt.mime, category
        )
        onProgress(1f, "Completed", false)

        OutputItem(
            filePath = savedFile.absolutePath,
            contentUri = shareUri.toString(),
            displayName = savedFile.name,
            mimeType = outFmt.mime,
            sizeBytes = savedFile.length(),
            originalSizeBytes = input.sizeBytes,
            originalUri = input.uriString,
            durationMs = input.durationMs,
            extraSummary = "${outFmt.label} · FFmpeg LGPL"
        )
    }

    private suspend fun convertToGifFfmpeg(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        onProgress: (Float, String, Boolean) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        val uri = Uri.parse(input.uriString)
        val staged = SafeFileStore.newTempFile(context, "gif", "gif")
        val safInput = runCatching { FFmpegKitConfig.getSafParameterForRead(context, uri) }.getOrNull()
        val tempCopy = if (safInput == null) SafeFileStore.copyUriToTemp(context, uri, input.detectedExt) else null
        val inputArg = safInput ?: tempCopy!!.absolutePath

        val startSec = (config.advanced.trimStartMs / 1000.0).coerceAtLeast(0.0)
        val maxDurSec = if (config.advanced.trimEndMs > config.advanced.trimStartMs) {
            ((config.advanced.trimEndMs - config.advanced.trimStartMs) / 1000.0).coerceAtMost(20.0)
        } else (input.durationMs / 1000.0).coerceIn(1.0, 10.0)

        val fps = config.advanced.gifFps.coerceIn(6, 24)
        val width = config.advanced.gifWidth.coerceIn(240, 720)
        val filter = "fps=$fps,scale=$width:-1:flags=lanczos,split[s0][s1];[s0]palettegen=max_colors=128[p];[s1][p]paletteuse=dither=bayer"

        val args = arrayOf(
            "-y",
            "-ss", String.format(java.util.Locale.US, "%.2f", startSec),
            "-t", String.format(java.util.Locale.US, "%.2f", maxDurSec),
            "-i", inputArg,
            "-vf", filter,
            "-loop", "0",
            staged.absolutePath
        )

        onProgress(0.05f, "Creating GIF\u2026", false)
        try {
            executeFfmpegAsync(args, (maxDurSec * 1000.0).toLong()) { pct ->
                onProgress(pct, "Rendering GIF ${(pct * 100).toInt()}%", false)
            }
        } finally {
            tempCopy?.let { runCatching { it.delete() } }
        }
        if (!staged.exists() || staged.length() == 0L) {
            throw IllegalStateException("Could not create animated GIF from ${input.displayName}.")
        }

        val outName = "${Formatters.baseNameWithoutExt(input.displayName)}.gif"
        val (savedFile, shareUri) = SafeFileStore.promoteToPersistentOutput(
            context, staged, outName, OutputFormat.GIF.mime, FileCategory.IMAGE
        )
        OutputItem(
            filePath = savedFile.absolutePath,
            contentUri = shareUri.toString(),
            displayName = savedFile.name,
            mimeType = OutputFormat.GIF.mime,
            sizeBytes = savedFile.length(),
            originalSizeBytes = input.sizeBytes,
            originalUri = input.uriString,
            extraSummary = "${width}px · ${fps} fps · FFmpeg LGPL"
        )
    }

    private fun ffmpegThreadCount(context: Context): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val mi = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val lowEnd = am.isLowRamDevice || mi.totalMem <= 4_400L * 1024L * 1024L ||
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q
        return if (lowEnd) 2 else minOf(4, Runtime.getRuntime().availableProcessors().coerceAtLeast(2))
    }

    private fun buildFfmpegArgs(
        context: Context,
        inputArg: String,
        outputPath: String,
        input: InputFileInfo,
        config: TaskConfig
    ): Array<String> {
        val args = mutableListOf("-y", "-threads", ffmpegThreadCount(context).toString())
        if (config.advanced.trimStartMs > 0L) {
            args += listOf("-ss", String.format(java.util.Locale.US, "%.2f", config.advanced.trimStartMs / 1000.0))
        }
        args += listOf("-i", inputArg)
        if (config.advanced.trimEndMs > config.advanced.trimStartMs) {
            val dur = (config.advanced.trimEndMs - config.advanced.trimStartMs) / 1000.0
            args += listOf("-t", String.format(java.util.Locale.US, "%.2f", dur))
        }
        if (config.advanced.stripMetadata) {
            args += listOf("-map_metadata", "-1")
        }

        val audioKbps = config.advanced.audioBitrateKbps ?: when (config.preset) {
            SmartPreset.SMALLEST -> 64
            SmartPreset.BALANCED -> 128
            SmartPreset.BEST_QUALITY -> 256
            SmartPreset.TARGET_SIZE -> {
                val secs = (input.durationMs / 1000.0).coerceAtLeast(1.0)
                ((config.advanced.targetSizeKb.coerceAtLeast(16L) * 1024.0 * 8.0) / secs / 1000.0).toInt().coerceIn(32, 320)
            }
        }

        when (config.outputFormat) {
            // Audio formats (20 verified LGPL codecs!)
            OutputFormat.MP3 -> args += listOf("-vn", "-c:a", "libmp3lame", "-b:a", "${audioKbps}k")
            OutputFormat.FLAC -> args += listOf("-vn", "-c:a", "flac", "-compression_level", "6")
            OutputFormat.ALAC -> args += listOf("-vn", "-c:a", "alac")
            OutputFormat.OGG -> args += listOf("-vn", "-c:a", "libvorbis", "-b:a", "${audioKbps}k")
            OutputFormat.OPUS -> args += listOf("-vn", "-c:a", "libopus", "-b:a", "${audioKbps}k")
            OutputFormat.WAV, OutputFormat.W64 -> args += listOf("-vn", "-c:a", "pcm_s16le")
            OutputFormat.AIFF, OutputFormat.AU, OutputFormat.CAF -> args += listOf("-vn", "-c:a", "pcm_s16be")
            OutputFormat.M4A -> args += listOf("-vn", "-c:a", "aac", "-b:a", "${audioKbps}k")
            OutputFormat.AAC -> args += listOf("-vn", "-c:a", "aac", "-b:a", "${audioKbps}k", "-f", "adts")
            OutputFormat.AC3 -> args += listOf("-vn", "-c:a", "ac3", "-b:a", "${audioKbps.coerceIn(96, 448)}k")
            OutputFormat.EAC3 -> args += listOf("-vn", "-c:a", "eac3", "-b:a", "${audioKbps.coerceIn(96, 640)}k")
            OutputFormat.WMA -> args += listOf("-vn", "-c:a", "wmav2", "-b:a", "${audioKbps.coerceIn(64, 320)}k")
            OutputFormat.MP2 -> args += listOf("-vn", "-c:a", "mp2", "-b:a", "${audioKbps.coerceIn(64, 320)}k")
            OutputFormat.WV -> args += listOf("-vn", "-c:a", "wavpack")
            OutputFormat.TTA -> args += listOf("-vn", "-c:a", "tta")
            OutputFormat.AMR -> args += listOf("-vn", "-ar", "8000", "-ac", "1", "-c:a", "libopencore_amrnb", "-b:a", "12.2k")
            OutputFormat.SPX -> args += listOf("-vn", "-ar", "16000", "-c:a", "libspeex", "-b:a", "24k")

            // Video formats (13 LGPL containers!)
            OutputFormat.MKV, OutputFormat.MP4_H264, OutputFormat.MP4_HEVC, OutputFormat.M4V,
            OutputFormat.MOV, OutputFormat.WEBM, OutputFormat.AVI, OutputFormat.FLV,
            OutputFormat.THREE_GP, OutputFormat.WMV, OutputFormat.MPG, OutputFormat.TS, OutputFormat.OGV -> {
                val targetKbps = config.advanced.videoBitrateKbps ?: when (config.preset) {
                    SmartPreset.SMALLEST -> 1500
                    SmartPreset.BALANCED -> 3800
                    SmartPreset.BEST_QUALITY -> 8000
                    SmartPreset.TARGET_SIZE -> {
                        val secs = (input.durationMs / 1000.0).coerceAtLeast(1.0)
                        val audioReserve = if (config.advanced.muteAudio) 0 else audioKbps
                        val totalKbps = ((config.advanced.targetSizeKb.coerceAtLeast(32L) * 1024.0 * 8.0) / secs / 1000.0).toInt()
                        (totalKbps - audioReserve).coerceIn(200, 18000)
                    }
                }
                val h = config.advanced.maxWidthOrEdge ?: when (config.preset) {
                    SmartPreset.SMALLEST -> 720
                    SmartPreset.BALANCED -> 1080
                    else -> 0
                }
                val isPortrait = input.height > input.width && input.width > 0
                if (config.outputFormat == OutputFormat.THREE_GP) {
                    args += listOf("-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2")
                } else if (h > 0) {
                    val shortEdge = if (isPortrait) input.width else input.height
                    if (shortEdge == 0 || h < shortEdge) {
                        args += listOf("-vf", if (isPortrait) "scale=$h:-2" else "scale=-2:$h")
                    }
                }
                config.advanced.videoFps?.let { args += listOf("-r", it.toString()) }

                // LGPL-safe video codecs per container
                when (config.outputFormat) {
                    OutputFormat.WEBM -> args += listOf("-c:v", "libvpx-vp9", "-b:v", "${targetKbps}k", "-deadline", "realtime", "-cpu-used", "6")
                    OutputFormat.OGV -> args += listOf("-c:v", "libtheora", "-q:v", "6")
                    OutputFormat.WMV -> args += listOf("-c:v", "wmv2", "-b:v", "${targetKbps}k")
                    OutputFormat.FLV -> args += listOf("-c:v", "flv", "-b:v", "${targetKbps}k")
                    OutputFormat.MPG -> args += listOf("-c:v", "mpeg2video", "-b:v", "${targetKbps}k")
                    OutputFormat.THREE_GP -> args += listOf("-c:v", "mpeg4", "-b:v", "${targetKbps.coerceAtMost(1500)}k")
                    OutputFormat.AVI -> args += listOf("-c:v", "mpeg4", "-b:v", "${targetKbps}k", "-q:v", "4")
                    OutputFormat.TS, OutputFormat.MOV, OutputFormat.M4V, OutputFormat.MKV,
                    OutputFormat.MP4_H264, OutputFormat.MP4_HEVC ->
                        args += listOf("-c:v", "libopenh264", "-b:v", "${targetKbps}k", "-pix_fmt", "yuv420p")
                }
                if (config.advanced.muteAudio) {
                    args += "-an"
                } else {
                    when (config.outputFormat) {
                        OutputFormat.WEBM -> args += listOf("-c:a", "libopus", "-b:a", "${audioKbps}k")
                        OutputFormat.OGV -> args += listOf("-c:a", "libvorbis", "-b:a", "${audioKbps}k")
                        OutputFormat.WMV -> args += listOf("-c:a", "wmav2", "-b:a", "${audioKbps.coerceIn(64, 320)}k")
                        OutputFormat.MPG -> args += listOf("-c:a", "mp2", "-ar", "48000", "-b:a", "${audioKbps.coerceIn(64, 320)}k")
                        OutputFormat.FLV -> args += listOf("-c:a", "libmp3lame", "-ar", "44100", "-b:a", "${audioKbps}k")
                        OutputFormat.AVI -> args += listOf("-c:a", "libmp3lame", "-b:a", "${audioKbps}k")
                        else -> args += listOf("-c:a", "aac", "-b:a", "${audioKbps}k")
                    }
                }
                if (config.outputFormat in setOf(OutputFormat.MP4_H264, OutputFormat.MP4_HEVC, OutputFormat.M4V, OutputFormat.MOV)) {
                    args += listOf("-movflags", "+faststart")
                }
            }
            else -> Unit
        }
        args += outputPath
        return args.toTypedArray()
    }

    private suspend fun executeFfmpegAsync(
        args: Array<String>,
        durationMs: Long,
        onProgress: (Float) -> Unit
    ) = suspendCancellableCoroutine { cont ->
        val session = FFmpegKit.executeWithArgumentsAsync(
            args,
            { finished ->
                val rc = finished.returnCode
                when {
                    ReturnCode.isSuccess(rc) -> cont.resume(Unit)
                    ReturnCode.isCancel(rc) -> cont.cancel()
                    else -> {
                        val tail = finished.allLogsAsString?.takeLast(400).orEmpty()
                        cont.resumeWithException(
                            IllegalStateException("FFmpeg failed (code $rc). ${tail.lineSequence().lastOrNull().orEmpty()}")
                        )
                    }
                }
            },
            { /* log stream ignored unless failed */ },
            { stats ->
                if (durationMs > 0L) {
                    val pct = (stats.time.toFloat() / durationMs.toFloat()).coerceIn(0f, 0.99f)
                    onProgress(pct)
                }
            }
        )
        cont.invokeOnCancellation {
            runCatching { FFmpegKit.cancel(session.sessionId) }
        }
    }

    private suspend fun grabVideoFrame(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        onProgress: (Float, String, Boolean) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        onProgress(0.3f, "Capturing video frame", true)
        val mmr = MediaMetadataRetriever()
        val bmp: Bitmap = try {
            mmr.setDataSource(context, Uri.parse(input.uriString))
            val timeUs = config.advanced.frameGrabMs.coerceAtLeast(0L) * 1000L
            mmr.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: mmr.frameAtTime
                ?: throw CorruptFileException("Could not read a frame from ${input.displayName}.")
        } finally {
            runCatching { mmr.release() }
        }
        val fmt = config.outputFormat
        val staged = SafeFileStore.newTempFile(context, "frame", fmt.ext)
        ImageProcessor.encodeBitmapToFormat(context, bmp, staged, fmt, 92)
        val w = bmp.width; val h = bmp.height
        bmp.recycle()
        val outName = "${Formatters.baseNameWithoutExt(input.displayName)}_frame.${fmt.ext}"
        val (savedFile, shareUri) = SafeFileStore.promoteToPersistentOutput(context, staged, outName, fmt.mime, FileCategory.IMAGE)
        OutputItem(
            filePath = savedFile.absolutePath,
            contentUri = shareUri.toString(),
            displayName = savedFile.name,
            mimeType = fmt.mime,
            sizeBytes = savedFile.length(),
            originalSizeBytes = input.sizeBytes,
            originalUri = input.uriString,
            width = w,
            height = h,
            extraSummary = "Frame ${w}x$h · ${Formatters.duration(config.advanced.frameGrabMs)}"
        )
    }

    private fun extractFramePreview(context: Context, uri: Uri, timeMs: Long, prefix: String): String = runCatching {
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(context, uri)
            val bmp = mmr.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return@runCatching ""
            val file = SafeFileStore.newTempFile(context, prefix, "jpg")
            FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 76, out) }
            bmp.recycle()
            file.absolutePath
        } finally {
            runCatching { mmr.release() }
        }
    }.getOrDefault("")
}
