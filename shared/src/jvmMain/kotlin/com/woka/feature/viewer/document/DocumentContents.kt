package com.woka.feature.viewer.document

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfOutline
import com.woka.core.pdf.PdfOutlineEntry
import com.woka.core.pdf.PdfPriority
import java.io.File

/**
 * One open PDF's outline for Contents (R111-131), read through [read] the first time the panel
 * opens and kept while the file is shown. [entries] is null until it is read, and empty for a
 * document without an outline or one whose outline cannot be read. What is [unfolded] stays while
 * the file is shown (the author, 2026-12-12); [focus] is the row with the keyboard, null without it.
 */
@Stable
class DocumentContents(private val read: suspend () -> List<PdfOutlineEntry>?) {
    var entries by mutableStateOf<List<PdfOutlineEntry>?>(null)
        private set
    var unfolded by mutableStateOf(emptySet<Int>())
        private set
    var focus by mutableStateOf<Int?>(null)

    /** The entry a jump went to, marked over the page in view's while its page is on screen (1.1.2). */
    private var picked by mutableStateOf<PickedEntry?>(null)

    suspend fun load() {
        if (entries == null) entries = read().orEmpty()
    }

    /**
     * The panel opens on page [page]: its entry's branch unfolded, the keyboard on its row, or on the
     * first row before the first entry's page.
     */
    fun opened(page: Int) {
        val all = entries ?: return
        val current = markedEntry(page)
        if (current != null) unfolded = unfolded + all.branchOf(current)
        val rows = all.shownRows(unfolded)
        focus = all.shownCurrent(current, rows) ?: rows.firstOrNull()
    }

    /**
     * The entry marked for page [page] in view: the one a jump went to while it is [picked], or the
     * last whose page is at most [page].
     */
    fun markedEntry(page: Int): Int? = picked?.index ?: entries?.let { currentEntry(it, page) }

    /**
     * A jump (a Contents entry, a link) to [place]: the first entry that points exactly there is
     * marked, though the page in view, the first of its row, may hold an earlier one.
     */
    fun jumped(place: PdfLinkTarget.Place) {
        val index = entries?.indexOfFirst { it.place == place }?.takeIf { it >= 0 }
        picked = index?.let { PickedEntry(it, place.page, seen = false) }
    }

    /** The pages on screen are [pages]: the picked entry stays marked until its page leaves them. */
    fun shown(pages: IntRange) {
        val entry = picked ?: return
        val on = entry.page in pages
        if (on && !entry.seen) picked = entry.copy(seen = true)
        if (!on && entry.seen) picked = null
    }

    /** The chevron of [index]: folds or unfolds it, and the keyboard goes to its row. */
    fun toggle(index: Int) {
        unfolded = if (index in unfolded) unfolded - index else unfolded + index
        focus = index
    }

    /** A key from the row with the keyboard; false when no row has it. */
    internal fun step(key: TreeKey): Boolean {
        val all = entries ?: return false
        val from = focus ?: return false
        val next = all.step(from, unfolded, key)
        unfolded = next.unfolded
        focus = next.focus
        return true
    }
}

/**
 * The entry for page [page]: the last, in outline order, whose page is at most [page], as the
 * mockup's `renderContents` picks it; null before the first entry's page.
 */
fun currentEntry(entries: List<PdfOutlineEntry>, page: Int): Int? =
    entries.indices.lastOrNull { index -> entries[index].place?.let { it.page <= page } == true }

/** [file]'s outline at `Visible`, opened again once if the cache closed it in between; null unread. */
internal suspend fun readOutline(documents: PdfDocumentCache, file: File): List<PdfOutlineEntry>? {
    val read = suspend {
        (documents.open(file, PdfPriority.Visible) as? PdfOpen.Opened)?.document?.outline(PdfPriority.Visible)
    }
    val first = read()
    val answer = if (first is PdfOutline.Failed && first.reason == PdfFailure.Closed) read() else first
    return (answer as? PdfOutline.Read)?.entries
}

/** An entry a jump went to, on [page]; [seen] once its page has been on screen. */
private data class PickedEntry(val index: Int, val page: Int, val seen: Boolean)
