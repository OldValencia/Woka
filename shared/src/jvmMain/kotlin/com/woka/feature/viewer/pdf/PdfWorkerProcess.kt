package com.woka.feature.viewer.pdf

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.EOFException
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * A stuck page, not a slow one: hayro draws a page in milliseconds (R111-003), so a request still
 * unanswered after this has hung and its worker is ended.
 */
const val PDF_WORKER_DEADLINE_MS = 20_000L

/** The protocol `natives/pdf/README.md` describes; a worker answering another is not used. */
private const val PROTOCOL = 1

/** Why the worker gave no answer. Only [Died] and [TimedOut] blame the file being read. */
class PdfWorkerGone(val why: Why) : Exception("the PDF worker gave no answer: $why") {
    enum class Why { Died, TimedOut, NotStarted }
}

/**
 * The `woka_pdf` process (R111-101): started on the first call, one request and its reply at a
 * time, ended by a watchdog past [deadlineMs], started afresh by the call after a death.
 * [generation] counts the starts, so a holder of a document can tell that the worker it was
 * opened in is gone. [command] is asked at each start, so a missing program is found then.
 */
class PdfWorkerProcess(
    private val deadlineMs: Long = PDF_WORKER_DEADLINE_MS,
    private val command: () -> List<String>
) : AutoCloseable {

    private class Running(val process: Process) {
        val input = BufferedInputStream(process.inputStream)
        val output = BufferedOutputStream(process.outputStream)
    }

    private val lock = ReentrantLock()
    private val watchdog: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "Woka-PdfWorker-Watchdog").apply { isDaemon = true }
    }
    private var running: Running? = null
    private var tags = 0

    var generation = 0
        private set

    /** The live worker's [generation], starting one if none runs. */
    fun ensureRunning(): Int = lock.withLock {
        current()
        generation
    }

    /** The running worker's [generation], or `null` when none runs. */
    fun liveGeneration(): Int? = lock.withLock {
        running?.takeIf { it.process.isAlive }?.let { generation }
    }

    /** Sends the frame [build] makes for a fresh tag and returns its reply. */
    fun call(build: (tag: Int) -> ByteArray): PdfReply = lock.withLock {
        val worker = current()
        val tag = ++tags
        val timedOut = AtomicBoolean(false)
        val alarm = watchdog.schedule({
            timedOut.set(true)
            worker.process.destroyForcibly()
        }, deadlineMs, TimeUnit.MILLISECONDS)
        try {
            worker.output.write(build(tag))
            worker.output.flush()
            val reply = PdfWire.readReply(worker.input) ?: throw EOFException("the worker ended")
            check(reply.tag == tag) { "reply ${reply.tag} to request $tag: the worker is out of step" }
            reply
        } catch (lost: IOException) {
            throw gone(timedOut, lost)
        } catch (lost: IllegalStateException) {
            throw gone(timedOut, lost)
        } finally {
            alarm.cancel(false)
        }
    }

    override fun close() = lock.withLock {
        stop()
        watchdog.shutdownNow()
        Unit
    }

    private fun gone(timedOut: AtomicBoolean, cause: Exception): PdfWorkerGone {
        stop()
        val why = if (timedOut.get()) PdfWorkerGone.Why.TimedOut else PdfWorkerGone.Why.Died
        return PdfWorkerGone(why).apply { initCause(cause) }
    }

    private fun current(): Running {
        running?.takeIf { it.process.isAlive }?.let { return it }
        stop()
        val started = try {
            Running(ProcessBuilder(command()).redirectError(ProcessBuilder.Redirect.INHERIT).start())
        } catch (missing: IOException) {
            throw PdfWorkerGone(PdfWorkerGone.Why.NotStarted).apply { initCause(missing) }
        } catch (missing: IllegalStateException) {
            throw PdfWorkerGone(PdfWorkerGone.Why.NotStarted).apply { initCause(missing) }
        }
        running = started
        generation++
        handshake()
        return started
    }

    /** A worker that answers `HELLO` with another protocol is not the one this client speaks to. */
    private fun handshake() {
        val reply = try {
            call { tag -> PdfWire.hello(tag) }
        } catch (lost: PdfWorkerGone) {
            throw PdfWorkerGone(PdfWorkerGone.Why.NotStarted).apply { initCause(lost) }
        }
        val body = ByteBuffer.wrap(reply.body).order(ByteOrder.LITTLE_ENDIAN)
        val protocol = if (body.remaining() >= 4) body.getInt() else -1
        if (reply.status != PdfWire.OK || protocol != PROTOCOL) {
            stop()
            throw PdfWorkerGone(PdfWorkerGone.Why.NotStarted)
        }
    }

    private fun stop() {
        running?.process?.destroyForcibly()
        running = null
    }
}
