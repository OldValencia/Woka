package com.woka.feature.editor.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.woka.core.ui.components.formatFileSize
import com.woka.feature.editor.engine.video.render.GifProgress
import java.io.File
import kotlin.math.roundToInt

@Composable
internal fun GifExportFooter(
    state: GifExportState,
    request: GifExportRequest?,
    filename: String?,
    dismiss: () -> Unit,
    saved: (File) -> Unit
) {
    val item = state.previewFor(request)
    val progress = state.progress
    val size = when {
        state.publishing -> "Saving GIF…"
        progress != null -> encodingText(progress)
        item != null -> formatFileSize(item.length)
        state.stale -> "Preview again to update the size"
        else -> "Preview to see the file size"
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        GifLabel(size, Modifier.testTag("gif-file-size"))
        GifLabel("GIF has no sound and can be larger than the video it comes from.", muted = true)
        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorDialogButton(
                if (progress == null) "Cancel" else "Stop",
                "gif-cancel", DialogButtonKind.Quiet, if (progress == null) dismiss else state::cancel,
                enabled = !state.publishing, compact = true
            )
            EditorDialogButton(
                if (progress != null && !state.saving) "Encoding…" else "Preview", "gif-generate", DialogButtonKind.Secondary,
                { request?.let(state::generate) }, enabled = request != null && progress == null, compact = true
            )
            EditorDialogButton(
                if (state.saving) "Saving…" else "Save GIF", "gif-save", DialogButtonKind.Primary,
                { if (request != null && filename != null) state.save(request, filename, saved) },
                enabled = request != null && filename != null && progress == null, compact = true
            )
        }
    }
}

/** "≈ 34.2 MB · 45 %" once the second pass has written enough to project from, the percentage before. */
private fun encodingText(progress: GifProgress): String {
    val percent = "${(progress.fraction * 100).roundToInt()} %"
    return progress.projectedBytes?.let { "≈ ${formatFileSize(it)} · $percent" } ?: "Encoding · $percent"
}
