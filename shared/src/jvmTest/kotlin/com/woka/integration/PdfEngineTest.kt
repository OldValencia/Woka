package com.woka.integration

import androidx.compose.ui.graphics.ImageBitmap
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.pdf.PdfFailure
import com.woka.feature.viewer.pdf.PdfOpen
import com.woka.feature.viewer.pdf.PdfPageSize
import com.woka.feature.viewer.pdf.PdfRender
import com.woka.feature.viewer.pdf.PdfWorkerProcess
import com.woka.feature.viewer.pdf.WorkerPdfEngine
import com.woka.support.PDF_FIXTURE_PASSWORD
import com.woka.support.PdfFixtures
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val BLACK = 0xFF000000.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

/**
 * The engine against the real `woka_pdf` (R111-122): sizes, pixels, passwords and the files that
 * are not PDFs. Skipped where the worker is not built for this machine — `natives/pdf/build.sh`
 * (or `build.ps1`) puts it into `desktopApp/appResources/<os>-<arch>/`.
 */
class PdfEngineTest {

    private val folder: File = Files.createTempDirectory("woka-pdf-engine").toFile()
    private val fixtures = PdfFixtures(folder)
    private lateinit var engine: WorkerPdfEngine

    @BeforeTest
    fun startEngine() {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        engine = WorkerPdfEngine(PdfWorkerProcess { listOf(program!!.absolutePath) })
    }

    @AfterTest
    fun closeEngine() {
        if (::engine.isInitialized) engine.close()
        folder.deleteRecursively()
    }

    private fun ImageBitmap.pixel(x: Int, y: Int): Int {
        val one = IntArray(1)
        readPixels(one, startX = x, startY = y, width = 1, height = 1)
        return one[0]
    }

    @Test
    fun `a document opens with each page's size in points`() {
        val document = assertIs<PdfOpen.Opened>(engine.open(fixtures.plain)).document
        assertEquals(listOf(PdfPageSize(200f, 100f), PdfPageSize(100f, 200f)), document.pages)
        document.close()
    }

    @Test
    fun `a page draws black where it is filled and white where it is not`() {
        val document = assertIs<PdfOpen.Opened>(engine.open(fixtures.plain)).document
        val first = assertIs<PdfRender.Drawn>(document.render(0, 1f, 0f, 0f, 200, 100)).bitmap
        assertEquals(BLACK, first.pixel(20, 50))
        assertEquals(WHITE, first.pixel(180, 50))
        val second = assertIs<PdfRender.Drawn>(document.render(1, 2f, 0f, 0f, 200, 400)).bitmap
        assertEquals(BLACK, second.pixel(40, 200))
        assertEquals(WHITE, second.pixel(160, 200))
        document.close()
    }

    @Test
    fun `a region draws only that part of the page`() {
        val document = assertIs<PdfOpen.Opened>(engine.open(fixtures.plain)).document
        val right = assertIs<PdfRender.Drawn>(document.render(0, 1f, 100f, 0f, 100, 100)).bitmap
        assertEquals(WHITE, right.pixel(50, 50))
        document.close()
    }

    @Test
    fun `a locked document asks for its password and opens with the right one`() {
        assertEquals(PdfOpen.NeedsPassword, engine.open(fixtures.locked))
        assertEquals(PdfOpen.NeedsPassword, engine.open(fixtures.locked, "wrong"))
        val document = assertIs<PdfOpen.Opened>(engine.open(fixtures.locked, PDF_FIXTURE_PASSWORD)).document
        assertIs<PdfRender.Drawn>(document.render(0, 1f, 0f, 0f, 200, 100))
        document.close()
    }

    @Test
    fun `a file that is not a PDF is unreadable and a missing one missing`() {
        assertEquals(PdfFailure.Unreadable, assertIs<PdfOpen.Failed>(engine.open(fixtures.junk)).reason)
        assertEquals(PdfFailure.Missing, assertIs<PdfOpen.Failed>(engine.open(fixtures.missing)).reason)
    }

    @Test
    fun `a page outside the document or a closed document is a bad request`() {
        val document = assertIs<PdfOpen.Opened>(engine.open(fixtures.plain)).document
        assertEquals(PdfFailure.BadRequest, assertIs<PdfRender.Failed>(document.render(2, 1f, 0f, 0f, 10, 10)).reason)
        document.close()
        assertEquals(PdfFailure.BadRequest, assertIs<PdfRender.Failed>(document.render(0, 1f, 0f, 0f, 10, 10)).reason)
    }
}
