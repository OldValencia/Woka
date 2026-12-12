package com.woka.feature.viewer.document

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPriority
import com.woka.feature.viewer.shell.hideCursorWhen
import java.io.File
import kotlin.math.max

/** The presentation's stage, for tests. */
const val PDF_PRESENT_TAG = "pdf-present"

/**
 * A presentation's screen (R111-133), `#viewer/pdf-present`: black, page [page] centred at [zoom]'s
 * size (Fit when it starts, 1.1.2), drawn as [marks] say; the next page drawn ahead at background
 * priority. A primary click goes on; a page larger than the screen moves by dragging or the wheel,
 * and a new page starts at its top. The controls and the pointer show on a move and on a turn, and
 * go after 2.5 s of stillness, not while the zoom's menu is open.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun PresentationContent(
    file: File,
    sizes: List<PdfPageSize>,
    page: Int,
    bitmaps: PageBitmaps,
    marks: PageMarks,
    zoom: PresentationZoom,
    onPage: (Int) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var held by remember { mutableStateOf(false) }
    val chrome = rememberPresentationChrome(held || zoom.menuOpen)
    LaunchedEffect(page) { chrome.poke() }
    val last = sizes.lastIndex
    val down = rememberScrollState()
    val across = rememberScrollState()
    LaunchedEffect(page) { down.scrollTo(0) }
    LaunchedEffect(zoom.recentred) {
        down.scrollTo(0)
        across.scrollTo(0)
    }
    val screen = remember { StageViewport() }
    val density = LocalDensity.current.density
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPlaced { screen.coordinates = it }
            .hideCursorWhen(!chrome.isVisible)
            .onPointerEvent(PointerEventType.Move) { chrome.poke() }
            .presentationWheelZoom(zoom)
            .presentationPointer(down, across) { onPage((page + 1).coerceAtMost(last)) }
            .testTag(PDF_PRESENT_TAG)
    ) {
        val stage = IntSize(constraints.maxWidth, constraints.maxHeight)
        val size = sizes[page]
        val scale = zoom.scaleOf(size, stage, density)
        SideEffect {
            zoom.container = stage
            zoom.native = nativeOf(size, density)
        }
        Box(Modifier.fillMaxSize().verticalScroll(down).horizontalScroll(across)) {
            // At least the screen, so a page smaller than it stays centred.
            val width = max(size.widthPt * scale, stage.width.toFloat()) / density
            val height = max(size.heightPt * scale, stage.height.toFloat()) / density
            Box(Modifier.size(width.dp, height.dp), contentAlignment = Alignment.Center) {
                PresentedPage(file, page, size, scale, bitmaps, marks, screen, Modifier)
            }
        }
        if (page < last) {
            val next = sizes[page + 1]
            val bucket = exactRenderScale(zoom.scaleOf(next, stage, density), next)
            LaunchedEffect(file, page + 1, bucket) { bitmaps.render(file, page + 1, bucket, PdfPriority.Background) }
        }
        PresentationBar(
            page = page,
            count = sizes.size,
            visible = chrome.isVisible,
            onPage = onPage,
            onExit = onExit,
            onHeld = { held = it },
            zoom = zoom,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
        )
    }
}
