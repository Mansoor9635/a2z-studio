package com.a2z.studio.engine

import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.ToolId
import java.util.Locale
import kotlin.math.abs

data class SearchMatch(
    val toolId: ToolId,
    val title: String,
    val subtitle: String,
    val suggestedFormat: OutputFormat? = null,
    val score: Int = 0,
    val matchHint: String? = null
)

/**
 * Lightweight, 100% offline natural-language intent matcher for A2Z Studio.
 * Uses normalized tokens, format-pair parsing (e.g. "MP4 to MP3"), synonym dictionaries,
 * keyword scoring, recent usage relevance, and bounded edit-distance typo tolerance.
 */
object IntentSearchEngine {

    val popularSuggestions: List<String> = listOf(
        "Make photo smaller",
        "Reduce PDF size",
        "Combine PDFs",
        "MP4 to MP3",
        "Change PNG to JPG",
        "Unzip a file"
    )

    private data class ToolIndex(
        val toolId: ToolId,
        val humanTitle: String,
        val humanSubtitle: String,
        val phrases: List<String>,
        val tokens: Set<String>,
        val formats: List<OutputFormat>
    )

    private val stopWords = setOf(
        "a", "an", "the", "my", "me", "i", "want", "need", "can", "you", "how",
        "please", "file", "files", "into", "in", "on", "of", "for", "from", "with", "it", "this"
    )

    private val formatAliases: Map<String, OutputFormat> = buildMap {
        OutputFormat.entries.forEach { fmt ->
            val ext = fmt.ext.lowercase(Locale.US).replace(".", "")
            if (fmt != OutputFormat.HASH && fmt != OutputFormat.WEBP_LOSSLESS && fmt != OutputFormat.MP4_HEVC && fmt != OutputFormat.ALAC) {
                putIfAbsent(ext, fmt)
                putIfAbsent(fmt.ext.lowercase(Locale.US), fmt)
            }
        }
        put("jpeg", OutputFormat.JPG)
        put("jpe", OutputFormat.JPG)
        put("tif", OutputFormat.TIFF)
        put("h264", OutputFormat.MP4_H264)
        put("hevc", OutputFormat.MP4_HEVC)
        put("h265", OutputFormat.MP4_HEVC)
        put("mp4", OutputFormat.MP4_H264)
        put("webm", OutputFormat.WEBM)
        put("mkv", OutputFormat.MKV)
        put("mov", OutputFormat.MOV)
        put("avi", OutputFormat.AVI)
        put("mp3", OutputFormat.MP3)
        put("m4a", OutputFormat.M4A)
        put("aac", OutputFormat.AAC)
        put("flac", OutputFormat.FLAC)
        put("alac", OutputFormat.ALAC)
        put("ogg", OutputFormat.OGG)
        put("opus", OutputFormat.OPUS)
        put("wav", OutputFormat.WAV)
        put("aiff", OutputFormat.AIFF)
        put("wma", OutputFormat.WMA)
        put("amr", OutputFormat.AMR)
        put("speex", OutputFormat.SPX)
        put("webp", OutputFormat.WEBP)
        put("avif", OutputFormat.AVIF)
        put("bmp", OutputFormat.BMP)
        put("tiff", OutputFormat.TIFF)
        put("ico", OutputFormat.ICO)
        put("icon", OutputFormat.ICO)
        put("gif", OutputFormat.GIF)
        put("pdf", OutputFormat.PDF)
        put("txt", OutputFormat.TXT)
        put("text", OutputFormat.TXT)
        put("json", OutputFormat.JSON)
        put("csv", OutputFormat.CSV)
        put("tsv", OutputFormat.TSV)
        put("xml", OutputFormat.XML)
        put("html", OutputFormat.HTML)
        put("markdown", OutputFormat.MD)
        put("md", OutputFormat.MD)
        put("base64", OutputFormat.BASE64)
        put("b64", OutputFormat.BASE64)
        put("zip", OutputFormat.ZIP)
        put("7z", OutputFormat.SEVEN_Z)
        put("7zip", OutputFormat.SEVEN_Z)
        put("tar", OutputFormat.TAR)
        put("targz", OutputFormat.TAR_GZ)
        put("tgz", OutputFormat.TAR_GZ)
        put("tar.gz", OutputFormat.TAR_GZ)
        put("tarbz2", OutputFormat.TAR_BZ2)
        put("tar.bz2", OutputFormat.TAR_BZ2)
        put("tarxz", OutputFormat.TAR_XZ)
        put("tar.xz", OutputFormat.TAR_XZ)
        put("jar", OutputFormat.JAR)
        put("cpio", OutputFormat.CPIO)
    }

    private val videoExts = setOf("mp4", "mov", "mkv", "webm", "avi", "flv", "3gp", "m4v", "wmv", "mpg", "mpeg", "ts", "ogv")
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "avif", "bmp", "tiff", "tif", "gif", "ico", "tga", "ppm", "pgm", "pbm", "qoi", "jp2", "pcx", "sgi", "hdr", "dng", "raw")
    private val audioExts = setOf("mp3", "m4a", "aac", "flac", "alac", "ogg", "opus", "wav", "aiff", "ac3", "eac3", "wma", "mp2", "wv", "tta", "au", "caf", "amr", "spx", "speex", "w64")
    private val docExts = setOf("txt", "json", "csv", "tsv", "xml", "html", "htm", "md", "markdown", "doc", "document", "note", "notes", "text")
    private val archiveExts = setOf("zip", "7z", "7zip", "tar", "gz", "tgz", "bz2", "xz", "jar", "cpio", "ar", "rar")

    private val rawSynonyms: Map<ToolId, List<String>> = mapOf(
        ToolId.IMAGE_COMPRESS to listOf(
            "make photo smaller", "make image smaller", "make picture smaller", "shrink photo",
            "compress photo", "compress image", "reduce image size", "reduce photo size",
            "lower kb", "target size", "smaller jpeg", "smaller jpg", "optimize photo",
            "photo", "image", "picture", "pic", "kb", "mb", "compress", "shrink", "smaller", "reduce"
        ),
        ToolId.IMAGE_CONVERT to listOf(
            "change image format", "change photo format", "convert photo", "convert image",
            "change png to jpg", "png to jpg", "jpg to png", "heic to jpg", "webp to png",
            "jpg to webp", "save as png", "save as jpg", "make icon", "to avif", "to tiff",
            "to bmp", "to ico", "to qoi", "to tga", "photo", "image", "picture", "format", "convert"
        ),
        ToolId.IMAGE_RESIZE to listOf(
            "resize photo", "resize image", "crop photo", "crop image", "change dimensions",
            "square photo", "make square", "instagram crop", "width", "height", "aspect ratio",
            "scale", "trim edges", "cut photo", "resize", "crop"
        ),
        ToolId.IMAGE_TRANSFORM to listOf(
            "rotate photo", "rotate image", "flip photo", "mirror photo", "upside down",
            "turn sideways", "remove location", "remove exif", "strip metadata", "hide gps",
            "clean photo info", "privacy photo", "rotate", "flip", "exif", "metadata", "location"
        ),
        ToolId.IMAGES_TO_PDF to listOf(
            "images to pdf", "photos to pdf", "pictures to pdf", "jpg to pdf", "png to pdf",
            "create pdf from photo", "turn photo into pdf", "combine photos into pdf",
            "scan to pdf", "make pdf", "photo", "image", "pdf"
        ),
        ToolId.VIDEO_COMPRESS to listOf(
            "make video smaller", "compress video", "shrink video", "reduce video size",
            "whatsapp video", "email video", "smaller mp4", "lower video size",
            "video", "clip", "movie", "mp4", "compress", "shrink", "smaller", "reduce"
        ),
        ToolId.VIDEO_CONVERT to listOf(
            "change video format", "convert video", "mov to mp4", "mkv to mp4", "avi to mp4",
            "webm to mp4", "mp4 to mkv", "mp4 to webm", "mp4 to mov", "mp4 to avi",
            "video", "movie", "clip", "convert", "format", "transcode"
        ),
        ToolId.VIDEO_TRIM to listOf(
            "trim video", "cut video", "shorten clip", "remove sound from video",
            "mute video", "strip audio", "remove audio", "silent video", "no sound",
            "cut clip", "trim", "cut", "mute", "silent", "sound"
        ),
        ToolId.VIDEO_EXTRACT_AUDIO to listOf(
            "save audio from video", "extract audio", "mp4 to mp3", "video to mp3",
            "video to audio", "rip audio", "get sound from video", "save sound from video",
            "audio from video", "convert video to mp3", "extract sound", "extract music",
            "mp3", "m4a", "audio", "sound", "music", "song"
        ),
        ToolId.VIDEO_TO_GIF to listOf(
            "video to gif", "make gif", "turn video into gif", "animated gif",
            "mp4 to gif", "mov to gif", "create gif", "clip to gif", "gif", "animation"
        ),
        ToolId.VIDEO_FRAME_GRAB to listOf(
            "grab frame", "save frame", "screenshot video", "photo from video",
            "still image from video", "capture frame", "video thumbnail", "frame", "snapshot"
        ),
        ToolId.AUDIO_COMPRESS to listOf(
            "make audio smaller", "compress audio", "shrink mp3", "reduce audio size",
            "smaller song", "smaller voice note", "voice recording smaller",
            "audio", "mp3", "voice", "sound", "compress", "shrink", "smaller"
        ),
        ToolId.AUDIO_CONVERT to listOf(
            "change audio format", "convert audio", "wav to mp3", "m4a to mp3",
            "flac to mp3", "ogg to mp3", "mp3 to wav", "mp3 to flac", "mp3 to opus",
            "aac to mp3", "voice note", "convert music", "convert song",
            "audio", "music", "song", "sound", "convert", "format"
        ),
        ToolId.AUDIO_TRIM to listOf(
            "trim audio", "cut audio", "cut mp3", "shorten song", "make ringtone",
            "clip audio", "trim sound", "trim", "cut", "ringtone"
        ),
        ToolId.PDF_COMPRESS to listOf(
            "reduce pdf size", "compress pdf", "make pdf smaller", "shrink pdf",
            "smaller pdf", "optimize pdf", "email pdf", "pdf kb", "pdf mb",
            "pdf", "document", "compress", "shrink", "smaller", "reduce"
        ),
        ToolId.PDF_MERGE to listOf(
            "combine pdf", "combine two pdfs", "combine pdfs", "merge pdf", "merge pdfs",
            "join pdf", "stitch pdf", "put pdfs together", "append pdf",
            "pdf", "combine", "merge", "join", "together"
        ),
        ToolId.PDF_SPLIT to listOf(
            "split pdf", "extract pages", "pull out pages", "separate pdf",
            "one page from pdf", "divide pdf", "cut pdf pages", "pages", "split", "extract", "pdf"
        ),
        ToolId.PDF_ROTATE to listOf(
            "rotate pdf", "fix sideways pdf", "turn pdf page", "upside down pdf",
            "landscape pdf", "portrait pdf", "rotate", "turn", "pdf"
        ),
        ToolId.PDF_TO_IMAGES to listOf(
            "pdf to image", "pdf to images", "pdf to png", "pdf to jpg", "pdf to photo",
            "save pdf page as image", "export pdf pages", "pdf", "photo", "image", "png", "jpg"
        ),
        ToolId.PDF_SECURITY to listOf(
            "lock pdf", "unlock pdf", "password pdf", "remove pdf password",
            "protect pdf", "encrypt pdf", "decrypt pdf", "secure pdf", "password", "lock", "unlock", "pdf"
        ),
        ToolId.TEXT_UTILITY to listOf(
            "convert document to pdf", "text to pdf", "notes to pdf", "markdown to pdf",
            "format json", "minify json", "pretty json", "csv to json", "json to csv",
            "json to xml", "markdown to html", "base64 encode", "clean text", "tidy text",
            "document", "text", "txt", "json", "csv", "tsv", "xml", "html", "markdown", "base64", "pdf"
        ),
        ToolId.ARCHIVE_CREATE to listOf(
            "create zip", "make zip", "zip files", "pack files", "compress folder",
            "create archive", "bundle files", "make 7z", "create tar", "tar.gz", "tar.xz",
            "pack", "zip", "archive", "bundle", "7z", "tar"
        ),
        ToolId.ARCHIVE_EXTRACT to listOf(
            "unzip", "unzip a file", "extract zip", "open zip", "unpack", "extract files",
            "extract 7z", "open 7z", "extract tar", "open archive", "decompress",
            "unzip", "unpack", "extract", "zip", "7z", "tar", "gz", "bz2", "xz"
        ),
        ToolId.CHECKSUM_HASH to listOf(
            "verify file", "check file", "checksum", "hash", "sha256", "sha1", "md5",
            "fingerprint", "inspect file", "file details", "check integrity", "verify", "details"
        )
    )

    private val index: List<ToolIndex> by lazy {
        ToolId.entries.map { id ->
            val human = HumanLabels.forTool(id)
            val phrases = buildList {
                add(human.title.lowercase(Locale.US))
                add(human.subtitle.lowercase(Locale.US))
                add(id.title.lowercase(Locale.US))
                add(id.description.lowercase(Locale.US))
                add(id.category.label.lowercase(Locale.US))
                addAll(rawSynonyms[id].orEmpty())
            }
            val tokenSet = phrases
                .flatMap { tokenize(it) }
                .filter { it !in stopWords && it.length >= 2 }
                .toMutableSet()
            val fmts = ToolCatalog.formatsFor(id)
            fmts.forEach { f ->
                tokenSet.add(f.ext.lowercase(Locale.US).replace(".", ""))
                tokenSet.add(f.simpleLabel.lowercase(Locale.US).substringBefore(' '))
            }
            ToolIndex(id, human.title, human.subtitle, phrases, tokenSet, fmts)
        }
    }

    fun search(
        rawQuery: String,
        usageCounts: Map<ToolId, Int> = emptyMap(),
        limit: Int = 8
    ): List<SearchMatch> {
        val cleaned = normalize(rawQuery)
        if (cleaned.isEmpty()) return emptyList()

        // 1) Detect explicit conversion pair: e.g. "mp4 to mp3", "change png to jpg", "mov -> gif"
        val conversionPair = parseConversionPair(cleaned)
        val queryTokens = tokenize(cleaned).filter { it !in stopWords }
        if (queryTokens.isEmpty() && conversionPair == null) return emptyList()

        val matches = mutableListOf<SearchMatch>()
        for (item in index) {
            var score = 0
            var suggestedFormat: OutputFormat? = null
            var hint: String? = null

            // Strong boost for format-to-format intent
            if (conversionPair != null) {
                val (src, dst) = conversionPair
                val dstFmt = formatAliases[dst]
                val routeHit = matchConversionRoute(item.toolId, src, dst, dstFmt)
                if (routeHit > 0) {
                    score += routeHit
                    suggestedFormat = dstFmt?.takeIf { it in item.formats }
                    if (suggestedFormat != null) {
                        hint = "\u2192 ${suggestedFormat.simpleLabel}"
                    }
                }
            }

            // Direct phrase matches
            for (phrase in item.phrases) {
                if (phrase == cleaned) {
                    score += 120
                } else if (cleaned.length >= 4 && phrase.contains(cleaned)) {
                    score += 75
                } else if (phrase.length >= 6 && cleaned.contains(phrase)) {
                    score += 55
                }
            }

            // Token matches with bounded typo tolerance
            var matchedTokens = 0
            for (qt in queryTokens) {
                val tokenScore = when {
                    qt in item.tokens -> 24
                    item.tokens.any { it.startsWith(qt) && qt.length >= 3 } -> 18
                    qt.length >= 4 && item.tokens.any { fuzzyClose(qt, it) } -> 14
                    else -> 0
                }
                if (tokenScore > 0) {
                    matchedTokens++
                    score += tokenScore
                }
                // Check if user mentioned a single target format like "gif" or "avif" or "7z"
                if (suggestedFormat == null) {
                    val f = formatAliases[qt]
                    if (f != null && f in item.formats && item.toolId in formatPreferredTools(f)) {
                        suggestedFormat = f
                        score += 16
                    }
                }
            }

            // Bonus when ALL meaningful user tokens match
            if (queryTokens.isNotEmpty() && matchedTokens == queryTokens.size) {
                score += 32
            }

            // Subtle usage tie-breaker (never turns an irrelevant tool into a match)
            if (score >= 24) {
                val uses = (usageCounts[item.toolId] ?: 0).coerceAtMost(20)
                score += uses
                matches += SearchMatch(
                    toolId = item.toolId,
                    title = item.humanTitle,
                    subtitle = item.humanSubtitle,
                    suggestedFormat = suggestedFormat,
                    score = score,
                    matchHint = hint
                )
            }
        }

        // Keep results meaningful (avoid weak noise on random strings or unsupported asks)
        val best = matches.maxOfOrNull { it.score } ?: return emptyList()
        val floor = if (best >= 80) 40 else 28
        return matches
            .filter { it.score >= floor }
            .sortedWith(compareByDescending<SearchMatch> { it.score }.thenBy { it.title })
            .take(limit)
    }

    private fun parseConversionPair(cleaned: String): Pair<String, String>? {
        val normalized = cleaned.replace("->", " to ").replace(" into ", " to ").replace(" as ", " to ")
        val regex = Regex("(?:^|\\s)([a-z0-9.]{2,10})\\s+to\\s+([a-z0-9.]{2,10})(?:\\s|$)")
        val m = regex.find(normalized) ?: return null
        val src = m.groupValues[1].trim('.')
        val dst = m.groupValues[2].trim('.')
        val srcKnown = src in imageExts || src in videoExts || src in audioExts || src in docExts || src in archiveExts || src == "pdf" || src == "video" || src == "photo" || src == "image" || src == "audio" || src == "sound"
        val dstKnown = dst in formatAliases || dst in setOf("pdf", "audio", "sound", "gif", "image", "photo", "video", "zip")
        return if (srcKnown && dstKnown) src to dst else null
    }

    private fun matchConversionRoute(toolId: ToolId, src: String, dst: String, dstFmt: OutputFormat?): Int {
        val isSrcImg = src in imageExts || src == "photo" || src == "image"
        val isSrcVid = src in videoExts || src == "video"
        val isSrcAud = src in audioExts || src == "audio" || src == "sound"
        val isSrcPdf = src == "pdf"
        val isSrcDoc = src in docExts
        val isSrcArc = src in archiveExts

        return when (toolId) {
            ToolId.VIDEO_EXTRACT_AUDIO -> if (isSrcVid && (dst in audioExts || dst == "audio" || dst == "sound")) 180 else 0
            ToolId.VIDEO_TO_GIF -> if (isSrcVid && dst == "gif") 180 else 0
            ToolId.VIDEO_CONVERT -> if (isSrcVid && (dst in videoExts || dst == "video")) 170 else 0
            ToolId.VIDEO_FRAME_GRAB -> if (isSrcVid && (dst in imageExts || dst == "photo" || dst == "image") && dst != "gif") 160 else 0
            ToolId.IMAGES_TO_PDF -> if (isSrcImg && dst == "pdf") 180 else 0
            ToolId.IMAGE_CONVERT -> if (isSrcImg && (dst in imageExts || dst == "photo" || dst == "image")) 170 else 0
            ToolId.AUDIO_CONVERT -> if (isSrcAud && (dst in audioExts || dst == "audio")) 170 else 0
            ToolId.PDF_TO_IMAGES -> if (isSrcPdf && (dst in imageExts || dst == "photo" || dst == "image")) 180 else 0
            ToolId.TEXT_UTILITY -> if (isSrcDoc && (dstFmt in ToolCatalog.formatsFor(ToolId.TEXT_UTILITY) || dst == "pdf")) 175 else 0
            ToolId.ARCHIVE_CREATE -> if (isSrcArc && (dst in archiveExts || dst == "zip")) 165 else 0
            else -> 0
        }
    }

    private fun formatPreferredTools(format: OutputFormat): Set<ToolId> = when (format) {
        OutputFormat.GIF -> setOf(ToolId.VIDEO_TO_GIF, ToolId.IMAGE_CONVERT)
        OutputFormat.PDF -> setOf(ToolId.IMAGES_TO_PDF, ToolId.TEXT_UTILITY, ToolId.PDF_COMPRESS)
        OutputFormat.ZIP, OutputFormat.SEVEN_Z, OutputFormat.TAR, OutputFormat.TAR_GZ, OutputFormat.TAR_BZ2, OutputFormat.TAR_XZ, OutputFormat.JAR, OutputFormat.CPIO, OutputFormat.AR ->
            setOf(ToolId.ARCHIVE_CREATE)
        OutputFormat.MP3, OutputFormat.M4A, OutputFormat.AAC, OutputFormat.FLAC, OutputFormat.ALAC, OutputFormat.OGG, OutputFormat.OPUS, OutputFormat.WAV, OutputFormat.AIFF ->
            setOf(ToolId.AUDIO_CONVERT, ToolId.VIDEO_EXTRACT_AUDIO)
        OutputFormat.JPG, OutputFormat.PNG, OutputFormat.WEBP, OutputFormat.AVIF, OutputFormat.BMP, OutputFormat.TIFF, OutputFormat.ICO, OutputFormat.TGA, OutputFormat.QOI, OutputFormat.JP2 ->
            setOf(ToolId.IMAGE_CONVERT, ToolId.PDF_TO_IMAGES)
        else -> emptySet()
    }

    private fun normalize(text: String): String =
        text.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9.\\-> ]"), " ").replace(Regex("\\s+"), " ")

    private fun tokenize(text: String): List<String> =
        normalize(text).split(' ').map { it.trim('.') }.filter { it.isNotEmpty() }

    /** Bounded Damerau-Levenshtein distance (supports adjacent transpositions like "vidoe" -> "video"). */
    private fun fuzzyClose(a: String, b: String): Boolean {
        val maxDist = when {
            minOf(a.length, b.length) >= 6 -> 2
            minOf(a.length, b.length) >= 4 -> 1
            else -> return false
        }
        if (abs(a.length - b.length) > maxDist) return false
        if (a[0] != b[0] && maxDist == 1) return false
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) {
            var rowMin = Int.MAX_VALUE
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = minOf(
                    d[i - 1][j] + 1,
                    d[i][j - 1] + 1,
                    d[i - 1][j - 1] + cost
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = minOf(best, d[i - 2][j - 2] + 1)
                }
                d[i][j] = best
                if (best < rowMin) rowMin = best
            }
            if (rowMin > maxDist) return false
        }
        return d[a.length][b.length] <= maxDist
    }
}
