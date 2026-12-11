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

    /** Page [page]'s text if it was read, without reading it; observable. */
    fun cached(page: Int): SearchablePage? = shown[page]
}
