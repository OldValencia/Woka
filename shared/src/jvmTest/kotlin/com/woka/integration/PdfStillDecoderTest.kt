package com.woka.integration

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.FrameKind
import com.woka.core.data.MediaItem
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.image.PdfStillDecoder
import com.woka.feature.viewer.shell.MediaThumbnails
import com.woka.support.PdfFixtures
import com.woka.support.startKoinOnce
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.nio.file.Files
import kotlin.math.max
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val BLACK = 0xFF000000.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

/**
 * A PDF's pages as a still's frames (R111-119), through Koin's engine and the real `woka_pdf`,
 * on `PdfFixtures`' two pages (200 × 100 pt, then 100 × 200 pt, each with its left half black).
 * Skipped where the worker is not built for this machine.
 */
class PdfStillDecoderTest {

    private val folder = Files.createTempDirectory("woka-pdf-decoder").toFile()
    private val fixtures = PdfFixtures(folder)

    @BeforeTest
    fun startEngine() {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        startKoinOnce()
    }

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    private fun ImageBitmap.pixel(x: Int, y: Int): Int {
        val one = IntArray(1)
        readPixels(one, startX = x, startY = y, width = 1, height = 1)
        return one[0]
    }

    @Test
    fun `the pages are a strip of frames with no clock`() {
        val set = PdfStillDecoder.frameSet(fixtures.plain)
        assertEquals(listOf(FrameKind.Sequence, FrameKind.Sequence), set.frames.map { it.kind })
        assertFalse(set.isAnimated)
    }

    @Test
    fun `each page has its own native size at two pixels a point`() {
        assertEquals(IntSize(400, 200), PdfStillDecoder.nativeSize(fixtures.plain, 0))
        assertEquals(IntSize(200, 400), PdfStillDecoder.nativeSize(fixtures.plain, 1))
    }

    @Test
    fun `a page draws black where it is filled and white where it is not`() {
        val page = PdfStillDecoder.frame(fixtures.plain, 0)
        assertEquals(400, page.width)
        assertEquals(BLACK, page.pixel(40, 100))
        assertEquals(WHITE, page.pixel(360, 100))
    }

    @Test
    fun `a preview is drawn to fit, never larger`() {
        val preview = PdfStillDecoder.preview(fixtures.plain, 1, maxPx = 100)
        assertEquals(100, max(preview.width, preview.height))
        assertTrue(PdfStillDecoder.preview(fixtures.plain, 0, maxPx = 4000).width <= 400)
    }

    @Test
    fun `a file that is not a PDF throws, and the grid gets no picture for it`() {
        assertFailsWith<IllegalStateException> { PdfStillDecoder.frame(fixtures.junk, 0) }
        assertNull(runBlocking { MediaThumbnails.loadPreview(MediaItem.Document(fixtures.junk)) })
    }
}
