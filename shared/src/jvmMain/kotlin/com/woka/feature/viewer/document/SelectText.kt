package com.woka.feature.viewer.document

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput

/** The last press on text, to tell a double-click from two clicks. */
private class LastTap(var page: Int = -1, var glyph: Int = -1, var atMs: Long = 0L)

/**
 * Selection on page [page]'s sheet (R111-129), at [scale] px per point. A press on its text, then a
 * drag, selects from the glyph pressed to the glyph nearest the pointer; a double-click selects a
 * word; a right click with a selection opens its menu, and on another page that page's menu
 * (R111-110). A press off the text clears the selection
 * and is left unconsumed, so the scroll's pan takes it. The pointer is an I-beam over text.
 *
 * Links (R111-130): the pointer is a hand over one, and its hint shows. A click on it follows it; a
 * press on it that moves is a selection drag if it started on text, and nothing otherwise.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Modifier.selectText(page: Int, scale: Float, marks: PageMarks): Modifier {
    var icon by remember { mutableStateOf(PointerIcon.Default) }
    val last = remember { LastTap() }
    val selection = marks.selection
    val links = marks.links
    return this
        .onPointerEvent(PointerEventType.Move) { event ->
            val at = event.changes.first().position
            val link = links.cached(page)?.linkAt(at.x / scale, at.y / scale)
            val overText = marks.texts.cached(page)?.glyphAt(at.x / scale, at.y / scale) != null
            icon = if (link != null) PointerIcon.Hand else if (overText) PointerIcon.Text else PointerIcon.Default
            links.hover = link?.let { LinkHover(page, it, at) } ?: links.hover?.takeUnless { it.page == page }
        }
        .onPointerEvent(PointerEventType.Exit) {
            if (links.hover?.page == page) links.hover = null
        }
        .pointerHoverIcon(icon)
        .pointerInput(page, scale, marks) {
            awaitEachGesture {
                // Any button: `awaitFirstDown` waits for the primary one, and a right click opens the menu.
                var event = awaitPointerEvent()
                while (event.type != PointerEventType.Press) event = awaitPointerEvent()
                val down = event.changes.first()
                if (event.buttons.isSecondaryPressed) {
                    // On the selection's page its menu; on any other page the page's (R111-110).
                    if (selection.page == page) {
                        selection.pageMenu = null
                        selection.menuAt = down.position
                    } else {
                        selection.menuAt = null
                        selection.pageMenu = PageMenuAt(page, down.position)
                    }
                    down.consume()
                    return@awaitEachGesture
                }
                val x = down.position.x / scale
                val y = down.position.y / scale
                val link = links.cached(page)?.linkAt(x, y)
                val text = marks.texts.cached(page)
                val glyph = text?.glyphAt(x, y)
                if (link != null) {
                    down.consume()
                    if (releasedInPlace(down.position, viewConfiguration.touchSlop)) {
                        links.follow(link)
                        return@awaitEachGesture
                    }
                }
                if (text == null || glyph == null) {
                    if (link == null) selection.clear()
                    return@awaitEachGesture
                }
                down.consume()
                val now = down.uptimeMillis
                if (last.page == page && last.glyph == glyph && now - last.atMs < viewConfiguration.doubleTapTimeoutMillis) {
                    selection.select(page, text.wordAt(glyph))
                    last.page = -1
                    return@awaitEachGesture
                }
                last.page = page
                last.glyph = glyph
                last.atMs = now
                selection.clear()
                dragSelection(down.position, viewConfiguration.touchSlop) { at ->
                    if (selection.page != page) selection.start(page, glyph)
                    text.nearestGlyph(at.x / scale, at.y / scale)?.let { selection.moveTo(it) }
                }
            }
        }
}

/** Waits for the press to lift: true when it lifts within [slop] of [from], false once it moves past. */
private suspend fun AwaitPointerEventScope.releasedInPlace(from: Offset, slop: Float): Boolean {
    while (true) {
        val change = awaitPointerEvent().changes.first()
        if (!change.pressed) {
            change.consume()
            return true
        }
        if ((change.position - from).getDistance() > slop) return false
        change.consume()
    }
}

/** Follows the pressed pointer until it lifts, calling [onMove] once it has moved past [slop]. */
private suspend fun AwaitPointerEventScope.dragSelection(from: Offset, slop: Float, onMove: (Offset) -> Unit) {
    var dragging = false
    while (true) {
        val event: PointerEvent = awaitPointerEvent()
        val change = event.changes.first()
        if (!change.pressed) return
        if (!dragging && (change.position - from).getDistance() > slop) dragging = true
        if (dragging) {
            onMove(change.position)
            change.consume()
        }
    }
}
