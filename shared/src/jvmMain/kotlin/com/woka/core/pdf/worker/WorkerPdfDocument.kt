package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfDocument
import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfImages
import com.woka.core.pdf.PdfLinks
import com.woka.core.pdf.PdfOutline
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPriority
import com.woka.core.pdf.PdfRegion
import com.woka.core.pdf.PdfRender
import com.woka.core.pdf.PdfRestriction
import com.woka.core.pdf.PdfSource
import com.woka.core.pdf.PdfText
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

    override suspend fun text(page: Int, priority: PdfPriority): PdfText {
        if (isClosed.get()) return PdfText.Failed(PdfFailure.Closed)
        if (page !in pages.indices) return PdfText.Failed(PdfFailure.BadRequest)
        val answer = CompletableDeferred<PdfText>()
        return scheduler.run(PdfTextJob(record, priority, scheduler.nextOrder(), page, answer), answer)
    }

    override suspend fun links(page: Int, priority: PdfPriority): PdfLinks {
        if (isClosed.get()) return PdfLinks.Failed(PdfFailure.Closed)
        if (page !in pages.indices) return PdfLinks.Failed(PdfFailure.BadRequest)
        val answer = CompletableDeferred<PdfLinks>()
        return scheduler.run(PdfLinksJob(record, priority, scheduler.nextOrder(), page, answer), answer)
    }

    override suspend fun outline(priority: PdfPriority): PdfOutline {
        if (isClosed.get()) return PdfOutline.Failed(PdfFailure.Closed)
        val answer = CompletableDeferred<PdfOutline>()
        return scheduler.run(PdfOutlineJob(record, priority, scheduler.nextOrder(), answer), answer)
    }

    override suspend fun images(page: Int, priority: PdfPriority): PdfImages {
        if (isClosed.get()) return PdfImages.Failed(PdfFailure.Closed)
        if (page !in pages.indices) return PdfImages.Failed(PdfFailure.BadRequest)
        val answer = CompletableDeferred<PdfImages>()
        return scheduler.run(PdfImagesJob(record, priority, scheduler.nextOrder(), page, answer), answer)
    }

    override fun close() {
        if (isClosed.compareAndSet(false, true)) scheduler.closeDocument(record)
    }
}
