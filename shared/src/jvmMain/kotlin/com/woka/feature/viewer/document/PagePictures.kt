package com.woka.feature.viewer.document

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfImages
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfPicture
import com.woka.core.pdf.PdfPriority
import com.woka.core.ui.image.ImageBitmapCache
import java.io.File

/** How many pages' pictures one file keeps; past it the least recently used is read again. */
private const val KEPT_PAGES = 400

/**
 * One open PDF's picture rectangles, read through [read] and kept for night reading (R111-132): a
 * page is read once, only while night reading is on. A page read shows up in [cached], so a sheet
 * that waits for its pictures is drawn when they land.
 */
class PagePictures(private val read: suspend (Int) -> List<PdfPicture>?) {
    private val kept = object : LinkedHashMap<Int, List<PdfPicture>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, List<PdfPicture>>): Boolean {
            val full = size > KEPT_PAGES
            if (full) shown.remove(eldest.key)
            return full
        }
    }
    private val shown = mutableStateMapOf<Int, List<PdfPicture>>()

    /** Page [page]'s pictures, read now if they are not kept; null when they cannot be read. */
    suspend fun get(page: Int): List<PdfPicture>? {
        kept[page]?.let { return it }
        val pictures = read(page) ?: return null
        kept[page] = pictures
        shown[page] = pictures
        return pictures
    }

    /** Page [page]'s pictures if they were read, without reading them; observable. */
    fun cached(page: Int): List<PdfPicture>? = shown[page]
}

/**
 * Where [file]'s page [page] draws its pictures, at `Visible`: night reading draws the page only
 * once they are known. Opened again once if the cache closed it in between; null when unread.
 */
internal suspend fun readPictures(documents: PdfDocumentCache, file: File, page: Int): List<PdfPicture>? {
    val read = suspend {
        (documents.open(file, PdfPriority.Visible) as? PdfOpen.Opened)?.document?.images(page, PdfPriority.Visible)
    }
    val first = read()
    val answer = if (first is PdfImages.Failed && first.reason == PdfFailure.Closed) read() else first
    return (answer as? PdfImages.Read)?.pictures
}

/**
 * The page strip's [preview] of [file]'s page [page] as night reading draws it (R111-132), kept
 * beside the preview's own; the preview itself when the page's pictures cannot be read.
 */
internal suspend fun nightPreview(documents: PdfDocumentCache, file: File, page: Int, preview: ImageBitmap): ImageBitmap {
    val key = ImageBitmapCache.previewKey(file.absolutePath, page) + "#night"
    ImageBitmapCache[key]?.let { return it }
    val document = (documents.open(file, PdfPriority.Background) as? PdfOpen.Opened)?.document ?: return preview
    val size = document.pages.getOrNull(page) ?: return preview
    val pictures = (document.images(page, PdfPriority.Background) as? PdfImages.Read)?.pictures ?: return preview
    val baked = nightThumbnail(preview, pictures, size.widthPt)
    ImageBitmapCache[key] = baked
    return baked
}
