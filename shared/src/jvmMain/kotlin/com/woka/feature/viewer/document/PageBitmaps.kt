package com.woka.feature.viewer.document

import androidx.compose.ui.graphics.ImageBitmap
import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPriority
import com.woka.core.pdf.PdfRegion
import com.woka.core.pdf.PdfRender
import com.woka.core.ui.image.ImageBitmapCache
import com.woka.core.ui.image.toImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The reader's pages as bitmaps (R111-120), each drawn whole at its [renderBucket] and kept in
 * `ImageBitmapCache`, the viewer's LRU bounded in bytes. Keyed `"$path#pdf$page@$bucket"`, so
 * `removeAllFor(path)` drops them with the file's other entries.
 *
 * Suspending, unlike `PdfStillDecoder`: the stage calls it from the page's own effect, which a
 * row leaving the composition cancels, and the worker's queue does the waiting.
 */
class PageBitmaps(private val documents: PdfDocumentCache) {

    /** The document's page sizes in points, or null for a file that does not open. */
    suspend fun pages(file: File): List<PdfPageSize>? =
        (documents.open(file, PdfPriority.Visible) as? PdfOpen.Opened)?.document?.pages

    fun cached(file: File, page: Int, bucket: Float): ImageBitmap? = ImageBitmapCache[key(file, page, bucket)]

    /** Page [page] drawn at [bucket] px per point, or null when it cannot be: the sheet stays blank. */
    suspend fun render(file: File, page: Int, bucket: Float, priority: PdfPriority): ImageBitmap? {
        cached(file, page, bucket)?.let { return it }
        val drawn = draw(file, page, bucket, priority)
        // The cache closed it for a newer one between the open and the render: open it again, once.
        val answer = if (drawn is PdfRender.Failed && drawn.reason == PdfFailure.Closed) {
            draw(file, page, bucket, priority)
        } else {
            drawn
        }
        val pixels = (answer as? PdfRender.Drawn)?.pixels ?: return null
        val bitmap = withContext(Dispatchers.Default) { pixels.toImageBitmap() }
        ImageBitmapCache[key(file, page, bucket)] = bitmap
        return bitmap
    }

    private suspend fun draw(file: File, page: Int, bucket: Float, priority: PdfPriority): PdfRender? {
        val document = (documents.open(file, priority) as? PdfOpen.Opened)?.document ?: return null
        val size = document.pages.getOrNull(page) ?: return null
        return document.render(PdfRegion.whole(page, size, bucket), priority)
    }

    private fun key(file: File, page: Int, bucket: Float): String = "${file.absolutePath}#pdf$page@$bucket"
}
