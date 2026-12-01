package com.woka.feature.editor.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.woka.core.data.HdrView
import com.woka.feature.editor.EditorRenderStatus
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditScope
import com.woka.feature.editor.core.EditorEngine
import com.woka.feature.editor.core.EditorSession
import com.woka.feature.editor.core.layers
import com.woka.feature.editor.engine.video.GifExportSource
import com.woka.feature.editor.engine.video.VideoGifOutput
import kotlinx.coroutines.CancellationException

internal fun gifExportAction(engine: EditorEngine, document: EditDocument, open: () -> Unit): (() -> Unit)? =
    open.takeIf { engine is VideoGifOutput && (engine.timelineMs(document) ?: 0L) > 0L }

@Composable
internal fun EditorGifExport(
    engine: EditorEngine,
    session: EditorSession,
    scope: EditScope,
    dismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    val output = engine as? VideoGifOutput ?: return
    val layers = remember(session, scope) { session.layers(scope) }
    val mode = remember { HdrView.mode }
    val playhead = remember(engine) { engine.playHeadMs() ?: 0L }
    val result by produceState<Result<GifExportSource>?>(null, output, layers) {
        value = try {
            Result.success(output.captureGifSource(layers, mode))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Result.failure(failure)
        }
    }
    val source = result?.getOrNull()
    if (source == null) {
        EditorDialogFrame("Export GIF", "editor-gif-export", dismiss, compact = true) {
            EditorDialogText(result?.exceptionOrNull()?.message ?: "Reading the video…", compact = true)
        }
    } else {
        GifExportDialog(source, playhead, dismiss) { target ->
            if (!EditorRenderStatus.running) {
                EditorRenderStatus.rendered(target.absolutePath, "Saved ${target.name} next to the original.")
            }
            onSaved(target.absolutePath)
            dismiss()
        }
    }
}
