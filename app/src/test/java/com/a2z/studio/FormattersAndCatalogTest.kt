package com.a2z.studio

import com.a2z.studio.engine.Formatters
import com.a2z.studio.engine.SafeFileStore
import com.a2z.studio.engine.ToolCatalog
import com.a2z.studio.model.FileCategory
import com.a2z.studio.model.OutputFormat
import com.a2z.studio.model.ToolId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FormattersAndCatalogTest {

    @Test
    fun formatsSizesAndDeltasCorrectly() {
        assertEquals("512 B", Formatters.bytes(512L))
        assertEquals("1.0 MB", Formatters.bytes(1_048_576L))
        assertEquals("\u221275%", Formatters.deltaBadge(1000L, 250L))
        assertEquals("+20%", Formatters.deltaBadge(1000L, 1200L))
        assertEquals("01:42", Formatters.duration(102_000L))
        assertEquals("tar.gz", Formatters.extensionOf("backup.tar.gz"))
        assertEquals("500 KB", Formatters.kbWithHint(500L))
        assertEquals("1,536 KB (1.5 MB)", Formatters.kbWithHint(1536L))
    }

    @Test
    fun catalogRoutesCorrectToolsAndLgplFormats() {
        val vidTools = ToolCatalog.applicableTools(FileCategory.VIDEO, 1)
        assertTrue(ToolId.VIDEO_COMPRESS in vidTools)
        assertTrue(ToolId.VIDEO_TO_GIF in vidTools)
        assertTrue(ToolId.VIDEO_EXTRACT_AUDIO in vidTools)

        val audioFmts = ToolCatalog.formatsFor(ToolId.AUDIO_CONVERT)
        assertTrue(OutputFormat.MP3 in audioFmts)
        assertTrue(OutputFormat.FLAC in audioFmts)
        assertTrue(OutputFormat.OGG in audioFmts)

        val vidFmts = ToolCatalog.formatsFor(ToolId.VIDEO_CONVERT)
        assertTrue(OutputFormat.MKV in vidFmts)

        val imgFmts = ToolCatalog.formatsFor(ToolId.IMAGE_CONVERT)
        assertEquals(18, imgFmts.size)
        assertTrue(OutputFormat.AVIF in imgFmts)
        assertTrue(OutputFormat.QOI in imgFmts)
        assertTrue(OutputFormat.JP2 in imgFmts)
        assertTrue(OutputFormat.HDR in imgFmts)
        assertTrue(OutputFormat.PGM in imgFmts)
        assertTrue(OutputFormat.PBM in imgFmts)
        assertTrue(OutputFormat.PCX in imgFmts)
        assertTrue(OutputFormat.SGI in imgFmts)
        assertEquals(14, ToolCatalog.formatsFor(ToolId.VIDEO_CONVERT).size)
        assertEquals(20, ToolCatalog.formatsFor(ToolId.AUDIO_CONVERT).size)
        assertEquals(9, ToolCatalog.formatsFor(ToolId.TEXT_UTILITY).size)
        assertEquals(9, ToolCatalog.formatsFor(ToolId.ARCHIVE_CREATE).size)
    }

    @Test(expected = SecurityException::class)
    fun zipSlipPathTraversalIsBlocked() {
        val temp = File(System.getProperty("java.io.tmpdir"), "a2z_test_zip")
        SafeFileStore.safeZipEntryFile(temp, "../../evil.sh")
    }

    @Test
    fun appUpdaterComparesSemanticVersionsCorrectly() {
        assertTrue(com.a2z.studio.engine.AppUpdater.isNewerVersion("v1.0.4", "1.0.3"))
        assertTrue(com.a2z.studio.engine.AppUpdater.isNewerVersion("v1.0.4", "1.0.3-debug"))
        assertTrue(com.a2z.studio.engine.AppUpdater.isNewerVersion("v1.1.0", "1.0.9"))
        assertTrue(com.a2z.studio.engine.AppUpdater.isNewerVersion("v2.0.0", "1.9.9"))
        assertEquals(false, com.a2z.studio.engine.AppUpdater.isNewerVersion("v1.0.3", "1.0.3"))
        assertEquals(false, com.a2z.studio.engine.AppUpdater.isNewerVersion("v1.0.2", "1.0.3"))
    }

    @Test
    fun outputFolderFollowsOutputMimeNotInputCategory() {
        assertEquals("Pictures/A2Z Studio", SafeFileStore.folderLabelForMime("image/png"))
        assertEquals("Pictures/A2Z Studio", SafeFileStore.folderLabelForMime("image/gif"))
        assertEquals("Movies/A2Z Studio", SafeFileStore.folderLabelForMime("video/mp4"))
        assertEquals("Music/A2Z Studio", SafeFileStore.folderLabelForMime("audio/mpeg"))
        assertEquals("Music/A2Z Studio", SafeFileStore.folderLabelForMime("audio/mp4"))
        assertEquals("Download/A2Z Studio", SafeFileStore.folderLabelForMime("application/pdf"))
        assertEquals("Download/A2Z Studio", SafeFileStore.folderLabelForMime("application/zip"))
        assertEquals("Download/A2Z Studio", SafeFileStore.folderLabelForMime("text/plain"))
    }
}
