package com.woka.core.pdf.worker

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.lang.ProcessBuilder.Redirect
import java.util.concurrent.ConcurrentHashMap

/** What a connection reports, from its reader thread; `PdfScheduler` takes both onto its own. */
internal interface PdfEvents {
    fun onReply(from: PdfConnection, reply: PdfReply)
    fun onEnded(from: PdfConnection)
}

/**
 * One running `woka_pdf`: its pipes and the thread that reads them. It knows nothing of documents,
 * deadlines or blame — `PdfScheduler` does — so a connection is started, written to, read from and
 * ended, and a new one is started for the next worker. [generation] tells the scheduler which
 * worker a late event comes from.
 *
 * [send] is called from the scheduler's thread only; the reader is the only thread that reads.
 */
internal class PdfConnection private constructor(
    val generation: Int,
    private val process: Process,
    private val events: PdfEvents
) {
    private val output = BufferedOutputStream(process.outputStream)
    private val pixelTags = ConcurrentHashMap.newKeySet<Int>()

    @Volatile
    private var isKilled = false

    /**
     * Whether the worker has ended or is ending. A deadline that fires in between, before the death
     * is handled, has nothing left to stop, and must not mark its request as the one that hung.
     */
    val isEnding: Boolean
        get() = isKilled || !process.isAlive

    /**
     * Writes [frame]. A broken pipe is not reported here: the worker has ended, and the reader is
     * about to say so through [PdfEvents.onEnded], with everything that was in flight.
     */
    fun send(tag: Int, frame: ByteArray, carriesPixels: Boolean) {
        if (carriesPixels) pixelTags += tag
        try {
            output.write(frame)
            output.flush()
        } catch (broken: IOException) {
            process.destroyForcibly()
        }
    }

    /** Ends the worker now; thread-safe, so `close()` does not wait behind a stuck request. */
    fun kill() {
        isKilled = true
        process.destroyForcibly()
    }

    private fun read() {
        val input = DataInputStream(BufferedInputStream(process.inputStream, READ_BUFFER_BYTES))
        try {
            while (true) {
                val reply = PdfReplies.read(input) { tag -> pixelTags.remove(tag) } ?: break
                events.onReply(this, reply)
            }
        } catch (cut: IOException) {
            // The worker ended inside a reply.
        } catch (outOfStep: IllegalStateException) {
            // An impossible length: nothing after it can be trusted.
        } catch (tooLarge: OutOfMemoryError) {
            // A 64 MB reply that did not fit: the stream is half-read, so this worker is done.
        } finally {
            process.destroyForcibly()
            closeQuietly(input)
            closeQuietly(output)
            events.onEnded(this)
        }
    }

    private fun closeQuietly(stream: AutoCloseable) {
        try {
            stream.close()
        } catch (ignored: IOException) {
            // Already gone with the process.
        }
    }

    companion object {
        /** Replies are mostly pixels; a large buffer saves a system call per 8 KB. */
        private const val READ_BUFFER_BYTES = 1 shl 16

        /** `null` when the program cannot be started at all. */
        fun start(generation: Int, command: List<String>, log: Redirect, events: PdfEvents): PdfConnection? {
            val process = try {
                ProcessBuilder(command).redirectError(log).start()
            } catch (missing: IOException) {
                return null
            }
            val connection = PdfConnection(generation, process, events)
            val reader = Thread({ connection.read() }, "Woka-PdfWorker-Reader-$generation")
            reader.isDaemon = true
            reader.start()
            return connection
        }
    }
}

/**
 * Where the worker's stderr goes: one line per panic (`natives/pdf/README.md`). Into a file in
 * Woka's storage folder, started afresh by the session's first worker and appended to by the ones
 * after it, so a restart keeps the panic that caused it. `INHERIT` before R111-122 lost those
 * lines in the packaged app, which has no console.
 */
internal class PdfWorkerLog(private val file: File?) {
    private var started = false

    fun next(): Redirect {
        val target = file ?: return Redirect.INHERIT
        target.parentFile?.mkdirs()
        val redirect = if (started) Redirect.appendTo(target) else Redirect.to(target)
        started = true
        return redirect
    }
}
