package com.woka.feature.editor.core

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import com.woka.core.ui.components.frames.FrameTransport

/**
 * The half of the engine seam that **draws** — split out of [EditorEngine] when
 * ME-156 pushed that file past the size mandate.
 *
 * The cut is along the one line already in the interface: everything else there
 * *answers* a question about the medium and can be called from a coroutine or a
 * test, while these three are `@Composable` or are raised by the canvas. Nothing
 * else moved with them, and [EditorEngine] extends this, so no implementation and
 * no call site changes — a fake that overrides `Surface` still does.
 *
 * **It still names no bitmap, player or recipe** (§3.3). That constraint is the
 * whole reason the seam exists, and splitting it must not be an opportunity to
 * relax it.
 */
interface EditorEngineSurface {

    /** The live canvas for this medium, drawing [document] as it stands. */
    @Composable
    fun Surface(document: EditDocument, modifier: Modifier)

    /**
     * The same picture, small — one option of a preview-choice row (ME-112).
     *
     * **A thumbnail is a picture, and the shell may not name one** (§3.3). The row asks
     * for one per option, each with a document holding only that option's operation, and
     * never learns what comes back. Defaulted to drawing nothing, so a medium with
     * nothing to preview is unaffected.
     *
     * Implementations must reuse whatever [Surface] already holds: a decode per
     * thumbnail per recomposition is eight decodes a frame.
     */
    @Composable
    fun Thumbnail(document: EditDocument, modifier: Modifier) = Unit

    /**
     * The band under the canvas: a scrubber, and later a strip of clips (ME-206).
     *
     * **Defaulted to nothing, exactly as [Thumbnail] is**, so a medium with no timeline
     * draws none and no still's layout changes by a pixel. The shell places it in the
     * column it already builds — between the inspector and the rail — and learns nothing
     * about what it holds.
     *
     * **It names no player and no clip**, which is the constraint the whole seam exists
     * for (§3.3): the moment the shell can name either, every file that touches one
     * becomes a video ticket. What it writes, it writes through [edits] (ME-210).
     */
    @Composable
    fun Timeline(document: EditDocument, edits: EditorTimelineScope, modifier: Modifier) = Unit

    /**
     * Whether the engine draws tool [toolId]'s panel itself, in place of the schema's rows
     * (RD-302): a film's Clip, whose speed, split and delete act on the timeline's clips and
     * play head. False for everything else, which every still answers.
     */
    fun drawsPanel(toolId: String): Boolean = false

    /**
     * Whether the selection [id] is something no tool applies to — a film's chapter (R110-004).
     * The inspector then hides its tab row and scope line and shows only the engine's panel.
     */
    fun selectsAside(document: EditDocument, id: String?): Boolean = false

    /**
     * Opens the sitting on the chapter that holds result millisecond [resultMs] (R110-004): where
     * the viewer's play head stood when its Edit chapters pencil was pressed. Nothing for a still.
     */
    fun openOnChapterAt(resultMs: Long) = Unit

    /** That panel, for the clip [selectedClip] — the shell's selection, never its player. */
    @Composable
    fun ToolPanel(toolId: String, document: EditDocument, selectedClip: String?) = Unit

    /**
     * "Start or stop whatever is moving on the canvas", raised by a click on it.
     *
     * Media-agnostic on purpose: an animated still runs a frame clock and the video
     * editor (5b) will run a player, and the shell asks the same question of both
     * without learning what either is. Defaulted to nothing, which is the honest
     * answer for a photograph — the click still happens and nothing moves.
     */
    fun togglePlayback() = Unit

    /**
     * "Move the play head one frame", or one second when [bySecond] — `Alt+←`/`→` and the
     * bare arrows (ME-219). Answers whether it moved anything, so a medium with no time leaves the
     * arrows to whoever had them: defaulted to `false`, and a still is unchanged.
     */
    fun stepPlayHead(direction: Int, bySecond: Boolean): Boolean = false

    /**
     * A key the timeline owns (RD-301): `S` splits at the play head, `Home`/`End` move it to the
     * ends, `Delete` removes the selected clip — reached only once the canvas has declined it.
     * Answers whether it used the key; defaulted to `false`, so a still leaves every key alone.
     */
    fun timelineKey(key: Key): Boolean = false

    /**
     * An animation's transport (RD-501): the clock its bar, its strip and `,` / `.` move —
     * a GIF or an animated WebP, whose edit stays whole (ME-138). Null for every other file,
     * which draws neither.
     */
    val frameTransport: FrameTransport? get() = null

    /**
     * Where the play head stands in the result, in milliseconds — what `Cover`'s button
     * writes (ME-287). Null for a medium with no time, which is a still.
     */
    fun playHeadMs(): Long? = null

    /** How long the result of [document] is, in milliseconds (ME-263); null for a still. */
    fun timelineMs(document: EditDocument): Long? = null
}
