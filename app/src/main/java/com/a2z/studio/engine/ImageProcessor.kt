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
        // Composite transparent images over white before encoding opaque formats so alpha never turns black.
        val opaqueFormats = setOf(
            OutputFormat.JPG, OutputFormat.BMP, OutputFormat.TGA,
            OutputFormat.PPM, OutputFormat.PGM, OutputFormat.PBM,
            OutputFormat.PCX, OutputFormat.SGI, OutputFormat.HDR
        )
        val working = if (format in opaqueFormats && transformed.hasAlpha()) {
            val flattened = Bitmap.createBitmap(transformed.width, transformed.height, Bitmap.Config.ARGB_8888)
            Canvas(flattened).apply {
                drawColor(Color.WHITE)
                drawBitmap(transformed, 0f, 0f, null)
            }
            transformed.recycle()
            flattened
        } else transformed

        var outWidth = working.width
        var outHeight = working.height
        val quality = when (format) {
            OutputFormat.BMP -> {
                writeBmp24(working, staged)
                100
            }
            OutputFormat.TGA -> {
                writeTga24(working, staged)
                100
            }
            OutputFormat.PPM -> {
                writePpmP6(working, staged)
                100
            }
            OutputFormat.PGM -> {
                writePgmP5(working, staged)
                100
            }
            OutputFormat.PBM -> {
                writePbmP4(working, staged)
                100
            }
            OutputFormat.ICO -> {
                val (iw, ih) = writeIcoPng(working, staged)
                outWidth = iw
                outHeight = ih
                100
            }
            OutputFormat.AVIF, OutputFormat.TIFF, OutputFormat.GIF,
            OutputFormat.PCX, OutputFormat.QOI, OutputFormat.JP2,
            OutputFormat.SGI, OutputFormat.HDR -> {
                encodeStaticViaFfmpeg(context, working, staged, format, config.preset)
            }
            OutputFormat.PNG -> {
                FileOutputStream(staged).use { out ->
                    if (!working.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IllegalStateException("Image encoder failed for ${format.label}.")
                    }
                    out.flush()
                }
                100
            }
            OutputFormat.WEBP_LOSSLESS -> {
                val cf = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSLESS
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                FileOutputStream(staged).use { out ->
                    if (!working.compress(cf, 100, out)) {
                        throw IllegalStateException("Image encoder failed for ${format.label}.")
                    }
                    out.flush()
                }
                100
            }
            else -> {
                val compressFmt = toCompressFormat(format)
                if (config.toolId == ToolId.IMAGE_COMPRESS && config.preset == SmartPreset.TARGET_SIZE) {
                    val targetBytes = (config.advanced.targetSizeKb.coerceAtLeast(5L) * 1024L)
                    val result = encodeToTargetBytes(working, compressFmt, targetBytes, staged)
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
                        if (!working.compress(compressFmt, q, out)) {
                            throw IllegalStateException("Image encoder failed for ${format.label}.")
                        }
                        out.flush()
                    }
                    q
                }
            }
        }

        if (!config.advanced.stripMetadata && format == OutputFormat.JPG) {
            copyBasicExif(context, uri, staged)
        }

        val previewAfter = decodeSampled(context, Uri.fromFile(staged), 720)?.let { afterBmp ->
            writePreviewThumb(context, afterBmp, "prev_after").also { afterBmp.recycle() }
        }.orEmpty()

        val w = outWidth
        val h = outHeight
        working.recycle()

        val prefix = config.advanced.renamePrefix.trim()
        val base = if (prefix.isNotEmpty()) "${prefix}_${index + 1}" else "${Formatters.baseNameWithoutExt(input.displayName)}_a2z"
        val outName = "$base.${format.ext}"

        val (savedFile, shareUri) = SafeFileStore.promoteToPersistentOutput(
            context, staged, outName, format.mime, FileCategory.IMAGE
        )
        onProgress(1f, "Saved $outName")

        val isLossless = format in setOf(
            OutputFormat.PNG, OutputFormat.WEBP_LOSSLESS, OutputFormat.BMP,
            OutputFormat.TIFF, OutputFormat.ICO, OutputFormat.TGA, OutputFormat.PPM,
            OutputFormat.PGM, OutputFormat.PBM, OutputFormat.QOI, OutputFormat.SGI, OutputFormat.PCX
        )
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
            extraSummary = "${w}x$h · ${if (isLossless) "Lossless" else if (format == OutputFormat.GIF) "256-color" else "Q$quality"}",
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
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
        if (decoded != null) return decoded
        // Fallback: decode exotic formats (TIFF, TGA, PPM, AVIF, HEIC, QOI, etc.) via FFmpegKit into a temp PNG
        return runCatching {
            val tmpPng = SafeFileStore.newTempFile(context, "ffdec", "png")
            val safIn = com.arthenica.ffmpegkit.FFmpegKitConfig.getSafParameterForRead(context, uri)
            val tempCopy = if (safIn == null) SafeFileStore.copyUriToTemp(context, uri, "img") else null
            val inputArg = safIn ?: tempCopy!!.absolutePath
            try {
                val rc = com.arthenica.ffmpegkit.FFmpegKit.executeWithArguments(
                    arrayOf("-y", "-i", inputArg, "-frames:v", "1", tmpPng.absolutePath)
                ).returnCode
                if (com.arthenica.ffmpegkit.ReturnCode.isSuccess(rc) && tmpPng.exists() && tmpPng.length() > 0L) {
                    BitmapFactory.decodeFile(tmpPng.absolutePath, decodeOpts)
                } else null
            } finally {
                tempCopy?.let { runCatching { it.delete() } }
                runCatching { tmpPng.delete() }
            }
        }.getOrNull()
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

    /** Shared helper so PDF-to-Images and Video Frame Grab support BMP/TIFF/WebP/PNG/JPG identically. */
    fun encodeBitmapToFormat(context: Context, bmp: Bitmap, dest: File, fmt: OutputFormat, quality: Int = 90) {
        when (fmt) {
            OutputFormat.BMP -> writeBmp24(bmp, dest)
            OutputFormat.TGA -> writeTga24(bmp, dest)
            OutputFormat.PPM -> writePpmP6(bmp, dest)
            OutputFormat.PGM -> writePgmP5(bmp, dest)
            OutputFormat.PBM -> writePbmP4(bmp, dest)
            OutputFormat.ICO -> writeIcoPng(bmp, dest)
            OutputFormat.AVIF, OutputFormat.TIFF, OutputFormat.GIF,
            OutputFormat.PCX, OutputFormat.QOI, OutputFormat.JP2,
            OutputFormat.SGI, OutputFormat.HDR -> encodeStaticViaFfmpeg(context, bmp, dest, fmt, SmartPreset.BALANCED)
            else -> FileOutputStream(dest).use { out ->
                val cf = toCompressFormat(fmt)
                val q = if (fmt == OutputFormat.PNG || fmt == OutputFormat.WEBP_LOSSLESS) 100 else quality.coerceIn(10, 100)
                if (!bmp.compress(cf, q, out)) throw IllegalStateException("Image encoder failed for ${fmt.label}.")
                out.flush()
            }
        }
    }

    /** Encodes a 24-bit uncompressed Windows BMP (instant, zero external dependencies). */
    private fun writeBmp24(bmp: Bitmap, dest: File) {
        val w = bmp.width
        val h = bmp.height
        val rowBytes = w * 3
        val pad = (4 - (rowBytes % 4)) % 4
        val dataSize = (rowBytes + pad) * h
        val fileSize = 54 + dataSize
        val pixels = IntArray(w)
        FileOutputStream(dest).buffered(16 * 1024).use { out ->
            fun writeIntLE(v: Int) {
                out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
                out.write((v shr 16) and 0xFF); out.write((v shr 24) and 0xFF)
            }
            fun writeShortLE(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }
            // BITMAPFILEHEADER (14 bytes)
            out.write('B'.code); out.write('M'.code)
            writeIntLE(fileSize); writeShortLE(0); writeShortLE(0); writeIntLE(54)
            // BITMAPINFOHEADER (40 bytes)
            writeIntLE(40); writeIntLE(w); writeIntLE(h); writeShortLE(1); writeShortLE(24)
            writeIntLE(0); writeIntLE(dataSize); writeIntLE(2835); writeIntLE(2835)
            writeIntLE(0); writeIntLE(0)
            val rowBuf = ByteArray(rowBytes + pad)
            for (y in h - 1 downTo 0) {
                bmp.getPixels(pixels, 0, w, 0, y, w, 1)
                var pos = 0
                for (x in 0 until w) {
                    val p = pixels[x]
                    rowBuf[pos++] = (p and 0xFF).toByte()
                    rowBuf[pos++] = ((p shr 8) and 0xFF).toByte()
                    rowBuf[pos++] = ((p shr 16) and 0xFF).toByte()
                }
                out.write(rowBuf)
            }
            out.flush()
        }
    }

    /** Encodes a 24-bit uncompressed Truevision TGA (top-left origin). */
    private fun writeTga24(bmp: Bitmap, dest: File) {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w)
        FileOutputStream(dest).buffered(16 * 1024).use { out ->
            val header = ByteArray(18)
            header[2] = 2 // Uncompressed true-color
            header[12] = (w and 0xFF).toByte(); header[13] = ((w shr 8) and 0xFF).toByte()
            header[14] = (h and 0xFF).toByte(); header[15] = ((h shr 8) and 0xFF).toByte()
            header[16] = 24
            header[17] = 0x20 // top-to-bottom origin
            out.write(header)
            val rowBuf = ByteArray(w * 3)
            for (y in 0 until h) {
                bmp.getPixels(pixels, 0, w, 0, y, w, 1)
                var pos = 0
                for (x in 0 until w) {
                    val p = pixels[x]
                    rowBuf[pos++] = (p and 0xFF).toByte()
                    rowBuf[pos++] = ((p shr 8) and 0xFF).toByte()
                    rowBuf[pos++] = ((p shr 16) and 0xFF).toByte()
                }
                out.write(rowBuf)
            }
            out.flush()
        }
    }

    /** Encodes a Netpbm P6 binary PPM image. */
    private fun writePpmP6(bmp: Bitmap, dest: File) {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w)
        FileOutputStream(dest).buffered(16 * 1024).use { out ->
            out.write("P6\n$w $h\n255\n".toByteArray(Charsets.US_ASCII))
            val rowBuf = ByteArray(w * 3)
            for (y in 0 until h) {
                bmp.getPixels(pixels, 0, w, 0, y, w, 1)
                var pos = 0
                for (x in 0 until w) {
                    val p = pixels[x]
                    rowBuf[pos++] = ((p shr 16) and 0xFF).toByte()
                    rowBuf[pos++] = ((p shr 8) and 0xFF).toByte()
                    rowBuf[pos++] = (p and 0xFF).toByte()
                }
                out.write(rowBuf)
            }
            out.flush()
        }
    }

    /** Encodes a Netpbm P5 binary grayscale PGM image. */
    private fun writePgmP5(bmp: Bitmap, dest: File) {
        val w = bmp.width; val h = bmp.height
        val pixels = IntArray(w)
        FileOutputStream(dest).buffered(16 * 1024).use { out ->
            out.write("P5\n$w $h\n255\n".toByteArray(Charsets.US_ASCII))
            val rowBuf = ByteArray(w)
            for (y in 0 until h) {
                bmp.getPixels(pixels, 0, w, 0, y, w, 1)
                for (x in 0 until w) {
                    val p = pixels[x]
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF
                    rowBuf[x] = ((r * 77 + g * 150 + b * 29) shr 8).toByte()
                }
                out.write(rowBuf)
            }
            out.flush()
        }
    }

    /** Encodes a Netpbm P4 binary 1-bit monochrome PBM image. */
    private fun writePbmP4(bmp: Bitmap, dest: File) {
        val w = bmp.width; val h = bmp.height
        val pixels = IntArray(w)
        val rowBytes = (w + 7) / 8
        FileOutputStream(dest).buffered(16 * 1024).use { out ->
            out.write("P4\n$w $h\n".toByteArray(Charsets.US_ASCII))
            val rowBuf = ByteArray(rowBytes)
            for (y in 0 until h) {
                bmp.getPixels(pixels, 0, w, 0, y, w, 1)
                rowBuf.fill(0)
                for (x in 0 until w) {
                    val p = pixels[x]
                    val lum = (((p shr 16) and 0xFF) * 77 + ((p shr 8) and 0xFF) * 150 + (p and 0xFF) * 29) shr 8
                    if (lum < 128) {
                        rowBuf[x / 8] = (rowBuf[x / 8].toInt() or (1 shl (7 - (x % 8)))).toByte()
                    }
                }
                out.write(rowBuf)
            }
            out.flush()
        }
    }

    /** Encodes a modern PNG-wrapped Windows ICO icon (max 256px edge). */
    private fun writeIcoPng(bmp: Bitmap, dest: File): Pair<Int, Int> {
        val maxSide = 256
        val scale = min(1f, maxSide.toFloat() / max(bmp.width, bmp.height).coerceAtLeast(1))
        val w = (bmp.width * scale).roundToInt().coerceIn(1, 256)
        val h = (bmp.height * scale).roundToInt().coerceIn(1, 256)
        val iconBmp = if (w == bmp.width && h == bmp.height) bmp else Bitmap.createScaledBitmap(bmp, w, h, true)
        val pngBytes = ByteArrayOutputStream().use { baos ->
            iconBmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
            baos.toByteArray()
        }
        if (iconBmp !== bmp) iconBmp.recycle()
        FileOutputStream(dest).use { out ->
            fun writeShortLE(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }
            fun writeIntLE(v: Int) {
                out.write(v and 0xFF); out.write((v shr 8) and 0xFF)
                out.write((v shr 16) and 0xFF); out.write((v shr 24) and 0xFF)
            }
            // ICONDIR (6 bytes)
            writeShortLE(0); writeShortLE(1); writeShortLE(1)
            // ICONDIRENTRY (16 bytes) — 0 represents 256 in the ICO spec
            out.write(if (w >= 256) 0 else w)
            out.write(if (h >= 256) 0 else h)
            out.write(0); out.write(0)
            writeShortLE(1); writeShortLE(32)
            writeIntLE(pngBytes.size)
            writeIntLE(22)
            out.write(pngBytes)
            out.flush()
        }
        return w to h
    }

    /** Encodes static AVIF (libaom-av1), TIFF (LZW), or GIF via bundled LGPL FFmpegKit. */
    private fun encodeStaticViaFfmpeg(
        context: Context,
        bmp: Bitmap,
        dest: File,
        format: OutputFormat,
        preset: SmartPreset
    ): Int {
        val tmpPng = SafeFileStore.newTempFile(context, "ffsrc", "png")
        try {
            FileOutputStream(tmpPng).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
            val args = when (format) {
                OutputFormat.AVIF -> {
                    val crf = when (preset) {
                        SmartPreset.SMALLEST -> "40"
                        SmartPreset.BALANCED -> "30"
                        SmartPreset.BEST_QUALITY -> "20"
                        SmartPreset.TARGET_SIZE -> "32"
                    }
                    // Ensure even dimensions for yuv420p AV1 still picture
                    arrayOf(
                        "-y", "-i", tmpPng.absolutePath,
                        "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2",
                        "-c:v", "libaom-av1", "-still-picture", "1",
                        "-crf", crf, "-b:v", "0", "-cpu-used", "6",
                        "-pix_fmt", "yuv420p", "-frames:v", "1",
                        dest.absolutePath
                    )
                }
                OutputFormat.TIFF -> arrayOf(
                    "-y", "-i", tmpPng.absolutePath,
                    "-c:v", "tiff", "-compression_algo", "lzw",
                    "-frames:v", "1",
                    dest.absolutePath
                )
                OutputFormat.GIF -> arrayOf(
                    "-y", "-i", tmpPng.absolutePath,
                    "-vf", "split[s0][s1];[s0]palettegen=max_colors=256[p];[s1][p]paletteuse=dither=bayer",
                    "-frames:v", "1",
                    dest.absolutePath
                )
                OutputFormat.PCX -> arrayOf("-y", "-i", tmpPng.absolutePath, "-c:v", "pcx", "-frames:v", "1", dest.absolutePath)
                OutputFormat.QOI -> arrayOf("-y", "-i", tmpPng.absolutePath, "-c:v", "qoi", "-frames:v", "1", dest.absolutePath)
                OutputFormat.JP2 -> arrayOf("-y", "-i", tmpPng.absolutePath, "-c:v", "jpeg2000", "-frames:v", "1", dest.absolutePath)
                OutputFormat.SGI -> arrayOf("-y", "-i", tmpPng.absolutePath, "-c:v", "sgi", "-frames:v", "1", dest.absolutePath)
                OutputFormat.HDR -> arrayOf("-y", "-i", tmpPng.absolutePath, "-c:v", "hdr", "-frames:v", "1", dest.absolutePath)
                else -> throw UnsupportedFileException("Unsupported image encoder: ${format.label}")
            }
            val session = com.arthenica.ffmpegkit.FFmpegKit.executeWithArguments(args)
            if (!com.arthenica.ffmpegkit.ReturnCode.isSuccess(session.returnCode) || !dest.exists() || dest.length() == 0L) {
                val tail = session.allLogsAsString?.takeLast(240).orEmpty()
                throw IllegalStateException("Could not encode ${format.label}. ${tail.lineSequence().lastOrNull().orEmpty()}")
            }
            return when (format) {
                OutputFormat.AVIF -> when (preset) {
                    SmartPreset.SMALLEST -> 40; SmartPreset.BALANCED -> 30; else -> 20
                }
                else -> 100
            }
        } finally {
            runCatching { tmpPng.delete() }
        }
    }

    private fun toCompressFormat(fmt: OutputFormat): Bitmap.CompressFormat = when (fmt) {
        OutputFormat.PNG -> Bitmap.CompressFormat.PNG
        OutputFormat.WEBP, OutputFormat.WEBP_LOSSLESS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (fmt == OutputFormat.WEBP_LOSSLESS) Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP_LOSSY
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
