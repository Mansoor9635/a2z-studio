package com.a2z.studio.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.OutputItem
import com.a2z.studio.model.SmartPreset
import com.a2z.studio.model.TaskConfig
import com.a2z.studio.model.ToolId
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.multipdf.Splitter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext

object DocumentProcessor {

    private val prettyJson = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val compactJson = Json { prettyPrint = false; ignoreUnknownKeys = true }

    suspend fun compressPdf(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        password: String?,
        onProgress: (Float, String) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        val staged = SafeFileStore.newTempFile(context, "pdfc", "pdf")
        onProgress(0.2f, "Opening PDF stream")
        loadPdf(context, Uri.parse(input.uriString), password).use { doc ->
            if (doc.numberOfPages <= 0) throw CorruptFileException("${input.displayName} has no readable pages.")
            doc.setAllSecurityToBeRemoved(true)
            if (config.advanced.stripMetadata) {
                doc.documentInformation = PDDocumentInformation()
            }
            if (config.advanced.pdfDownsample) {
                val quality = when (config.preset) {
                    SmartPreset.SMALLEST -> 0.45f
                    SmartPreset.BALANCED -> 0.65f
                    SmartPreset.BEST_QUALITY -> 0.82f
                    SmartPreset.TARGET_SIZE -> 0.55f
                }
                val total = doc.numberOfPages.coerceAtLeast(1)
                doc.pages.forEachIndexed { idx, page ->
                    coroutineContext.ensureActive()
                    onProgress(0.2f + (idx.toFloat() / total) * 0.6f, "Optimizing page ${idx + 1}/$total")
                    val res = page.resources ?: return@forEachIndexed
                    for (name in res.xObjectNames) {
                        val xo = runCatching { res.getXObject(name) }.getOrNull()
                        if (xo is PDImageXObject && xo.width > 600) {
                            runCatching {
                                val bmp = xo.image
                                val recompressed = JPEGFactory.createFromImage(doc, bmp, quality)
                                if (recompressed.stream.length < xo.stream.length) {
                                    res.put(name, recompressed)
                                }
                                bmp.recycle()
                            }
                        }
                    }
                }
            }
            doc.save(staged)
        }
        val outName = "${Formatters.baseNameWithoutExt(input.displayName)}_compressed.pdf"
        val (savedFile, shareUri) = SafeFileStore.promoteToPersistentOutput(
            context, staged, outName, "application/pdf", FileCategory.DOCUMENT
        )
        OutputItem(
            filePath = savedFile.absolutePath,
            contentUri = shareUri.toString(),
            displayName = savedFile.name,
            mimeType = "application/pdf",
            sizeBytes = savedFile.length(),
            originalSizeBytes = input.sizeBytes,
            originalUri = input.uriString,
            extraSummary = if (config.advanced.pdfDownsample) "Stream + images optimized" else "Lossless stream deflate"
        )
    }

    suspend fun mergePdfs(
        context: Context,
        files: List<InputFileInfo>,
        config: TaskConfig,
        onProgress: (Float, String) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        if (files.size < 2) {
            throw IllegalStateException("Select at least 2 PDF files to combine.")
        }
        val staged = SafeFileStore.newTempFile(context, "pdfm", "pdf")
        val merger = PDFMergerUtility()
        merger.destinationFileName = staged.absolutePath
        val tempInputs = mutableListOf<File>()
        try {
            files.forEachIndexed { i, info ->
                coroutineContext.ensureActive()
                onProgress((i.toFloat() / files.size.coerceAtLeast(1)) * 0.7f, "Staging PDF ${i + 1}/${files.size}")
                val tmp = SafeFileStore.copyUriToTemp(context, Uri.parse(info.uriString), "pdf")
                tempInputs += tmp
                merger.addSource(tmp)
            }
            onProgress(0.85f, "Merging losslessly")
            merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly())
        } finally {
            tempInputs.forEach { runCatching { it.delete() } }
        }
        val name = config.advanced.renamePrefix.trim().ifBlank { "A2Z_Merged" }
        val (savedFile, shareUri) = SafeFileStore.promoteToPersistentOutput(
            context, staged, "$name.pdf", "application/pdf", FileCategory.DOCUMENT
        )
        OutputItem(
            filePath = savedFile.absolutePath,
            contentUri = shareUri.toString(),
            displayName = savedFile.name,
            mimeType = "application/pdf",
            sizeBytes = savedFile.length(),
            originalSizeBytes = files.sumOf { it.sizeBytes },
            extraSummary = "${files.size} PDFs merged losslessly"
        )
    }

    suspend fun splitPdf(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        password: String?,
        onProgress: (Float, String) -> Unit
    ): List<OutputItem> = withContext(Dispatchers.IO) {
        val outItems = mutableListOf<OutputItem>()
        loadPdf(context, Uri.parse(input.uriString), password).use { doc ->
            val totalPages = doc.numberOfPages
            if (config.advanced.splitEveryPage) {
                val splitter = Splitter()
                val parts = splitter.split(doc)
                parts.forEachIndexed { i, part ->
                    coroutineContext.ensureActive()
                    onProgress(i.toFloat() / parts.size.coerceAtLeast(1), "Writing page ${i + 1}/${parts.size}")
                    val staged = SafeFileStore.newTempFile(context, "pdfs", "pdf")
                    part.use { it.save(staged) }
                    val name = "${Formatters.baseNameWithoutExt(input.displayName)}_p${i + 1}.pdf"
                    val (saved, uri) = SafeFileStore.promoteToPersistentOutput(context, staged, name, "application/pdf", FileCategory.DOCUMENT)
                    outItems += OutputItem(saved.absolutePath, uri.toString(), saved.name, "application/pdf", saved.length(), input.sizeBytes / totalPages.coerceAtLeast(1), input.uriString, extraSummary = "Page ${i + 1} of $totalPages")
                }
            } else {
                val pages = parsePageRange(config.advanced.pageRange, totalPages)
                val outDoc = PDDocument()
                outDoc.use { target ->
                    pages.forEach { pNum -> target.addPage(doc.getPage(pNum - 1)) }
                    val staged = SafeFileStore.newTempFile(context, "pdfe", "pdf")
                    target.save(staged)
                    val name = "${Formatters.baseNameWithoutExt(input.displayName)}_extracted.pdf"
                    val (saved, uri) = SafeFileStore.promoteToPersistentOutput(context, staged, name, "application/pdf", FileCategory.DOCUMENT)
                    outItems += OutputItem(saved.absolutePath, uri.toString(), saved.name, "application/pdf", saved.length(), input.sizeBytes, input.uriString, extraSummary = "${pages.size} extracted page(s)")
                }
            }
        }
        outItems
    }

    suspend fun rotatePdf(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        password: String?,
        onProgress: (Float, String) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        val staged = SafeFileStore.newTempFile(context, "pdfr", "pdf")
        val deg = if (config.advanced.rotateDegrees == 0) 90 else config.advanced.rotateDegrees
        onProgress(0.35f, "Rotating pages by $deg\u00B0")
        loadPdf(context, Uri.parse(input.uriString), password).use { doc ->
            doc.pages.forEach { page -> page.rotation = (page.rotation + deg) % 360 }
            if (config.advanced.stripMetadata) doc.documentInformation = PDDocumentInformation()
            doc.save(staged)
        }
        val name = "${Formatters.baseNameWithoutExt(input.displayName)}_rot$deg.pdf"
        val (saved, uri) = SafeFileStore.promoteToPersistentOutput(context, staged, name, "application/pdf", FileCategory.DOCUMENT)
        OutputItem(saved.absolutePath, uri.toString(), saved.name, "application/pdf", saved.length(), input.sizeBytes, input.uriString, extraSummary = "Rotated $deg\u00B0 · lossless")
    }

    suspend fun securityPdf(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        password: String?,
        onProgress: (Float, String) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        val pwd = password?.trim().orEmpty()
        if (pwd.isEmpty()) throw PasswordRequiredException("Enter a password for ${input.displayName}.")
        val staged = SafeFileStore.newTempFile(context, "pdfsec", "pdf")
        val protect = config.advanced.protectPdf
        onProgress(0.4f, if (protect) "Encrypting PDF" else "Unlocking PDF")
        if (protect) {
            loadPdf(context, Uri.parse(input.uriString), null).use { doc ->
                val ap = AccessPermission()
                val policy = StandardProtectionPolicy(pwd, pwd, ap).apply { encryptionKeyLength = 128 }
                doc.protect(policy)
                doc.save(staged)
            }
        } else {
            loadPdf(context, Uri.parse(input.uriString), pwd).use { doc ->
                doc.setAllSecurityToBeRemoved(true)
                doc.save(staged)
            }
        }
        val suffix = if (protect) "locked" else "unlocked"
        val name = "${Formatters.baseNameWithoutExt(input.displayName)}_$suffix.pdf"
        val (saved, uri) = SafeFileStore.promoteToPersistentOutput(context, staged, name, "application/pdf", FileCategory.DOCUMENT)
        OutputItem(saved.absolutePath, uri.toString(), saved.name, "application/pdf", saved.length(), input.sizeBytes, input.uriString, extraSummary = if (protect) "AES-128 encrypted" else "Password removed")
    }

    suspend fun pdfToImages(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        onProgress: (Float, String) -> Unit
    ): List<OutputItem> = withContext(Dispatchers.IO) {
        val tmp = SafeFileStore.copyUriToTemp(context, Uri.parse(input.uriString), "pdf")
        val outputs = mutableListOf<OutputItem>()
        val dpiScale = (config.advanced.pdfDpi.coerceIn(72, 300) / 72f)
        val fmt = config.outputFormat
        try {
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = renderer.pageCount
                    for (i in 0 until count) {
                        coroutineContext.ensureActive()
                        onProgress(i.toFloat() / count.coerceAtLeast(1), "Rendering page ${i + 1}/$count")
                        renderer.openPage(i).use { page ->
                            val w = (page.width * dpiScale).toInt().coerceIn(200, 3200)
                            val h = (page.height * dpiScale).toInt().coerceIn(200, 3200)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val staged = SafeFileStore.newTempFile(context, "pimg", fmt.ext)
                            ImageProcessor.encodeBitmapToFormat(context, bmp, staged, fmt, 86)
                            bmp.recycle()
                            val name = "${Formatters.baseNameWithoutExt(input.displayName)}_p${i + 1}.${fmt.ext}"
                            val (saved, uri) = SafeFileStore.promoteToPersistentOutput(context, staged, name, fmt.mime, FileCategory.IMAGE)
                            outputs += OutputItem(saved.absolutePath, uri.toString(), saved.name, fmt.mime, saved.length(), input.sizeBytes / count.coerceAtLeast(1), input.uriString, w, h, extraSummary = "Page ${i + 1} · ${config.advanced.pdfDpi} DPI")
                        }
                    }
                }
            }
        } catch (e: SecurityException) {
            throw PasswordRequiredException("${input.displayName} is password-protected.")
        } finally {
            runCatching { tmp.delete() }
        }
        outputs
    }

    suspend fun textUtility(
        context: Context,
        input: InputFileInfo,
        config: TaskConfig,
        onProgress: (Float, String) -> Unit
    ): OutputItem = withContext(Dispatchers.IO) {
        if (input.sizeBytes > 20L * 1024L * 1024L) {
            throw IllegalStateException("Text utility supports files up to 20 MB to stay responsive.")
        }
        onProgress(0.3f, "Processing text")
        val raw = context.contentResolver.openInputStream(Uri.parse(input.uriString))
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: throw CorruptFileException("Could not read text from ${input.displayName}.")

        val action = config.advanced.textAction
        val clean = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val base = Formatters.baseNameWithoutExt(input.displayName)

        if (config.outputFormat == OutputFormat.PDF) {
            val staged = SafeFileStore.newTempFile(context, "txtpdf", "pdf")
            writeTextToPdf(clean, staged)
            val (saved, uri) = SafeFileStore.promoteToPersistentOutput(context, staged, "${base}.pdf", "application/pdf", FileCategory.DOCUMENT)
            return@withContext OutputItem(saved.absolutePath, uri.toString(), saved.name, "application/pdf", saved.length(), input.sizeBytes, input.uriString, extraSummary = "Exported text to PDF")
        }

        val outFmt = config.outputFormat
        val resultText = when (outFmt) {
            OutputFormat.BASE64 -> android.util.Base64.encodeToString(clean.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
            OutputFormat.HTML -> {
                val safeTitle = base.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                val escaped = clean.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                "<!DOCTYPE html><html><head><meta charset=\"utf-8\"><title>$safeTitle</title>" +
                    "<style>body{font-family:system-ui,sans-serif;max-width:760px;margin:2rem auto;padding:0 1rem;line-height:1.5}pre{white-space:pre-wrap;background:#f4f5f7;padding:1rem;border-radius:12px}</style>" +
                    "</head><body><h1>$safeTitle</h1><pre>$escaped</pre></body></html>"
            }
            OutputFormat.XML -> {
                val safeName = base.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
                val escaped = clean.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<document name=\"$safeName\">\n  <content>$escaped</content>\n</document>\n"
            }
            OutputFormat.CSV -> clean.lines().filter { it.isNotBlank() }.mapIndexed { i, line ->
                val esc = line.replace("\"", "\"\"")
                "${i + 1},\"$esc\""
            }.let { listOf("line,text") + it }.joinToString("\n")
            OutputFormat.TSV -> clean.lines().filter { it.isNotBlank() }.mapIndexed { i, line ->
                "${i + 1}\t${line.replace("\t", " ")}"
            }.let { listOf("line\ttext") + it }.joinToString("\n")
            OutputFormat.MD -> "# $base\n\n$clean\n"
            OutputFormat.JSON -> runCatching {
                val el = (if (action == "Minify") compactJson else prettyJson).decodeFromString(JsonElement.serializer(), clean)
                (if (action == "Minify") compactJson else prettyJson).encodeToString(JsonElement.serializer(), el)
            }.getOrElse {
                val linesArr = clean.lines().joinToString(",") { "\"${it.replace("\\", "\\\\").replace("\"", "\\\"")}\"" }
                "{\"name\":\"$base\",\"lines\":[$linesArr]}"
            }
            else -> when (action) {
                "Format" -> if (input.detectedExt == "json") {
                    runCatching {
                        val el = prettyJson.decodeFromString(JsonElement.serializer(), clean)
                        prettyJson.encodeToString(JsonElement.serializer(), el)
                    }.getOrDefault(clean.lines().joinToString("\n") { it.trimEnd() })
                } else clean.lines().joinToString("\n") { it.trimEnd() }
                "Minify" -> if (input.detectedExt == "json") {
                    runCatching {
                        val el = compactJson.decodeFromString(JsonElement.serializer(), clean)
                        compactJson.encodeToString(JsonElement.serializer(), el)
                    }.getOrDefault(clean.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n"))
                } else clean.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
                else -> clean.lines().joinToString("\n") { it.trimEnd() }
            }
        }
        val staged = SafeFileStore.newTempFile(context, "txt", outFmt.ext.substringAfterLast('.'))
        staged.writeText(resultText, Charsets.UTF_8)
        val (saved, uri) = SafeFileStore.promoteToPersistentOutput(context, staged, "${base}_a2z.${outFmt.ext}", outFmt.mime, FileCategory.DOCUMENT)
        OutputItem(saved.absolutePath, uri.toString(), saved.name, outFmt.mime, saved.length(), input.sizeBytes, input.uriString, extraSummary = "${outFmt.simpleLabel} · UTF-8")
    }

    private fun writeTextToPdf(text: String, dest: File) {
        val doc = PdfDocument()
        val pageW = 595; val pageH = 842
        val margin = 40f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 10.5f }
        val lineHeight = 15f
        val maxChars = 84
        val wrapped = text.lines().flatMap { line ->
            if (line.length <= maxChars) listOf(line)
            else line.chunked(maxChars)
        }
        val perPage = ((pageH - margin * 2) / lineHeight).toInt().coerceAtLeast(1)
        val chunks = wrapped.ifEmpty { listOf("") }.chunked(perPage)
        chunks.forEachIndexed { i, lines ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, i + 1).create())
            var y = margin + lineHeight
            lines.forEach { ln ->
                page.canvas.drawText(ln, margin, y, paint)
                y += lineHeight
            }
            doc.finishPage(page)
        }
        FileOutputStream(dest).use { doc.writeTo(it) }
        doc.close()
    }

    private fun loadPdf(context: Context, uri: Uri, password: String?): PDDocument {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                if (password.isNullOrEmpty()) PDDocument.load(stream, MemoryUsageSetting.setupTempFileOnly())
                else PDDocument.load(stream, password, MemoryUsageSetting.setupTempFileOnly())
            } ?: throw CorruptFileException("Cannot open PDF stream.")
        } catch (_: InvalidPasswordException) {
            throw PasswordRequiredException("Incorrect or missing password for this PDF.")
        }
    }

    private fun parsePageRange(spec: String, maxPage: Int): List<Int> {
        val clean = spec.trim()
        if (clean.isEmpty()) return listOf(1)
        val result = linkedSetOf<Int>()
        for (part in clean.split(',')) {
            val token = part.trim()
            if (token.contains('-')) {
                val a = token.substringBefore('-').trim().toIntOrNull() ?: continue
                val b = token.substringAfter('-').trim().toIntOrNull() ?: continue
                val lo = minOf(a, b).coerceIn(1, maxPage)
                val hi = maxOf(a, b).coerceIn(1, maxPage)
                for (p in lo..hi) result.add(p)
            } else {
                token.toIntOrNull()?.takeIf { it in 1..maxPage }?.let { result.add(it) }
            }
        }
        return result.toList().ifEmpty { listOf(1) }
    }
}
