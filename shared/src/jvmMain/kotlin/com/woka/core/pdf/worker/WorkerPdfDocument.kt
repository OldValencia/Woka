package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfDocument
import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPriority
import com.woka.core.pdf.PdfRegion
import com.woka.core.pdf.PdfRender
import com.woka.core.pdf.PdfRestriction
import com.woka.core.pdf.PdfSource
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.atomic.AtomicBoolean

/**
 * A document open through [WorkerPdfEngine]. A request the worker would refuse — a page it does not
 * have, a region outside the bounds (`PdfWire.fits`) — is answered here, before it is queued, so
 * a bad caller costs nothing in the worker. [record] itself is touched by the scheduler's thread
 * only; [pages] is a copy made when the document opened.
 */
internal class WorkerPdfDocument(
    private val scheduler: PdfScheduler,
    private val record: PdfRecord,
    override val pages: List<PdfPageSize>,
    override val restrictions: Set<PdfRestriction>
) : PdfDocument {
    private val isClosed = AtomicBoolean(false)

    override val source: PdfSource = PdfSource.OnDisk(record.file)

    override suspend fun render(region: PdfRegion, priority: PdfPriority): PdfRender {
        if (isClosed.get()) return PdfRender.Failed(PdfFailure.Closed)
        if (region.page !in pages.indices || !PdfWire.fits(region)) return PdfRender.Failed(PdfFailure.BadRequest)
        val answer = CompletableDeferred<PdfRender>()
        val job = PdfJob.Render(record, priority, scheduler.nextOrder(), region, answer)
        return scheduler.run(job, answer)
    }

    override fun close() {
        if (isClosed.compareAndSet(false, true)) scheduler.closeDocument(record)
    }
}
