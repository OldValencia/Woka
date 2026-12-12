package com.woka.feature.viewer.document

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced

/** The last press on text, to tell a double- or a triple-click from single ones; [count] in a row. */
private class LastTap(var page: Int = -1, var glyph: Int = -1, var atMs: Long = 0L, var count: Int = 0)

/**
 * Selection on page [page]'s sheet (R111-129), at [scale] px per point. A press on its text, then a
 * drag, selects from the glyph pressed to the glyph nearest the pointer, on any page (`selectAcross`,
 * 1.1.2, which follows the drag); a double-click selects a word, a triple-click its line, and a
 * Shift+click selects from the selection's start, or the last click, to there (1.1.2); a right
 * click on a page of the
 * selection opens its menu, and on another page that page's menu (R111-110). The sheet's place is
 * kept in [PageMarks.sheets] while it is on the stage. A press off the text clears the selection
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
    val placed = remember { StageViewport() }
    DisposableEffect(page, marks) { onDispose { marks.sheets.forget(page, placed.coordinates) } }
    return this
        .onPlaced {
            placed.coordinates = it
            marks.sheets.put(page, it)
        }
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
                    if (page in selection.pages) {
                        selection.pageMenu = null
                        selection.menu = PageMenuAt(page, down.position)
                    } else {
                        selection.menu = null
                        selection.pageMenu = PageMenuAt(page, down.position)
                    }
                    down.consume()
                    return@awaitEachGesture
                }
                val x = down.position.x / scale
                val y = down.position.y / scale
                val text = marks.texts.cached(page)
                // Shift+click, on text or off it, a link's too: from the start to the glyph nearest.
                val from = selection.anchor ?: selection.caret
                val nearest = text?.nearestGlyph(x, y)
                if (event.keyboardModifiers.isShiftPressed && from != null && nearest != null) {
                    down.consume()
                    selection.extend(from, PageGlyph(page, nearest))
                    return@awaitEachGesture
                }
                val link = links.cached(page)?.linkAt(x, y)
                val glyph = text?.glyphAt(x, y)
                if (link != null) {
                    down.consume()
                    if (releasedInPlace(down.position, viewConfiguration.touchSlop)) {
                        links.follow(link)
                        return@awaitEachGesture
                    }
                }
                if (text == null || glyph == null) {
                    if (link == null) {
                        selection.clear()
                        selection.caret = null
                    }
                    return@awaitEachGesture
                }
                down.consume()
                val now = down.uptimeMillis
                val again = last.page == page && last.glyph == glyph && now - last.atMs < viewConfiguration.doubleTapTimeoutMillis
                last.count = if (again) last.count % 3 + 1 else 1
                last.page = page
                last.glyph = glyph
                last.atMs = now
                when (last.count) {
                    2 -> selection.select(page, text.wordAt(glyph))
                    3 -> selection.select(page, text.lineAt(glyph))
                    else -> {
                        selection.clear()
                        selection.caret = PageGlyph(page, glyph)
                        selection.pressed = PageGlyph(page, glyph)
                    }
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
