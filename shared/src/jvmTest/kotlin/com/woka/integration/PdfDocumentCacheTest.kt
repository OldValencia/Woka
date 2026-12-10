package com.woka.integration

import com.woka.core.pdf.PdfDocument
import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfPriority
import com.woka.support.PdfTestEngines
import com.woka.support.awaitTrue
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

/**
 * The documents the grid and the viewer share (R111-119), against `FakePdfWorker`, which logs each
 * request: a file is opened once, the least recently used is closed past the bound, an edited file
 * opens again, and an answer that is not a document is never kept.
 */
class PdfDocumentCacheTest {

    private val engines = PdfTestEngines(Files.createTempDirectory("woka-pdf-cache").toFile())
    private val cache = PdfDocumentCache(engines.fake(), capacity = 2)

    @AfterTest
    fun closeEngines() {
        engines.close()
    }

    /** Each file written once: writing it again is an edit, which the cache rightly opens anew. */
    private val files = HashMap<String, File>()

    private suspend fun opened(name: String): PdfDocument {
        val file = files.getOrPut(name) { engines.file(name) }
        return assertIs<PdfOpen.Opened>(cache.open(file, PdfPriority.Cover)).document
    }

    @Test
    fun `a file opened twice is opened once`() = runBlocking {
        val first = opened("report")
        assertSame(first, opened("report"))
        assertEquals(1, engines.logged("OPEN").size)
    }

    @Test
    fun `past the bound the least recently used is closed`() = runBlocking {
        opened("first")
        opened("second")
        opened("first")
        opened("third")
        awaitTrue("the second document closed") { engines.logged("CLOSE") == listOf("CLOSE 2") }
    }

    @Test
    fun `an edited file is opened again`() = runBlocking {
        val file = engines.file("report")
        cache.open(file, PdfPriority.Cover)
        file.writeText("pages=3 and an edit")
        file.setLastModified(file.lastModified() + 10_000)
        val edited = assertIs<PdfOpen.Opened>(cache.open(file, PdfPriority.Cover)).document
        assertEquals(3, edited.pages.size)
        assertEquals(2, engines.logged("OPEN").size)
    }

    @Test
    fun `a password asked for is asked again next time`() = runBlocking {
        val locked = engines.file("open-locked")
        repeat(2) { assertEquals(PdfOpen.NeedsPassword, cache.open(locked, PdfPriority.Cover)) }
        assertEquals(2, engines.logged("OPEN").size)
    }
}
