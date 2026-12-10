package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfEngine
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfPriority
import com.woka.core.pdf.PdfSource
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.atomic.AtomicInteger

/**
 * [PdfEngine] over the `woka_pdf` worker (R111-122). It only turns a call into a job: the queue,
 * the worker and every failure belong to [scheduler], whose thread is the one owner of that state.
 */
internal class WorkerPdfEngine(private val scheduler: PdfScheduler) : PdfEngine {
    private val docs = AtomicInteger()

    override suspend fun open(source: PdfSource, password: String?, priority: PdfPriority): PdfOpen {
        val file = when (source) {
            is PdfSource.OnDisk -> source.file
        }
        val record = PdfRecord(docs.incrementAndGet(), file, password, PdfFileKey.of(file))
        val answer = CompletableDeferred<PdfOpen>()
        val job = PdfJob.Open(record, priority, scheduler.nextOrder(), answer)
        return scheduler.run(job, answer)
    }

    override fun close() {
        scheduler.close()
    }
}
