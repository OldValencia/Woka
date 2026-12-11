package com.woka.feature.viewer.document

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfOutline
import com.woka.core.pdf.PdfOutlineEntry
import com.woka.core.pdf.PdfPriority
import java.io.File

/**
 * One open PDF's outline for Contents (R111-131), read through [read] the first time the panel
 * opens and kept while the file is shown. [entries] is null until it is read, and empty for a
 * document without an outline or one whose outline cannot be read.
 */
@Stable
class DocumentContents(private val read: suspend () -> List<PdfOutlineEntry>?) {
    var entries by mutableStateOf<List<PdfOutlineEntry>?>(null)
        private set

    suspend fun load() {
        if (entries == null) entries = read().orEmpty()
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
