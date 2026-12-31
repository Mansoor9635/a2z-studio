package com.a2z.studio.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.a2z.studio.model.FileCategory
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Atomic staging + safe publication helper.
 * Guarantees originals are never overwritten or deleted without explicit user consent.
 */
object SafeFileStore {
    const val OUTPUT_FOLDER = "A2Z Studio"

    data class SavedLocation(
        val uri: Uri,
        val folderLabel: String
    )

    fun stagingDir(context: Context): File = File(context.cacheDir, "staging").apply { mkdirs() }

    fun outputsDir(context: Context): File = File(context.filesDir, "outputs").apply { mkdirs() }

    fun newTempFile(context: Context, prefix: String, ext: String): File {
        val cleanExt = ext.trimStart('.').ifBlank { "bin" }
        return File(stagingDir(context), "${prefix}_${System.nanoTime()}.$cleanExt")
    }

    fun copyUriToTemp(context: Context, uri: Uri, extHint: String): File {
        val dest = newTempFile(context, "in", extHint)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                val buf = ByteArray(128 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    output.write(buf, 0, n)
                }
                output.flush()
            }
        } ?: throw IllegalStateException("Could not open input file stream.")
        return dest
    }

    fun promoteToPersistentOutput(
        context: Context,
        stagedFile: File,
        desiredName: String,
        mimeType: String,
        category: FileCategory
    ): Pair<File, Uri> {
        val safeName = sanitizeFilename(desiredName)
        var target = File(outputsDir(context), safeName)
        var counter = 1
        while (target.exists()) {
            val base = Formatters.baseNameWithoutExt(safeName)
            val ext = Formatters.extensionOf(safeName)
            target = File(outputsDir(context), if (ext.isNotEmpty()) "${base}_$counter.$ext" else "${base}_$counter")
            counter++
        }
        stagedFile.copyTo(target, overwrite = false)
        runCatching { stagedFile.delete() }
        val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
        return target to shareUri
    }

    /**
     * Resolves the correct MediaStore collection strictly from the OUTPUT MIME type
     * (never the input tool category, so e.g. Photo -> PDF goes to Downloads, Video -> MP3 goes to Music).
     */
    fun folderLabelForMime(mimeType: String): String {
        val mime = mimeType.lowercase()
        return when {
            mime.startsWith("image/") -> "Pictures/$OUTPUT_FOLDER"
            mime.startsWith("video/") -> "Movies/$OUTPUT_FOLDER"
            mime.startsWith("audio/") -> "Music/$OUTPUT_FOLDER"
            else -> "Download/$OUTPUT_FOLDER"
        }
    }

    /**
     * Publishes a copy to shared Pictures/Movies/Music/Downloads via MediaStore (never overwrites).
     * Automatically falls back to Downloads if a strict media table rejects an uncommon MIME subtype
     * (e.g. image/x-tga, image/qoi, audio/x-caf, etc.).
     */
    fun saveCopyToSharedStorage(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String,
        category: FileCategory? = null
    ): Uri? = saveCopyWithLocation(context, sourceFile, displayName, mimeType)?.uri

    fun saveCopyWithLocation(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String
    ): SavedLocation? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        if (!sourceFile.exists() || sourceFile.length() <= 0L) return null
        val normalizedMime = mimeType.trim().lowercase().ifBlank { "application/octet-stream" }
        val safeName = sanitizeFilename(displayName)

        val primary = when {
            normalizedMime.startsWith("image/") ->
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/$OUTPUT_FOLDER"
            normalizedMime.startsWith("video/") ->
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/$OUTPUT_FOLDER"
            normalizedMime.startsWith("audio/") ->
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MUSIC}/$OUTPUT_FOLDER"
            else ->
                MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/$OUTPUT_FOLDER"
        }

        val candidates = buildList {
            add(primary to normalizedMime)
            if (primary.first != MediaStore.Downloads.EXTERNAL_CONTENT_URI) {
                add((MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/$OUTPUT_FOLDER") to normalizedMime)
            }
            add((MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/$OUTPUT_FOLDER") to "application/octet-stream")
        }.distinct()

        val resolver = context.contentResolver
        for ((target, mimeToUse) in candidates) {
            val (collection, relativePath) = target
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeToUse)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val itemUri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: continue
            val copied = runCatching {
                val out = resolver.openOutputStream(itemUri) ?: error("Output stream unavailable")
                out.use { dst ->
                    FileInputStream(sourceFile).use { inp ->
                        val buf = ByteArray(128 * 1024)
                        while (true) {
                            val n = inp.read(buf)
                            if (n <= 0) break
                            dst.write(buf, 0, n)
                        }
                        dst.flush()
                    }
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                true
            }.getOrDefault(false)
            if (copied) {
                return SavedLocation(itemUri, relativePath)
            } else {
                runCatching { resolver.delete(itemUri, null, null) }
            }
        }
        return null
    }

    fun stagingSizeBytes(context: Context): Long =
        stagingDir(context).walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun clearStaging(context: Context): Long {
        val dir = stagingDir(context)
        val freed = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        dir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        return freed
    }

    fun renameOutput(context: Context, filePath: String, newBaseName: String): Pair<File, Uri>? {
        val oldFile = File(filePath)
        if (!oldFile.exists()) return null
        val ext = Formatters.extensionOf(oldFile.name)
        val clean = sanitizeFilename(newBaseName.trim())
        if (clean.isEmpty()) return null
        val finalName = if (ext.isNotEmpty() && !clean.endsWith(".$ext", true)) "$clean.$ext" else clean
        val newFile = File(oldFile.parentFile, finalName)
        if (newFile.exists()) return null
        if (!oldFile.renameTo(newFile)) return null
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", newFile)
        return newFile to uri
    }

    fun sanitizeFilename(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "output" }

    /** Ensures extracted archive paths stay strictly inside destDir (Zip Slip protection). */
    fun safeZipEntryFile(destDir: File, entryName: String): File {
        val canonicalBase = destDir.canonicalPath
        val outFile = File(destDir, entryName)
        val canonicalOut = outFile.canonicalPath
        if (!canonicalOut.startsWith(canonicalBase + File.separator) && canonicalOut != canonicalBase) {
            throw SecurityException("Blocked unsafe archive path: $entryName")
        }
        return outFile
    }
}
