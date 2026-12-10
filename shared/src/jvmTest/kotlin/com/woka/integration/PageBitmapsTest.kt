package com.woka.integration

import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfPriority
import com.woka.core.ui.image.ImageBitmapCache
import com.woka.feature.viewer.document.PageBitmaps
import com.woka.feature.viewer.document.renderBucket
import com.woka.support.PdfTestEngines
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * The reader's page bitmaps (R111-120), against `FakePdfWorker`, which logs each request: a page is
 * drawn once per bucket and kept in `ImageBitmapCache`, which a file's eviction empties.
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

    @Test
    fun `a file's eviction drops its pages`() = runBlocking {
        val file = engines.file("evicted", pages = 2)
        bitmaps.render(file, 0, 1f, PdfPriority.Visible)
        ImageBitmapCache.removeAllFor(file.absolutePath)
        assertNull(bitmaps.cached(file, 0, 1f))
    }

    @Test
    fun `a file that does not open draws nothing`() = runBlocking {
        val missing = File(engines.folder, "missing.pdf")
        assertNull(bitmaps.pages(missing))
        assertNull(bitmaps.render(missing, 0, 1f, PdfPriority.Visible))
    }
}
