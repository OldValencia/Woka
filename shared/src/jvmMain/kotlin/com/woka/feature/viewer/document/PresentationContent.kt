package com.woka.feature.viewer.document

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPriority
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.hideCursorWhen
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

/** The presentation's stage, for tests. */
const val PDF_PRESENT_TAG = "pdf-present"

/** The scale, px per point, that fits [size] whole into a stage [width] × [height] px. */
internal fun presentationScale(size: PdfPageSize, width: Int, height: Int): Float =
    min(width / size.widthPt, height / size.heightPt)

/**
 * A presentation's screen (R111-133), `#viewer/pdf-present`: black, page [page] fitted whole and
 * centred, darkened with its pictures as they are while [night]; the next page drawn ahead at
 * background priority. A primary click goes on; the controls and the pointer show on a move and on
 * a turn, and go after 2.5 s of stillness.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun PresentationContent(
    file: File,
    sizes: List<PdfPageSize>,
    page: Int,
    night: Boolean,
    bitmaps: PageBitmaps,
    pictures: PagePictures,
    onPage: (Int) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var held by remember { mutableStateOf(false) }
    val chrome = rememberPresentationChrome(held)
    LaunchedEffect(page) { chrome.poke() }
    val last = sizes.lastIndex
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .hideCursorWhen(!chrome.isVisible)
            .onPointerEvent(PointerEventType.Move) { chrome.poke() }
            .pointerInput(page, last) {
                awaitEachGesture {
                    awaitFirstDown()
                    val primary = currentEvent.buttons.isPrimaryPressed
                    if (waitForUpOrCancellation() != null && primary) onPage((page + 1).coerceAtMost(last))
                }
            }
            .testTag(PDF_PRESENT_TAG)
    ) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        PresentedPage(file, page, sizes[page], presentationScale(sizes[page], width, height), night, bitmaps, pictures, Modifier.align(Alignment.Center))
        if (page < last) {
            val next = sizes[page + 1]
            val bucket = exactRenderScale(presentationScale(next, width, height), next)
            LaunchedEffect(file, page + 1, bucket) { bitmaps.render(file, page + 1, bucket, PdfPriority.Background) }
        }
        PresentationBar(
            page = page,
            count = sizes.size,
            visible = chrome.isVisible,
            onPage = onPage,
            onExit = onExit,
            onHeld = { held = it },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
        )
    }
}

/** Page [page] at [scale], one to one when it is under the whole page's bound, as the viewer's sheets are. */
@Composable
private fun PresentedPage(
    file: File,
    page: Int,
    size: PdfPageSize,
    scale: Float,
    night: Boolean,
    bitmaps: PageBitmaps,
    pictures: PagePictures,
    modifier: Modifier
) {
    val bucket = exactRenderScale(scale, size)
    var shown by remember(file, page) { mutableStateOf(bitmaps.cached(file, page, bucket)) }
    LaunchedEffect(file, page, bucket) {
        bitmaps.render(file, page, bucket, PdfPriority.Visible)?.let { shown = it }
    }
    LaunchedEffect(file, page, night) { if (night) pictures.get(page) }
    val density = LocalDensity.current.density
    val paper = if (night) nightColor(Theme.viewer.page) else Theme.viewer.page
    val width = size.widthPt * scale / density
    val height = size.heightPt * scale / density
    Canvas(modifier.size(width.dp, height.dp).background(paper)) {
        val bitmap = shown ?: return@Canvas
        val ratio = scale / bucket
        val dst = IntSize((bitmap.width * ratio).roundToInt(), (bitmap.height * ratio).roundToInt())
        drawPage(bitmap, IntOffset.Zero, dst, night, pictures.cached(page), scale)
    }
}
