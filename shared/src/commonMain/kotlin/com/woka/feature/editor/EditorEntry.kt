package com.woka.feature.editor

import com.woka.feature.editor.core.EditCapability
import com.woka.feature.editor.core.EditorEngineFactory

/**
 * What both doors hand the editor: one path and one frame.
 *
 * In `commonMain` because the grid's context menu and `FolderScreen` are, and both need
 * to speak this. Nothing here is JVM-specific — `EditorEngineFactory` is a `commonMain`
 * interface precisely so the decision can live above the engine that answers it.
 *
 * [frameIndex] is carried from the start and both callers pass 0 today. Editing frame
 * N of a burst goes through ME-108's conversion and what the carousel shows afterwards
 * is ME-126 — the parameter exists now so neither of those has to change this type.
 */
data class EditorTarget(
    val path: String,
    val frameIndex: Int = 0,
    /** An animation's clock as the viewer left it (RD-501); the defaults are a fresh open. */
    val clock: FrameClockStart = FrameClockStart(),
    /** A film's play head on the result, from the viewer's Edit chapters (R110-004): its chapter opens selected. */
    val chapterAtMs: Long? = null
)

/**
 * How an animation's clock starts in the editor (RD-501): the viewer's play/pause, Loop and
 * label mode, carried as the prototype's one clock carries them. Speed is not here — it
 * opens at 1× in the editor whatever the viewer played at (the author, 2026-11-27).
 */
data class FrameClockStart(
    val playing: Boolean = true,
    val loop: Boolean = true,
    val frameNumbers: Boolean = false
)

/**
 * Whether this file can be edited — asked by the viewer's control pill and by the
 * grid's context menu, answered in one place.
 *
 * **The factory is the decision** (§4.1). It routes on `File.mediaKind()`, which is the
 * app's single answer to what a file is, and returns null for anything it does not
 * recognise. **A video is recognised since ME-201**, and since ME-288 it is answered by
 * the same carrier table a photograph is: an `mp4` or a `mov` is editable, a container
 * with no slot yet is not. Neither door may grow its own extension list; that is the
 * mistake `MediaKind` was extracted to end.
 *
 * Cheap enough to call while drawing a menu: the answer is a question about the
 * **container**, so it costs a stat and reads no pixel. A path that is not there, or
 * whose format can neither carry a recipe nor be re-encoded (§5.1), answers false —
 * before any work is done rather than after it.
 */
fun isEditable(factory: EditorEngineFactory, path: String): Boolean =
    runCatching { factory.capability(path) != EditCapability.Unavailable }.getOrDefault(false)

/**
 * **The video editor's doors, open again 2026-11-01** after a pause from 2026-10-17. They
 * reopened with the timeline (trim, split, delete, duplicate, reorder) and `Render video…`
 * shipped; `Done` keeps a cut in the file, but only the editor reads it until ME-284.
 * False removes Edit from a video in the grid's menu, the viewer's pill and the viewer's
 * right-click; the factory answers for video either way, so the engine's tests keep running.
 */
const val VIDEO_EDITING_ENABLED = true

/**
 * **A PDF's Edit, hidden while 1.1.1 ships the reader alone** (the author, 2026-12-11): the PDF
 * editor moved to 1.1.2. False removes Edit from a PDF in the grid's menu, the viewer's pill and the
 * viewer's right-click, where it only said that editing is not there yet.
 */
const val PDF_EDITING_ENABLED = false
