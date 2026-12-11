package com.woka.feature.viewer.document

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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

/** The menus, for tests. */
const val PDF_SELECTION_MENU_TAG = "pdf-selection-menu"
const val PDF_PAGE_MENU_TAG = "pdf-page-menu"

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
 * opened on: Copy and Find "…", each with its key, then Copy page (R111-110), with none: Ctrl+C
 * there copies the text.
 */
@Composable
internal fun SelectionMenu(
    at: Offset,
    text: String,
    onCopy: () -> Unit,
    onFind: () -> Unit,
    onCopyPage: () -> Unit,
    onDismiss: () -> Unit
) {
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
            // `.context-menu hr`.
            Box(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp).height(1.dp).background(Theme.colors.border))
            MenuRow("Copy page", key = null) {
                onDismiss()
                onCopyPage()
            }
        }
    }
}

/** A page's menu (`#viewer/pdf-page-menu`, R111-110), at [at] in the sheet it opened on: Copy page. */
@Composable
internal fun PageMenu(at: Offset, onCopyPage: () -> Unit, onDismiss: () -> Unit) {
    ContextMenuPopup(offset = IntOffset(at.x.roundToInt(), at.y.roundToInt()), onDismiss = onDismiss) {
        Column(Modifier.testTag(PDF_PAGE_MENU_TAG)) {
            MenuRow("Copy page", "Ctrl+C") {
                onDismiss()
                onCopyPage()
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, key: String?, onClick: () -> Unit) {
    DropdownItem(
        text = label,
        trailing = key?.let { { BasicText(it, style = TextStyle(Theme.colors.textTertiary, 12.sp), softWrap = false, maxLines = 1) } },
        onClick = onClick
    )
}

/** The selection's menu, on page [page]'s sheet while it is open there. */
@Composable
internal fun SelectionMenuOn(page: Int, marks: PageMarks) {
    val selection = marks.selection
    val at = selection.menuAt?.takeIf { selection.page == page } ?: return
    val text = selection.text(marks.texts) ?: return
    val on = selection.page ?: return
    SelectionMenu(at, text, marks.onCopy, marks.onFind, { marks.onCopyPage(on) }) { selection.menuAt = null }
}

/** A page's menu, on page [page]'s sheet while it is open there. */
@Composable
internal fun PageMenuOn(page: Int, marks: PageMarks) {
    val menu = marks.selection.pageMenu?.takeIf { it.page == page } ?: return
    PageMenu(menu.at, { marks.onCopyPage(page) }) { marks.selection.pageMenu = null }
}
