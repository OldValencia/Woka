package com.woka.feature.viewer.document

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.woka.core.pdf.PdfLink
import com.woka.core.pdf.PdfLinkTarget

/** How many pages' links one file keeps; past it the least recently used is read again. */
private const val KEPT_PAGES = 200

/** The schemes Woka opens: any other could start a program on the author's machine. */
private val WEB_SCHEMES = setOf("http", "https", "mailto")

/** A hint longer than this is cut with "…". */
private const val LONGEST_HINT = 80

/** The pointer over [link] on page [page], at [at] on its sheet, in px. */
@Immutable
data class LinkHover(val page: Int, val link: PdfLink, val at: Offset)

/**
 * A place to scroll to: each click is a new one, so the same link followed twice scrolls twice. One
 * that [remembers] keeps where the view was before it, for [DocumentLinks.back] (R111-134).
 */
class LinkJump(val target: PdfLinkTarget.Place, val remembers: Boolean = false)

/** Where a jump left from: [place] to scroll back to, and [page], counted from 1, to name it by. */
@Immutable
data class LinkBack(val place: PdfLinkTarget.Place, val page: Int)

/**
 * One open PDF's links (R111-130), read through [read] when a sheet is first shown and kept as
 * [PageTexts] keeps text. A link followed to a place raises [jump]; one to a URI goes to [browse].
 */
@Stable
class DocumentLinks(private val read: suspend (Int) -> List<PdfLink>?, private val browse: (String) -> Unit) {
    private val kept = object : LinkedHashMap<Int, List<PdfLink>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, List<PdfLink>>): Boolean {
            val full = size > KEPT_PAGES
            if (full) shown.remove(eldest.key)
            return full
        }
    }
    private val shown = mutableStateMapOf<Int, List<PdfLink>>()

    /** The link under the pointer, for its hint; null when the pointer is over none. */
    var hover by mutableStateOf<LinkHover?>(null)

    var jump by mutableStateOf<LinkJump?>(null)
        private set

    /** Where the last remembering jump left from, while the way back is offered; one step, no history. */
    var back by mutableStateOf<LinkBack?>(null)

    /** Page [page]'s links, read now if they are not kept; null when they cannot be read. */
    suspend fun get(page: Int): List<PdfLink>? {
        kept[page]?.let { return it }
        val links = read(page) ?: return null
        kept[page] = links
        shown[page] = links
        return links
    }

    /** Page [page]'s links if they were read, without reading them; observable. */
    fun cached(page: Int): List<PdfLink>? = shown[page]

    fun follow(link: PdfLink) {
        hover = null
        when (val target = link.target) {
            is PdfLinkTarget.Place -> jumpTo(target, remembers = true)
            is PdfLinkTarget.Uri -> browse(target.uri)
        }
    }

    /**
     * Scrolls to [place]: a link's, or a Contents entry's (R111-131), which [remembers] where the view
     * was; the presentation's way out does not, it is not a jump.
     */
    fun jumpTo(place: PdfLinkTarget.Place, remembers: Boolean = false) {
        jump = LinkJump(place, remembers)
    }

    /** Back to where the last remembering jump left from, and the way back is no longer offered. */
    fun goBack() {
        val from = back ?: return
        back = null
        jump = LinkJump(from.place)
    }
}

/** The link at ([x], [y]) in points: the last drawn of those that hold it, as the topmost. */
fun List<PdfLink>.linkAt(x: Float, y: Float): PdfLink? = lastOrNull { x in it.left..it.right && y in it.top..it.bottom }

/** Whether Woka opens [uri]: `http:`, `https:` or `mailto:`, in any case. */
fun isWebLink(uri: String): Boolean = uri.trim().substringBefore(':', "").lowercase() in WEB_SCHEMES

/** What the hint says: "Page N", or the URI, cut to [LONGEST_HINT] characters. */
fun hintOf(target: PdfLinkTarget): String = when (target) {
    is PdfLinkTarget.Place -> "Page ${target.page + 1}"
    is PdfLinkTarget.Uri -> if (target.uri.length > LONGEST_HINT) target.uri.take(LONGEST_HINT - 1) + "…" else target.uri
}
