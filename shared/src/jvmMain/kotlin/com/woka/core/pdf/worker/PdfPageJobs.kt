package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfImages
import com.woka.core.pdf.PdfLinks
import com.woka.core.pdf.PdfOutline
import com.woka.core.pdf.PdfPriority
import com.woka.core.pdf.PdfText
import kotlinx.coroutines.CompletableDeferred

/** Page [page]'s text (R111-103), read by the worker's `TEXT`. */
internal class PdfTextJob(
    record: PdfRecord,
    priority: PdfPriority,
    order: Long,
    val page: Int,
    val answer: CompletableDeferred<PdfText>
) : PdfJob.OnPage(record, priority, order) {
    override val carriesPixels = false

    override fun frame(tag: Int): ByteArray = PdfWire.text(tag, record.doc, page)

    override fun complete(reply: PdfReply): Boolean {
        val text = PdfReplies.text(reply.body) ?: return false
        answer.complete(PdfText.Read(text))
        return true
    }

    override fun fail(failure: PdfFailure) {
        answer.complete(PdfText.Failed(failure))
    }
}

/** Page [page]'s links (R111-130), read by the worker's `LINKS`. */
internal class PdfLinksJob(
    record: PdfRecord,
    priority: PdfPriority,
    order: Long,
    val page: Int,
    val answer: CompletableDeferred<PdfLinks>
) : PdfJob.OnPage(record, priority, order) {
    override val carriesPixels = false

    override fun frame(tag: Int): ByteArray = PdfWire.links(tag, record.doc, page)

    override fun complete(reply: PdfReply): Boolean {
        val links = PdfReplies.links(reply.body) ?: return false
        answer.complete(PdfLinks.Read(links))
        return true
    }

    override fun fail(failure: PdfFailure) {
        answer.complete(PdfLinks.Failed(failure))
    }
}

/**
 * The document's outline (R111-131), read by the worker's `OUTLINE`. Not about one page, but sent
 * as a page's request is: once the document is open in the running worker.
 */
internal class PdfOutlineJob(
    record: PdfRecord,
    priority: PdfPriority,
    order: Long,
    val answer: CompletableDeferred<PdfOutline>
) : PdfJob.OnPage(record, priority, order) {
    override val carriesPixels = false

    override fun frame(tag: Int): ByteArray = PdfWire.outline(tag, record.doc)

    override fun complete(reply: PdfReply): Boolean {
        val entries = PdfReplies.outline(reply.body) ?: return false
        answer.complete(PdfOutline.Read(entries))
        return true
    }

    override fun fail(failure: PdfFailure) {
        answer.complete(PdfOutline.Failed(failure))
    }
}

/** Where page [page] draws its pictures (R111-132), read by the worker's `IMAGES`. */
internal class PdfImagesJob(
    record: PdfRecord,
    priority: PdfPriority,
    order: Long,
    val page: Int,
    val answer: CompletableDeferred<PdfImages>
) : PdfJob.OnPage(record, priority, order) {
    override val carriesPixels = false

    override fun frame(tag: Int): ByteArray = PdfWire.images(tag, record.doc, page)

    override fun complete(reply: PdfReply): Boolean {
        val pictures = PdfReplies.images(reply.body) ?: return false
        answer.complete(PdfImages.Read(pictures))
        return true
    }

    override fun fail(failure: PdfFailure) {
        answer.complete(PdfImages.Failed(failure))
    }
}
