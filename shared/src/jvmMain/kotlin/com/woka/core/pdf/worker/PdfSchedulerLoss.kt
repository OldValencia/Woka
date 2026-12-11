package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfFailure

// Deaths, on the scheduler's thread (`PdfScheduler`). The worker ended — it crashed, a deadline
// killed it, or it closed its pipe — and every request in it is lost. Each one is judged by
// `PdfBlame`'s rule, then failed or queued again; the next request starts a new worker.

/** What a lost request's file is held to have done. */
private enum class PdfVerdict {
    /** It hung, or the worker died with it alone inside: its file is blamed and it fails. */
    Guilty,

    /** One of several in flight when the worker died with no hang: sent again, alone. */
    Suspect,

    /** Another request hung: this one only shared the worker, and is sent again as it was. */
    Innocent
}

internal fun PdfScheduler.lose() {
    connection = null
    threads = 0
    table.forgetWorker()
    if (isClosed.get()) return
    val lost = sent.values.toList()
    sent.clear()
    lost.forEach { entry ->
        entry.deadline?.cancel(false)
        entry.record?.let { it.inFlight-- }
    }
    val hung = lost.any { it.isTimedOut }
    val bearing = lost.filter { it.record != null && it !is PdfSent.Closing }
    lost.forEach { entry ->
        val verdict = when {
            entry.isTimedOut -> PdfVerdict.Guilty
            hung -> PdfVerdict.Innocent
            bearing.size == 1 || entry.isSolo -> PdfVerdict.Guilty
            else -> PdfVerdict.Suspect
        }
        judge(entry, verdict)
    }
    lost.mapNotNull { it.record }.distinct().forEach { settle(it) }
    pump()
}

private fun PdfScheduler.judge(entry: PdfSent, verdict: PdfVerdict) {
    val record = entry.record
    if (entry is PdfSent.Hello) {
        // Dead before it said which protocol it speaks: nothing queued can be sent to it.
        failQueued(PdfFailure.Unavailable)
        return
    }
    if (record == null || entry is PdfSent.Closing) return
    val isDrawing = entry is PdfSent.Drawing
    when (verdict) {
        PdfVerdict.Guilty -> blame.blame(record.key, isDrawing)
        PdfVerdict.Suspect -> blame.suspect(record.key, isDrawing)
        PdfVerdict.Innocent -> Unit
    }
    val failure = if (entry.isTimedOut) PdfFailure.TimedOut else PdfFailure.WorkerDied
    when (entry) {
        is PdfSent.Opening -> settleJob(entry.job, verdict, failure)
        is PdfSent.Drawing -> settleJob(entry.job, verdict, failure)
        is PdfSent.Reopening -> {
            val waiting = record.waiting.toList()
            record.waiting.clear()
            waiting.forEach { settleJob(it, verdict, failure) }
        }
        else -> Unit
    }
}

private fun PdfScheduler.settleJob(job: PdfJob, verdict: PdfVerdict, failure: PdfFailure) {
    if (verdict == PdfVerdict.Guilty) {
        job.fail(failure)
    } else {
        requeue(job)
    }
}

/**
 * Back to the queue with its own priority and order. A request that keeps being lost to other
 * files' deaths still ends: past `MAX_ATTEMPTS` it fails as `WorkerDied`.
 */
private fun PdfScheduler.requeue(job: PdfJob) {
    if (job.isCancelled) return
    job.attempts++
    if (job.attempts > MAX_ATTEMPTS) {
        job.fail(PdfFailure.WorkerDied)
        return
    }
    queue += job
}

/** Fails every queued request: no worker can be started for them. */
internal fun PdfScheduler.failQueued(failure: PdfFailure) {
    val queued = queue.toList()
    queue.clear()
    queued.forEach { it.fail(failure) }
}

/** The engine closed: every request queued, in flight or waiting for a reopen ends with [failure]. */
internal fun PdfScheduler.failEverything(failure: PdfFailure) {
    connection = null
    threads = 0
    failQueued(failure)
    val lost = sent.values.toList()
    sent.clear()
    lost.forEach { entry ->
        entry.deadline?.cancel(false)
        when (entry) {
            is PdfSent.Opening -> entry.job.fail(failure)
            is PdfSent.Drawing -> entry.job.fail(failure)
            else -> Unit
        }
    }
    table.all().forEach { failWaiting(it, failure) }
}
