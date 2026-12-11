package com.woka.core.pdf

/**
 * Reading PDFs (R111-122): the one door through which the viewer, the grid, the editor and the
 * tools see a PDF, so none of them names hayro, PDFium or the worker process behind it. The only
 * implementation, `WorkerPdfEngine`, draws in `woka_pdf` (R111-101), a process of its own, so a
 * file that crashes or hangs the engine costs its own request and never Woka.
 *
 * **Suspending, with a priority.** The first cut was blocking and served one request at a time,
 * so a hundred covers of the grid queued in front of the page on screen (the review, 2026-12-10).
 * Requests now wait in one queue ordered by [PdfPriority] and run in parallel in the worker's
 * threads. Cancelling the caller withdraws a request not yet sent; a sent one finishes in the
 * worker and its answer is dropped.
 *
 * **Failure is a value** (`engine.md`, Errors): nothing here throws to its caller except
 * `CancellationException`.
 */
interface PdfEngine : AutoCloseable {

    /** Opens [source]; [password] is tried as the user's and the owner's password alike. */
    suspend fun open(
        source: PdfSource,
        password: String? = null,
        priority: PdfPriority = PdfPriority.Visible
    ): PdfOpen
}

/**
 * An open document. [close] it when it is no longer shown: the worker keeps a bounded number of
 * documents open and reopens an evicted one on its next render, but a closed one is gone at once.
 */
interface PdfDocument : AutoCloseable {

    val source: PdfSource

    /** Each page's size in points, rotation applied — what the viewer lays out. */
    val pages: List<PdfPageSize>

    /** What its owner restricted; empty for a file that is not encrypted (R111-128). */
    val restrictions: Set<PdfRestriction>

    /**
     * [region] of one page on white paper. A whole page and a tile of a deep zoom are the same call;
     * a side over [PdfRegion.MAX_SIDE] pixels is a [PdfFailure.BadRequest], so a caller tiles.
     */
    suspend fun render(region: PdfRegion, priority: PdfPriority = PdfPriority.Visible): PdfRender

    /** Page [page]'s text and glyph boxes, for find and selection (R111-103). */
    suspend fun text(page: Int, priority: PdfPriority = PdfPriority.Visible): PdfText

    /** Page [page]'s links and where each goes (R111-130). */
    suspend fun links(page: Int, priority: PdfPriority = PdfPriority.Visible): PdfLinks

    /** The document's outline, for Contents (R111-131). */
    suspend fun outline(priority: PdfPriority = PdfPriority.Visible): PdfOutline

    /** Where page [page] draws its pictures, for night reading (R111-132). */
    suspend fun images(page: Int, priority: PdfPriority = PdfPriority.Visible): PdfImages
}
