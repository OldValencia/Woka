package com.woka.support

import com.woka.feature.viewer.document.DocumentFind
import com.woka.feature.viewer.document.DocumentLinks
import com.woka.feature.viewer.document.DocumentSelection
import com.woka.feature.viewer.document.PageMarks
import com.woka.feature.viewer.document.PagePictures
import com.woka.feature.viewer.document.PageTexts

/** What a presentation draws a page with, outside the viewer: no text, links or pictures, by day. */
fun presentationMarks(): PageMarks = PageMarks(
    find = DocumentFind(),
    texts = PageTexts { null },
    selection = DocumentSelection(),
    links = DocumentLinks(read = { null }, browse = {}),
    onCopy = {},
    onFind = {},
    pictures = PagePictures { null }
)
