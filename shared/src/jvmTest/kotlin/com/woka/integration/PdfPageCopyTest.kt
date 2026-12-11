package com.woka.integration

import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.COPY_DPI
import com.woka.feature.viewer.document.pageOnClipboard
import com.woka.support.PdfFixtures
import com.woka.support.PdfTestEngines
import kotlinx.coroutines.runBlocking
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.junit.Assume.assumeTrue
import java.awt.Image
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.math.ceil
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Copy a page (R111-110), through the real worker (skipped where it is not built): what goes on the
 * clipboard is the page at 150 DPI and a PNG of it, as a photo's copy is a picture and a file.
 */
class PdfPageCopyTest {

    private val folder = Files.createTempDirectory("woka-pdf-copy").toFile()
    private val engines = PdfTestEngines(File(folder, "engines").apply { mkdirs() })
    private val fixtures = PdfFixtures(folder)

    @AfterTest
    fun cleanUp() {
        engines.close()
        folder.deleteRecursively()
    }

    private fun documents(): PdfDocumentCache {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        return PdfDocumentCache(engines.real(program!!))
    }

    private fun Transferable.png(): File = (getTransferData(DataFlavor.javaFileListFlavor) as List<*>).single() as File

    private fun Transferable.image(): Image = getTransferData(DataFlavor.imageFlavor) as Image

    @Test
    fun `a page goes over as its picture at 150 DPI and a PNG of it`() = runBlocking {
        val copy = assertNotNull(pageOnClipboard(documents(), fixtures.words, 0))

        assertTrue(copy.isDataFlavorSupported(DataFlavor.imageFlavor))
        val width = ceil(PDRectangle.A4.width * COPY_DPI / 72f).toInt()
        val height = ceil(PDRectangle.A4.height * COPY_DPI / 72f).toInt()
        assertEquals(width, copy.image().getWidth(null))
        assertEquals(height, copy.image().getHeight(null))
        val png = copy.png()
        assertEquals("words – page 1.png", png.name)
        val read = ImageIO.read(png)
        assertEquals(width, read.width)
        assertEquals(height, read.height)
    }

    @Test
    fun `a page too large for 150 DPI comes back 4096 px on its longer side`() = runBlocking {
        val big = File(folder, "big.pdf")
        PDDocument().use { document ->
            document.addPage(PDPage(PDRectangle(2000f, 3000f)))
            document.save(big)
        }
        val copy = assertNotNull(pageOnClipboard(documents(), big, 0))

        assertEquals(4096, copy.image().getHeight(null))
        assertEquals(4096, ImageIO.read(copy.png()).height)
    }

    @Test
    fun `a protected file copies nothing`() = runBlocking {
        assertNull(pageOnClipboard(documents(), fixtures.locked, 0))
    }
}
