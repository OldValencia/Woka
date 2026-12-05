package com.woka.feature.editor.shell

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.woka.feature.editor.core.ExportFormats

/**
 * Export (RD-401): a new file with the edits applied, at the
 * chosen size, beside the original — which stays as it is.
 *
 * **No SDR switch** (the author, 2026-11-27): the copy is what the screen shows, under the
 * pill's colour mode. [retone] is the mode's name when it changes the picture — `SDR` on an
 * HDR file, `HDR` on an SDR one — and the dialog says so, since the copy's tone mapping
 * changes with it.
 *
 * [formats] is the engine's Format group (R110-004) — an AVI with chapters — and its pick goes
 * with the size, while the size is Original.
 */
@Composable
internal fun ExportDialog(
    size: OutputSizeState,
    title: String,
    retone: String?,
    onCreate: (IntSize?, String?) -> Unit,
    onCancel: () -> Unit,
    formats: ExportFormats? = null
) {
    var picked by remember(formats) { mutableStateOf(formats?.choices?.firstOrNull()?.key) }
    EditorDialogFrame(title, "editor-copy-dialog", onDismiss = onCancel, compact = true) {
        EditorDialogText("A new file with your edits. The original stays as it is.", compact = true)
        OutputSizeControls(size)
        if (formats != null) ExportFormatGroup(formats, picked.orEmpty(), size.exportSize == null) { picked = it }
        if (retone != null) {
            EditorDialogText(
                "Colour is set to $retone on screen. The copy follows it, so its tone mapping changes too.",
                compact = true,
                modifier = Modifier.padding(top = 10.dp).testTag("editor-copy-retone")
            )
        }
        EditorDialogActions(compact = true) {
            EditorDialogButton("Cancel", "editor-copy-cancel", DialogButtonKind.Quiet, onCancel, compact = true)
            EditorDialogButton(
                label = "Export",
                tag = "editor-copy-confirm",
                kind = DialogButtonKind.Primary,
                onClick = { onCreate(size.exportSize, picked.takeIf { size.exportSize == null }) },
                enabled = size.valid,
                compact = true
            )
        }
    }
}
