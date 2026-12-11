package com.woka.core.pdf.worker

import java.util.concurrent.ScheduledFuture

/**
 * A request in the worker, awaiting its reply. [isSolo] marks one sent alone to find out whether
 * its file is the one that ends the worker; [isTimedOut] is set by its deadline, on the same
 * thread as its reply, so the two cannot both win.
 */
internal sealed class PdfSent(val tag: Int, val record: PdfRecord?, val isSolo: Boolean) {
    var deadline: ScheduledFuture<*>? = null
    var isTimedOut = false

    class Hello(tag: Int) : PdfSent(tag, null, false)
    class Opening(tag: Int, val job: PdfJob.Open, isSolo: Boolean) : PdfSent(tag, job.record, isSolo)
    class Reopening(tag: Int, record: PdfRecord, isSolo: Boolean) : PdfSent(tag, record, isSolo)
    class Drawing(tag: Int, val job: PdfJob.OnPage, isSolo: Boolean) : PdfSent(tag, job.record, isSolo)
    class Closing(tag: Int, record: PdfRecord) : PdfSent(tag, record, false)
}
