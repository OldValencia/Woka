package com.woka.feature.viewer.shell

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/**
 * Find's keys, ahead of the viewer's own (R111-103): Ctrl+F (⌘F) opens the bar on a PDF's pages,
 * or focuses its field again; Esc closes it while the field does not have the keys.
 */
internal fun findKey(state: MediaViewerState, event: KeyEvent): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    if (event.key == Key.F && (event.isCtrlPressed || event.isMetaPressed) && state.findable) {
        state.finding = true
        state.findEvent.raise()
        return true
    }
    if (event.key == Key.Escape && state.finding && !state.typing) {
        state.finding = false
        return true
    }
    return false
}
