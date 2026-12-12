package com.woka.core.pdf

import java.io.File
import kotlin.math.ceil

/**
 * Where a document's bytes come from. A file on disk is the only source today; a PDF inside an
 * archive (1.1.4, the umbrella's "What later releases expect") becomes a second case here and a
 * request of its own in the worker, without a change to any caller that already holds a source.
 */
sealed interface PdfSource {
    data class OnDisk(val file: File) : PdfSource
}

data class PdfPageSize(val widthPt: Float, val heightPt: Float)

/**
 * The [width] × [height] pixel window whose top-left corner is ([left], [top]) of page [page]
 * drawn at [scale] pixels per point. [left] and [top] are pixels at that scale, so the tiles of a
 * deep zoom are adjacent windows of one scale.
 */
data class PdfRegion(
    val page: Int,
    val scale: Float,
    val left: Float,
    val top: Float,
    val width: Int,
    val height: Int
) {
    companion object {
        /** The worker's bound per side (`natives/pdf/README.md`): 4096² pixels, 64 MB. */
        const val MAX_SIDE = 4096

        /** The worker's largest scale, px per point (`render.rs`): 4608 DPI. */
        const val MAX_SCALE = 64f

        /** All of page [page], [size] points, at [scale]. */
        fun whole(page: Int, size: PdfPageSize, scale: Float) = PdfRegion(
            page = page,
            scale = scale,
            left = 0f,
            top = 0f,
            width = ceil(size.widthPt * scale).toInt(),
            height = ceil(size.heightPt * scale).toInt()
        )
    }
}

/**
 * Who is waiting, most urgent first: the page on screen, the pages beside it, the grid's covers,
 * then work nobody watches (a folder search, an export). The queue sends in this order; within one
 * priority, first come, first served.
 */
enum class PdfPriority { Visible, Nearby, Cover, Background }

/**
 * A drawn region: [rgba] is [width] × [height] pixels, RGBA8, premultiplied, rows top-down. Bytes
 * and not an `ImageBitmap`, so export, print and compare use them as they are and only the UI pays
 * for a bitmap (`core/ui/image/PdfPixelsBitmap.kt`). Not a data class: two drawings are never
 * compared by their bytes.
 */
class PdfPixels(val width: Int, val height: Int, val rgba: ByteArray)

/**
 * What the owner of a PDF restricted (R111-128). Woka shows the file fully and does not enforce
 * these; the viewer says so. In the order of the worker's bits (`natives/pdf/README.md`).
 */
enum class PdfRestriction { Printing, CopyingText, Changes }

sealed interface PdfOpen {
    data class Opened(val document: PdfDocument) : PdfOpen

    /** It needs a password, or the one given is wrong: the two are one answer in PDF. */
    data object NeedsPassword : PdfOpen

    data class Failed(val reason: PdfFailure) : PdfOpen
}

/**
 * One glyph of a page's text (R111-103): its Unicode and its em square's bounds in the page's points,
 * y down, rotation applied, as `PdfDocument.pages` lays the page out.
 */
data class PdfGlyph(val text: String, val left: Float, val top: Float, val right: Float, val bottom: Float)

/** A page's glyphs in drawing order; none for a page without a text layer, such as a scan. */
class PdfPageText(val glyphs: List<PdfGlyph>)

sealed interface PdfText {
    class Read(val text: PdfPageText) : PdfText
    data class Failed(val reason: PdfFailure) : PdfText
}

sealed interface PdfRender {
    class Drawn(val pixels: PdfPixels) : PdfRender
    data class Failed(val reason: PdfFailure) : PdfRender
}

/**
 * Who a failure is about, which is all most callers decide on: a [Document] failure shows a
 * placeholder for that file, an [Engine] failure may succeed if asked again, a [Call] failure is a
 * mistake in Woka.
 */
enum class PdfFailureGroup { Document, Engine, Call }

enum class PdfFailure(val group: PdfFailureGroup) {
    /** Not a PDF the engine reads. */
    Unreadable(PdfFailureGroup.Document),

    /** The file cannot be read from disk. */
    Missing(PdfFailureGroup.Document),

    /** The file on disk is no longer the one opened; open it again. */
    Changed(PdfFailureGroup.Document),

    /** It ended the engine twice this session; tried again once the file is edited or Woka restarts. */
    Disabled(PdfFailureGroup.Document),

    /** The worker ended during this request, which counted against this file. */
    WorkerDied(PdfFailureGroup.Engine),

    /** The request passed its deadline and the worker was ended. */
    TimedOut(PdfFailureGroup.Engine),

    /** The engine failed on this page without ending; the page may draw if asked again. */
    EngineFailed(PdfFailureGroup.Engine),

    /** The worker cannot be started, or speaks another protocol. */
    Unavailable(PdfFailureGroup.Engine),

    /** A page, size or scale outside what the document or the worker allows. */
    BadRequest(PdfFailureGroup.Call),

    /** The document or the engine was closed. */
    Closed(PdfFailureGroup.Call)
}
