package com.woka.core.pdf.worker

/** Deaths of the worker caused by one file, after which it is not tried again this session. */
private const val DEATHS_TO_DISABLE = 2

/**
 * Which file ends the worker. With several requests in flight a death names no culprit, so blaming
 * all of them would disable innocent files that were only drawn at the wrong moment. Instead each
 * of them becomes a **suspect**: its requests are sent alone until one succeeds, and a death while
 * it is alone is its own. A request that hung, or that was alone in the worker when it died, is
 * blamed at once. Owned by the scheduler's thread.
 *
 * Keyed by `PdfFileKey`, so an edit of the file starts it with a clean record.
 */
internal class PdfBlame {
    private val deaths = HashMap<PdfFileKey, Int>()

    /** Each suspect, and whether it was lost while drawing rather than opening. */
    private val suspects = HashMap<PdfFileKey, Boolean>()

    fun isDisabled(key: PdfFileKey): Boolean = (deaths[key] ?: 0) >= DEATHS_TO_DISABLE

    /** Whether requests for [key] go to the worker alone. */
    fun isSuspect(key: PdfFileKey): Boolean = key in suspects

    /** [key]'s file ended the worker; it stays a suspect, so its next try is alone too. */
    fun blame(key: PdfFileKey, isDrawing: Boolean) {
        deaths[key] = (deaths[key] ?: 0) + 1
        suspect(key, isDrawing)
    }

    /** A suspect lost while drawing stays one until a drawing succeeds, whatever opens meanwhile. */
    fun suspect(key: PdfFileKey, isDrawing: Boolean) {
        suspects[key] = isDrawing || suspects[key] == true
    }

    /**
     * A request for [key] succeeded alone. An open clears only a suspect lost while opening: a file
     * that ends the worker when drawn opens fine, and its reopen must not set it loose beside the
     * others. Its deaths stay counted.
     */
    fun acquit(key: PdfFileKey, isDrawing: Boolean) {
        if (isDrawing || suspects[key] == false) suspects -= key
    }
}
