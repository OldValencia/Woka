package com.woka.feature.viewer.pdf

import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** Deaths of the worker while one file was being read, after which that file is not tried again. */
private const val DEATHS_TO_DISABLE = 2

/** A file as it is on disk now: an edit gives it a new key and a fresh chance. */
internal data class PdfFileKey(val path: String, val length: Long, val modified: Long) {
    companion object {
        fun of(file: File) = PdfFileKey(file.absolutePath, file.length(), file.lastModified())
    }
}

/** What one request came back with: the worker's reply, or why there was none. */
internal sealed interface PdfExchange {
    class Replied(val reply: PdfReply) : PdfExchange
    class Lost(val failure: PdfFailure) : PdfExchange
}

/**
 * [PdfEngine] over the `woka_pdf` worker (R111-122). One lock for everything, because the worker
 * answers one request at a time anyway and a document's reopen-then-draw must not interleave with
 * another's. A file that ends the worker [DEATHS_TO_DISABLE] times is [PdfFailure.Disabled] for
 * the rest of the session, so a folder holding one cannot crash-loop the grid.
 */
class WorkerPdfEngine(private val worker: PdfWorkerProcess) : PdfEngine, AutoCloseable {

    private val lock = ReentrantLock()
    private val deaths = HashMap<PdfFileKey, Int>()
    private var nextDoc = 0

    override fun open(file: File, password: String?): PdfOpen = lock.withLock {
        val key = PdfFileKey.of(file)
        if (isDisabled(key)) return PdfOpen.Failed(PdfFailure.Disabled)
        val doc = ++nextDoc
        try {
            worker.ensureRunning()
        } catch (gone: PdfWorkerGone) {
            return PdfOpen.Failed(PdfFailure.Unavailable)
        }
        when (val exchange = exchange(key) { tag -> PdfWire.open(tag, doc, file.absolutePath, password) }) {
            is PdfExchange.Lost -> PdfOpen.Failed(exchange.failure)
            is PdfExchange.Replied -> when (exchange.reply.status) {
                PdfWire.OK -> {
                    val pages = PdfWire.pageSizes(exchange.reply.body)
                    PdfOpen.Opened(WorkerPdfDocument(this, doc, file, password, key, pages, worker.generation))
                }
                PdfWire.PASSWORD -> PdfOpen.NeedsPassword
                else -> PdfOpen.Failed(failureOf(exchange.reply.status))
            }
        }
    }

    override fun close() = worker.close()

    /** Opens [document] in the worker that runs now, if it was opened in an earlier one. */
    internal fun <T> withDocument(document: WorkerPdfDocument, lost: (PdfFailure) -> T, body: () -> T): T =
        lock.withLock {
            if (isDisabled(document.key)) return lost(PdfFailure.Disabled)
            val generation = try {
                worker.ensureRunning()
            } catch (gone: PdfWorkerGone) {
                return lost(PdfFailure.Unavailable)
            }
            if (document.openedIn != generation) {
                val reopened = exchange(document.key) { tag ->
                    PdfWire.open(tag, document.doc, document.file.absolutePath, document.password)
                }
                if (reopened is PdfExchange.Lost) return lost(reopened.failure)
                val status = (reopened as PdfExchange.Replied).reply.status
                if (status != PdfWire.OK) return lost(failureOf(status))
                document.openedIn = worker.generation
            }
            body()
        }

    /** One request about [key]'s file; a death or a hang during it counts against that file. */
    internal fun exchange(key: PdfFileKey?, build: (tag: Int) -> ByteArray): PdfExchange =
        lock.withLock {
            try {
                PdfExchange.Replied(worker.call(build))
            } catch (gone: PdfWorkerGone) {
                if (key != null && gone.why != PdfWorkerGone.Why.NotStarted) {
                    deaths[key] = (deaths[key] ?: 0) + 1
                }
                PdfExchange.Lost(lostFailure(gone.why))
            }
        }

    /** Tells the worker that runs now to drop [document], if it holds it; never starts one for it. */
    internal fun closeInWorker(document: WorkerPdfDocument) = lock.withLock {
        if (worker.liveGeneration() == document.openedIn) {
            exchange(key = null) { tag -> PdfWire.close(tag, document.doc) }
        }
    }

    private fun isDisabled(key: PdfFileKey) = (deaths[key] ?: 0) >= DEATHS_TO_DISABLE

    private fun lostFailure(why: PdfWorkerGone.Why) = when (why) {
        PdfWorkerGone.Why.Died -> PdfFailure.WorkerDied
        PdfWorkerGone.Why.TimedOut -> PdfFailure.TimedOut
        PdfWorkerGone.Why.NotStarted -> PdfFailure.Unavailable
    }
}

/** A worker status that is not `OK`, as the value the caller sees. */
internal fun failureOf(status: Int): PdfFailure = when (status) {
    PdfWire.INVALID -> PdfFailure.Unreadable
    PdfWire.IO -> PdfFailure.Missing
    PdfWire.PANIC -> PdfFailure.EngineFailed
    else -> PdfFailure.BadRequest
}
