package com.woka.core.pdf.worker

/**
 * The documents handed out and not yet closed. The worker keeps each open document's bytes and, per
 * thread, its render cache (R111-003: +42 MB over one page for the 756-page ISO standard), so the
 * table holds at most `maxOpen` open in the worker and closes the least recently used; it is opened
 * again on its next render, as after a restart. A grid that forgets to close a cover therefore
 * costs a reopen, not the worker's memory. Owned by the scheduler's thread.
 */
internal class PdfDocumentTable(private val maxOpen: Int) {
    private val records = LinkedHashSet<PdfRecord>()

    fun add(record: PdfRecord) {
        records += record
    }

    fun remove(record: PdfRecord) {
        records -= record
    }

    fun all(): List<PdfRecord> = records.toList()

    /** The worker ended: nothing is open in any worker now. */
    fun forgetWorker() {
        records.forEach { record ->
            record.openedIn = NOT_OPEN
            record.isOpening = false
        }
    }

    /**
     * The document to close before one more opens in worker [generation], or `null` while there is
     * room. Only an idle one: closing a document with a request in flight would fail that request.
     */
    fun evictionFor(generation: Int): PdfRecord? {
        val open = records.filter { it.openedIn == generation }
        if (open.size < maxOpen) return null
        return open
            .filter { it.inFlight == 0 && !it.isOpening }
            .minByOrNull { it.lastUsedTick }
    }
}
