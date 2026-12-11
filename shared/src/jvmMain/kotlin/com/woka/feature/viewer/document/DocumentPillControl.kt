package com.woka.feature.viewer.document

import androidx.compose.runtime.Immutable
import com.woka.core.data.MediaItem
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.openFind

/**
 * What a PDF's buttons in the pill show and do: how many pages a row holds, and how to change it
 * (R111-120); whether find's bar is open, and how to open it (R111-103); whether Contents is offered
 * and open, and its toggle (R111-131); whether night reading is on, and its toggle (R111-132); how
 * to start a presentation (R111-133).
 */
@Immutable
data class PagesAcrossControl(
    val value: Int,
    val finding: Boolean = false,
    val onFind: () -> Unit = {},
    val contents: Boolean = false,
    val hasContents: Boolean = false,
    val onContents: () -> Unit = {},
    val night: Boolean = false,
    val onNight: () -> Unit = {},
    val onPresent: () -> Unit = {},
    val onChange: (Int) -> Unit
)

/**
 * The control for the open file: a PDF's, wired to the viewer's state and to night reading, which
 * is the reader's setting ([night], [setNight]); nothing for the rest or a locked PDF.
 */
fun pagesAcrossFor(
    state: MediaViewerState,
    item: MediaItem?,
    night: Boolean = false,
    setNight: (Boolean) -> Unit = {}
): PagesAcrossControl? {
    if (item !is MediaItem.Document || state.documentLocked) return null
    return PagesAcrossControl(
        value = state.pagesAcross,
        finding = state.finding,
        onFind = { state.openFind() },
        contents = state.contents,
        hasContents = state.hasContents,
        onContents = { state.contents = !state.contents },
        night = night,
        onNight = { setNight(!night) },
        onPresent = { state.presenting = true }
    ) { state.pagesAcross = it }
}
