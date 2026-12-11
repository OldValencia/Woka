package com.woka.integration

import com.woka.core.pdf.PdfEngine
import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPixels
import com.woka.core.pdf.PdfPriority
import com.woka.core.pdf.PdfRegion
import com.woka.core.pdf.PdfRender
import com.woka.core.system.BundledNatives
import com.woka.core.ui.image.toImageBitmap
import com.woka.support.PDF_FIXTURE_PASSWORD
import com.woka.support.PdfFixtures
import com.woka.support.PdfTestEngines
import com.woka.support.openFile
import com.woka.support.opened
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private const val BLACK = 0xFF000000.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

/**
 * The engine against the real `woka_pdf` (R111-122): sizes, pixels, passwords, the files that are
 * not PDFs, and renders in parallel. Skipped where the worker is not built for this machine —
 * `natives/pdf/build.sh` (or `build.ps1`) puts it into `desktopApp/appResources/<os>-<arch>/`.
 */
class PdfEngineTest {

    private val engines = PdfTestEngines(Files.createTempDirectory("woka-pdf-engine").toFile())
    private val fixtures = PdfFixtures(engines.folder)
    private lateinit var engine: PdfEngine

    @BeforeTest
    fun startEngine() {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        engine = engines.real(program!!)
    }

    @AfterTest
    fun closeEngine() {
        engines.close()
    }

    /** ARGB of one pixel; the paper is opaque, so premultiplied and straight are the same here. */
    private fun PdfPixels.argb(x: Int, y: Int): Int {
        val at = (y * width + x) * 4
        val channel = { offset: Int -> rgba[at + offset].toInt() and 0xFF }
        return (channel(3) shl 24) or (channel(0) shl 16) or (channel(1) shl 8) or channel(2)
    }

    private suspend fun drawn(region: PdfRegion): PdfPixels {
        val document = engine.opened(fixtures.plain)
        val pixels = assertIs<PdfRender.Drawn>(document.render(region)).pixels
        document.close()
        return pixels
    }

    @Test
    fun `a document opens with each page's size in points`() = runBlocking {
        val document = engine.opened(fixtures.plain)
        assertEquals(listOf(PdfPageSize(200f, 100f), PdfPageSize(100f, 200f)), document.pages)
        document.close()
    }

    @Test
    fun `a page draws black where it is filled and white where it is not`() = runBlocking {
        val first = drawn(PdfRegion(0, 1f, 0f, 0f, 200, 100))
        assertEquals(BLACK, first.argb(20, 50))
        assertEquals(WHITE, first.argb(180, 50))
        val second = drawn(PdfRegion(1, 2f, 0f, 0f, 200, 400))
        assertEquals(BLACK, second.argb(40, 200))
        assertEquals(WHITE, second.argb(160, 200))
        assertEquals(200, second.toImageBitmap().width)
    }

    @Test
    fun `a region draws only that part of the page`() = runBlocking {
        val right = drawn(PdfRegion(0, 1f, 100f, 0f, 100, 100))
        assertEquals(WHITE, right.argb(50, 50))
    }

    @Test
    fun `eight renders at once each get their own region`() = runBlocking {
        val document = engine.opened(fixtures.plain)
        val widths = (1..8).map { it * 20 }
        val drawn = widths
            .map { width -> async { document.render(PdfRegion(0, 1f, 0f, 0f, width, 50), PdfPriority.Cover) } }
            .awaitAll()
        assertEquals(widths, drawn.map { assertIs<PdfRender.Drawn>(it).pixels.width })
        document.close()
    }

    @Test
    fun `a locked document asks for its password and opens with the right one`() = runBlocking {
        assertEquals(PdfOpen.NeedsPassword, engine.openFile(fixtures.locked))
        assertEquals(PdfOpen.NeedsPassword, engine.openFile(fixtures.locked, "wrong"))
        val document = engine.opened(fixtures.locked, PDF_FIXTURE_PASSWORD)
        assertIs<PdfRender.Drawn>(document.render(PdfRegion(0, 1f, 0f, 0f, 200, 100)))
        document.close()
    }

    @Test
    fun `a file that is not a PDF is unreadable and a missing one missing`() = runBlocking {
        assertEquals(PdfFailure.Unreadable, assertIs<PdfOpen.Failed>(engine.openFile(fixtures.junk)).reason)
        assertEquals(PdfFailure.Missing, assertIs<PdfOpen.Failed>(engine.openFile(fixtures.missing)).reason)
    }

    @Test
    fun `a page outside the document is a bad request and a closed document closed`() = runBlocking {
        val document = engine.opened(fixtures.plain)
        val outside = document.render(PdfRegion(2, 1f, 0f, 0f, 10, 10))
        assertEquals(PdfFailure.BadRequest, assertIs<PdfRender.Failed>(outside).reason)
        document.close()
        val closed = document.render(PdfRegion(0, 1f, 0f, 0f, 10, 10))
        assertEquals(PdfFailure.Closed, assertIs<PdfRender.Failed>(closed).reason)
    }
}
