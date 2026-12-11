package com.woka.core.pdf

/**
 * Where a page draws one of its pictures (R111-132), in its points from the top-left corner with its
 * rotation applied, as a link's rectangle is: night reading draws it again as it is.
 */
data class PdfPicture(val left: Float, val top: Float, val right: Float, val bottom: Float)

sealed interface PdfImages {
    /** The page's raster images, a scan's page included; none for a page of text and drawings. */
    class Read(val pictures: List<PdfPicture>) : PdfImages
    data class Failed(val reason: PdfFailure) : PdfImages
}
