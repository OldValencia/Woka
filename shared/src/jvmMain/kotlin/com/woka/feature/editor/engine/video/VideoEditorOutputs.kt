package com.woka.feature.editor.engine.video

import androidx.compose.ui.unit.IntSize
import com.woka.core.data.HdrViewMode
import com.woka.feature.editor.core.EditCapability
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditLayers
import com.woka.feature.editor.core.EditSaveResult
import com.woka.feature.editor.core.EditScope
import com.woka.feature.editor.core.EditorEngine
import com.woka.feature.editor.core.EditorExport
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.core.ToolOp
import com.woka.feature.editor.engine.video.render.RenderChoices
import com.woka.feature.editor.engine.video.render.RenderVideo
import com.woka.feature.editor.engine.video.render.SaveFramePhoto
import com.woka.feature.editor.engine.video.render.saveFramePhoto
import com.woka.feature.editor.engine.video.render.renderOnlyNote
import com.woka.feature.editor.engine.video.render.renderVideo
import com.woka.feature.editor.tools.resize.ResizeTool
import com.woka.feature.editor.tools.resize.sizedFor
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.editor.tools.trim.totalMs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Everything the video engine **writes** — `Done`, Revert and `Render video…` — apart from
 * what it draws, which is `VideoEditorEngine`.
 *
 * Split when the render (ME-291) and the Resize note pushed the engine past the size
 * mandate, along the line `VideoEditorWrites` had already drawn: none of this touches a
 * player, a frame or a composable. An abstract class rather than a delegate because the
 * members are `EditorEngine`'s own overrides, and Kotlin delegates a whole interface or
 * nothing.
 */
internal abstract class VideoEditorOutputs(
    private val file: File,
    private val registry: EditorToolRegistry,
    capability: EditCapability
) : EditorEngine, VideoGifOutput {

    /** The file's own chapters (R110-004), read once: what the lane and a render use until the document says otherwise. */
    protected val embeddedChapters by lazy { codedChapters(file) }

    /** What a write does to the file, and the stamp it carries — see `VideoEditorWrites`. */
    private val writes = VideoEditorWrites(file, capability)

    /**
     * A save that **changes how long the film is** leaves it not watched (ME-285, the author
     * 2026-11-05): its old resume point may be cut away. A look, a filter, markup or sound
     * keeps the film as long as it was, and keeps the record.
     */
    override suspend fun save(layers: EditLayers): EditSaveResult = withContext(Dispatchers.IO) {
        videoWriteFailure(file)?.let { return@withContext it }
        val before = resultLengthOf(file)
        writes.save(layers).also { result ->
            if (result is EditSaveResult.Saved && resultLengthOf(file) != before) {
                registry.settingsRepository.clearWatchRecord(file.absolutePath)
            }
        }
    }

    /** The whole edit under All Clips; one clip's look under This Clip (ME-215). */
    override suspend fun revert(scope: EditScope, frameIndex: Int): EditSaveResult =
        withContext(Dispatchers.IO) { writes.revert(scope, frameIndex) }

    /** `Create a copy…` and `Save frame as photo…` (ME-291, ME-294, RD-401) — new files, the source untouched. */
    override val exports = listOf(RenderVideo, SaveFramePhoto)

    override fun toolNote(toolId: String): String? = renderOnlyNote(toolId)

    override suspend fun export(export: EditorExport, layers: EditLayers, progress: (Float) -> Unit) =
        withContext(Dispatchers.IO) {
            val job = coroutineContext.job
            if (export.id == SaveFramePhoto.id) {
                saveFramePhoto(file, layers.base, looksFor(layers), registry, sourceSize, export.atMs ?: 0L)
            } else {
                // The copy's own size replaces any Resize, the film's or a clip's (RD-401).
                val looks = looksFor(layers)
                val unsized = { key: Int -> looks(key).filterNot { it.toolId == ResizeTool.manifest.id } }
                val choices = RenderChoices(embeddedChapters, export.container)
                renderVideo(file, layers.base.sizedFor(export.size), unsized, registry, sourceSize, { job.isActive }, progress, choices)
            }
        }

    abstract override val sourceSize: IntSize

    protected open val gifVideoStream: Int? get() = null

    override suspend fun captureGifSource(layers: EditLayers, mode: HdrViewMode): GifExportSource =
        captureGifExportSource(file, layers.base, registry, mode, gifVideoStream) { looksFor(layers) }

    /**
     * Each clip's own look for a render (ME-215): this sitting's where it touched the clip,
     * what the file carries otherwise — a render is of the edit as it stands, saved or not.
     */
    private fun looksFor(layers: EditLayers): (Int) -> List<ToolOp> {
        val stored = storedVideoPayload(file)
        return { key ->
            if (key in layers.touched) layers.frames[key]?.ops.orEmpty()
            else stored.frames[key]?.ops.orEmpty()
        }
    }
}

/** How long the result [file] carries is, or null for no cut — the film as shot. */
private fun resultLengthOf(file: File): Long? =
    TrimTool.clipsIn(EditDocument(storedVideoPayload(file).ops))?.totalMs()
