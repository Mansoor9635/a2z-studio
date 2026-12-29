package com.a2z.studio

import com.a2z.studio.engine.ContextualActionResolver
import com.a2z.studio.engine.HumanLabels
import com.a2z.studio.engine.IntentSearchEngine
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.InputFileInfo
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.SmartPreset
import com.a2z.studio.model.ToolId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeIntelligenceTest {

    private fun sampleFile(
        name: String,
        ext: String,
        category: FileCategory,
        mime: String = "application/octet-stream",
        sizeBytes: Long = 1_500_000L,
        isCorrupt: Boolean = false,
        isPasswordProtected: Boolean = false
    ) = InputFileInfo(
        uriString = "content://test/$name",
        displayName = name,
        mimeType = mime,
        detectedExt = ext,
        category = category,
        sizeBytes = sizeBytes,
        isCorrupt = isCorrupt,
        isPasswordProtected = isPasswordProtected
    )

    @Test
    fun intentSearchUnderstandsNaturalLanguageAndFormatPairs() {
        assertEquals(ToolId.IMAGE_COMPRESS, IntentSearchEngine.search("Make my photo smaller").first().toolId)
        assertEquals(ToolId.PDF_COMPRESS, IntentSearchEngine.search("Reduce PDF size").first().toolId)
        assertEquals(ToolId.PDF_MERGE, IntentSearchEngine.search("Combine two PDFs").first().toolId)
        assertEquals(ToolId.VIDEO_TRIM, IntentSearchEngine.search("Remove sound from video").first().toolId)
        assertEquals(ToolId.ARCHIVE_EXTRACT, IntentSearchEngine.search("Unzip a file").first().toolId)
        assertEquals(ToolId.PDF_SPLIT, IntentSearchEngine.search("Split PDF").first().toolId)

        val mp4ToMp3 = IntentSearchEngine.search("MP4 to MP3").first()
        assertEquals(ToolId.VIDEO_EXTRACT_AUDIO, mp4ToMp3.toolId)
        assertEquals(OutputFormat.MP3, mp4ToMp3.suggestedFormat)

        val pngToJpg = IntentSearchEngine.search("Change PNG to JPG").first()
        assertEquals(ToolId.IMAGE_CONVERT, pngToJpg.toolId)
        assertEquals(OutputFormat.JPG, pngToJpg.suggestedFormat)

        val docToPdf = IntentSearchEngine.search("Convert document to PDF").first()
        assertEquals(ToolId.TEXT_UTILITY, docToPdf.toolId)
        assertEquals(OutputFormat.PDF, docToPdf.suggestedFormat)
    }

    @Test
    fun intentSearchHandlesTyposUsageBoostAndUnknownQueries() {
        val typo = IntentSearchEngine.search("compres vidoe")
        assertTrue(typo.isNotEmpty())
        assertEquals(ToolId.VIDEO_COMPRESS, typo.first().toolId)

        val empty = IntentSearchEngine.search("xyzzy qwertz")
        assertTrue(empty.isEmpty())

        val boosted = IntentSearchEngine.search("format", usageCounts = mapOf(ToolId.AUDIO_CONVERT to 25))
        assertTrue(boosted.any { it.toolId == ToolId.AUDIO_CONVERT })
    }

    @Test
    fun resolverReturnsTailoredActionsForSingleAndMultipleFiles() {
        val img = ContextualActionResolver.resolve(
            listOf(sampleFile("photo.png", "png", FileCategory.IMAGE, "image/png"))
        )
        assertEquals(ToolId.IMAGE_COMPRESS, img.primaryActions.first().toolId)
        assertTrue(img.primaryActions.any { it.toolId == ToolId.IMAGES_TO_PDF })
        assertFalse(img.isUnsupported)

        val pdf = ContextualActionResolver.resolve(
            listOf(sampleFile("doc.pdf", "pdf", FileCategory.DOCUMENT, "application/pdf"))
        )
        assertTrue(pdf.primaryActions.any { it.toolId == ToolId.PDF_COMPRESS })
        assertTrue(pdf.primaryActions.any { it.toolId == ToolId.PDF_SPLIT })

        val multiPdf = ContextualActionResolver.resolve(
            listOf(
                sampleFile("a.pdf", "pdf", FileCategory.DOCUMENT, "application/pdf"),
                sampleFile("b.pdf", "pdf", FileCategory.DOCUMENT, "application/pdf")
            )
        )
        assertEquals(ToolId.PDF_MERGE, multiPdf.primaryActions.first().toolId)

        val mixed = ContextualActionResolver.resolve(
            listOf(
                sampleFile("a.png", "png", FileCategory.IMAGE, "image/png"),
                sampleFile("b.mp4", "mp4", FileCategory.VIDEO, "video/mp4")
            )
        )
        assertTrue(mixed.isMixedBatch)
        assertEquals(ToolId.ARCHIVE_CREATE, mixed.primaryActions.first().toolId)
    }

    @Test
    fun resolverHandlesUnsupportedCorruptAndLockedFilesHonestly() {
        val unsupported = ContextualActionResolver.resolve(
            listOf(sampleFile("report.docx", "docx", FileCategory.ARCHIVE, "application/octet-stream"))
        )
        assertTrue(unsupported.isUnsupported)
        assertTrue(unsupported.warningMessage!!.contains("safe", ignoreCase = true))

        val corrupt = ContextualActionResolver.resolve(
            listOf(sampleFile("broken.jpg", "jpg", FileCategory.IMAGE, "image/jpeg", isCorrupt = true))
        )
        assertTrue(corrupt.isCorrupt)
        assertEquals(ToolId.CHECKSUM_HASH, corrupt.primaryActions.first().toolId)

        val lockedPdf = ContextualActionResolver.resolve(
            listOf(sampleFile("secret.pdf", "pdf", FileCategory.DOCUMENT, "application/pdf", isPasswordProtected = true))
        )
        assertTrue(lockedPdf.isPasswordProtected)
        assertEquals(ToolId.PDF_SECURITY, lockedPdf.primaryActions.first().toolId)
    }

    @Test
    fun humanLabelsPresetsAndDateBucketsWorkAccurately() {
        assertEquals("Smaller file", HumanLabels.presetLabel(SmartPreset.SMALLEST))
        assertEquals("Balanced", HumanLabels.presetLabel(SmartPreset.BALANCED))
        assertEquals("Higher quality", HumanLabels.presetLabel(SmartPreset.BEST_QUALITY))
        assertEquals("Custom size", HumanLabels.presetLabel(SmartPreset.TARGET_SIZE))

        val dayMs = 86_400_000L
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 29, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        assertEquals("Today", HumanLabels.dateBucket(now - 60_000L, now))
        assertEquals("Yesterday", HumanLabels.dateBucket(now - dayMs, now))
        assertEquals("This week", HumanLabels.dateBucket(now - 3L * dayMs, now))
        assertEquals("Earlier", HumanLabels.dateBucket(now - 14L * dayMs, now))

        val meta = HumanLabels.fileMetadataLine(
            sampleFile("clip.mp4", "mp4", FileCategory.VIDEO, "video/mp4", sizeBytes = 2_097_152L)
                .copy(width = 1920, height = 1080, durationMs = 65_000L)
        )
        assertTrue(meta.contains("MP4"))
        assertTrue(meta.contains("1920\u00D71080"))
        assertTrue(meta.contains("01:05"))
    }
}
