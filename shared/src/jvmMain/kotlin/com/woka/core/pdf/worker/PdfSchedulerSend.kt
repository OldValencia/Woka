package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfFailure
import java.util.concurrent.TimeUnit

// Sending, on the scheduler's thread (`PdfScheduler`): the window, the order, the reopen and the
// least recently used close. Nothing here waits for a reply; replies arrive as events.

/**
 * Sends from the head of the queue while the worker has a free thread. A suspect's request goes
 * alone: it waits for the worker to empty, and nothing is sent beside it (`PdfBlame`).
 */
internal fun PdfScheduler.pump() {
    if (isClosed.get() || queue.isEmpty()) return
    val live = connection ?: start() ?: return
    if (threads == 0) return
    while (sent.values.count { it !is PdfSent.Closing } < threads) {
        val job = queue.peek() ?: return
        val solo = blame.isSuspect(job.record.key)
        if (solo && sent.isNotEmpty()) return
        if (sent.values.any { it.isSolo }) return
        queue.poll()
        dispatch(live, job, solo)
    }
}

/** A worker for the queue, which answers `HELLO` before anything else is sent to it. */
private fun PdfScheduler.start(): PdfConnection? {
    val command = try {
        command()
    } catch (missing: IllegalStateException) {
        null
    }
    val launched = command
        ?.takeUnless { refusesToStart }
        ?.let { PdfConnection.start(generation + 1, it, log.next(), this) }
    if (launched == null) {
        failQueued(PdfFailure.Unavailable)
        return null
    }
    generation = launched.generation
    connection = launched
    threads = 0
    val tag = ++tags
    send(launched, PdfSent.Hello(tag), PdfWire.hello(tag), deadlines.helloMs)
    return launched
}

private fun PdfScheduler.dispatch(live: PdfConnection, job: PdfJob, solo: Boolean) {
    val record = job.record
    if (job.isCancelled) return
    val refusal = when {
        record.isClosed -> PdfFailure.Closed
        record.isChanged -> PdfFailure.Changed
        blame.isDisabled(record.key) -> PdfFailure.Disabled
        else -> null
    }
    if (refusal != null) {
        job.fail(refusal)
        return
    }
    when (job) {
        is PdfJob.Open -> sendOpen(live, PdfSent.Opening(++tags, job, solo))
        is PdfJob.Render -> if (record.openedIn == live.generation) {
            val tag = ++tags
            val frame = PdfWire.render(tag, record.doc, job.region)
            send(live, PdfSent.Drawing(tag, job, solo), frame, deadlines.renderMs, carriesPixels = true)
        } else {
            reopen(live, job, solo)
        }
    }
}

/**
 * Opens [job]'s document again in the running worker — after a restart, a panic or an eviction —
 * and parks the render until it is. A file that is no longer the one opened answers `Changed`
 * rather than being drawn with the old document's layout (the review's bug 15).
 */
private fun PdfScheduler.reopen(live: PdfConnection, job: PdfJob.Render, solo: Boolean) {
    val record = job.record
    record.waiting += job
    if (record.isOpening) return
    if (PdfFileKey.of(record.file) != record.key) {
        record.isChanged = true
        failWaiting(record, PdfFailure.Changed)
        return
    }
    record.isOpening = true
    sendOpen(live, PdfSent.Reopening(++tags, record, solo))
}

private fun PdfScheduler.sendOpen(live: PdfConnection, entry: PdfSent) {
    val record = entry.record ?: return
    table.evictionFor(live.generation)?.let { closeInWorker(it) }
    val frame = PdfWire.open(entry.tag, record.doc, record.file.absolutePath, record.password)
    if (frame == null) {
        // A path too long for one request: the worker would end on it, so it is never sent.
        record.isOpening = false
        if (entry is PdfSent.Opening) entry.job.fail(PdfFailure.BadRequest)
        failWaiting(record, PdfFailure.BadRequest)
        return
    }
    send(live, entry, frame, deadlines.open(record.file))
}

internal fun PdfScheduler.send(
    live: PdfConnection,
    entry: PdfSent,
    frame: ByteArray,
    deadlineMs: Long,
    carriesPixels: Boolean = false
) {
    sent[entry.tag] = entry
    entry.record?.let { record ->
        record.inFlight++
        record.lastUsedTick = ++ticks
    }
    entry.deadline = thread.schedule({ expire(live, entry.tag) }, deadlineMs, TimeUnit.MILLISECONDS)
    live.send(entry.tag, frame, carriesPixels)
}

/** Past its deadline the request is stuck: the worker is ended, and `lose` blames this request. */
private fun PdfScheduler.expire(live: PdfConnection, tag: Int) {
    if (live !== connection || live.isEnding) return
    val entry = sent[tag] ?: return
    entry.isTimedOut = true
    live.kill()
}
