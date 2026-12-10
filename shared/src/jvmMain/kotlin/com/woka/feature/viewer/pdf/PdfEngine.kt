package com.woka.feature.viewer.pdf

import androidx.compose.ui.graphics.ImageBitmap
import java.io.File

/**
 * Reading a PDF, whatever reads it (R111-122). The viewer, the grid and the editor speak this and
 * never name the engine: today hayro in its own process (R111-101), and PDFium may join it there
 * (the author, 2026-12-10). Every call blocks; callers are on IO threads.
 */
interface PdfEngine {

    /** Opens [file]; [password] is tried as the user's and the owner's password alike. */
    fun open(file: File, password: String? = null): PdfOpen
}

/** One open document. Close it when done; a closed document answers [PdfFailure.BadRequest]. */
interface PdfDocument : AutoCloseable {

    /** Each page's size in points, rotation applied — what the viewer lays out. */
    val pages: List<PdfPageSize>

    /**
     * The [width] × [height] window at ([left], [top]) of page [page] drawn at [scale] pixels per
     * point, on white paper. A whole page and a tile of a deep zoom are the same call. At most
     * 4096 × 4096 pixels per call; the caller tiles anything larger.
     */
    fun render(page: Int, scale: Float, left: Float, top: Float, width: Int, height: Int): PdfRender
}

data class PdfPageSize(val widthPt: Float, val heightPt: Float)

sealed interface PdfOpen {
    data class Opened(val document: PdfDocument) : PdfOpen

    /** It needs a password, or the one given is wrong: the two are one answer in PDF. */
    data object NeedsPassword : PdfOpen

    data class Failed(val reason: PdfFailure) : PdfOpen
}

sealed interface PdfRender {
    data class Drawn(val bitmap: ImageBitmap) : PdfRender
    data class Failed(val reason: PdfFailure) : PdfRender
}

enum class PdfFailure {
    /** Not a PDF the engine reads. */
    Unreadable,

    /** The file cannot be read from disk. */
    Missing,

    /** It ended the engine twice this session, and is not tried again until Woka restarts. */
    Disabled,

    /** The engine's process ended during this request; the next request starts a new one. */
    WorkerDied,

    /** The request ran past its deadline and the engine's process was ended. */
    TimedOut,

    /** The engine failed inside and said so; the next render opens the document again. */
    EngineFailed,

    /** The engine's process cannot be started at all; no file is blamed for it. */
    Unavailable,

    /** A page, a size or a scale the engine refuses; a closed document. */
    BadRequest
}
