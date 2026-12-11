package com.woka.feature.viewer.document

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.rememberWindowState
import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.pdf.PdfPageSize
import com.woka.core.system.AwakeLevel
import com.woka.core.system.KeepAwakeWhile
import com.woka.core.ui.icons.appWindowIcon
import com.woka.feature.viewer.shell.MediaViewerState
import java.io.File

/**
 * [file]'s presentation while [MediaViewerState.presenting], from the page in the position label;
 * on leaving, the viewer scrolls to the page that was on screen (R111-133).
 */
@Composable
internal fun PresentationOf(
    file: File,
    sizes: List<PdfPageSize>,
    state: MediaViewerState,
    dependencies: DocumentDependencies,
    marks: PageMarks
) {
    if (!state.presenting) return
    val night = dependencies.settings.settings.collectAsState().value.pdfNightReading
    PresentationWindow(file, sizes, state.frameIndex, night, dependencies.bitmaps, marks.pictures) { page ->
        state.presenting = false
        marks.links.jumpTo(PdfLinkTarget.Place(page, null))
    }
}

/**
 * A presentation of [file] (R111-133): a window of its own over the whole screen, from page [start].
 * The turning keys go through [presentationMove]; Esc, Exit and closing the window call [onExit]
 * with the page on screen. The display stays on while it is up, as for a film.
 */
@Composable
internal fun PresentationWindow(
    file: File,
    sizes: List<PdfPageSize>,
    start: Int,
    night: Boolean,
    bitmaps: PageBitmaps,
    pictures: PagePictures,
    onExit: (Int) -> Unit
) {
    var page by remember(file) { mutableStateOf(start.coerceIn(0, sizes.lastIndex)) }
    Window(
        onCloseRequest = { onExit(page) },
        undecorated = true,
        resizable = false,
        state = rememberWindowState(placement = WindowPlacement.Fullscreen),
        title = file.name,
        icon = appWindowIcon(),
        onPreviewKeyEvent = { presentationKey(it, page, sizes.size, { to -> page = to }) { onExit(page) } }
    ) {
        // Created while the main window is active: without this it never gets the keys.
        LaunchedEffect(Unit) {
            window.toFront()
            window.requestFocus()
        }
        KeepAwakeWhile(AwakeLevel.Display, file) { true }
        PresentationContent(file, sizes, page, night, bitmaps, pictures, onPage = { page = it }, onExit = { onExit(page) })
    }
}

/** A key in the presentation's window: Esc leaves, a turning key turns; whether it was taken. */
private fun presentationKey(event: KeyEvent, page: Int, count: Int, onPage: (Int) -> Unit, onExit: () -> Unit): Boolean {
    if (event.key == Key.Escape) {
        if (event.type == KeyEventType.KeyDown) onExit()
        return true
    }
    val to = presentationMove(event.key, event.isShiftPressed, page, count) ?: return false
    if (event.type == KeyEventType.KeyDown) onPage(to)
    return true
}
