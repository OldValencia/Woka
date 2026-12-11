package com.woka.feature.viewer.document

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.components.ContextMenuPopup
import com.woka.core.ui.components.DropdownItem
import com.woka.core.ui.theme.Theme
import kotlin.math.roundToInt

/** The menu, for tests. */
const val PDF_SELECTION_MENU_TAG = "pdf-selection-menu"

/** How much of the selection the Find item quotes before it cuts with "…". */
private const val QUOTED = 20

/** Wide enough for Find with [QUOTED] characters and its key on one line; `.context-menu` is 216 px at least. */
private val MENU_WIDTH = 280.dp

/** `Find “…”`: the selection quoted, its white space collapsed, cut at [QUOTED] characters. */
fun findLabel(text: String): String {
    val flat = text.replace(Regex("\\s+"), " ").trim()
    val quoted = if (flat.length > QUOTED) flat.take(QUOTED).trimEnd() + "…" else flat
    return "Find “$quoted”"
}

/**
 * The selection's menu (`.context-menu`, `#viewer/pdf-select`, R111-129), at [at] in the sheet it
 * opened on: Copy and Find "…", each with its key.
 */
@Composable
internal fun SelectionMenu(at: Offset, text: String, onCopy: () -> Unit, onFind: () -> Unit, onDismiss: () -> Unit) {
    ContextMenuPopup(offset = IntOffset(at.x.roundToInt(), at.y.roundToInt()), onDismiss = onDismiss, width = MENU_WIDTH) {
        Column(Modifier.testTag(PDF_SELECTION_MENU_TAG)) {
            MenuRow("Copy", "Ctrl+C") {
                onDismiss()
                onCopy()
            }
            MenuRow(findLabel(text), "Ctrl+F") {
                onDismiss()
                onFind()
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, key: String, onClick: () -> Unit) {
    DropdownItem(
        text = label,
        trailing = { BasicText(key, style = TextStyle(Theme.colors.textTertiary, 12.sp), softWrap = false, maxLines = 1) },
        onClick = onClick
    )
}

/** The selection's menu, on page [page]'s sheet while it is open there. */
@Composable
internal fun SelectionMenuOn(page: Int, marks: PageMarks) {
    val selection = marks.selection
    val at = selection.menuAt?.takeIf { selection.page == page } ?: return
    val text = selection.text(marks.texts) ?: return
    SelectionMenu(at, text, marks.onCopy, marks.onFind) { selection.menuAt = null }
}
