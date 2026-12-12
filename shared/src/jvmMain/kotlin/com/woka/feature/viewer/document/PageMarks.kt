package com.woka.feature.viewer.document

import androidx.compose.ui.geometry.Offset

/**
 * What goes over a sheet besides its pixels: find's hits while [finding], the selection, the
 * selection's menu actions, and the links (R111-130); and how the pixels are drawn, darkened with
 * their [pictures] as they are while [night] (R111-132). One per file, copied when [finding] or
 * [night] changes.
 */
data class PageMarks(
    val find: DocumentFind,
    val texts: PageTexts,
    val selection: DocumentSelection,
    val links: DocumentLinks,
    val finding: Boolean = false,
    val onCopy: () -> Unit,
    val onFind: () -> Unit,
    val onCopyPage: (Int) -> Unit = {},
    val pictures: PagePictures,
    val night: Boolean = false,
    val sheets: SheetPlaces = SheetPlaces()
)

/** Where a page's menu opened: page [page], at [at] in its sheet. */
data class PageMenuAt(val page: Int, val at: Offset)
