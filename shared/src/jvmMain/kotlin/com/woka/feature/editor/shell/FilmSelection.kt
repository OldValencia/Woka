package com.woka.feature.editor.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import com.woka.feature.editor.core.CanvasTool
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditorEngine
import com.woka.feature.editor.core.EditorSession
import com.woka.feature.editor.core.NO_CLIP
import com.woka.feature.editor.core.ToolDomain
import com.woka.feature.editor.core.pickClip

/**
 * What a film's editor has selected — a clip (the session's, ME-221) or a Markup shape (the
 * canvas's, ME-114) — and the two ways back to `Whole video` (RD-302, `app.js` `scope-all` and
 * the Esc handler). Markup is the whole film's, so the two never stand together: opening Markup
 * clears the clip (`clearsClipSelection`).
 *
 * Built every composition from the screen's own state; it holds nothing.
 */
internal class FilmSelection(
    private val session: EditorSession,
    private val tabs: EditorTabState,
    private val shapes: ToolSelection,
    private val film: Boolean
) {
    /**
     * The crumb `Whole video`: drops the clip and the shape, and leaves the tab holding the shape
     * for the first look tab (Styles), as the prototype's `scope-all` does. Clips stays open: with
     * nothing selected it lists the clips and chapters (R110-004).
     */
    fun wholeVideo() {
        val open = tabs.tab
        val about = open != null && shapes.id != null && open.canvasTool is CanvasTool
        shapes.id = null
        session.pickClip(null, NO_CLIP)
        if (about) tabs.tabs.firstOrNull { it.canvasTool.manifest.domain != ToolDomain.Time }?.let { tabs.choose(it.id) }
    }

    /**
     * Esc: the shape first, then the clip or chapter — the tab stays. False with nothing
     * selected, or on a still, so Esc goes on to close the editor.
     */
    fun back(): Boolean {
        if (!film) return false
        if (shapes.id != null) {
            shapes.id = null
            return true
        }
        if (session.clipSelection.value == null) return false
        session.pickClip(null, NO_CLIP)
        return true
    }

    /** The open tab's selection by name, for the scope line — a Markup shape's; null otherwise. */
    fun shapeLabel(engine: EditorEngine, document: EditDocument): String? {
        if (!film) return null
        val tool = tabs.tab?.canvasTool as? CanvasTool ?: return null
        return tool.selectionLabel(paramsOf(document, tool, engine.sourceSize), shapes.id)
    }
}

/** The screen's [FilmSelection], with Esc's half handed to the editor's keyboard. */
@Composable
internal fun rememberFilmSelection(
    session: EditorSession,
    tabs: EditorTabState,
    shapes: ToolSelection,
    film: Boolean,
    keys: CanvasKeys?
): FilmSelection {
    val selection = FilmSelection(session, tabs, shapes, film)
    SideEffect { keys?.onBack = selection::back }
    return selection
}
