package com.a2z.studio.engine

import android.content.Context
import android.net.Uri
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.OutputItem
import com.a2z.studio.model.TaskConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.ar.ArArchiveEntry
import org.apache.commons.compress.archivers.ar.ArArchiveOutputStream
import org.apache.commons.compress.archivers.cpio.CpioArchiveEntry
import org.apache.commons.compress.archivers.cpio.CpioArchiveOutputStream
import org.apache.commons.compress.archivers.jar.JarArchiveEntry
import org.apache.commons.compress.archivers.jar.JarArchiveOutputStream
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.archivers.zip.ZipArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext

object ArchiveProcessor {
    private const val MAX_EXTRACTED_BYTES = 2L * 1024L * 1024L * 1024L // 2 GB zip-bomb guard

    private fun ioBufferSize(context: Context): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        return if (am.isLowRamDevice || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
            64 * 1024
        } else 128 * 1024
    }

    suspend fun createArchive(
        context: Context,
        files: List<InputFileInfo>,
        config: TaskConfig,
        onProgress: (Float, String) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        val fmt = config.outputFormat
        val staged = SafeFileStore.newTempFile(context, "arc", fmt.ext)
        val totalBytes = files.sumOf { it.sizeBytes.coerceAtLeast(1L) }.coerceAtLeast(1L)
        var written = 0L
        val buf = ByteArray(ioBufferSize(context))

        when (fmt) {
            OutputFormat.SEVEN_Z -> {
                SevenZOutputFile(staged).use { sz ->
                    files.forEach { info ->
                        coroutineContext.ensureActive()
                        val safeName = SafeFileStore.sanitizeFilename(info.displayName)
                        val tmpIn = if (info.sizeBytes <= 0L) SafeFileStore.copyUriToTemp(context, Uri.parse(info.uriString), info.detectedExt) else null
                        try {
                            val entry = SevenZArchiveEntry().apply {
                                name = safeName
                                size = tmpIn?.length() ?: info.sizeBytes.coerceAtLeast(0L)
                            }
                            sz.putArchiveEntry(entry)
                            val stream = tmpIn?.inputStream() ?: context.contentResolver.openInputStream(Uri.parse(info.uriString))
                            stream?.use { inp ->
                                while (true) {
                                    val n = inp.read(buf)
                                    if (n <= 0) break
                                    sz.write(buf, 0, n)
                                    written += n
                                    onProgress((written.toFloat() / totalBytes).coerceIn(0f, 0.96f), "Packing 7z: ${info.displayName}")
                                }
                            }
                            sz.closeArchiveEntry()
                        } finally {
                            tmpIn?.let { runCatching { it.delete() } }
                        }
                    }
                    sz.finish()
                }
            }
            OutputFormat.TAR, OutputFormat.TAR_GZ, OutputFormat.TAR_BZ2, OutputFormat.TAR_XZ -> {
                val baseOut = BufferedOutputStream(FileOutputStream(staged))
                val compOut = when (fmt) {
                    OutputFormat.TAR_XZ -> XZCompressorOutputStream(baseOut)
                    OutputFormat.TAR_BZ2 -> BZip2CompressorOutputStream(baseOut)
                    OutputFormat.TAR_GZ -> GzipCompressorOutputStream(baseOut)
                    else -> baseOut
                }
                TarArchiveOutputStream(compOut).use { tos ->
                    tos.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                    files.forEach { info ->
                        coroutineContext.ensureActive()
                        val tmpIn = if (info.sizeBytes <= 0L) SafeFileStore.copyUriToTemp(context, Uri.parse(info.uriString), info.detectedExt) else null
                        try {
                            val entry = TarArchiveEntry(SafeFileStore.sanitizeFilename(info.displayName))
                            entry.size = tmpIn?.length() ?: info.sizeBytes.coerceAtLeast(0L)
                            tos.putArchiveEntry(entry)
                            val stream = tmpIn?.inputStream() ?: context.contentResolver.openInputStream(Uri.parse(info.uriString))
                            stream?.use { inp ->
                                while (true) {
                                    val n = inp.read(buf)
                                    if (n <= 0) break
                                    tos.write(buf, 0, n)
                                    written += n
                                    onProgress((written.toFloat() / totalBytes).coerceIn(0f, 0.96f), "Packing ${info.displayName}")
                                }
                            }
                            tos.closeArchiveEntry()
                        } finally {
                            tmpIn?.let { runCatching { it.delete() } }
                        }
                    }
                    tos.finish()
                }
            }
            OutputFormat.JAR -> {
                JarArchiveOutputStream(BufferedOutputStream(FileOutputStream(staged))).use { jos ->
                    files.forEach { info ->
                        coroutineContext.ensureActive()
                        jos.putArchiveEntry(JarArchiveEntry(SafeFileStore.sanitizeFilename(info.displayName)))
                        context.contentResolver.openInputStream(Uri.parse(info.uriString))?.use { inp ->
                            while (true) {
                                val n = inp.read(buf)
                                if (n <= 0) break
                                jos.write(buf, 0, n)
                                written += n
                                onProgress((written.toFloat() / totalBytes).coerceIn(0f, 0.96f), "Packing ${info.displayName}")
                            }
                        }
                        jos.closeArchiveEntry()
                    }
                    jos.finish()
                }
            }
            OutputFormat.CPIO -> {
                CpioArchiveOutputStream(BufferedOutputStream(FileOutputStream(staged))).use { cos ->
                    files.forEach { info ->
                        coroutineContext.ensureActive()
                        val name = SafeFileStore.sanitizeFilename(info.displayName)
                        val tmpIn = if (info.sizeBytes <= 0L) SafeFileStore.copyUriToTemp(context, Uri.parse(info.uriString), info.detectedExt) else null
                        try {
                            val entry = CpioArchiveEntry(name, tmpIn?.length() ?: info.sizeBytes.coerceAtLeast(0L))
                            cos.putArchiveEntry(entry)
                            val stream = tmpIn?.inputStream() ?: context.contentResolver.openInputStream(Uri.parse(info.uriString))
                            stream?.use { inp ->
                                while (true) {
                                    val n = inp.read(buf)
                                    if (n <= 0) break
                                    cos.write(buf, 0, n)
                                    written += n
                                    onProgress((written.toFloat() / totalBytes).coerceIn(0f, 0.96f), "Packing ${info.displayName}")
                                }
                            }
                            cos.closeArchiveEntry()
                        } finally {
                            tmpIn?.let { runCatching { it.delete() } }
                        }
                    }
                    cos.finish()
                }
            }
            OutputFormat.AR -> {
                ArArchiveOutputStream(BufferedOutputStream(FileOutputStream(staged))).use { aos ->
                    val usedArNames = mutableSetOf<String>()
                    files.forEach { info ->
                        coroutineContext.ensureActive()
                        val cleanBase = SafeFileStore.sanitizeFilename(info.displayName)
                        var shortName = cleanBase.take(16)
                        var idx = 1
                        while (!usedArNames.add(shortName)) {
                            val suffix = "_$idx"
                            shortName = cleanBase.take(16 - suffix.length) + suffix
                            idx++
                        }
                        val tmpIn = if (info.sizeBytes <= 0L) SafeFileStore.copyUriToTemp(context, Uri.parse(info.uriString), info.detectedExt) else null
                        try {
                            aos.putArchiveEntry(ArArchiveEntry(shortName, tmpIn?.length() ?: info.sizeBytes.coerceAtLeast(0L)))
                            val stream = tmpIn?.inputStream() ?: context.contentResolver.openInputStream(Uri.parse(info.uriString))
                            stream?.use { inp ->
                                while (true) {
                                    val n = inp.read(buf)
                                    if (n <= 0) break
                                    aos.write(buf, 0, n)
                                    written += n
                                    onProgress((written.toFloat() / totalBytes).coerceIn(0f, 0.96f), "Packing ${info.displayName}")
                                }
                            }
                            aos.closeArchiveEntry()
                        } finally {
                            tmpIn?.let { runCatching { it.delete() } }
                        }
                    }
                    aos.finish()
                }
            }
            else -> {
                ZipOutputStream(BufferedOutputStream(FileOutputStream(staged))).use { zos ->
                    val usedNames = mutableSetOf<String>()
                    files.forEach { info ->
                        coroutineContext.ensureActive()
                        val safe = SafeFileStore.sanitizeFilename(info.displayName)
                        var entryName = safe
                        var idx = 1
                        while (!usedNames.add(entryName)) {
                            val base = Formatters.baseNameWithoutExt(safe)
                            val ext = Formatters.extensionOf(safe)
                            entryName = if (ext.isNotEmpty()) "${base}_$idx.$ext" else "${base}_$idx"
                            idx++
                        }
                        zos.putNextEntry(ZipEntry(entryName))
                        context.contentResolver.openInputStream(Uri.parse(info.uriString))?.use { inp ->
                            while (true) {
                                val n = inp.read(buf)
                                if (n <= 0) break
                                zos.write(buf, 0, n)
                                written += n
                                onProgress((written.toFloat() / totalBytes).coerceIn(0f, 0.96f), "Zipping ${info.displayName}")
                            }
                        }
                        zos.closeEntry()
                    }
                }
            }
        }

        val prefix = config.advanced.renamePrefix.trim().ifBlank {
            if (files.size == 1) Formatters.baseNameWithoutExt(files.first().displayName) else "A2Z_Archive"
        }
        val (saved, uri) = SafeFileStore.promoteToPersistentOutput(context, staged, "$prefix.${fmt.ext}", fmt.mime, FileCategory.ARCHIVE)
        OutputItem(saved.absolutePath, uri.toString(), saved.name, fmt.mime, saved.length(), totalBytes, extraSummary = "${files.size} file(s) · ${fmt.label}")
    }

    suspend fun extractArchive(
        context: Context,
        input: InputFileInfo,
        password: String?,
        onProgress: (Float, String) -> Unit
    ): List<OutputItem> = withContext(Dispatchers.IO) {
        val extDir = File(SafeFileStore.stagingDir(context), "ext_${System.nanoTime()}").apply { mkdirs() }
        val outputs = mutableListOf<OutputItem>()
        val buf = ByteArray(ioBufferSize(context))
        var totalExtracted = 0L

        fun copyBounded(readFn: (ByteArray) -> Int, dest: File) {
            dest.parentFile?.mkdirs()
            FileOutputStream(dest).use { out ->
                while (true) {
                    val n = readFn(buf)
                    if (n <= 0) break
                    totalExtracted += n
                    if (totalExtracted > MAX_EXTRACTED_BYTES) {
                        throw IllegalStateException("Archive exceeded the 2 GB safety extraction cap.")
                    }
                    out.write(buf, 0, n)
                }
            }
        }

        try {
            val uri = Uri.parse(input.uriString)
            onProgress(0.15f, "Inspecting ${input.displayName}")
            when (input.detectedExt.lowercase()) {
                "zip", "jar" -> {
                    context.contentResolver.openInputStream(uri)?.use { raw ->
                        ZipArchiveInputStream(BufferedInputStream(raw)).use { zis ->
                            while (true) {
                                coroutineContext.ensureActive()
                                val entry = zis.nextEntry ?: break
                                if (entry.isDirectory) continue
                                if (entry.generalPurposeBit?.usesEncryption() == true) {
                                    throw PasswordRequiredException("This ZIP archive is password-protected.")
                                }
                                val safe = SafeFileStore.safeZipEntryFile(extDir, entry.name)
                                onProgress(0.45f, "Extracting ${safe.name}")
                                copyBounded({ zis.read(it) }, safe)
                            }
                        }
                    } ?: throw CorruptFileException("Could not read archive.")
                }
                "7z" -> {
                    val tmp = SafeFileStore.copyUriToTemp(context, uri, "7z")
                    try {
                        val builder = SevenZFile.builder().setFile(tmp)
                        if (!password.isNullOrEmpty()) builder.setPassword(password)
                        builder.get().use { sz ->
                            while (true) {
                                coroutineContext.ensureActive()
                                val entry = sz.nextEntry ?: break
                                if (entry.isDirectory) continue
                                val safe = SafeFileStore.safeZipEntryFile(extDir, entry.name)
                                onProgress(0.45f, "Extracting ${safe.name}")
                                copyBounded({ sz.read(it) }, safe)
                            }
                        }
                    } catch (e: Exception) {
                        if (e.message?.contains("password", true) == true) {
                            throw PasswordRequiredException("This 7z archive is encrypted.")
                        }
                        throw e
                    } finally {
                        runCatching { tmp.delete() }
                    }
                }
                "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "tar.gz", "tar.bz2", "tar.xz" -> {
                    context.contentResolver.openInputStream(uri)?.use { raw ->
                        val ext = input.detectedExt.lowercase()
                        val buffered = BufferedInputStream(raw)
                        val inner = when (ext) {
                            "gz", "tgz", "tar.gz" -> GzipCompressorInputStream(buffered)
                            "bz2", "tbz2", "tar.bz2" -> BZip2CompressorInputStream(buffered)
                            "xz", "txz", "tar.xz" -> XZCompressorInputStream(buffered)
                            else -> buffered
                        }
                        if (input.displayName.lowercase().contains(".tar") || ext in setOf("tar", "tgz", "tbz2", "txz")) {
                            TarArchiveInputStream(inner).use { tis ->
                                while (true) {
                                    coroutineContext.ensureActive()
                                    val entry = tis.nextEntry ?: break
                                    if (entry.isDirectory) continue
                                    val safe = SafeFileStore.safeZipEntryFile(extDir, entry.name)
                                    onProgress(0.45f, "Extracting ${safe.name}")
                                    copyBounded({ tis.read(it) }, safe)
                                }
                            }
                        } else {
                            val singleName = Formatters.baseNameWithoutExt(input.displayName).ifBlank { "extracted_file" }
                            val safe = SafeFileStore.safeZipEntryFile(extDir, singleName)
                            copyBounded({ inner.read(it) }, safe)
                        }
                    }
                }
                else -> throw UnsupportedFileException("Archive format .${input.detectedExt} is not supported for extraction.")
            }

            val extractedFiles = extDir.walkTopDown().filter { it.isFile }.toList()
            if (extractedFiles.isEmpty()) throw CorruptFileException("Archive contained no extractable files.")
            extractedFiles.forEachIndexed { idx, file ->
                onProgress(0.75f + (idx.toFloat() / extractedFiles.size) * 0.2f, "Saving ${file.name}")
                val (saved, shareUri) = SafeFileStore.promoteToPersistentOutput(
                    context, file, file.name, "application/octet-stream", FileCategory.ARCHIVE
                )
                outputs += OutputItem(saved.absolutePath, shareUri.toString(), saved.name, "application/octet-stream", saved.length(), input.sizeBytes / extractedFiles.size.coerceAtLeast(1), input.uriString, extraSummary = "Extracted safely")
            }
        } finally {
            runCatching { extDir.deleteRecursively() }
        }
        outputs
    }

    suspend fun computeChecksum(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        onProgress: (Float, String) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        val algo = config.advanced.hashAlgorithm.ifBlank { "SHA-256" }
        val md = MessageDigest.getInstance(algo)
        val buf = ByteArray(ioBufferSize(context))
        var read = 0L
        val total = input.sizeBytes.coerceAtLeast(1L)

        context.contentResolver.openInputStream(Uri.parse(input.uriString))?.use { inp ->
            while (true) {
                coroutineContext.ensureActive()
                val n = inp.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
                read += n
                onProgress((read.toFloat() / total).coerceIn(0f, 0.98f), "Hashing with $algo")
            }
        } ?: throw CorruptFileException("Cannot open file to compute checksum.")

        val hex = md.digest().joinToString("") { "%02x".format(it) }
        val report = buildString {
            appendLine("File: ${input.displayName}")
            appendLine("Detected: ${input.magicDescription} (.${input.detectedExt})")
            appendLine("Size: ${Formatters.bytes(input.sizeBytes)} (${input.sizeBytes} bytes)")
            appendLine("Algorithm: $algo")
            appendLine("Digest: $hex")
            if (input.width > 0 && input.height > 0) appendLine("Dimensions: ${input.width} x ${input.height}")
            if (input.durationMs > 0) appendLine("Duration: ${Formatters.duration(input.durationMs)}")
            if (input.pageCount > 0) appendLine("PDF Pages: ${input.pageCount}")
        }
        val staged = SafeFileStore.newTempFile(context, "hash", "txt")
        staged.writeText(report, Charsets.UTF_8)
        val (saved, uri) = SafeFileStore.promoteToPersistentOutput(
            context, staged, "${Formatters.baseNameWithoutExt(input.displayName)}_${algo.lowercase()}.txt", "text/plain", FileCategory.ARCHIVE
        )
        OutputItem(saved.absolutePath, uri.toString(), saved.name, "text/plain", saved.length(), input.sizeBytes, input.uriString, extraSummary = "$algo: $hex")
    }
}
