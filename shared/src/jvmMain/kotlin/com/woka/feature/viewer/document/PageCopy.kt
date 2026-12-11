package com.woka.feature.viewer.document

import androidx.compose.ui.graphics.toAwtImage
import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfFailure
import com.woka.core.pdf.PdfOpen
import com.woka.core.pdf.PdfPriority
import com.woka.core.pdf.PdfRegion
import com.woka.core.pdf.PdfRender
import com.woka.core.ui.image.toImageBitmap
import com.woka.core.utils.ClipboardCopies
import com.woka.core.utils.ImageOnClipboard
import com.woka.feature.editor.EditorNoticeStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.max
import kotlin.math.min

/** A copied page's resolution: pages → images' default (Decisions, 2026-12-10). A4 is 1240 × 1754. */
const val COPY_DPI = 150

private const val COPY_FAILED = "The page could not be copied."

/** The app's lifetime, not the menu's: closing the menu is the first thing its Copy page does. */
private val copyScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

/**
 * Page [page] of [file] as a photo's copy hands it over (R111-110): the picture, and a PNG of it
 * named `<name> – page <n>.png`, at [COPY_DPI] or at most [PdfRegion.MAX_SIDE] px a side. Null when
 * the file does not open or the page does not draw. It never touches the system clipboard, like
 * `drawnImageOf`, so a test can read what it hands over.
 */
internal suspend fun pageOnClipboard(documents: PdfDocumentCache, file: File, page: Int): Transferable? =
    withContext(Dispatchers.IO) {
        val drawn = drawPage(documents, file, page)
        // The cache closed it for a newer one between the open and the render: open it again, once.
        val answer = if (drawn is PdfRender.Failed && drawn.reason == PdfFailure.Closed) drawPage(documents, file, page) else drawn
        val pixels = (answer as? PdfRender.Drawn)?.pixels ?: return@withContext null
        val image = pixels.toImageBitmap().toAwtImage()
        val directory = ClipboardCopies.newDirectory()
        val png = File(directory, "${file.nameWithoutExtension} – page ${page + 1}.png")
        val written = runCatching { ImageIO.write(image, "png", png) }.getOrDefault(false)
        if (!written) {
            png.delete()
            directory.delete()
            return@withContext null
        }
        ImageOnClipboard(image, png)
    }

private suspend fun drawPage(documents: PdfDocumentCache, file: File, page: Int): PdfRender? {
    val document = (documents.open(file, PdfPriority.Visible) as? PdfOpen.Opened)?.document ?: return null
    val size = document.pages.getOrNull(page) ?: return null
    // Half a pixel short of the limit, because `PdfRegion.whole` rounds its sides up.
    val longer = max(size.widthPt, size.heightPt)
    val scale = min(COPY_DPI / 72f, (PdfRegion.MAX_SIDE - 0.5f) / longer)
    return document.render(PdfRegion.whole(page, size, scale), PdfPriority.Visible)
}

/** Puts page [page] on the system clipboard; a failure says so in the status banner. */
internal fun copyPage(documents: PdfDocumentCache, file: File, page: Int) {
    copyScope.launch {
        val contents = pageOnClipboard(documents, file, page)
        if (contents == null) {
            EditorNoticeStatus.show(COPY_FAILED)
            return@launch
        }
        val copied = withContext(Dispatchers.IO) {
            runCatching {
                Toolkit.getDefaultToolkit().systemClipboard.setContents(contents, null)
                contents.getTransferData(DataFlavor.javaFileListFlavor) as List<*>
            }.getOrNull()
        }
        val png = copied?.singleOrNull() as? File
        if (png == null) EditorNoticeStatus.show(COPY_FAILED) else ClipboardCopies.keep(png)
    }
}
