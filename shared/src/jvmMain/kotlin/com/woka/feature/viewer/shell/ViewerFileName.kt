package com.woka.feature.viewer.shell

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.theme.Theme

internal const val VIEWER_FILE_NAME_TAG = "viewer-file-name"

/**
 * The open file's name beside Back (`#viewer-filename`, R110-003): the base name
 * gives way to an ellipsis and the extension stays, so `holiday-….jpg` still says
 * what kind of file it is. The whole name is on hover and to a screen reader.
 *
 * The windowed viewer's own: fullscreen and PiP draw no header, and the editor puts
 * Cancel, Undo and Redo in this slot instead.
 */
@Composable
internal fun ViewerFileName(name: String, modifier: Modifier = Modifier) {
    val (base, extension) = remember(name) { splitExtension(name) }
    val style = TextStyle(color = Theme.colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    ViewerTooltip(name, modifier = modifier) {
        Row(
            modifier = Modifier
                .padding(start = 4.dp)
                .testTag(VIEWER_FILE_NAME_TAG)
                .clearAndSetSemantics { contentDescription = name },
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                base,
                modifier = Modifier.weight(1f, fill = false),
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            BasicText(extension, style = style, maxLines = 1, softWrap = false)
        }
    }
}

/** `name.ext` → `name` and `.ext`; a leading dot is part of the name, as `.gitignore` is. */
internal fun splitExtension(name: String): Pair<String, String> {
    val at = name.lastIndexOf('.')
    return if (at > 0) name.substring(0, at) to name.substring(at) else name to ""
}
