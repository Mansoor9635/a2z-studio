package com.a2z.studio.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.OutputItem
import com.a2z.studio.model.SmartPreset
import com.a2z.studio.model.TaskConfig
import com.a2z.studio.model.ToolId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ImageProcessor {

    suspend fun processSingle(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        index: Int,
        onProgress: (Float, String) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        coroutineContext.ensureActive()
        val uri = Uri.parse(input.uriString)
        onProgress(0.15f, "Decoding ${input.displayName}")

        val isLowRam = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            val mi = android.app.ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            am.isLowRamDevice || mi.totalMem <= 4_400L * 1024L * 1024L
        }.getOrDefault(false)

        val defaultCap = if (isLowRam) 2560 else 4096
        val maxEdge = config.advanced.maxWidthOrEdge ?: when (config.toolId) {
            ToolId.IMAGE_COMPRESS -> when (config.preset) {
                SmartPreset.SMALLEST -> 1280
                SmartPreset.BALANCED -> if (isLowRam) 1600 else 2048
                SmartPreset.BEST_QUALITY -> defaultCap
                SmartPreset.TARGET_SIZE -> if (isLowRam) 1920 else 2400
            }
            ToolId.IMAGE_RESIZE -> 1920
            else -> defaultCap
        }

        val preferRgb565 = isLowRam && config.outputFormat == OutputFormat.JPG
        val decoded = decodeSampled(context, uri, maxEdge, preferRgb565)
            ?: throw CorruptFileException("Could not decode image data from ${input.displayName}.")

        val orientation = readExifRotation(context, uri)
        val transformed = applyGeometry(
            src = decoded,
            exifRotation = orientation,
            userRotate = config.advanced.rotateDegrees,
            flipH = config.advanced.flipHorizontal,
            cropRatio = config.advanced.cropRatio,
            maxEdge = maxEdge
        )
        if (transformed !== decoded) decoded.recycle()

        // Generate lightweight before preview for Result comparison slider
        val previewBefore = writePreviewThumb(context, transformed, "prev_before")

        coroutineContext.ensureActive()
        onProgress(0.55f, "Encoding ${config.outputFormat.label}")

        val format = config.outputFormat
        val staged = SafeFileStore.newTempFile(context, "img", format.ext)
        val compressFmt = toCompressFormat(format)

        var outWidth = transformed.width
        var outHeight = transformed.height
        val quality = if (format == OutputFormat.PNG) {
            FileOutputStream(staged).use { out ->
                if (!transformed.compress(compressFmt, 100, out)) {
                    throw IllegalStateException("Image encoder failed for ${format.label}.")
                }
                out.flush()
            }
            100
        } else if (config.preset == SmartPreset.TARGET_SIZE) {
            val targetBytes = (config.advanced.targetSizeKb.coerceAtLeast(5L) * 1024L)
            val result = encodeToTargetBytes(transformed, compressFmt, targetBytes, staged)
            outWidth = result.first
            outHeight = result.second
            result.third
        } else {
            val q = (config.advanced.customQuality ?: when (config.preset) {
                SmartPreset.SMALLEST -> 52
                SmartPreset.BALANCED -> 76
                SmartPreset.BEST_QUALITY -> 90
                SmartPreset.TARGET_SIZE -> 75
            }).coerceIn(10, 100)
            FileOutputStream(staged).use { out ->
                if (!transformed.compress(compressFmt, q, out)) {
                    throw IllegalStateException("Image encoder failed for ${format.label}.")
                }
                out.flush()
            }
            q
        }

        if (!config.advanced.stripMetadata && format == OutputFormat.JPG) {
            copyBasicExif(context, uri, staged)
        }

        val previewAfter = decodeSampled(context, Uri.fromFile(staged), 720)?.let { afterBmp ->
            writePreviewThumb(context, afterBmp, "prev_after").also { afterBmp.recycle() }
        }.orEmpty()

        val w = outWidth
        val h = outHeight
        transformed.recycle()

        val prefix = config.advanced.renamePrefix.trim()
        val base = if (prefix.isNotEmpty()) "${prefix}_${index + 1}" else "${Formatters.baseNameWithoutExt(input.displayName)}_a2z"
        val outName = "$base.${format.ext}"

        val (savedFile, shareUri) = SafeFileStore.promoteToPersistentOutput(
            context, staged, outName, format.mime, FileCategory.IMAGE
        )
        onProgress(1f, "Saved $outName")

        OutputItem(
            filePath = savedFile.absolutePath,
            contentUri = shareUri.toString(),
            displayName = savedFile.name,
            mimeType = format.mime,
            sizeBytes = savedFile.length(),
            originalSizeBytes = input.sizeBytes,
            originalUri = input.uriString,
            width = w,
            height = h,
            extraSummary = "${w}x$h · ${if (format == OutputFormat.PNG) "Lossless" else "Q$quality"}",
            previewBeforePath = previewBefore,
            previewAfterPath = previewAfter
        )
    }

    suspend fun imagesToPdf(
        context: Context,
        files: List<InputFileInfo>,
        config: TaskConfig,
        onProgress: (Float, String) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val staged = SafeFileStore.newTempFile(context, "imgpdf", "pdf")
        val maxEdge = when (config.preset) {
            SmartPreset.SMALLEST -> 1200
            SmartPreset.BALANCED -> 1800
            SmartPreset.BEST_QUALITY -> 2600
            SmartPreset.TARGET_SIZE -> 1600
        }
        try {
            files.forEachIndexed { idx, file ->
                coroutineContext.ensureActive()
                onProgress((idx.toFloat() / files.size.coerceAtLeast(1)) * 0.9f, "Adding page ${idx + 1}/${files.size}")
                val bmp = decodeSampled(context, Uri.parse(file.uriString), maxEdge)
                    ?: throw CorruptFileException("Could not decode ${file.displayName}.")
                val rotated = applyGeometry(bmp, readExifRotation(context, Uri.parse(file.uriString)), 0, false, "Original", maxEdge)
                if (rotated !== bmp) bmp.recycle()

                // Standard A4 portrait points (595 x 842) or landscape
                val isLandscape = rotated.width > rotated.height
                val pageW = if (isLandscape) 842 else 595
                val pageH = if (isLandscape) 595 else 842
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                val margin = 24f
                val availW = pageW - margin * 2f
                val availH = pageH - margin * 2f
                val scale = min(availW / rotated.width, availH / rotated.height)
                val drawW = rotated.width * scale
                val drawH = rotated.height * scale
                val left = (pageW - drawW) / 2f
                val top = (pageH - drawH) / 2f
                val paint = Paint(Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(rotated, null, android.graphics.RectF(left, top, left + drawW, top + drawH), paint)
                doc.finishPage(page)
                rotated.recycle()
            }
            FileOutputStream(staged).use { out -> doc.writeTo(out) }
        } finally {
            doc.close()
        }

        val prefix = config.advanced.renamePrefix.trim().ifBlank {
            if (files.size == 1) Formatters.baseNameWithoutExt(files.first().displayName) else "A2Z_Images"
        }
        val (savedFile, shareUri) = SafeFileStore.promoteToPersistentOutput(
            context, staged, "${prefix}.pdf", "application/pdf", FileCategory.DOCUMENT
        )
        onProgress(1f, "Created PDF")

        OutputItem(
            filePath = savedFile.absolutePath,
            contentUri = shareUri.toString(),
            displayName = savedFile.name,
            mimeType = "application/pdf",
            sizeBytes = savedFile.length(),
            originalSizeBytes = files.sumOf { it.sizeBytes },
            originalUri = files.firstOrNull()?.uriString.orEmpty(),
            extraSummary = "${files.size} page${if (files.size == 1) "" else "s"} · A4"
        )
    }

    private fun decodeSampled(context: Context, uri: Uri, maxEdge: Int, preferRgb565: Boolean = false): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            val largest = max(bounds.outWidth, bounds.outHeight)
            while (largest / sample > maxEdge * 2) sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            // RGB_565 halves peak RAM on low-end phones for opaque JPEG exports.
            inPreferredConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }

    private fun readExifRotation(context: Context, uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use { inp ->
            when (ExifInterface(inp).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    }.getOrDefault(0)

    private fun copyBasicExif(context: Context, sourceUri: Uri, destJpg: File) = runCatching {
        val srcTags = context.contentResolver.openInputStream(sourceUri)?.use { inp ->
            val src = ExifInterface(inp)
            listOf(ExifInterface.TAG_DATETIME, ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_F_NUMBER)
                .mapNotNull { tag -> src.getAttribute(tag)?.let { tag to it } }
        } ?: return@runCatching
        val dst = ExifInterface(destJpg)
        srcTags.forEach { (k, v) -> dst.setAttribute(k, v) }
        dst.saveAttributes()
    }

    private fun applyGeometry(
        src: Bitmap,
        exifRotation: Int,
        userRotate: Int,
        flipH: Boolean,
        cropRatio: String,
        maxEdge: Int
    ): Bitmap {
        var current = src
        val totalRotate = (exifRotation + userRotate) % 360
        if (totalRotate != 0 || flipH) {
            val matrix = Matrix().apply {
                if (flipH) postScale(-1f, 1f)
                if (totalRotate != 0) postRotate(totalRotate.toFloat())
            }
            val rotated = Bitmap.createBitmap(current, 0, 0, current.width, current.height, matrix, true)
            if (current !== src) current.recycle()
            current = rotated
        }

        val ratio = when (cropRatio) {
            "1:1" -> 1f
            "4:5" -> 4f / 5f
            "16:9" -> 16f / 9f
            else -> null
        }
        if (ratio != null) {
            val curRatio = current.width.toFloat() / current.height.toFloat()
            val (cropW, cropH) = if (curRatio > ratio) {
                (current.height * ratio).roundToInt() to current.height
            } else {
                current.width to (current.width / ratio).roundToInt()
            }
            val x = ((current.width - cropW) / 2).coerceAtLeast(0)
            val y = ((current.height - cropH) / 2).coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(current, x, y, cropW.coerceAtLeast(1), cropH.coerceAtLeast(1))
            if (current !== src) current.recycle()
            current = cropped
        }

        val largest = max(current.width, current.height)
        if (largest > maxEdge && maxEdge > 64) {
            val scale = maxEdge.toFloat() / largest.toFloat()
            val w = (current.width * scale).roundToInt().coerceAtLeast(1)
            val h = (current.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(current, w, h, true)
            if (current !== src) current.recycle()
            current = scaled
        }
        return current
    }

    /**
     * Accurately hits a target byte budget in KB by binary-searching quality (8..95),
     * then iteratively downscaling resolution (0.78x per step) only if Q8 still exceeds target.
     */
    private fun encodeToTargetBytes(
        src: Bitmap,
        fmt: Bitmap.CompressFormat,
        targetBytes: Long,
        dest: File
    ): Triple<Int, Int, Int> {
        var current = src
        val baos = ByteArrayOutputStream()
        var bestBytes: ByteArray? = null
        var bestQuality = 60
        var bestW = src.width
        var bestH = src.height

        try {
            repeat(5) { pass ->
                var lo = 8
                var hi = 95
                var passBestBytes: ByteArray? = null
                var passBestQ = 8
                while (lo <= hi) {
                    val mid = (lo + hi) / 2
                    baos.reset()
                    current.compress(fmt, mid, baos)
                    if (baos.size() <= targetBytes) {
                        passBestBytes = baos.toByteArray()
                        passBestQ = mid
                        lo = mid + 5
                    } else {
                        hi = mid - 5
                    }
                }
                if (passBestBytes != null) {
                    dest.writeBytes(passBestBytes)
                    return Triple(current.width, current.height, passBestQ)
                }
                // Save smallest attempt so far in case target is below physical minimum
                baos.reset()
                current.compress(fmt, 8, baos)
                val curBytes = bestBytes
                if (curBytes == null || baos.size() < curBytes.size) {
                    bestBytes = baos.toByteArray()
                    bestQuality = 8
                    bestW = current.width
                    bestH = current.height
                }
                val largest = max(current.width, current.height)
                if (largest <= 240 || pass == 4) return@repeat
                val scale = 0.78f
                val nw = (current.width * scale).roundToInt().coerceAtLeast(160)
                val nh = (current.height * scale).roundToInt().coerceAtLeast(160)
                val next = Bitmap.createScaledBitmap(current, nw, nh, true)
                if (current !== src) current.recycle()
                current = next
            }
            dest.writeBytes(bestBytes ?: ByteArray(0))
            return Triple(bestW, bestH, bestQuality)
        } finally {
            if (current !== src) current.recycle()
        }
    }

    private fun toCompressFormat(fmt: OutputFormat): Bitmap.CompressFormat = when (fmt) {
        OutputFormat.PNG -> Bitmap.CompressFormat.PNG
        OutputFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        else -> Bitmap.CompressFormat.JPEG
    }

    private fun writePreviewThumb(context: Context, bmp: Bitmap, prefix: String): String = runCatching {
        val maxSide = 720
        val scale = min(1f, maxSide.toFloat() / max(bmp.width, bmp.height).coerceAtLeast(1))
        val w = (bmp.width * scale).roundToInt().coerceAtLeast(1)
        val h = (bmp.height * scale).roundToInt().coerceAtLeast(1)
        val thumb = Bitmap.createScaledBitmap(bmp, w, h, true)
        val file = SafeFileStore.newTempFile(context, prefix, "jpg")
        FileOutputStream(file).use { out ->
            thumb.compress(Bitmap.CompressFormat.JPEG, 78, out)
        }
        if (thumb !== bmp) thumb.recycle()
        file.absolutePath
    }.getOrDefault("")
}
