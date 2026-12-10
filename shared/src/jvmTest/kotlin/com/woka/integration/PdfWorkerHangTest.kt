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
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * The engine's answers when its worker hangs, panics or cannot run (R111-122), against
 * `FakePdfWorker`: a hang is the hung request's alone, its neighbours are sent again; a panic
 * costs one request and no restart; closing the engine never waits for a hung request.
 */
class PdfWorkerHangTest {

    private val engines = PdfTestEngines(Files.createTempDirectory("woka-pdf-hang").toFile())

    @AfterTest
    fun closeEngines() {
        engines.close()
    }

    private fun failure(open: PdfOpen) = assertIs<PdfOpen.Failed>(open).reason

    private fun failure(render: PdfRender) = assertIs<PdfRender.Failed>(render).reason

    @Test
    fun `a hang ends as timed out and the next request works`() = runBlocking {
        val engine = engines.fake()
        assertEquals(PdfFailure.TimedOut, failure(engine.openFile(engines.file("open-hang"))))
        engine.opened(engines.file("fine"))
        Unit
    }

    @Test
    fun `the neighbour of a hung render is sent again and drawn, not blamed`() = runBlocking {
        val engine = engines.fake(threads = 2)
        val hung = engine.opened(engines.file("draw-hang"))
        val neighbour = engine.opened(engines.file("draw-once-slow"))
        val first = async(Dispatchers.Default) { hung.render(hung.whole()) }
        // Well inside the hang's 1.5 s, so the neighbour's own deadline is far behind the kill.
        delay(700)
        val second = async(Dispatchers.Default) { neighbour.render(neighbour.whole()) }
        assertEquals(PdfFailure.TimedOut, failure(first.await()))
        assertIs<PdfRender.Drawn>(second.await())
        assertEquals(2, engines.logged("RENDER 2").size)
    }

    @Test
    fun `a panic fails its request and leaves the worker running`() = runBlocking {
        val engine = engines.fake()
        val document = engine.opened(engines.file("fine"))
        assertEquals(PdfFailure.EngineFailed, failure(engine.openFile(engines.file("open-panic"))))
        assertIs<PdfRender.Drawn>(document.render(document.whole()))
        assertEquals(1, engines.logged("OPEN 1").size)
    }

    @Test
    fun `closing the engine ends a hung request at once`() = runBlocking {
        val engine = engines.fake(deadlineMs = 30_000)
        val hung = async(Dispatchers.Default) { engine.openFile(engines.file("open-hang")) }
        delay(1_000)
        val started = System.nanoTime()
        engine.close()
        assertEquals(PdfFailure.Closed, failure(hung.await()))
        assertTrue((System.nanoTime() - started) / 1_000_000 < 2_000)
    }

    @Test
    fun `a worker that cannot start or speaks another protocol is unavailable`() = runBlocking {
        val missing = File(engines.folder, "no-such-worker").absolutePath
        val absent = engines.engine(engines.scheduler(listOf(missing)))
        val other = engines.fake(protocol = 1)
        val fine = engines.file("fine")
        repeat(3) {
            assertEquals(PdfFailure.Unavailable, failure(absent.openFile(fine)))
            assertEquals(PdfFailure.Unavailable, failure(other.openFile(fine)))
        }
    }
}
