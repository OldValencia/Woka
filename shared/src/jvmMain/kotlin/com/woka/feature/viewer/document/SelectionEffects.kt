package com.woka.feature.viewer.document

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.utils.copyTextToClipboard
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.openFind
import java.io.File

/**
 * [file]'s find, page text, selection, links and pictures, with the menus' Copy, Find and Copy page,
 * one per file.
 */
@Composable
internal fun rememberPageMarks(
    file: File,
    state: MediaViewerState,
    bitmaps: PageBitmaps,
    documents: PdfDocumentCache
): PageMarks = remember(file) {
    val texts = PageTexts { bitmaps.searchable(file, it) }
    val selection = DocumentSelection()
    PageMarks(
        find = DocumentFind(),
        texts = texts,
        selection = selection,
        links = DocumentLinks(read = { bitmaps.links(file, it) }, browse = { state.browse(it) }),
        onCopy = { state.selectionCopy.raise() },
        onFind = { state.openFind(selection.text(texts) ?: selection.preview(texts)) },
        onCopyPage = { copyPage(documents, file, it) },
        pictures = PagePictures { readPictures(documents, file, it) }
    )
}

/**
 * The selection and the viewer (R111-129): its text is published for Ctrl+F's seed and to tell
 * there is one, all of it once its pages are read and its start until then; Esc's
 * [MediaViewerState.selectionCleared] and opening find drop it; leaving the file forgets it. Ctrl+C
 * with nothing selected, [MediaViewerState.pageCopy], copies the page in the position label (R111-110).
 * Ctrl+A selects all [pageCount] pages; Copy reads each page of the selection, kept or not (1.1.2).
 */
@Composable
internal fun SelectionEffects(marks: PageMarks, state: MediaViewerState, pageCount: Int) {
    LaunchedEffect(marks) {
        snapshotFlow { marks.selection.text(marks.texts) ?: marks.selection.preview(marks.texts) }
            .collect { state.selectedText = it }
    }
    LaunchedEffect(marks, state.selectionCleared.seq) { marks.selection.clear() }
    val alls = remember(marks) { state.selectAll.seq }
    LaunchedEffect(marks, state.selectAll.seq) {
        if (state.selectAll.seq != alls) marks.selection.extend(PageGlyph(0, 0), PageGlyph(pageCount - 1, Int.MAX_VALUE))
    }
    val copied = remember(marks) { state.selectionCopy.seq }
    LaunchedEffect(marks, state.selectionCopy.seq) {
        if (state.selectionCopy.seq != copied) marks.selection.fullText(marks.texts)?.let { copyTextToClipboard(it) }
    }
    // Keyed on the count, so the file's first frame does not copy: a raise is a change after it.
    val copies = remember(marks) { state.pageCopy.seq }
    LaunchedEffect(marks, state.pageCopy.seq) {
        if (state.pageCopy.seq != copies) marks.onCopyPage(state.frameIndex)
    }
    LaunchedEffect(marks, state.finding) {
        if (state.finding) marks.selection.clear()
    }
    DisposableEffect(marks) {
        onDispose {
            state.selectedText = null
            state.findSeed = null
        }
    }
}
