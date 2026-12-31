package com.a2z.studio.engine

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.InputFileInfo
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.InputStream
import java.util.Locale

/**
 * Streams headers and metadata only (never loads large files into memory).
 * Sniffs magic bytes to classify type accurately even when file extensions lie.
 */
object FileInspector {

    suspend fun inspect(context: Context, uri: Uri): InputFileInfo = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
        var sizeBytes = 0L

        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) displayName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }

        if (sizeBytes <= 0L) {
            runCatching {
                resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) sizeBytes = afd.length
                }
            }
        }

        val mimeFromResolver = runCatching { resolver.getType(uri) }.getOrNull().orEmpty()
        val extHint = Formatters.extensionOf(displayName)

        // Read first 64 bytes for magic-byte sniffing
        val header = ByteArray(64)
        var headerLen = 0
        var openFailed = false
        try {
            resolver.openInputStream(uri)?.use { stream ->
                headerLen = readUpTo(stream, header)
            } ?: run { openFailed = true }
        } catch (_: Exception) {
            openFailed = true
        }

        if (openFailed || (sizeBytes == 0L && headerLen == 0)) {
            return@withContext InputFileInfo(
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = mimeFromResolver.ifBlank { "application/octet-stream" },
                detectedExt = extHint,
                category = categorize(mimeFromResolver, extHint),
                sizeBytes = sizeBytes,
                isCorrupt = true,
                magicDescription = "File is empty or unreadable"
            )
        }

        val sniffed = sniffMagic(header, headerLen)
        val detectedExt = sniffed?.first ?: extHint
        val magicDesc = sniffed?.second ?: mimeFromResolver.ifBlank { "Unknown binary" }
        val mime = when {
            mimeFromResolver.isNotBlank() && mimeFromResolver != "application/octet-stream" -> mimeFromResolver
            else -> mimeForExt(detectedExt)
        }
        val category = categorize(mime, detectedExt)

        var width = 0
        var height = 0
        var durationMs = 0L
        var bitrateBps = 0L
        var frameRate = 0f
        var codecHint = ""
        var pageCount = 0
        var archiveEntries = 0
        var isPasswordProtected = false
        var isCorrupt = false

        when (category) {
            FileCategory.IMAGE -> {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                runCatching {
                    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                }.onFailure { isCorrupt = true }
                width = opts.outWidth.coerceAtLeast(0)
                height = opts.outHeight.coerceAtLeast(0)
                if (width == 0 || height == 0) {
                    // Exotic formats (AVIF/HEIC/TIFF/TGA/PPM/PGM/PBM/ICO/QOI/PCX/SGI/HDR/JP2) decode via FFmpegKit fallback
                    if (detectedExt !in setOf("heic", "heif", "avif", "tiff", "tif", "tga", "ppm", "pgm", "pbm", "ico", "qoi", "jp2", "j2k", "pcx", "sgi", "hdr", "dng", "raw", "cr2", "nef", "arw")) {
                        isCorrupt = true
                    }
                }
            }

            FileCategory.VIDEO, FileCategory.AUDIO -> {
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, uri)
                    width = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    bitrateBps = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
                    val metaMime = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
                    codecHint = metaMime.substringAfter('/').uppercase(Locale.US)
                    val frameCount = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toFloatOrNull()
                    if (frameCount != null && durationMs > 0L) {
                        frameRate = (frameCount / (durationMs / 1000f)).coerceIn(1f, 240f)
                    }
                } catch (_: Exception) {
                    // Container like MKV/FLAC/OGG may not parse in MediaMetadataRetriever; FFmpeg handles it.
                    codecHint = detectedExt.uppercase(Locale.US)
                } finally {
                    runCatching { mmr.release() }
                }
            }

            FileCategory.DOCUMENT -> {
                if (detectedExt == "pdf") {
                    try {
                        resolver.openInputStream(uri)?.use { stream ->
                            PDDocument.load(stream).use { doc ->
                                pageCount = doc.numberOfPages
                                if (doc.isEncrypted) isPasswordProtected = true
                            }
                        }
                    } catch (_: InvalidPasswordException) {
                        isPasswordProtected = true
                    } catch (_: Exception) {
                        isCorrupt = true
                    }
                }
            }

            FileCategory.ARCHIVE -> {
                if (detectedExt == "zip") {
                    runCatching {
                        resolver.openInputStream(uri)?.use { stream ->
                            org.apache.commons.compress.archivers.zip.ZipArchiveInputStream(stream).use { zis ->
                                var count = 0
                                while (count < 2000) {
                                    val entry = zis.nextEntry ?: break
                                    count++
                                    if (entry.generalPurposeBit?.usesEncryption() == true) {
                                        isPasswordProtected = true
                                    }
                                }
                                archiveEntries = count
                            }
                        }
                    }.onFailure { isCorrupt = true }
                } else if (detectedExt == "7z") {
                    // Quick header peek only for 7z without unpacking
                    codecHint = "7-Zip"
                    val tempProbe = runCatching {
                        val tmp = File(context.cacheDir, "staging/probe_${System.nanoTime()}.7z")
                        tmp.parentFile?.mkdirs()
                        if (sizeBytes < 64L * 1024L * 1024L) {
                            resolver.openInputStream(uri)?.use { inp -> tmp.outputStream().use { out -> inp.copyTo(out) } }
                            SevenZFile.builder().setFile(tmp).get().use { sz ->
                                var count = 0
                                while (sz.nextEntry != null && count < 2000) count++
                                archiveEntries = count
                            }
                        }
                        tmp.delete()
                    }
                    if (tempProbe.isFailure) {
                        val msg = tempProbe.exceptionOrNull()?.message.orEmpty()
                        if (msg.contains("password", true)) isPasswordProtected = true
                    }
                }
            }
        }

        InputFileInfo(
            uriString = uri.toString(),
            displayName = displayName,
            mimeType = mime,
            detectedExt = detectedExt,
            category = category,
            sizeBytes = sizeBytes,
            width = width,
            height = height,
            durationMs = durationMs,
            pageCount = pageCount,
            archiveEntries = archiveEntries,
            bitrateBps = bitrateBps,
            frameRate = frameRate,
            codecHint = codecHint.ifBlank { detectedExt.uppercase(Locale.US) },
            isPasswordProtected = isPasswordProtected,
            isCorrupt = isCorrupt,
            magicDescription = magicDesc
        )
    }

    private fun readUpTo(stream: InputStream, buf: ByteArray): Int {
        var total = 0
        while (total < buf.size) {
            val n = stream.read(buf, total, buf.size - total)
            if (n <= 0) break
            total += n
        }
        return total
    }

    private fun sniffMagic(b: ByteArray, len: Int): Pair<String, String>? {
        if (len < 4) return null
        fun u(i: Int) = b[i].toInt() and 0xFF
        return when {
            u(0) == 0xFF && u(1) == 0xD8 && u(2) == 0xFF -> "jpg" to "JPEG image"
            u(0) == 0x89 && u(1) == 0x50 && u(2) == 0x4E && u(3) == 0x47 -> "png" to "PNG image"
            len >= 12 && b.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "RIFF" &&
                b.copyOfRange(8, 12).toString(Charsets.US_ASCII) == "WEBP" -> "webp" to "WebP image"
            len >= 12 && b.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "RIFF" &&
                b.copyOfRange(8, 12).toString(Charsets.US_ASCII) == "WAVE" -> "wav" to "WAV audio"
            u(0) == 0x47 && u(1) == 0x49 && u(2) == 0x46 -> "gif" to "GIF image"
            u(0) == 0x42 && u(1) == 0x4D -> "bmp" to "BMP image"
            (u(0) == 0x49 && u(1) == 0x49 && u(2) == 0x2A && u(3) == 0x00) ||
                (u(0) == 0x4D && u(1) == 0x4D && u(2) == 0x00 && u(3) == 0x2A) -> "tiff" to "TIFF image"
            u(0) == 0x00 && u(1) == 0x00 && u(2) == 0x01 && u(3) == 0x00 -> "ico" to "ICO icon"
            len >= 4 && b.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "qoif" -> "qoi" to "QOI image"
            u(0) == 0x50 && (u(1) == 0x36 || u(1) == 0x35 || u(1) == 0x34) -> "ppm" to "Netpbm image"
            u(0) == 0x25 && u(1) == 0x50 && u(2) == 0x44 && u(3) == 0x46 -> "pdf" to "PDF document"
            u(0) == 0x50 && u(1) == 0x4B && (u(2) == 0x03 || u(2) == 0x05) -> "zip" to "ZIP archive"
            u(0) == 0x1F && u(1) == 0x8B -> "gz" to "GZIP archive"
            u(0) == 0x42 && u(1) == 0x5A && u(2) == 0x68 -> "bz2" to "BZIP2 archive"
            len >= 6 && u(0) == 0xFD && u(1) == 0x37 && u(2) == 0x7A && u(3) == 0x58 && u(4) == 0x5A -> "xz" to "XZ archive"
            len >= 6 && u(0) == 0x37 && u(1) == 0x7A && u(2) == 0xBC && u(3) == 0xAF -> "7z" to "7-Zip archive"
            u(0) == 0x1A && u(1) == 0x45 && u(2) == 0xDF && u(3) == 0xA3 -> "mkv" to "Matroska / WebM"
            len >= 4 && b.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "fLaC" -> "flac" to "FLAC audio"
            len >= 4 && b.copyOfRange(0, 4).toString(Charsets.US_ASCII) == "OggS" -> "ogg" to "Ogg container"
            len >= 3 && b.copyOfRange(0, 3).toString(Charsets.US_ASCII) == "ID3" -> "mp3" to "MP3 audio"
            u(0) == 0xFF && (u(1) and 0xE0) == 0xE0 -> "mp3" to "MPEG audio"
            len >= 12 && b.copyOfRange(4, 8).toString(Charsets.US_ASCII) == "ftyp" -> {
                val brand = b.copyOfRange(8, 12).toString(Charsets.US_ASCII).lowercase(Locale.US)
                when {
                    brand.startsWith("heic") || brand.startsWith("heix") || brand.startsWith("mif1") -> "heic" to "HEIF image"
                    brand.startsWith("avif") || brand.startsWith("avis") -> "avif" to "AVIF image"
                    brand.startsWith("m4a") -> "m4a" to "M4A audio"
                    brand.startsWith("qt") -> "mov" to "QuickTime video"
                    else -> "mp4" to "MP4 media"
                }
            }
            else -> null
        }
    }

    private fun categorize(mime: String, ext: String): FileCategory = when {
        mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "jpe", "png", "webp", "heic", "heif", "bmp", "dib", "gif", "avif", "tiff", "tif", "ico", "tga", "ppm", "pgm", "pbm", "dng", "raw", "cr2", "nef", "arw", "jp2", "j2k", "qoi", "pcx", "sgi", "hdr") ->
            FileCategory.IMAGE
        mime.startsWith("video/") || ext in setOf("mp4", "mov", "mkv", "webm", "avi", "flv", "3gp", "m4v", "wmv", "mpg", "mpeg", "ts", "ogv") ->
            FileCategory.VIDEO
        mime.startsWith("audio/") || ext in setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma", "alac", "aiff", "ac3", "eac3", "mp2", "wv", "tta", "au", "caf", "amr", "spx", "w64") ->
            FileCategory.AUDIO
        ext in setOf("zip", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "7z", "tar.gz", "tar.bz2", "tar.xz", "jar", "cpio", "ar") ->
            FileCategory.ARCHIVE
        mime == "application/pdf" || mime.startsWith("text/") || ext in setOf("pdf", "txt", "json", "csv", "tsv", "md", "xml", "html", "htm", "log") ->
            FileCategory.DOCUMENT
        else -> FileCategory.ARCHIVE
    }

    private fun mimeForExt(ext: String): String = when (ext.lowercase(Locale.US)) {
        "jpg", "jpeg", "jpe" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "avif" -> "image/avif"
        "heic", "heif" -> "image/heic"
        "bmp", "dib" -> "image/bmp"
        "tiff", "tif" -> "image/tiff"
        "ico" -> "image/x-icon"
        "tga" -> "image/x-tga"
        "ppm" -> "image/x-portable-pixmap"
        "pgm" -> "image/x-portable-graymap"
        "pbm" -> "image/x-portable-bitmap"
        "qoi" -> "image/qoi"
        "pcx" -> "image/x-pcx"
        "sgi" -> "image/sgi"
        "hdr" -> "image/vnd.radiance"
        "jp2", "j2k" -> "image/jp2"
        "gif" -> "image/gif"
        "mp4", "m4v" -> "video/mp4"
        "mov" -> "video/quicktime"
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "avi" -> "video/x-msvideo"
        "flv" -> "video/x-flv"
        "3gp" -> "video/3gpp"
        "wmv" -> "video/x-ms-wmv"
        "mpg", "mpeg" -> "video/mpeg"
        "ts" -> "video/mp2t"
        "ogv" -> "video/ogg"
        "mp3", "mp2" -> "audio/mpeg"
        "m4a", "alac" -> "audio/mp4"
        "aac" -> "audio/aac"
        "flac" -> "audio/flac"
        "ogg", "opus", "spx" -> "audio/ogg"
        "wav", "w64" -> "audio/wav"
        "aiff" -> "audio/aiff"
        "ac3" -> "audio/ac3"
        "eac3" -> "audio/eac3"
        "wma" -> "audio/x-ms-wma"
        "wv" -> "audio/x-wavpack"
        "tta" -> "audio/x-tta"
        "au" -> "audio/basic"
        "caf" -> "audio/x-caf"
        "amr" -> "audio/amr"
        "pdf" -> "application/pdf"
        "json" -> "application/json"
        "csv" -> "text/csv"
        "tsv" -> "text/tab-separated-values"
        "xml" -> "application/xml"
        "html", "htm" -> "text/html"
        "md" -> "text/markdown"
        "txt", "log" -> "text/plain"
        "zip" -> "application/zip"
        "jar" -> "application/java-archive"
        "7z" -> "application/x-7z-compressed"
        "tar" -> "application/x-tar"
        "gz", "tgz", "tar.gz" -> "application/gzip"
        "bz2", "tbz2", "tar.bz2" -> "application/x-bzip2"
        "xz", "txz", "tar.xz" -> "application/x-xz"
        "cpio" -> "application/x-cpio"
        "ar" -> "application/x-archive"
        else -> "application/octet-stream"
    }
}
