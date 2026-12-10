package com.woka.support

import com.woka.core.pdf.PdfDocument
import com.woka.core.pdf.PdfEngine
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfRegion
import com.woka.core.pdf.PdfSource
import com.woka.core.pdf.worker.PdfDeadlines
import com.woka.core.pdf.worker.PdfScheduler
import com.woka.core.pdf.worker.PdfWire
import com.woka.core.pdf.worker.PdfWorkerLog
import com.woka.core.pdf.worker.WorkerPdfEngine
import java.io.File
import kotlin.test.assertIs

/** The class `FakePdfWorker.kt`'s `main` compiles into. */
private const val FAKE_MAIN_CLASS = "com.woka.support.FakePdfWorkerKt"

/** The command that starts `FakePdfWorker`'s `main` in a JVM of its own, on this test run's class path. */
fun fakePdfWorkerCommand(threads: Int = 2, protocol: Int = PdfWire.PROTOCOL): List<String> {
    val java = ProcessHandle.current().info().command().orElse(File(System.getProperty("java.home"), "bin/java").path)
    return listOf(
        java,
        "-Dwoka.fake.threads=$threads",
        "-Dwoka.fake.protocol=$protocol",
        "-cp",
        System.getProperty("java.class.path"),
        FAKE_MAIN_CLASS
    )
}

/**
 * Engines for the PDF tests, each with its worker's stderr in [log], and the files the fake worker
 * reacts to by name (`FakePdfWorker`). [close] ends every engine made and deletes [folder].
 */
class PdfTestEngines(val folder: File) : AutoCloseable {
    val log = File(folder, "woka_pdf.log")
    private val engines = mutableListOf<PdfEngine>()

    /** Short deadlines: a hang in the fake is meant, and a test should not wait 20 s for it. */
    fun fake(threads: Int = 2, protocol: Int? = null, deadlineMs: Long = 1_500, maxOpen: Int = 8): PdfEngine {
        val deadlines = PdfDeadlines(
            helloMs = 10_000,
            openMs = deadlineMs,
            openPerMegabyteMs = 0,
            renderMs = deadlineMs,
            closeMs = deadlineMs
        )
        val command = if (protocol == null) fakePdfWorkerCommand(threads) else fakePdfWorkerCommand(threads, protocol)
        return engine(PdfScheduler({ command }, PdfWorkerLog(log), deadlines, maxOpen))
    }

    fun real(program: File): PdfEngine = engine(scheduler(listOf(program.absolutePath)))

    internal fun scheduler(command: List<String>) = PdfScheduler({ command }, PdfWorkerLog(log))

    internal fun engine(scheduler: PdfScheduler): PdfEngine = WorkerPdfEngine(scheduler).also { engines += it }

    /** A file the fake worker opens: [name] carries its cue, [pages] its page count. */
    fun file(name: String, pages: Int = 1): File = File(folder, "$name.pdf").apply { writeText("pages=$pages") }

    /** Lines of [log] that start with [prefix], e.g. `RENDER`. */
    fun logged(prefix: String): List<String> = if (log.isFile) log.readLines().filter { it.startsWith(prefix) } else emptyList()

    override fun close() {
        engines.forEach { it.close() }
        folder.deleteRecursively()
    }
}

suspend fun PdfEngine.opened(file: File, password: String? = null): PdfDocument =
    assertIs<PdfOpen.Opened>(open(PdfSource.OnDisk(file), password)).document

suspend fun PdfEngine.openFile(file: File, password: String? = null): PdfOpen = open(PdfSource.OnDisk(file), password)

/** The whole of page [page] at one pixel per point. */
fun PdfDocument.whole(page: Int = 0): PdfRegion = PdfRegion.whole(page, pages[page], 1f)
