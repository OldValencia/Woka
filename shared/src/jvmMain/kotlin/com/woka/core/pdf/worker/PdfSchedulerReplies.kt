package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfRender

// Replies, on the scheduler's thread (`PdfScheduler`). A reply removes its request from `sent`
// first, so a deadline that fires after it finds nothing to end.

internal fun PdfScheduler.receive(reply: PdfReply) {
    val entry = sent.remove(reply.tag) ?: return
    entry.deadline?.cancel(false)
    entry.record?.let { it.inFlight-- }
    when (entry) {
        is PdfSent.Hello -> greet(reply)
        is PdfSent.Opening -> opened(entry, reply)
        is PdfSent.Reopening -> reopened(entry, reply)
        is PdfSent.Drawing -> drawn(entry, reply)
        is PdfSent.Closing -> Unit
    }
    entry.record?.let { settle(it) }
    pump()
}

/**
 * A worker that answers another protocol, or no thread count, is not one this client can drive,
 * and a new start would find the same program: nothing is started again this session.
 */
private fun PdfScheduler.greet(reply: PdfReply) {
    val hello = PdfReplies.hello(reply.body)
    if (reply.status == PdfWire.OK && hello != null && hello.protocol == PdfWire.PROTOCOL && hello.threads > 0) {
        threads = hello.threads
        return
    }
    refusesToStart = true
    connection?.kill()
    failQueued(PdfFailure.Unavailable)
}

private fun PdfScheduler.opened(entry: PdfSent.Opening, reply: PdfReply) {
    val job = entry.job
    val record = job.record
    when (reply.status) {
        PdfWire.OK -> {
            record.openedIn = generation
            table.add(record)
            val opened = PdfReplies.opened(reply.body)
            if (opened == null) {
                // Open in the worker but unusable: `settle` closes it there.
                record.isClosed = true
                job.fail(PdfFailure.EngineFailed)
                return
            }
            record.pages = opened.pages
            if (entry.isSolo) blame.acquit(record.key, isDrawing = false)
            if (job.isCancelled) {
                // Nobody holds it: the caller gave up after it was sent.
                record.isClosed = true
            } else {
                job.answer.complete(PdfOpen.Opened(WorkerPdfDocument(this, record, opened.pages, opened.restrictions)))
            }
        }
        PdfWire.PASSWORD -> job.answer.complete(PdfOpen.NeedsPassword)
        else -> job.fail(failureOf(reply.status))
    }
}

/**
 * The document is open in the running worker again; its renders go back to the queue with their
 * own priority and order. Another page count or size, or a password no longer right, means the
 * file is not the one opened.
 */
private fun PdfScheduler.reopened(entry: PdfSent.Reopening, reply: PdfReply) {
    val record = entry.record ?: return
    record.isOpening = false
    if (reply.status != PdfWire.OK) {
        val failure = if (reply.status == PdfWire.PASSWORD) PdfFailure.Changed else failureOf(reply.status)
        failWaiting(record, failure)
        return
    }
    record.openedIn = generation
    val pages = PdfReplies.opened(reply.body)?.pages
    if (pages == null) {
        failWaiting(record, PdfFailure.EngineFailed)
        return
    }
    if (entry.isSolo) blame.acquit(record.key, isDrawing = false)
    if (pages != record.pages) {
        record.isChanged = true
        failWaiting(record, PdfFailure.Changed)
        return
    }
    val waiting = record.waiting.toList()
    record.waiting.clear()
    queue.addAll(waiting.filterNot { it.isCancelled })
}

private fun PdfScheduler.drawn(entry: PdfSent.Drawing, reply: PdfReply) {
    val job = entry.job
    if (reply.status != PdfWire.OK) {
        job.fail(failureOf(reply.status))
        return
    }
    if (entry.isSolo) blame.acquit(job.record.key, isDrawing = true)
    // Anything but the format and size asked for is the two sides out of step, not a picture.
    val pixels = reply.pixels(job.region)
    if (pixels == null) {
        job.fail(PdfFailure.EngineFailed)
        return
    }
    job.answer.complete(PdfRender.Drawn(pixels))
}

/** A worker status that is not `OK`, as the value a caller sees. */
internal fun failureOf(status: Int): PdfFailure = when (status) {
    PdfWire.INVALID -> PdfFailure.Unreadable
    PdfWire.IO -> PdfFailure.Missing
    PdfWire.PANIC -> PdfFailure.EngineFailed
    else -> PdfFailure.BadRequest
}
