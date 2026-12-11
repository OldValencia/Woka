package com.woka.feature.viewer.document

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.woka.feature.viewer.shell.MediaViewerState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.io.File

/** One match: its page, and a rectangle per line it spans, in the page's points. */
data class FindHit(val page: Int, val rects: List<PageRect>)

/** How long the query holds still before it is searched. */
private const val TYPING_MS = 150L

/** How many pages are read at once: about what the worker's pool draws in parallel. */
private const val READ_AHEAD = 8

/** How many pages' text a search keeps for the next query; past it the oldest is read again. */
private const val KEPT_PAGES = 200

/**
 * Find in one open PDF (R111-103): the query, the matches found so far, the current one, and the
 * pages that have no text. The search reads every page from the first, [READ_AHEAD] at a time;
 * the matches appear as their pages are read.
 */
class DocumentFind {
    var query by mutableStateOf("")
    var hits by mutableStateOf<List<FindHit>>(emptyList())
        private set
    var at by mutableIntStateOf(0)
        private set
    var searching by mutableStateOf(false)
        private set
    var withoutText by mutableStateOf<Set<Int>>(emptySet())
        private set

    /** Raised whenever the current match should be scrolled into view. */
    var reveals by mutableIntStateOf(0)
        private set
    private var pagesRead = 0
    private var pageCount = 0
    private val kept = object : LinkedHashMap<Int, SearchablePage>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, SearchablePage>) = size > KEPT_PAGES
    }

    val current: FindHit? get() = hits.getOrNull(at)

    /** Every page was read and none had text: a scan with no text layer. */
    val noText: Boolean get() = !searching && pageCount > 0 && pagesRead == pageCount && withoutText.size == pageCount

    fun next() = step(1)

    fun previous() = step(-1)

    private fun step(by: Int) {
        if (hits.isEmpty()) return
        at = (at + by).mod(hits.size)
        reveals++
    }

    /** What the bar says beside the field. */
    fun status(): String = when {
        normalisedQuery(query).isEmpty() -> ""
        hits.isNotEmpty() -> "${at + 1} of ${hits.size}"
        searching -> "Searching…"
        noText -> "No text to search"
        else -> "Not found"
    }

    /**
     * Reads [pages] pages through [read] and finds the query in each. The current match is the
     * first at or after page [from], or the first of all once nothing follows it.
     */
    suspend fun search(pages: Int, from: Int, read: suspend (Int) -> SearchablePage?) {
        val needle = normalisedQuery(query)
        hits = emptyList()
        at = 0
        pageCount = pages
        pagesRead = 0
        searching = true
        var placed = false
        coroutineScope {
            for (start in 0 until pages step READ_AHEAD) {
                val window = start until minOf(start + READ_AHEAD, pages)
                val texts = window.map { page -> async { kept[page] ?: read(page)?.also { kept[page] = it } } }.awaitAll()
                window.zip(texts).forEach { (page, text) ->
                    pagesRead++
                    if (text == null) return@forEach
                    if (!text.hasText) withoutText = withoutText + page
                    val found = text.find(needle).map { FindHit(page, it) }
                    if (found.isEmpty()) return@forEach
                    hits = hits + found
                    if (!placed && page >= from) {
                        at = hits.size - found.size
                        placed = true
                        reveals++
                    }
                }
            }
        }
        if (!placed && hits.isNotEmpty()) reveals++
        searching = false
    }

    /** The bar closed: the matches go, the query is not kept. */
    fun close() {
        query = ""
        hits = emptyList()
        at = 0
        searching = false
    }
}

/**
 * Searches [file]'s [pages] pages while the bar is open, [TYPING_MS] after the last key, from the
 * page in view; closing the bar clears the search. An empty query still reads the pages, so the
 * ones without text say so.
 */
@Composable
internal fun FindSearchEffect(find: DocumentFind, file: File, pages: Int, state: MediaViewerState, bitmaps: PageBitmaps) {
    LaunchedEffect(find, state.finding, find.query) {
        if (!state.finding) {
            find.close()
            return@LaunchedEffect
        }
        delay(TYPING_MS)
        find.search(pages, state.frameIndex) { bitmaps.searchable(file, it) }
    }
}
