package com.woka.feature.folder

import androidx.compose.foundation.focusable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.dialogs.ConfirmationDialog
import com.woka.core.ui.theme.Theme

/** Paths waiting on the question, and whether a yes also ends select mode. */
class PendingDelete(val paths: List<String>, val endsSelectMode: Boolean)

/**
 * Delete asks first (R110-008), every time: Copy and Move have a folder picker that already
 * is the question, Delete had nothing (the author, 2026-12-05). The same three entry points —
 * the tile's menu, the `Delete` key, the selection bar — all land here.
 *
 * The wording follows where the files go. With a Trash they can be fished back out; without
 * one (`FolderActions.trashAvailable`) the delete is final and says so. Enter answers yes,
 * Esc and a click outside no — the answer that changes nothing is the dismissal.
 */
@Composable
internal fun DeleteFilesDialog(pending: PendingDelete, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val toTrash = remember { FolderActions.trashAvailable }
    val keys = remember { FocusRequester() }
    LaunchedEffect(Unit) { keys.requestFocus() }
    ConfirmationDialog(
        title = if (toTrash) "Move to Trash?" else "Delete permanently?",
        onConfirm = onConfirm,
        onDismiss = onCancel,
        width = 340.dp,
        confirmText = if (toTrash) "Move to Trash" else "Delete",
        dismissText = "Cancel"
    ) {
        BasicText(
            text = deleteBody(pending.paths, toTrash),
            modifier = Modifier
                .focusRequester(keys)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Enter, Key.NumPadEnter -> onConfirm().let { true }
                        Key.Escape -> onCancel().let { true }
                        else -> false
                    }
                },
            style = TextStyle(color = Theme.colors.textSecondary, fontSize = 14.sp)
        )
    }
}

/** `“clip.mkv” will be moved to the Trash. You can restore it from there.` */
internal fun deleteBody(paths: List<String>, toTrash: Boolean): String {
    val subject = subjectOf(paths)
    val one = paths.size == 1
    return if (toTrash) {
        "$subject will be moved to the Trash. You can restore ${if (one) "it" else "them"} from there."
    } else {
        "$subject will be deleted for good. This can't be undone."
    }
}
