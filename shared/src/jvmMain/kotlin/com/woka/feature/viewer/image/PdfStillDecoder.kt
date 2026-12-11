package com.woka.feature.viewer.image

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.ImageFrameSet
import com.woka.core.pdf.PdfDocument
import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPriority
import com.woka.core.pdf.PdfRegion
import com.woka.core.pdf.PdfRender
import com.woka.core.ui.image.toImageBitmap
import kotlinx.coroutines.runBlocking
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** Pixels per point of a page at its native size: 144 DPI, as `IllustratorStillDecoder` draws. */
private const val NATIVE_SCALE = 2f

/** A page asked of a protected PDF before its password (R111-102): an ordinary answer, not news. */
internal class PdfLockedException(file: File) : IllegalStateException("${file.name} needs a password")

/**
 * A PDF's pages as a still's frames (R111-119), drawn by the `woka_pdf` worker through
 * `PdfDocumentCache`: the thumbnail cache, the preview cache, the viewer's still load and the frame
 * strip then serve a PDF unchanged. Its pages are `Sequence` frames with no durations, a strip with
 * no clock, as a multi-page TIFF's.
 *
 * **Blocking, as every `StillDecoder` is.** Each call already runs on `ImageBitmapCache`'s two IO
 * threads, so `runBlocking` holds one of them while the worker draws, milliseconds a page
 * (R111-003). A request still waiting for those threads stays cancellable; making the contract
 * `suspend` would change eleven decoders for this one.
 *
 * The viewer's page is `Visible`; everything else the grid and the strip ask is `Cover`. A failure
 * throws with its `PdfFailure` named, which `MediaThumbnails.decoded` turns into its fallback.
 */
internal object PdfStillDecoder : StillDecoder, KoinComponent {

    private val documents: PdfDocumentCache by inject()

    override fun frameSet(file: File): ImageFrameSet = runBlocking {
        val count = document(file).pages.size
        if (count <= 1) {
            ImageFrameSet.Single
        } else {
            ImageFrameSet(List(count) { ImageFrame(it, FrameKind.Sequence) })
        }
    }

    override fun nativeSize(file: File, frameIndex: Int): IntSize = runBlocking {
        val region = region(document(file).page(frameIndex), frameIndex, maxPx = PdfRegion.MAX_SIDE)
        IntSize(region.width, region.height)
    }

    override fun frame(file: File, frameIndex: Int): ImageBitmap =
        draw(file, frameIndex, PdfRegion.MAX_SIDE, PdfPriority.Visible)

    /** Whether [file] was opened by a password (R111-102): its previews are not written to disk. */
    fun unlocked(file: File): Boolean = documents.unlocked(file)

    /** Whether [file] needs a password (R111-127): the grid draws no page of it. */
    suspend fun isProtected(file: File): Boolean = documents.isProtected(file)

    /** Page [frameIndex] drawn to fit [maxPx], never larger than its native size. */
    fun preview(file: File, frameIndex: Int, maxPx: Int): ImageBitmap =
        draw(file, frameIndex, maxPx, PdfPriority.Cover)

    private fun draw(file: File, frameIndex: Int, maxPx: Int, priority: PdfPriority): ImageBitmap = runBlocking {
        val drawn = render(document(file, priority), frameIndex, maxPx, priority)
        // The cache closed it for a newer one between the open and the render: open it again, once.
        val answer = if (drawn is PdfRender.Failed && drawn.reason == PdfFailure.Closed) {
            render(document(file, priority), frameIndex, maxPx, priority)
        } else {
            drawn
        }
        when (answer) {
            is PdfRender.Drawn -> answer.pixels.toImageBitmap()
            is PdfRender.Failed -> error("page ${frameIndex + 1} of ${file.name}: ${answer.reason}")
        }
    }

    private suspend fun render(document: PdfDocument, frameIndex: Int, maxPx: Int, priority: PdfPriority): PdfRender {
        val region = region(document.page(frameIndex), frameIndex, maxPx)
        return document.render(region, priority)
    }

    private suspend fun document(file: File, priority: PdfPriority = PdfPriority.Cover): PdfDocument =
        when (val opened = documents.open(file, priority)) {
            is PdfOpen.Opened -> opened.document
            PdfOpen.NeedsPassword -> throw PdfLockedException(file)
            is PdfOpen.Failed -> error("${file.name}: ${opened.reason}")
        }

    private fun PdfDocument.page(frameIndex: Int): PdfPageSize =
        pages.getOrNull(frameIndex) ?: error("no page ${frameIndex + 1} in a document of ${pages.size}")

    /**
     * The whole page at [NATIVE_SCALE], or smaller so its longer side fits [maxPx]. Half a pixel
     * short of it, because `PdfRegion.whole` rounds up and 4096 / 841.89 × 841.89 lands a hair over
     * 4096, which the worker refuses.
     */
    private fun region(size: PdfPageSize, frameIndex: Int, maxPx: Int): PdfRegion {
        val longest = max(size.widthPt, size.heightPt).coerceAtLeast(1f)
        val scale = min(NATIVE_SCALE, (maxPx - 0.5f) / longest)
        return PdfRegion.whole(frameIndex, size, scale)
    }
}
