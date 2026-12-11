package com.woka.feature.editor.engine

import com.woka.core.data.MediaKind
import com.woka.core.data.mediaKind
import com.woka.feature.editor.FrameClockStart
import com.woka.feature.editor.core.EditCapability
import com.woka.feature.editor.core.EditorEngine
import com.woka.feature.editor.core.EditorEngineFactory
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.engine.image.ImageEditorEngine
import com.woka.feature.editor.engine.video.VideoEditorEngine
import com.woka.feature.editor.recipe.carrierFor
import com.woka.feature.editor.recipe.carriesHere
import com.woka.feature.editor.recipe.carriesWhole
import com.woka.feature.editor.save.formatFor
import java.io.File

/**
 * Routes a path to the engine for its medium, using `File.mediaKind()` — the
 * app's single answer to what a file is. No extension list lives here, and none
 * may: the one in `core/data/MediaKind.kt` exists because six copies of it
 * disagreed with each other.
 *
 * **A video is asked the same question an image is** (ME-288): a container with a
 * carrier answers `Recorded` and one without answers `RenderOnly`, which is what
 * retired the temporary `Preview` case ME-201 shipped. An `mp4` or a `mov` keeps its edit
 * in a `uuid` box, an `mkv`/`webm` in an EBML element (ME-282), an `avi` in a RIFF chunk
 * (ME-283); every other video is `RenderOnly` (ME-289) and leaves through a render.
 *
 * `EditorEngineFactory` is a `commonMain` interface and this is its JVM half,
 * because a `commonMain` module cannot name `ImageEditorEngine` (`di.md`).
 */
class EditorEngineFactoryImpl(
    private val registry: EditorToolRegistry
) : EditorEngineFactory {

    /**
     * Which of §5.1's buckets the file is in — the two extension tables that
     * already exist, asked in order and never duplicated.
     *
     * A file that is not there is not editable, and nothing downstream would say
     * so: `mediaKind()` reads the extension alone, and `SourceStamp` answers 0/0
     * for a missing file rather than failing. Without this the grid's Edit entry
     * stays enabled for a file deleted out from under it, and the error arrives
     * as a failed save instead of a greyed menu item.
     */
    override fun capability(path: String): EditCapability {
        val file = File(path)
        if (!file.isFile) return EditCapability.Unavailable
        return when (file.mediaKind()) {
            MediaKind.Image -> imageCapability(file)
            MediaKind.Video -> videoCapability(file)
            // Playback only — the author, 2026-11-01: no audio editor.
            MediaKind.Audio -> EditCapability.Unavailable
            // Read-only until R111-104; `isReadOnlyMedia` shows the notice before this is asked.
            MediaKind.Document -> EditCapability.Unavailable
            null -> EditCapability.Unavailable
        }
    }

    /** The two extension tables that already exist, asked in order and never duplicated. */
    private fun imageCapability(file: File): EditCapability = when {
        carrierFor(file) != null -> EditCapability.Recorded
        formatFor(file) != null -> EditCapability.Destructive
        else -> EditCapability.Unavailable
    }

    /**
     * **One question wide, and `formatFor` is deliberately not the second** (ME-288).
     * Bucket B means "no slot, but Skia can re-encode the file in place", and there is no
     * such road for a video: re-encoding one produces a *new* file by decision, which is
     * `render/` (§3.5). So a container with no carrier offers that new file and nothing
     * else (ME-289) — the editor opens, and `Done ▾` is `Render video…` alone.
     *
     * A carrier that refuses this particular file — a streamed Matroska, an OpenDML
     * `avi` — is asked here too, so the answer is given at the door and not at `Done`.
     */
    private fun videoCapability(file: File): EditCapability =
        if (carriesHere(file)) EditCapability.Recorded else EditCapability.RenderOnly

    /**
     * **Refusal moved forward, 2026-08-19.** This used to build an engine for all
     * eleven image formats and let eight of them fail at save time with "convert
     * first" — spending the user's work before saying it could not be kept. A
     * format with neither a carrier nor an encoder now has no engine at all, so
     * both doors grey out before anything is edited.
     */
    override fun create(path: String, frameIndex: Int, clock: FrameClockStart): EditorEngine? {
        val file = File(path)
        val capability = capability(path)
        if (capability == EditCapability.Unavailable) return null
        // **[frameIndex] is an image's own**: it selects the picture inside a container
        // that holds several. A video has one stream and its position is time, so the
        // video engine takes no frame — which is also why it is not keyed on one.
        return when (file.mediaKind()) {
            // `capability` stays cheap for menus; the box walk it skips is asked once, here.
            MediaKind.Video -> VideoEditorEngine(file, registry, if (carriesWhole(file)) capability else EditCapability.RenderOnly)
            else -> ImageEditorEngine(file, frameIndex, registry, capability, clock)
        }
    }
}
