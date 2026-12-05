package com.woka.feature.editor.engine.video

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.woka.feature.editor.EditorUndoToast
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.isFreeAt
import com.woka.feature.editor.tools.trim.landed
import com.woka.feature.editor.tools.trim.moveTo
import com.woka.feature.editor.tools.trim.totalMs
import java.awt.Cursor

internal const val CHAPTER_PICKUP_TAG = "editor-chapter-pickup"

/** Lifts chapter [id] to follow the pointer (`Move start…`, R110-004); the lane says how to place it. */
internal fun StripState.pickUpChapter(id: String) {
    lane.pickedUp = id
    EditorUndoToast.say("Move the pointer to where the chapter should start, then click. Esc cancels.")
}

/** Where the tracks are in the window, for a picked-up chapter to know a click inside them. */
internal fun Modifier.pickUpBounds(lane: ChapterLaneState) = onGloballyPositioned { lane.tracksInWindow = it.boundsInWindow() }

/**
 * A picked-up chapter (`chapters.js` `movePickup`): its start follows the pointer over the
 * timeline **ignoring its neighbours**, so it can pass them and the order changes — the one way a
 * chapter moves past another; a drag never does. It cannot land on another start or on the last
 * frame, and the badge then says why. A click on the timeline drops it there as one step; Esc, a
 * click anywhere else or a right press puts it back.
 *
 * **A window-wide focusable popup**, so the click outside the timeline that cancels reaches it, Esc
 * reaches it before the editor's own Esc, and nothing under it acts on the same click.
 */
@Composable
internal fun ChapterPickUp(state: StripState, clips: List<TrimClip>, view: TimelineView) {
    val id = state.lane.pickedUp ?: return
    val marks = remember(id) { state.chapters }
    val start = remember(id) { state.landedAt(id) }
    var last by remember(id) { mutableStateOf(start) }
    var badge by remember(id) { mutableStateOf<Pair<String, Offset>?>(null) }
    val focus = remember { FocusRequester() }
    val end = { place: Boolean ->
        state.lane.pickedUp = null
        view.guideMs = null
        EditorUndoToast.dismiss()
        if (place && last != start) state.edits.commit() else state.edits.cancel()
    }
    Popup(popupPositionProvider = WholeWindow, onDismissRequest = { end(false) }, properties = PopupProperties(focusable = true)) {
        Box(
            Modifier
                .fillMaxSize()
                .testTag(CHAPTER_PICKUP_TAG)
                .focusRequester(focus)
                .focusable()
                .onPreviewKeyEvent { event -> (event.key == Key.Escape).also { if (it) end(false) } }
                .pointerHoverIcon(PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR)))
                .pointerInput(id) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.first()
                            change.consume()
                            val bounds = state.lane.tracksInWindow
                            val inside = bounds.contains(change.position)
                            if (event.type == PointerEventType.Press) return@awaitPointerEventScope end(event.buttons.isPrimaryPressed && inside)
                            val geometry = view.geometry ?: continue
                            if (event.type != PointerEventType.Move || !inside) continue
                            val wanted = geometry.timelineAt(change.position.x - bounds.left - TimelineTokens.labelWidth.toPx())
                            val reach = (TimelineTokens.snapReach.toPx() / geometry.pxPerMs).toLong()
                            val snapped = if (event.keyboardModifiers.isAltPressed) null else snapTo(wanted, snapPoints(clips, state.playHeadMs), reach)
                            val at = (snapped ?: wanted).coerceAtMost(clips.totalMs() - state.frameMs - 1L)
                            val free = marks.isFreeAt(clips, at, state.frameMs, except = id)
                            view.guideMs = snapped?.takeIf { free && it == at }
                            badge = (if (free) startLabel(at) else "Another chapter starts here") to change.position
                            if (free && at != last) state.edits.preview(state.stripOp(clips, marks.moveTo(clips, id, at)))
                            if (free) last = at
                        }
                    }
                }
        ) {
            badge?.let { (text, at) -> LaneBadge(text, at.x, at.y) }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}

/** Where chapter [id] starts on the result now, or -1 for a mark this cut hides. */
private fun StripState.landedAt(id: String): Long =
    chapters.landed(clips, frameMs).firstOrNull { it.mark.id == id }?.atMs ?: -1L

/** The popup over the whole window, from its top-left corner. */
private object WholeWindow : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
        IntOffset.Zero
}
