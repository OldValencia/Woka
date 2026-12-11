package com.woka.core.pdf

/** What an entry with no title is called. */
private const val UNTITLED = "Untitled"

private val WHITESPACE = Regex("\\s+")

/**
 * One entry of a document's outline (R111-131): its depth from 0, its title, and where it goes;
 * no [place] when it names no destination or its page is not found.
 */
data class PdfOutlineEntry(val level: Int, val title: String, val place: PdfLinkTarget.Place?)

sealed interface PdfOutline {
    /** The entries depth first, as the panel lists them; none for a document without an outline. */
    class Read(val entries: List<PdfOutlineEntry>) : PdfOutline
    data class Failed(val reason: PdfFailure) : PdfOutline
}

/** A title as the panel shows it: control characters and runs of whitespace one space, trimmed. */
fun cleanTitle(raw: String): String {
    val visible = raw.map { if (it.isISOControl()) ' ' else it }.joinToString("")
    return visible.replace(WHITESPACE, " ").trim().ifEmpty { UNTITLED }
}
