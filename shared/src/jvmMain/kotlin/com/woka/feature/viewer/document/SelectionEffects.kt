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
        onCopy = { selection.text(texts)?.let { copyTextToClipboard(it) } },
        onFind = { state.openFind(selection.text(texts)) },
        onCopyPage = { copyPage(documents, file, it) },
        pictures = PagePictures { readPictures(documents, file, it) }
    )
}

/**
 * The selection and the viewer (R111-129): its text is published for Ctrl+C and Ctrl+F; Esc's
 * [MediaViewerState.selectionCleared] and opening find drop it; leaving the file forgets it. Ctrl+C
 * with nothing selected, [MediaViewerState.pageCopy], copies the page in the position label (R111-110).
 */
@Composable
internal fun SelectionEffects(marks: PageMarks, state: MediaViewerState) {
    LaunchedEffect(marks) {
        snapshotFlow { marks.selection.text(marks.texts) }.collect { state.selectedText = it }
    }
    LaunchedEffect(marks, state.selectionCleared.seq) { marks.selection.clear() }
    // A selection over pages not on screen: their text, to copy it (1.1.2).
    LaunchedEffect(marks, marks.selection.pages) {
        for (page in marks.selection.pages) marks.texts.get(page)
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
