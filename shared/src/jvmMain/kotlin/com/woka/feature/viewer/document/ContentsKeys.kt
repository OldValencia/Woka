package com.woka.feature.viewer.document

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.woka.core.pdf.PdfLinkTarget
import com.woka.feature.viewer.shell.MediaViewerState

/**
 * Contents while it is open (R111-131, folding and keys 1.1.2): each opening unfolds the branch of
 * the page in view and gives its row the keyboard; while a row has it, ↑ ↓ → ← Home End move and
 * fold, Enter goes to the entry, Esc closes. A jump from the panel can be gone back from (R111-134).
 */
@Composable
internal fun ContentsOf(contents: DocumentContents, state: MediaViewerState, links: DocumentLinks) {
    val onPick: (PdfLinkTarget.Place) -> Unit = { links.jumpTo(it, remembers = true) }
    val onClose = { state.contents = false }
    val loaded = contents.entries != null
    LaunchedEffect(contents, loaded) { contents.opened(state.frameIndex) }
    val pick by rememberUpdatedState(onPick)
    DisposableEffect(contents, state) {
        state.contentsKey = { event -> contentsKey(contents, event, pick, onClose) }
        onDispose {
            state.contentsKey = null
            contents.focus = null
        }
    }
    ContentsPanel(contents, state.frameIndex, onPick, onClose)
}

/**
 * Marks the entry a jump went to (1.1.2): with two pages or more across, or a few entries on a page,
 * the page in view's entry is not the one picked. Kept while its page is on screen, Contents open or
 * not; going back is not a jump to mark.
 */
@Composable
internal fun PickedEntryEffect(contents: DocumentContents, links: DocumentLinks, state: MediaViewerState) {
    LaunchedEffect(contents, links.jump) {
        val jump = links.jump ?: return@LaunchedEffect
        if (!jump.remembers) return@LaunchedEffect
        contents.jumped(jump.target)
        // Its page may be on screen already, and the pages shown may not change.
        contents.shown(state.pagesShown)
    }
    LaunchedEffect(contents, state.pagesShown) { contents.shown(state.pagesShown) }
}

/** [event] for the row with the keyboard: true when Contents took it. Keys with a modifier pass on. */
private fun contentsKey(
    contents: DocumentContents,
    event: KeyEvent,
    onPick: (PdfLinkTarget.Place) -> Unit,
    onClose: () -> Unit
): Boolean {
    val focus = contents.focus ?: return false
    if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed || event.isShiftPressed) return false
    val tree = when (event.key) {
        Key.DirectionUp -> TreeKey.Up
        Key.DirectionDown -> TreeKey.Down
        Key.MoveHome -> TreeKey.Home
        Key.MoveEnd -> TreeKey.End
        Key.DirectionRight -> TreeKey.Right
        Key.DirectionLeft -> TreeKey.Left
        else -> null
    }
    when {
        tree != null -> return contents.step(tree)
        event.key == Key.Enter || event.key == Key.NumPadEnter -> contents.entries?.getOrNull(focus)?.place?.let(onPick)
        event.key == Key.Escape -> onClose()
        else -> return false
    }
    return true
}

/** A press on the pages takes the keyboard back from Contents (`#viewer/pdf-contents-keys`). */
internal fun Modifier.releasesContentsKeys(contents: DocumentContents): Modifier = pointerInput(contents) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        contents.focus = null
    }
}
