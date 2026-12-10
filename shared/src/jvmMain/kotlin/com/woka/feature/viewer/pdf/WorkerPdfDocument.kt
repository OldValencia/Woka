package com.woka.feature.viewer.pdf

import java.io.File

/** The most pixels one render asks for: the worker's own bound (`natives/pdf/README.md`). */
private const val MAX_PIXELS = 4096 * 4096

/**
 * A document held open by [engine]'s worker under the number [doc]. [openedIn] is the worker it
 * was opened in: after a restart the engine opens it again before drawing, so a holder never sees
 * the worker die, only the one request that was lost with it.
 */
internal class WorkerPdfDocument(
    private val engine: WorkerPdfEngine,
    val doc: Int,
    val file: File,
    val password: String?,
    val key: PdfFileKey,
    override val pages: List<PdfPageSize>,
    var openedIn: Int
) : PdfDocument {

    private var closed = false

    override fun render(page: Int, scale: Float, left: Float, top: Float, width: Int, height: Int): PdfRender {
        if (closed || page !in pages.indices || width <= 0 || height <= 0 || width.toLong() * height > MAX_PIXELS) {
            return PdfRender.Failed(PdfFailure.BadRequest)
        }
        return engine.withDocument(this, lost = { PdfRender.Failed(it) }) {
            val exchange = engine.exchange(key) { tag ->
                PdfWire.render(tag, doc, page, scale, left, top, width, height)
            }
            when (exchange) {
                is PdfExchange.Lost -> PdfRender.Failed(exchange.failure)
                is PdfExchange.Replied -> drawn(exchange.reply, width, height)
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        engine.closeInWorker(this)
    }

    private fun drawn(reply: PdfReply, width: Int, height: Int): PdfRender {
        if (reply.status == PdfWire.OK) {
            // Anything but the asked size is the two sides out of step, not a picture to show.
            if (reply.body.size != width * height * 4) return PdfRender.Failed(PdfFailure.BadRequest)
            return PdfRender.Drawn(pdfBitmap(reply.body, width, height))
        }
        // A panic closed it inside the worker: the next render opens it again.
        if (reply.status == PdfWire.PANIC) openedIn = -1
        return PdfRender.Failed(failureOf(reply.status))
    }
}
