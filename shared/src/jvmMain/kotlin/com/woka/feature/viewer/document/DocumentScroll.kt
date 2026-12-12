package com.woka.feature.viewer.document

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.woka.core.data.ReadingPosition
import com.woka.core.pdf.PdfPageSize
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.SizeMode
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** `.pdf-view`'s padding: the strip's side on the left, the carousel's room at the bottom. */
private val INSET_TOP = 16.dp
private val INSET_END = 72.dp
private val INSET_BOTTOM = 132.dp
private val INSET_START = 96.dp

/** The left inset while Contents is open: its panel, 12 + 264 dp, and a 20 dp gap (R111-131). */
private val INSET_START_CONTENTS = 296.dp

/** How long the scale holds still before tiles are drawn at it one to one (R111-124). */
private const val SETTLE_MS = 150L

/**
 * The rows of pages (R111-120): a `LazyColumn` inside a horizontal scroll, so a row wider than the
 * stage scrolls sideways. One scale for the document ([PageRows]); the pill is told a container and
 * a native size ([scrollContainer]) that make its Fit, Fill and Actual the mockup's.
 */
@Composable
internal fun DocumentScroll(
    file: File,
    pages: List<PdfPageSize>,
    opening: ReadingPosition,
    state: MediaViewerState,
    dependencies: DocumentDependencies,
    marks: PageMarks,
    onSizeModeChange: (SizeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewport = remember { StageViewport() }
    val night = dependencies.settings.settings.collectAsState().value.pdfNightReading
    BoxWithConstraints(modifier.fillMaxSize().onPlaced { viewport.coordinates = it }.testTag(DOCUMENT_STAGE_TAG)) {
        val density = LocalDensity.current.density
        val rows = remember(pages, state.pagesAcross) { PageRows(pages, state.pagesAcross) }
        val insetStart = if (state.contents) INSET_START_CONTENTS else INSET_START
        val insetsWidth = ((insetStart + INSET_END).value * density).roundToInt()
        val insetsHeight = ((INSET_TOP + INSET_BOTTOM).value * density).roundToInt()
        val stage = IntSize(
            (constraints.maxWidth - insetsWidth).coerceAtLeast(1),
            (constraints.maxHeight - insetsHeight).coerceAtLeast(1)
        )
        val native = rows.nativeRow(density)
        val container = scrollContainer(stage, native, rows.gapsPx(density))
        SideEffect {
            state.containerSize = container
            state.nativeSize = native
        }
        val scale = pointScale(shownFraction(state.sizeMode, container, native), density)
        var settledScale by remember(file) { mutableStateOf(scale) }
        LaunchedEffect(scale) {
            delay(SETTLE_MS)
            settledScale = scale
        }
        val list = remember(file) {
            val row = rows.rowOf(opening.page)
            val offset = opening.offset * rows.rowHeightPt(row) * scale
            LazyListState(row, offset.roundToInt().coerceAtLeast(0))
        }
        val sideways = rememberScrollState()
        val anchor = remember(file) { ZoomAnchor() }
        val visible by remember(list) { derivedStateOf { list.visibleRows() } }
        val settled = settledScale == scale
        val view = DocumentView(list, sideways, rows, scale, settled, container, native, visible, anchor)
        val rowsWidth = rows.widestRowPt * scale + rows.gapsPx(density) + insetsWidth
        val listWidth = max(constraints.maxWidth.toFloat(), rowsWidth) / density

        DocumentScrollEffects(file, view, state, dependencies, density, insetStart.value * density)
        FindRevealEffect(marks.find, view, constraints.maxWidth, (insetStart.value * density).roundToInt(), insetsWidth, density)
        LinkJumpEffect(marks.links, view, state.frameIndex)
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(start = insetStart, top = INSET_TOP, end = INSET_END, bottom = INSET_BOTTOM),
            verticalArrangement = Arrangement.spacedBy(PAGE_GAP_DP.dp),
            modifier = Modifier
                .documentZoom(view, state, onSizeModeChange)
                .selectAcross(view, marks)
                .pointerInput(list, sideways) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        list.dispatchRawDelta(-drag.y)
                        sideways.dispatchRawDelta(-drag.x)
                    }
                }
                .holdSideways(view)
                .horizontalScroll(sideways)
                .width(listWidth.dp)
                .fillMaxHeight()
        ) {
            items(rows.rowCount) { row ->
                val shown = marks.copy(finding = state.finding, night = night)
                DocumentRow(file, rows, row, scale, settled, view.priorityOf(row), dependencies.bitmaps, viewport, shown)
            }
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(list),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
        )
        PagePositionLabel(
            page = state.frameIndex + 1,
            pages = pages.size,
            visible = state.isUiVisible && !state.finding,
            modifier = Modifier.align(Alignment.TopEnd)
        )
    }
}
