package com.woka.integration

import com.woka.feature.viewer.pdf.PdfFailure
import com.woka.feature.viewer.pdf.PdfOpen
import com.woka.feature.viewer.pdf.PdfRender
import com.woka.feature.viewer.pdf.PdfWorkerProcess
import com.woka.feature.viewer.pdf.WorkerPdfEngine
import com.woka.support.fakePdfWorkerCommand
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * The engine's answers when its worker fails (R111-122), against `FakePdfWorker`, which dies on
 * a path holding `crash` and hangs on one holding `hang`: a death or a hang costs the one request,
 * never the next, and never a document already open.
 */
class PdfWorkerFailureTest {

    private val folder: File = Files.createTempDirectory("woka-pdf-failure").toFile()
    private val engines = mutableListOf<WorkerPdfEngine>()

    @AfterTest
    fun closeEngines() {
        engines.forEach { it.close() }
        folder.deleteRecursively()
    }

    private fun engine(deadlineMs: Long = 10_000L, command: () -> List<String> = ::fakePdfWorkerCommand) =
        WorkerPdfEngine(PdfWorkerProcess(deadlineMs, command)).also { engines += it }

    private fun file(name: String) = File(folder, name).apply { writeText(name) }

    private fun failure(open: PdfOpen) = assertIs<PdfOpen.Failed>(open).reason

    @Test
    fun `a death fails its own request and the next one works`() {
        val engine = engine()
        assertEquals(PdfFailure.WorkerDied, failure(engine.open(file("crash.pdf"))))
        assertIs<PdfOpen.Opened>(engine.open(file("fine.pdf")))
    }

    @Test
    fun `a document opened before a death still draws after it`() {
        val engine = engine()
        val document = assertIs<PdfOpen.Opened>(engine.open(file("fine.pdf"))).document
        assertEquals(PdfFailure.WorkerDied, failure(engine.open(file("crash.pdf"))))
        val drawn = assertIs<PdfRender.Drawn>(document.render(0, 1f, 0f, 0f, 20, 10))
        assertEquals(20, drawn.bitmap.width)
        assertEquals(10, drawn.bitmap.height)
        document.close()
    }

    @Test
    fun `a hang ends as timed out and the next request works`() {
        val engine = engine(deadlineMs = 1_500L)
        assertEquals(PdfFailure.TimedOut, failure(engine.open(file("hang.pdf"))))
        assertIs<PdfOpen.Opened>(engine.open(file("fine.pdf")))
    }

    @Test
    fun `a file that ends the worker twice is disabled and the others still open`() {
        val engine = engine()
        val crash = file("crash.pdf")
        assertEquals(PdfFailure.WorkerDied, failure(engine.open(crash)))
        assertEquals(PdfFailure.WorkerDied, failure(engine.open(crash)))
        assertEquals(PdfFailure.Disabled, failure(engine.open(crash)))
        assertIs<PdfOpen.Opened>(engine.open(file("fine.pdf")))
    }

    @Test
    fun `an edited file gets a fresh chance`() {
        val engine = engine()
        val crash = file("crash.pdf")
        repeat(2) { engine.open(crash) }
        crash.appendText(" edited")
        assertEquals(PdfFailure.WorkerDied, failure(engine.open(crash)))
    }

    @Test
    fun `a worker that cannot start is unavailable and blames no file`() {
        val missing = File(folder, "no-such-worker").absolutePath
        val engine = engine { listOf(missing) }
        val fine = file("fine.pdf")
        repeat(3) {
            assertEquals(PdfFailure.Unavailable, failure(engine.open(fine)))
        }
    }
}
