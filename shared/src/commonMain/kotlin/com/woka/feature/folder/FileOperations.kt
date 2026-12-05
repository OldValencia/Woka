package com.woka.feature.folder

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/** One of the folder's operations, as the status pill names it. */
enum class FileVerb(val running: String, val done: String, val noun: String) {
    Duplicate("Duplicating", "Duplicated", "duplicate"),
    Copy("Copying", "Copied", "copy"),
    Move("Moving", "Moved", "move"),
    Delete("Deleting", "Deleted", "delete")
}

/** The operation running now: what the pill says while bytes are being copied. */
class FileOperationRun(val verb: FileVerb, val subject: String, private val totalBytes: Long) {
    private var doneBytes = 0L

    /** Whole percent; moves only when the integer does, so the pill is not redrawn per chunk. */
    var percent by mutableIntStateOf(0)
        private set

    /** Whether any bytes were copied: a move within a volume is a rename and shows nothing. */
    var copying by mutableStateOf(false)
        private set

    internal fun add(bytes: Long) {
        doneBytes += bytes
        copying = true
        val now = if (totalBytes > 0L) (doneBytes * 100 / totalBytes).toInt().coerceAtMost(100) else 100
        if (now != percent) percent = now
    }
}

/**
 * Copy, Move, Duplicate and Delete, **one at a time and in order** (R110-008).
 *
 * - **Its own scope**, as `EditorSaveStatus` has: a 7 GB copy outlives the folder screen that
 *   started it, and the directory watch (SIDE-007) shows the result wherever the user is.
 * - **A `SupervisorJob`, and every failure caught.** The folder's operations used to run on
 *   its ViewModel's plain scope, where one throw — a second Duplicate racing the first —
 *   cancelled it and left the folder deaf until it was opened again.
 * - **One lane.** Two copies at once split the disk and finish no sooner. An operation is
 *   started on [arrivals], one thread, so each reaches the [lane] lock in the order it was
 *   submitted, and the lock hands itself to the longest waiter. Started on the whole IO pool,
 *   they reached it in whatever order their threads ran (a failed test, 2026-12-05).
 *
 * [cancel] stops the running operation and drops the queued ones: the author's choice,
 * 2026-12-05.
 */
object FileOperations {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lane = Mutex()
    private val arrivals = Dispatchers.IO.limitedParallelism(1)
    private val jobs = mutableListOf<Job>()

    var running by mutableStateOf<FileOperationRun?>(null)
        private set

    /** Operations waiting behind [running]. */
    var queued by mutableIntStateOf(0)
        private set

    /** How the last one ended, until the pill settles it. Null for a quiet success. */
    var outcome by mutableStateOf<String?>(null)
        private set

    /** Queues [work]; [after] runs however it ended, cancelled included. */
    fun submit(verb: FileVerb, paths: List<String>, after: () -> Unit, work: suspend ((Long) -> Unit) -> Unit) {
        val job = scope.launch(arrivals, start = CoroutineStart.LAZY) {
            lane.withLock { run(verb, paths, work) }
        }
        synchronized(jobs) { jobs += job }
        // Not a `finally` in the body: a queued one cancelled before it was dispatched never
        // enters its body, and its folder would not refresh.
        job.invokeOnCompletion {
            synchronized(jobs) { jobs -= job }
            recount()
            after()
        }
        recount()
        job.start()
    }

    fun cancel() {
        synchronized(jobs) { jobs.toList() }.forEach { it.cancel() }
    }

    fun settle(shown: String) {
        if (outcome == shown) outcome = null
    }

    /** Off the UI thread and beside the lane: a temp being written refuses to go anyway. */
    fun sweep(dirPath: String) {
        scope.launch { runCatching { sweepOrphanedTemps(File(dirPath)) } }
    }

    private suspend fun run(verb: FileVerb, paths: List<String>, work: suspend ((Long) -> Unit) -> Unit) {
        val total = if (verb == FileVerb.Delete) 0L else paths.sumOf { bytesOf(File(it)) }
        val run = FileOperationRun(verb, subjectOf(paths), total)
        running = run
        recount()
        try {
            work(run::add)
            if (run.copying) outcome = "${verb.done} ${run.subject}"
        } catch (e: CancellationException) {
            if (run.copying) outcome = "${verb.noun.replaceFirstChar(Char::uppercase)} cancelled"
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            outcome = failureLine(verb, run.subject, e)
        } finally {
            running = null
        }
    }

    private fun recount() {
        val waiting = synchronized(jobs) { jobs.size } - if (running != null) 1 else 0
        queued = waiting.coerceAtLeast(0)
    }
}

/** `“Yanni Live the Concert.mkv”`, or `3 items`. */
internal fun subjectOf(paths: List<String>): String =
    paths.singleOrNull()?.let { "“${File(it).name}”" } ?: "${paths.size} items"
