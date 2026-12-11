package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPriority
import com.woka.core.pdf.PdfRegion
import com.woka.core.pdf.PdfRender
import com.woka.core.pdf.PdfText
import kotlinx.coroutines.CompletableDeferred
import java.io.File

/** A file as it is on disk now: an edit gives it a new key, a clean record and a fresh chance. */
internal data class PdfFileKey(val path: String, val length: Long, val modified: Long) {
    companion object {
        fun of(file: File) = PdfFileKey(file.absolutePath, file.length(), file.lastModified())
    }
}

/**
 * How long each request may take before its worker is ended (R111-122). hayro draws a page in
 * milliseconds (R111-003), so 20 s is a stuck page, not a slow one. `OPEN` reads the whole file
 * first, so it gets more time per megabyte: a large scan on a network share is slow, not stuck,
 * and a fixed 20 s used to count it against the file (the review, 2026-12-10).
 */
internal data class PdfDeadlines(
    val helloMs: Long = 5_000,
    val openMs: Long = 20_000,
    val openPerMegabyteMs: Long = 200,
    val renderMs: Long = 20_000,
    val closeMs: Long = 5_000
) {
    fun open(file: File): Long = openMs + file.length() / (1 shl 20) * openPerMegabyteMs
}

/** A record not open in any running worker. */
internal const val NOT_OPEN = 0

/**
 * One document the engine handed out, under the worker's number [doc]. Mutable, and owned by the
 * scheduler's thread alone (`engine.md`, Threading: one owner per resource); no other thread
 * touches it after it is queued.
 */
internal class PdfRecord(val doc: Int, val file: File, val password: String?, val key: PdfFileKey) {
    var pages: List<PdfPageSize> = emptyList()

    /** The generation of the worker that holds it open, or [NOT_OPEN]. */
    var openedIn = NOT_OPEN
    var isOpening = false
    var isClosed = false
    var isChanged = false
    var inFlight = 0
    var lastUsedTick = 0L

    /** Renders and text reads waiting for this document to be opened again in the running worker. */
    val waiting = ArrayList<PdfJob.OnPage>()
}

/** A request from a caller, queued by [priority], then by [order] of arrival. */
internal sealed class PdfJob(val record: PdfRecord, val priority: PdfPriority, val order: Long) {
    /** Sends lost to a death that was not this request's fault; bounded by `MAX_ATTEMPTS`. */
    var attempts = 0
    var isCancelled = false

    abstract fun fail(failure: PdfFailure)

    class Open(
        record: PdfRecord,
        priority: PdfPriority,
        order: Long,
        val answer: CompletableDeferred<PdfOpen>
    ) : PdfJob(record, priority, order) {
        override fun fail(failure: PdfFailure) {
            answer.complete(PdfOpen.Failed(failure))
        }
    }

    /**
     * A request about one page of an open document, sent once it is open in the running worker:
     * a region drawn, or the page's text (R111-103). Each says its frame and reads its own reply.
     */
    sealed class OnPage(record: PdfRecord, priority: PdfPriority, order: Long) : PdfJob(record, priority, order) {
        abstract val carriesPixels: Boolean

        abstract fun frame(tag: Int): ByteArray

        /** Answers the caller from an `OK` [reply]; `false` when the reply is not what was asked. */
        abstract fun complete(reply: PdfReply): Boolean
    }

    class Render(
        record: PdfRecord,
        priority: PdfPriority,
        order: Long,
        val region: PdfRegion,
        val answer: CompletableDeferred<PdfRender>
    ) : OnPage(record, priority, order) {
        override val carriesPixels = true

        override fun frame(tag: Int): ByteArray = PdfWire.render(tag, record.doc, region)

        override fun complete(reply: PdfReply): Boolean {
            val pixels = reply.pixels(region) ?: return false
            answer.complete(PdfRender.Drawn(pixels))
            return true
        }

        override fun fail(failure: PdfFailure) {
            answer.complete(PdfRender.Failed(failure))
        }
    }

    class Text(
        record: PdfRecord,
        priority: PdfPriority,
        order: Long,
        val page: Int,
        val answer: CompletableDeferred<PdfText>
    ) : OnPage(record, priority, order) {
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
}
