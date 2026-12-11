package com.woka.integration

import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfPriority
import com.woka.core.ui.image.ImageBitmapCache
import com.woka.feature.viewer.document.PageBitmaps
import com.woka.feature.viewer.document.Tile
import com.woka.feature.viewer.document.renderBucket
import com.woka.support.PdfTestEngines
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * The reader's page bitmaps (R111-120) and deep zoom's tiles (R111-123), against `FakePdfWorker`,
 * which logs each request: each is drawn once and kept in `ImageBitmapCache`, which a file's
 * eviction empties.
 */
class PageBitmapsTest {

    private val engines = PdfTestEngines(Files.createTempDirectory("woka-pdf-pages").toFile())
    private val bitmaps = PageBitmaps(PdfDocumentCache(engines.fake()))

    @AfterTest
    fun closeEngines() {
        engines.close()
    }

    private fun renders() = engines.logged("RENDER").size

    @Test
    fun `a page drawn once is a cache hit the second time`() = runBlocking {
        val file = engines.file("report", pages = 3)
        val first = assertNotNull(bitmaps.render(file, 1, 1f, PdfPriority.Visible))
        assertSame(first, bitmaps.render(file, 1, 1f, PdfPriority.Visible))
        assertSame(first, bitmaps.cached(file, 1, 1f))
        assertEquals(1, renders())
        assertEquals(listOf(3), listOf(bitmaps.pages(file)?.size))
    }

    @Test
    fun `two scales in one bucket are one render`() = runBlocking {
        val file = engines.file("scaled", pages = 2)
        val size = assertNotNull(bitmaps.pages(file))[0]
        val bucket = renderBucket(1.05f, size)
        assertEquals(bucket, renderBucket(1.15f, size))
        bitmaps.render(file, 0, bucket, PdfPriority.Visible)
        bitmaps.render(file, 0, renderBucket(1.15f, size), PdfPriority.Visible)
        assertEquals(1, renders())
    }

    /** The fake's pages are 100 × 50 pt: at 12 px per point, three columns and two rows of tiles. */
    @Test
    fun `a tile is drawn at its region's size, once`() = runBlocking {
        val file = engines.file("tiled", pages = 2)
        val tile = assertNotNull(bitmaps.tile(file, 1, 12f, Tile(2, 1), PdfPriority.Visible))
        assertEquals(176 to 88, tile.width to tile.height)
        assertSame(tile, bitmaps.tile(file, 1, 12f, Tile(2, 1), PdfPriority.Visible))
        assertSame(tile, bitmaps.cachedTile(file, 1, 12f, Tile(2, 1)))
        assertEquals(1, renders())
    }

    @Test
    fun `a tile and the whole page are different entries`() = runBlocking {
        val file = engines.file("both", pages = 1)
        val whole = assertNotNull(bitmaps.render(file, 0, 12f, PdfPriority.Visible))
        val tile = assertNotNull(bitmaps.tile(file, 0, 12f, Tile(0, 0), PdfPriority.Visible))
        assertNotSame(whole, tile)
        assertEquals(1200 to 512, whole.width to tile.width)
        assertEquals(2, renders())
    }

    @Test
    fun `a file's eviction drops its pages and its tiles`() = runBlocking {
        val file = engines.file("evicted", pages = 2)
        bitmaps.render(file, 0, 1f, PdfPriority.Visible)
        bitmaps.tile(file, 0, 12f, Tile(1, 0), PdfPriority.Visible)
        ImageBitmapCache.removeAllFor(file.absolutePath)
        assertNull(bitmaps.cached(file, 0, 1f))
        assertNull(bitmaps.cachedTile(file, 0, 12f, Tile(1, 0)))
    }

    @Test
    fun `a file that does not open draws nothing`() = runBlocking {
        val missing = File(engines.folder, "missing.pdf")
        assertNull(bitmaps.pages(missing))
        assertNull(bitmaps.render(missing, 0, 1f, PdfPriority.Visible))
    }
}
