package com.woka.feature.viewer.document

import androidx.compose.runtime.mutableStateMapOf

/** How many pages' text one file keeps; past it the least recently used is read again. */
private const val KEPT_PAGES = 200

/**
 * One open PDF's page text, read through [read] and kept for find (R111-103) and selection
 * (R111-129) alike: a page is read once, whichever asks first. A page read shows up in [shown], so
 * a sheet that waits for its text is drawn again when it lands.
 */
class PageTexts(private val read: suspend (Int) -> SearchablePage?) {
    private val kept = object : LinkedHashMap<Int, SearchablePage>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, SearchablePage>): Boolean {
            val full = size > KEPT_PAGES
            if (full) shown.remove(eldest.key)
            return full
        }
    }
    private val shown = mutableStateMapOf<Int, SearchablePage>()

    /** Page [page]'s text, read now if it is not kept; null when it cannot be read. */
    suspend fun get(page: Int): SearchablePage? {
        kept[page]?.let { return it }
        val text = read(page) ?: return null
        kept[page] = text
        shown[page] = text
        return text
    }

    /** Page [page]'s text, kept or read for the moment without keeping it: a Copy over many pages (1.1.2). */
    suspend fun peek(page: Int): SearchablePage? = kept[page] ?: read(page)

    /** Page [page]'s text if it was read, without reading it; observable. */
    fun cached(page: Int): SearchablePage? = shown[page]
}

/** The selection's text on its first page whose text is read: Find's seed and the menu's name for it. */
fun DocumentSelection.preview(texts: PageTexts): String? = pages.asSequence()
    .mapNotNull { page -> texts.cached(page)?.let { text -> rangeOn(page, text.glyphs.size)?.let { text.textOf(it) } } }
    .firstOrNull { it.isNotEmpty() }

/** The selected text as it is copied, every page read for it whether kept or not; null with none. */
suspend fun DocumentSelection.fullText(texts: PageTexts): String? {
    val parts = pages.map { page ->
        val text = texts.peek(page) ?: return@map ""
        rangeOn(page, text.glyphs.size)?.let { text.textOf(it) }.orEmpty()
    }
    return parts.filter { it.isNotEmpty() }.joinToString("\n").takeIf { it.isNotEmpty() }
}
