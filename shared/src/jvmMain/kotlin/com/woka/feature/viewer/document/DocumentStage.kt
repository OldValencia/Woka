package com.woka.feature.viewer.document

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.woka.core.data.ReadingPosition
import com.woka.core.data.SettingsRepository
import com.woka.core.pdf.PdfDocumentCache
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.SizeMode
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File

/** Resolved here rather than threaded down, as `HdrModeControl` resolves its own. */
internal class DocumentDependencies : KoinComponent {
    val bitmaps: PageBitmaps by inject()
    val documents: PdfDocumentCache by inject()
    val settings: SettingsRepository by inject()
}

/** How far the owner's notice moves down while find's bar is open, so a narrow stage shows both. */
private val FIND_BAR_ROOM = 54.dp

/** The stage's root, tagged for tests. */
const val DOCUMENT_STAGE_TAG = "document-stage"

/**
 * A PDF read as a scroll of pages (R111-120), in `MediaViewerContent`'s place; the toolbar, the
 * strip and the pill stay the viewer's. It opens the document for its page sizes, puts the stored
 * reading position into the viewer's state, and only then draws [DocumentScroll], so a file does
 * not open at page 1 and jump.
 *
 * A file that does not open draws nothing, and a protected one its password form (R111-102). What
 * the owner restricted is said over the pages until `OK` (R111-128). Find's bar is top-right while
 * it is open (R111-103). A drag over a page's text selects it (R111-129). Contents lists the outline on
 * the left while it is open (R111-131). After a jump, the way back is under the position (R111-134).
 */
@Composable
internal fun DocumentStage(
    file: File,
    state: MediaViewerState,
    onSizeModeChange: (SizeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val dependencies = remember { DocumentDependencies() }
    // Bumped by the right password, so the file is opened again, now with it (R111-102).
    var unlocks by remember(file) { mutableStateOf(0) }
    var opening by remember(file) { mutableStateOf<DocumentOpening?>(null) }
    LaunchedEffect(file, unlocks) { opening = dependencies.bitmaps.opening(file) }
    LaunchedEffect(opening) {
        state.documentLocked = opening == DocumentOpening.Locked
        state.findable = opening is DocumentOpening.Pages
    }
    DisposableEffect(file) {
        onDispose {
            state.documentLocked = false
            state.typing = false
            state.finding = false
            state.presenting = false
            state.findable = false
            state.contents = false
            state.hasContents = false
        }
    }
    if (opening == DocumentOpening.Locked) {
        DocumentPassword(file, state, dependencies.bitmaps, modifier) { unlocks++ }
        return
    }
    val pages = opening as? DocumentOpening.Pages
    val sizes = pages?.sizes?.takeIf { it.isNotEmpty() } ?: return
    // `OK` hides the owner's restrictions while this file is shown; opened again, they show again.
    var noticed by remember(file) { mutableStateOf(false) }
    val marks = rememberPageMarks(file, state, dependencies.bitmaps, dependencies.documents)
    val contents = remember(file) { DocumentContents { readOutline(dependencies.documents, file) } }
    // Read as the pages open, not when the panel does: the pill offers Contents only for an outline.
    LaunchedEffect(contents) {
        contents.load()
        state.hasContents = !contents.entries.isNullOrEmpty()
    }
    FindSearchEffect(marks.find, marks.texts, sizes.size, state)
    SelectionEffects(marks, state)
    var opened by remember(file) { mutableStateOf<ReadingPosition?>(null) }
    LaunchedEffect(file, sizes) {
        val stored = dependencies.settings.settings.value.readingPositions[file.absolutePath]
        val position = stored?.takeIf { it.page in sizes.indices } ?: ReadingPosition(pages = sizes.size)
        state.pagesAcross = position.across.coerceIn(1, MAX_ACROSS)
        state.frameIndex = position.page
        opened = position
    }
    val start = opened ?: return
    PresentationOf(file, sizes, state, dependencies, marks)
    // One instance per file: what is saved when it leaves is that file's position, not the next's.
    Box(modifier.fillMaxSize()) {
        key(file) {
            DocumentScroll(
                file = file,
                pages = sizes,
                opening = start,
                state = state,
                dependencies = dependencies,
                marks = marks,
                onSizeModeChange = onSizeModeChange
            )
        }
        if (pages.restrictions.isNotEmpty() && !noticed) {
            val below = if (state.finding) FIND_BAR_ROOM else 0.dp
            // Centred over the pages, right of Contents while it is open (the author, 2026-12-11).
            val beside = if (state.contents) CONTENTS_PANEL_END else 0.dp
            RestrictionNotice(pages.restrictions, { noticed = true }, Modifier.align(Alignment.TopCenter).padding(start = beside, top = below))
        }
        if (state.finding) FindBar(marks.find, state, Modifier.align(Alignment.TopEnd))
        BackNoticeOf(marks.links, state, Modifier.align(Alignment.TopEnd))
        if (state.contents) {
            val current = contents.entries?.let { currentEntry(it, state.frameIndex) }
            ContentsPanel(contents.entries, current, { marks.links.jumpTo(it, remembers = true) }) { state.contents = false }
        }
    }
}
