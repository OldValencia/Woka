package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import java.util.PriorityQueue
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Documents open in the worker at once before the least recently used is closed (R111-122). */
internal const val MAX_OPEN_DOCUMENTS = 8

/** Sends of one request lost to deaths that were not its fault, before it fails as `WorkerDied`. */
internal const val MAX_ATTEMPTS = 2

/**
 * The single owner of everything about the worker (R111-122): the queue, the requests in flight,
 * the open documents, the blame and the running connection. Every event — a request, a reply, a
 * deadline, a death, a close — runs on [thread], one after another, so no state here is ever seen
 * by two threads and a reply cannot race its own deadline (the review's bug 11). The first cut held
 * one lock across each request and its reply; this sends as many requests as the worker has
 * threads, most urgent first, and blocks nobody.
 *
 * The work is split by event: sending (`PdfSchedulerSend.kt`), replies (`PdfSchedulerReplies.kt`)
 * and deaths (`PdfSchedulerLoss.kt`). Their state is `internal` for that split, and confined to
 * [thread] all the same.
 */
internal class PdfScheduler(
    internal val command: () -> List<String>,
    internal val log: PdfWorkerLog,
    internal val deadlines: PdfDeadlines = PdfDeadlines(),
    maxOpen: Int = MAX_OPEN_DOCUMENTS
) : PdfEvents {

    internal val thread: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "Woka-PdfScheduler").apply { isDaemon = true }
    }
    internal val queue = PriorityQueue(compareBy<PdfJob>({ it.priority.ordinal }, { it.order }))
    internal val sent = HashMap<Int, PdfSent>()
    internal val table = PdfDocumentTable(maxOpen)
    internal val blame = PdfBlame()

    /** Volatile for [close] alone, which kills the worker from the caller's thread. */
    @Volatile
    internal var connection: PdfConnection? = null

    /** The running worker's threads; 0 until it has answered `HELLO`. */
    internal var threads = 0
    internal var generation = 0
    internal var tags = 0
    internal var ticks = 0L

    /** Set when a worker answered with another protocol: it will not change, so none is started again. */
    internal var refusesToStart = false

    internal val isClosed = AtomicBoolean(false)
    private val orders = AtomicLong()

    fun nextOrder(): Long = orders.incrementAndGet()

    /** Queues [job] and waits for [answer]; a cancelled caller withdraws a job not yet sent. */
    suspend fun <T> run(job: PdfJob, answer: CompletableDeferred<T>): T {
        submit(job)
        try {
            return answer.await()
        } catch (cancelled: CancellationException) {
            post { withdraw(job) }
            throw cancelled
        }
    }

    fun closeDocument(record: PdfRecord) {
        post { closeRecord(record) }
    }

    /**
     * Ends the worker at once, from the caller's thread, before anything else: a request stuck in
     * the worker would otherwise hold Woka's exit for its whole deadline (the review's bug 14).
     */
    fun close() {
        if (!isClosed.compareAndSet(false, true)) return
        connection?.kill()
        post {
            failEverything(PdfFailure.Closed)
            thread.shutdownNow()
        }
    }

    override fun onReply(from: PdfConnection, reply: PdfReply) {
        post { if (from === connection) receive(reply) }
    }

    override fun onEnded(from: PdfConnection) {
        post { if (from === connection) lose() }
    }

    private fun submit(job: PdfJob) {
        val accepted = post {
            if (isClosed.get()) {
                job.fail(PdfFailure.Closed)
            } else {
                queue += job
                pump()
            }
        }
        if (!accepted) job.fail(PdfFailure.Closed)
    }

    private fun withdraw(job: PdfJob) {
        job.isCancelled = true
        queue -= job
        if (job is PdfJob.Render) job.record.waiting.remove(job)
    }

    /** `false` once the scheduler has shut down: the caller answers for the event itself. */
    private fun post(event: () -> Unit): Boolean = try {
        thread.execute(event)
        true
    } catch (shutDown: RejectedExecutionException) {
        false
    }
}
