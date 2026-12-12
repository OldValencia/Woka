package com.woka.feature.viewer.shell

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/** How long a query a selection makes, at most. */
private const val SEED_LENGTH = 128

/**
 * A PDF's keys, ahead of the viewer's own. Find (R111-103): Ctrl+F (⌘F) opens the bar on a PDF's
 * pages, or focuses its field again; Esc closes it while the field does not have the keys. The
 * selection (R111-129): Ctrl+C copies it, Ctrl+F finds it, Esc clears it. With nothing selected,
 * Ctrl+C copies the page (R111-110). Ctrl+A selects every page's text (1.1.2). A field with the keys keeps Ctrl+C and Esc for itself. F5
 * starts a presentation of a PDF's pages (R111-133). Alt+← goes back after a jump while the way back
 * is offered, and is left to change file when it is not (R111-134). Contents, while a row of it has
 * the keyboard, takes its keys first (1.1.2).
 */
internal fun documentKey(state: MediaViewerState, event: KeyEvent): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    if (!state.typing && state.contentsKey?.invoke(event) == true) return true
    val ctrl = event.isCtrlPressed || event.isMetaPressed
    val selected = state.selectedText.takeUnless { state.typing }
    when {
        ctrl && event.key == Key.F && state.findable -> state.openFind(selected)
        ctrl && event.key == Key.C && selected != null -> state.selectionCopy.raise()
        ctrl && event.key == Key.A && !state.typing && state.findable -> state.selectAll.raise()
        // Nothing selected: the page in the position label, as a picture (R111-110). Not while a
        // field has the keys, and not on a locked PDF, whose Ctrl+C still copies the file.
        ctrl && event.key == Key.C && !state.typing && state.findable -> state.pageCopy.raise()
        event.key == Key.Escape && state.finding && !state.typing -> state.finding = false
        event.key == Key.Escape && selected != null -> state.selectionCleared.raise()
        event.key == Key.F5 && state.findable && !state.typing -> state.presenting = true
        event.isAltPressed && event.key == Key.DirectionLeft && state.canGoBack && !state.typing -> state.goBack.raise()
        else -> return false
    }
    return true
}

/**
 * Opens find's bar, or focuses its field again; with [seed], the bar searches for it, its white
 * space collapsed and at most [SEED_LENGTH] characters long.
 */
internal fun MediaViewerState.openFind(seed: String? = null) {
    if (!findable) return
    findSeed = seed?.replace(Regex("\\s+"), " ")?.trim()?.take(SEED_LENGTH)
    finding = true
    findEvent.raise()
}
