package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfFailure

// Closing, on the scheduler's thread (`PdfScheduler`). A caller's close and an eviction both end
// in `CLOSE`, sent only when nothing for the document is in flight: the worker answers `CLOSE`
// on its reading thread at once, and would otherwise free a document under a request still
// queued for its pool.

/** The caller closed [record]: nothing more is sent for it, and the worker drops it once idle. */
internal fun PdfScheduler.closeRecord(record: PdfRecord) {
    record.isClosed = true
    val queued = queue.filter { it.record === record }
    queue.removeAll(queued.toSet())
    queued.forEach { it.fail(PdfFailure.Closed) }
    failWaiting(record, PdfFailure.Closed)
    settle(record)
}

/** A closed record leaves the worker and the table once nothing for it is in flight. */
internal fun PdfScheduler.settle(record: PdfRecord) {
    if (!record.isClosed || record.inFlight > 0) return
    closeInWorker(record)
    table.remove(record)
}

/** `CLOSE` in the running worker, if [record] is open there; never starts a worker for it. */
internal fun PdfScheduler.closeInWorker(record: PdfRecord) {
    val live = connection
    val wasOpen = live != null && record.openedIn == live.generation
    record.openedIn = NOT_OPEN
    if (!wasOpen || live == null) return
    val tag = ++tags
    send(live, PdfSent.Closing(tag, record), PdfWire.close(tag, record.doc), deadlines.closeMs)
}

internal fun PdfScheduler.failWaiting(record: PdfRecord, failure: PdfFailure) {
    val waiting = record.waiting.toList()
    record.waiting.clear()
    waiting.forEach { it.fail(failure) }
}
