package com.woka.feature.viewer.document

import androidx.compose.ui.graphics.ImageBitmap
import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfLink
import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.pdf.PdfLinks
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPriority
import com.woka.core.pdf.PdfRegion
import com.woka.core.pdf.PdfRender
import com.woka.core.pdf.PdfRestriction
import com.woka.core.pdf.PdfText
import com.woka.core.ui.image.ImageBitmapCache
import com.woka.core.ui.image.toImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The reader's pages as bitmaps (R111-120), each drawn whole at its [renderBucket], and a deep
 * zoom's tiles (R111-123), kept in `ImageBitmapCache`, the viewer's LRU bounded in bytes. Keyed
 * `"$path#pdf$page@$bucket"` and `"$path#pdf$page@$s/$column,$row"`, so `removeAllFor(path)` drops
 * them with the file's other entries.
 *
 * Suspending, unlike `PdfStillDecoder`: the stage calls it from the page's own effect, which a
 * row leaving the composition cancels, and the worker's queue does the waiting.
 */
class PageBitmaps(private val documents: PdfDocumentCache) {

    /** What the stage draws for [file]: its pages, the password form, or nothing (R111-102). */
    suspend fun opening(file: File): DocumentOpening = when (val opened = documents.open(file, PdfPriority.Visible)) {
        is PdfOpen.Opened -> DocumentOpening.Pages(opened.document.pages, opened.document.restrictions)
        PdfOpen.NeedsPassword -> DocumentOpening.Locked
        is PdfOpen.Failed -> DocumentOpening.Unreadable
    }

    /** The document's page sizes in points, or null for a file that does not open. */
    suspend fun pages(file: File): List<PdfPageSize>? = (opening(file) as? DocumentOpening.Pages)?.sizes

    /** Whether [password] opens [file]; the right one is kept until Woka closes. */
    suspend fun unlock(file: File, password: String): Boolean = documents.unlock(file, password) is PdfOpen.Opened

    /**
     * Page [page]'s text as find reads it (R111-103), at `Background`: the page on screen is drawn
     * first. Null when it cannot be read; an empty page is one without a text layer.
     */
    suspend fun searchable(file: File, page: Int): SearchablePage? {
        val read = suspend {
            val document = (documents.open(file, PdfPriority.Background) as? PdfOpen.Opened)?.document
            document?.text(page, PdfPriority.Background)
        }
        val first = read()
        // The cache closed it for a newer one between the open and the read: open it again, once.
        val answer = if (first is PdfText.Failed && first.reason == PdfFailure.Closed) read() else first
        val text = (answer as? PdfText.Read)?.text ?: return null
        return withContext(Dispatchers.Default) { SearchablePage(text.glyphs) }
    }

    /** Page [page]'s links (R111-130), at `Background`, without a URI Woka does not open; null when unread. */
    suspend fun links(file: File, page: Int): List<PdfLink>? {
        val read = suspend {
            val document = (documents.open(file, PdfPriority.Background) as? PdfOpen.Opened)?.document
            document?.links(page, PdfPriority.Background)
        }
        val first = read()
        val answer = if (first is PdfLinks.Failed && first.reason == PdfFailure.Closed) read() else first
        val links = (answer as? PdfLinks.Read)?.links ?: return null
        return links.filter { (it.target as? PdfLinkTarget.Uri)?.let { uri -> isWebLink(uri.uri) } ?: true }
    }

    fun cached(file: File, page: Int, bucket: Float): ImageBitmap? = ImageBitmapCache[key(file, page, bucket)]

    fun cachedTile(file: File, page: Int, s: Float, tile: Tile): ImageBitmap? = ImageBitmapCache[tileKey(file, page, s, tile)]

    /** Page [page] drawn at [bucket] px per point, or null when it cannot be: the sheet stays blank. */
    suspend fun render(file: File, page: Int, bucket: Float, priority: PdfPriority): ImageBitmap? =
        cached(file, page, bucket) ?: bitmap(file, page, key(file, page, bucket), priority) { size ->
            PdfRegion.whole(page, size, bucket)
        }

    /** [tile] of page [page] at tile scale [s], or null when it cannot be: the whole page shows there. */
    suspend fun tile(file: File, page: Int, s: Float, tile: Tile, priority: PdfPriority): ImageBitmap? =
        cachedTile(file, page, s, tile) ?: bitmap(file, page, tileKey(file, page, s, tile), priority) { size ->
            tileRegion(page, size, s, tile)
        }

    /** Draws the region of page [page] that [regionOf] names from its size, and caches it as [key]. */
    private suspend fun bitmap(
        file: File,
        page: Int,
        key: String,
        priority: PdfPriority,
        regionOf: (PdfPageSize) -> PdfRegion
    ): ImageBitmap? {
        val drawn = draw(file, page, priority, regionOf)
        // The cache closed it for a newer one between the open and the render: open it again, once.
        val answer = if (drawn is PdfRender.Failed && drawn.reason == PdfFailure.Closed) {
            draw(file, page, priority, regionOf)
        } else {
            drawn
        }
        val pixels = (answer as? PdfRender.Drawn)?.pixels ?: return null
        val bitmap = withContext(Dispatchers.Default) { pixels.toImageBitmap() }
        ImageBitmapCache[key] = bitmap
        return bitmap
    }

    private suspend fun draw(
        file: File,
        page: Int,
        priority: PdfPriority,
        regionOf: (PdfPageSize) -> PdfRegion
    ): PdfRender? {
        val document = (documents.open(file, priority) as? PdfOpen.Opened)?.document ?: return null
        val size = document.pages.getOrNull(page) ?: return null
        return document.render(regionOf(size), priority)
    }

    private fun key(file: File, page: Int, bucket: Float): String = "${file.absolutePath}#pdf$page@$bucket"

    private fun tileKey(file: File, page: Int, s: Float, tile: Tile): String =
        "${file.absolutePath}#pdf$page@$s/${tile.column},${tile.row}"
}

/** A document as its stage opens it. */
sealed interface DocumentOpening {
    /** [restrictions]: what its owner restricted, said over the pages (R111-128). */
    data class Pages(
        val sizes: List<PdfPageSize>,
        val restrictions: Set<PdfRestriction> = emptySet()
    ) : DocumentOpening

    /** It needs a password, or the one kept is no longer right. */
    data object Locked : DocumentOpening

    data object Unreadable : DocumentOpening
}
