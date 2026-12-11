package com.woka.integration

import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfRender
import com.woka.support.PdfTestEngines
import com.woka.support.openFile
import com.woka.support.opened
import com.woka.support.whole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * The engine's answers when its worker fails (R111-122), against `FakePdfWorker`, which dies,
 * on cue by the file's name: a death costs the request that caused it, never its neighbours, never
 * the next request, and never a document already open. Hangs, panics and closing are
 * `PdfWorkerHangTest`.
 */
class PdfWorkerFailureTest {

    private val engines = PdfTestEngines(Files.createTempDirectory("woka-pdf-failure").toFile())

    @AfterTest
    fun closeEngines() {
        engines.close()
    }

    private fun failure(open: PdfOpen) = assertIs<PdfOpen.Failed>(open).reason

    private fun failure(render: PdfRender) = assertIs<PdfRender.Failed>(render).reason

    @Test
    fun `a death alone fails its own request and the next one works`() = runBlocking {
        val engine = engines.fake()
        assertEquals(PdfFailure.WorkerDied, failure(engine.openFile(engines.file("open-crash"))))
        engine.opened(engines.file("fine"))
        Unit
    }

    @Test
    fun `a document opened before a death is opened again and draws after it`() = runBlocking {
        val engine = engines.fake()
        val document = engine.opened(engines.file("fine"))
        assertEquals(PdfFailure.WorkerDied, failure(engine.openFile(engines.file("open-crash"))))
        val drawn = assertIs<PdfRender.Drawn>(document.render(document.whole())).pixels
        assertEquals(100, drawn.width)
        assertEquals(50, drawn.height)
        assertEquals(2, engines.logged("OPEN 1").size)
    }

    @Test
    fun `a file edited while its worker was gone answers changed`() = runBlocking {
        val engine = engines.fake()
        val file = engines.file("fine")
        val document = engine.opened(file)
        engine.openFile(engines.file("open-crash"))
        file.writeText("pages=3")
        file.setLastModified(file.lastModified() + 10_000)
        assertEquals(PdfFailure.Changed, failure(document.render(document.whole())))
    }

    @Test
    fun `of two renders lost together only the one that ends the worker alone fails`() = runBlocking {
        val engine = engines.fake(threads = 2)
        val crashing = engine.opened(engines.file("draw-crash"))
        val slow = engine.opened(engines.file("draw-slow"))
        val first = async(Dispatchers.Default) { slow.render(slow.whole()) }
        delay(50)
        val second = async(Dispatchers.Default) { crashing.render(crashing.whole()) }
        assertEquals(PdfFailure.WorkerDied, failure(second.await()))
        assertIs<PdfRender.Drawn>(first.await())
        assertIs<PdfRender.Drawn>(slow.render(slow.whole()))
        Unit
    }

    @Test
    fun `a file that ends the worker twice is disabled and the others still open`() = runBlocking {
        val engine = engines.fake()
        val crash = engines.file("open-crash")
        assertEquals(PdfFailure.WorkerDied, failure(engine.openFile(crash)))
        assertEquals(PdfFailure.WorkerDied, failure(engine.openFile(crash)))
        assertEquals(PdfFailure.Disabled, failure(engine.openFile(crash)))
        engine.opened(engines.file("fine"))
        Unit
    }

    @Test
    fun `an edited file gets a fresh chance`() = runBlocking {
        val engine = engines.fake()
        val crash = engines.file("open-crash")
        repeat(2) { engine.openFile(crash) }
        crash.appendText(" edited")
        assertEquals(PdfFailure.WorkerDied, failure(engine.openFile(crash)))
    }
}
