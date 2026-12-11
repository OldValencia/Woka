package com.woka.integration

import com.woka.core.pdf.PdfPriority
import com.woka.core.pdf.PdfRender
import com.woka.support.PdfTestEngines
import com.woka.support.opened
import com.woka.support.whole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.util.Collections
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * The scheduler's order and bounds (R111-122), against `FakePdfWorker`, which refuses a request
 * beyond its threads and logs each one it receives: the most urgent goes first, a withdrawn
 * request is never sent, the worker never holds more than its threads, and the least recently
 * used document is closed to make room.
 */
class PdfSchedulerTest {

    private val engines = PdfTestEngines(Files.createTempDirectory("woka-pdf-scheduler").toFile())

    @AfterTest
    fun closeEngines() {
        engines.close()
    }

    @Test
    fun `a visible page overtakes covers queued before it`() = runBlocking {
        val engine = engines.fake(threads = 1)
        val document = engine.opened(engines.file("draw-slow"))
        val finished = Collections.synchronizedList(mutableListOf<PdfPriority>())
        val busy = async(Dispatchers.Default) { document.render(document.whole()) }
        delay(100)
        val queued = listOf(PdfPriority.Cover, PdfPriority.Cover, PdfPriority.Background, PdfPriority.Visible)
        val renders = queued.map { priority ->
            delay(20)
            async(Dispatchers.Default) {
                document.render(document.whole(), priority).also { finished += priority }
            }
        }
        busy.await()
        renders.awaitAll().forEach { assertIs<PdfRender.Drawn>(it) }
        assertEquals(listOf(PdfPriority.Visible, PdfPriority.Cover, PdfPriority.Cover, PdfPriority.Background), finished)
    }

    @Test
    fun `a render withdrawn before it is sent never reaches the worker`() = runBlocking {
        val engine = engines.fake(threads = 1)
        val document = engine.opened(engines.file("draw-slow"))
        val busy = async(Dispatchers.Default) { document.render(document.whole()) }
        delay(100)
        val withdrawn = launch(Dispatchers.Default) { document.render(document.whole(), PdfPriority.Cover) }
        delay(50)
        withdrawn.cancel()
        assertIs<PdfRender.Drawn>(busy.await())
        assertIs<PdfRender.Drawn>(document.render(document.whole()))
        assertEquals(2, engines.logged("RENDER").size)
    }

    @Test
    fun `the worker never holds more requests than it has threads`() = runBlocking {
        val engine = engines.fake(threads = 2)
        val documents = (1..3).map { engine.opened(engines.file("draw-slow-$it")) }
        val renders = (0 until 12).map { at ->
            val document = documents[at % documents.size]
            async(Dispatchers.Default) { document.render(document.whole(), PdfPriority.Nearby) }
        }
        renders.awaitAll().forEach { assertIs<PdfRender.Drawn>(it) }
        assertTrue(engines.logged("OVER").isEmpty())
        assertEquals(12, engines.logged("RENDER").size)
    }

    @Test
    fun `the least recently used document is closed for a new one and opened again when drawn`() = runBlocking {
        val engine = engines.fake(maxOpen = 2)
        val first = engine.opened(engines.file("first"))
        val second = engine.opened(engines.file("second"))
        assertIs<PdfRender.Drawn>(second.render(second.whole()))
        engine.opened(engines.file("third"))
        assertEquals(listOf("CLOSE 1"), engines.logged("CLOSE"))
        assertIs<PdfRender.Drawn>(first.render(first.whole()))
        assertEquals(listOf("CLOSE 1", "CLOSE 2"), engines.logged("CLOSE"))
        assertEquals(2, engines.logged("OPEN 1").size)
    }

    @Test
    fun `a closed document leaves the worker`() = runBlocking {
        val engine = engines.fake()
        val document = engine.opened(engines.file("fine"))
        document.close()
        engine.opened(engines.file("next"))
        assertEquals(listOf("CLOSE 1"), engines.logged("CLOSE"))
    }
}
