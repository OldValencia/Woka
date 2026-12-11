package com.woka.core.pdf

/** Where a link of a page goes (R111-130). */
sealed interface PdfLinkTarget {

    /** Page [page], counted from 0, with [top] the height to bring to the top, in its points, y down. */
    data class Place(val page: Int, val top: Float?) : PdfLinkTarget

    /** A URI as the file writes it; which ones Woka opens is the viewer's choice. */
    data class Uri(val uri: String) : PdfLinkTarget
}

/** A link annotation: its rectangle in the page's points, y down, rotation applied, and its target. */
data class PdfLink(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val target: PdfLinkTarget
)

sealed interface PdfLinks {
    class Read(val links: List<PdfLink>) : PdfLinks
    data class Failed(val reason: PdfFailure) : PdfLinks
}
