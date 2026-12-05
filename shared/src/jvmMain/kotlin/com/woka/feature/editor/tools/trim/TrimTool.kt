package com.woka.feature.editor.tools.trim

import com.woka.core.data.MediaKind
import com.woka.core.ui.icons.Icons
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditorTool
import com.woka.feature.editor.core.ObjectParam
import com.woka.feature.editor.core.ParamSet
import com.woka.feature.editor.core.ParamSpec
import com.woka.feature.editor.core.ToolCardinality
import com.woka.feature.editor.core.ToolDomain
import com.woka.feature.editor.core.ToolInteraction
import com.woka.feature.editor.core.ToolManifest
import com.woka.feature.editor.core.ToolOp
import com.woka.feature.editor.core.ToolStage
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable

/**
 * `✂ Clips` — the whole cut as one ordered clip list (ME-210, `timeline.md` §3.1). Named
 * `Trim` until 2026-11-05, when the author renamed it for all it does; the id stays `trim`,
 * because every film edited before carries it in its recipe.
 *
 * **One tool, not three** (decision 2026-09-03): split, delete and reorder are gestures on
 * one object, the strip, and three rail entries for one object is the overload the feature
 * is defined against. So the tool owns one [ObjectParam] and the strip writes it — the
 * shell renders nothing for that spec, which is what the type exists to say. Its tab is drawn
 * by the engine (RD-302): the clip and chapter lists with nothing selected, `ClipPanel` for a
 * clip, `ChapterPanel` for a chapter — they need the strip's play head and clips, which no
 * schema row has. **Always there and first** (R110-004): RD-302 showed it only while a clip
 * was selected, a rule taken from the old prototype without the author, and a tab that
 * appears only after a click is a hidden action.
 *
 * **The chapters ride in the same op** (R110-004), so a clip edit and the marks it carries
 * are one undo step.
 *
 * **`Single`**, for markup's reason: a new list replaces the old one, so undo is one entry
 * per gesture and a committed cut can still be edited. **Video only**, the second override
 * of the manifest's default after HDR's — a still has no time to cut.
 *
 * [stage] returns a [ClipStage], which is not a `RasterStage`: the raster fold drops it
 * with the `as?` it already ends in, and the render reads it. That is the 2026-08-16
 * decision that `stage()` returns a marker rather than a matrix, finally used.
 */
object TrimTool : EditorTool {

    val Clips = ObjectParam("clips", ListSerializer(TrimClip.serializer()), emptyList())

    /**
     * The chapter marks (R110-004). **Null says nothing**, and the file's embedded chapters
     * stand; an empty list is the author having removed every one. Null is also what every
     * film edited before 1.1.0 reads as, which is why it is the default.
     */
    val Chapters = ObjectParam("chapters", ListSerializer(ChapterMark.serializer()).nullable, null)

    override val manifest = ToolManifest(
        id = "trim",
        title = "Clips",
        summary = "Cut, order, speed and freeze",
        icon = Icons.Static.Trim,
        domain = ToolDomain.Time,
        order = 0,
        supports = setOf(MediaKind.Video),
        cardinality = ToolCardinality.Single,
        interaction = ToolInteraction.Instant
    )

    override val params: List<ParamSpec<*>> = listOf(Clips, Chapters)

    override fun stage(params: ParamSet): ToolStage? =
        params[Clips].takeIf { it.isNotEmpty() }?.let { ClipStage(it) }

    /**
     * The op the strip commits for [clips] and [chapters]. An op that cuts nothing but carries
     * chapters stays in the recipe; null [chapters] are not written, so the key stays absent —
     * the default, for a test or a probe that cuts a film with no chapters in it.
     */
    fun opFor(clips: List<TrimClip>, chapters: List<ChapterMark>? = null): ToolOp {
        val params = ParamSet().with(Clips, clips)
        return ToolOp(manifest.id, if (chapters == null) params else params.with(Chapters, chapters))
    }

    /**
     * The clip list [document] describes — the one in flight first, then the committed
     * one — or null for a document nothing has cut, which plays the whole file.
     */
    fun clipsIn(document: EditDocument): List<TrimClip>? {
        val op = document.pending?.takeIf { it.toolId == manifest.id }
            ?: document.opsOf(manifest.id).lastOrNull()
            ?: return null
        return op.params[Clips].takeIf { it.isNotEmpty() }
    }

    /** The chapter marks [document] states, in flight first; null where it states none. */
    fun chaptersIn(document: EditDocument): List<ChapterMark>? {
        val op = document.pending?.takeIf { it.toolId == manifest.id }
            ?: document.opsOf(manifest.id).lastOrNull()
            ?: return null
        return op.params[Chapters]
    }
}

/** What a cut folds to: the clip list, for the render and the timeline walk to read. */
data class ClipStage(val clips: List<TrimClip>) : ToolStage
