package com.woka.feature.viewer.document

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import com.woka.core.utils.copyTextToClipboard
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.openFind
import java.io.File

/** [file]'s find, page text, selection and links, with the selection menu's Copy and Find, one per file. */
@Composable
internal fun rememberPageMarks(file: File, state: MediaViewerState, bitmaps: PageBitmaps): PageMarks = remember(file) {
    val texts = PageTexts { bitmaps.searchable(file, it) }
    val selection = DocumentSelection()
    PageMarks(
        find = DocumentFind(),
        texts = texts,
        selection = selection,
        links = DocumentLinks(read = { bitmaps.links(file, it) }, browse = { state.browse(it) }),
        onCopy = { selection.text(texts)?.let { copyTextToClipboard(it) } },
        onFind = { state.openFind(selection.text(texts)) }
    )
}

/**
 * The selection and the viewer (R111-129): its text is published for Ctrl+C and Ctrl+F; Esc's
 * [MediaViewerState.selectionCleared] and opening find drop it; leaving the file forgets it.
 */
@Composable
internal fun SelectionEffects(marks: PageMarks, state: MediaViewerState) {
    LaunchedEffect(marks) {
        snapshotFlow { marks.selection.text(marks.texts) }.collect { state.selectedText = it }
    }
    LaunchedEffect(marks, state.selectionCleared.seq) { marks.selection.clear() }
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
