package com.woka.feature.editor.engine.video

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.woka.feature.editor.tools.trim.ChapterRange
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.moveTo
import com.woka.feature.editor.tools.trim.onResult
import com.woka.feature.editor.tools.trim.totalMs
import kotlin.math.abs

const val CHAPTER_LANE_TAG = "editor-chapter-lane"

/**
 * The chapter lane (`.chapter-row`, R110-004), between the ruler and the clips and always there:
 * the chapters fill it from start to start, and the stretch before the first one — or the whole
 * lane, with none — is an "Add chapter" placeholder that puts a chapter at 00:00.
 *
 * **A drag on a chapter's start moves it**, stopping a frame short of its neighbours and of the
 * last frame and snapping as a Markup bar does — film start, play head, joins, film end; Alt for
 * none. One step a drag, none if it came back. Past a neighbour is `Move start…`'s job, never a
 * drag's. A press anywhere else on a chapter selects it; a right press opens its menu.
 *
 * One pointer handler for the lane, in its fixed coordinates, as `MarkupLane`'s.
 */
@Composable
internal fun ChapterLane(state: StripState, clips: List<TrimClip>, geometry: StripGeometry, view: TimelineView) {
    val ranges = state.chapters.onResult(clips, state.frameMs)
    val spans = drawnSpans(ranges, geometry, clips.totalMs(), with(LocalDensity.current) { TimelineTokens.chapterMinWidth.toPx() })
    val now by rememberUpdatedState(Triple(ranges, spans, geometry))
    var badge by remember { mutableStateOf<Pair<String, Offset>?>(null) }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(state) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (state.lane.pickedUp != null) return@awaitEachGesture
                    val (ranges, spans, layout) = now
                    val index = indexAt(ranges, spans, down.position.x) ?: return@awaitEachGesture
                    val hit = ranges.getOrNull(index)
                    down.consume()
                    val id = hit?.markId ?: return@awaitEachGesture state.addChapterAt(0L)
                    if (state.edits.selectedId != id) state.selectChapter(id)
                    val onStart = down.position.x - spans[index].left <= TimelineTokens.chapterHandleWidth.toPx() + 2f
                    if (!onStart) return@awaitEachGesture
                    val clips = state.clips
                    val marks = state.chapters
                    val frame = state.frameMs
                    val lo = ranges.getOrNull(index - 1)?.takeIf { it.markId != null }?.let { it.startMs + frame } ?: 0L
                    val hi = (ranges.getOrNull(index + 1)?.startMs ?: (clips.totalMs() - 1L)) - frame
                    val points = snapPoints(clips, state.playHeadMs)
                    val reach = (TimelineTokens.snapReach.toPx() / layout.pxPerMs).toLong()
                    var last = hit.startMs
                    var moved = false
                    try {
                        drag(down.id) { change ->
                            change.consume()
                            val dx = change.position.x - down.position.x
                            if (!moved && abs(dx) < viewConfiguration.touchSlop) return@drag
                            moved = true
                            val wanted = hit.startMs + (dx / layout.pxPerMs).toLong()
                            val snapped = if (currentEvent.keyboardModifiers.isAltPressed) null else snapTo(wanted, points, reach)
                            val at = (snapped ?: wanted).coerceIn(lo, hi.coerceAtLeast(lo))
                            view.guideMs = snapped?.takeIf { it == at }
                            badge = startLabel(at) to change.position
                            if (at != last) state.edits.preview(state.stripOp(clips, marks.moveTo(clips, id, at)))
                            last = at
                        }
                    } finally {
                        view.guideMs = null
                        badge = null
                        if (moved && last != hit.startMs) state.edits.commit() else if (moved) state.edits.cancel()
                    }
                }
            }
            .pointerInput(state) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type != PointerEventType.Press || !event.buttons.isSecondaryPressed) continue
                        val change = event.changes.first()
                        val (ranges, spans, _) = now
                        val id = indexAt(ranges, spans, change.position.x)?.let { ranges.getOrNull(it) }?.markId ?: continue
                        change.consume()
                        state.selectChapter(id)
                        view.menu.open(MenuTarget.Chapter(id))
                    }
                }
            }
            .testTag(CHAPTER_LANE_TAG)
    ) {
        if (ranges.isEmpty()) spans.single().visibleIn(geometry.viewPx)?.let { ChapterPlaceholder(it) }
        ranges.forEachIndexed { index, range ->
            val shown = spans[index].visibleIn(geometry.viewPx) ?: return@forEachIndexed
            val markId = range.markId
            if (markId == null) ChapterPlaceholder(shown)
            else ChapterCell(range, shown, markId == state.edits.selectedId, spans[index].left >= 0f)
        }
        badge?.let { (text, at) -> LaneBadge(text, at.x, at.y) }
    }
}

/** Which of [spans] is under [x] — with no chapters, the one placeholder, standing for no range. */
private fun indexAt(ranges: List<ChapterRange>, spans: List<ClipSpan>, x: Float): Int? =
    spans.indexOfLast { x >= it.left && x <= it.right + CELL_GAP_PX }.takeIf { it >= 0 && (ranges.isEmpty() || it < ranges.size) }

/**
 * Where the lane draws each of [ranges] — or, with none, the one placeholder over the whole film:
 * from its start to the next one's, a 2 px gap short, but **never narrower than [minPx]**, so a
 * chapter a frame long still shows and can be grabbed (reported 2026-12-05: one dragged onto the
 * film's last frames vanished from the lane). A cell too narrow grows leftwards, laid out from the
 * end back, so the last one stays inside the lane and none hides under the one after it.
 */
private fun drawnSpans(ranges: List<ChapterRange>, geometry: StripGeometry, totalMs: Long, minPx: Float): List<ClipSpan> {
    val stretches = ranges.ifEmpty { listOf(ChapterRange(0L, totalMs, "", null)) }
    var limit = Float.MAX_VALUE
    return stretches.asReversed().map { range ->
        val right = (geometry.xOf(range.endMs) - CELL_GAP_PX).coerceAtMost(limit)
        val left = geometry.xOf(range.startMs).coerceAtMost(right - minPx)
        limit = left - CELL_GAP_PX
        ClipSpan(left, right - left)
    }.asReversed()
}

/** `width: calc(… - 2px)`. */
private const val CELL_GAP_PX = 2f
