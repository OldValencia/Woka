package com.woka.feature.settings

import com.woka.feature.editor.core.EditorTool
import com.woka.feature.editor.tools.adjust.AdjustTool
import com.woka.feature.editor.tools.cover.CoverTool
import com.woka.feature.editor.tools.crop.CropTool
import com.woka.feature.editor.tools.filter.FilterTool
import com.woka.feature.editor.tools.markup.MarkupTool
import com.woka.feature.editor.tools.resize.ResizeTool
import com.woka.feature.editor.tools.sound.SoundTool
import com.woka.feature.editor.tools.straighten.StraightenTool
import com.woka.feature.editor.tools.transform.TransformTool
import com.woka.feature.editor.tools.trim.TrimTool

/** Where a tool whose id no group names is listed, so its switch is never lost. */
internal const val OTHER_TOOLS = "Other"

/**
 * Settings → Editor's groups, by what a tool is for, in the prototype's order
 * (`settings.js`, R110-003). Ids, never titles: a title is wording and moves.
 *
 * Straighten frames the picture, so it sits with Transform and Crop (the author,
 * 2026-12-04). The prototype's HDR row is not here: HDR is the pill's control, not
 * a tool the registry declares.
 */
internal val TOOL_GROUPS: List<Pair<String, List<String>>> = listOf(
    "Framing & size" to listOf(TransformTool, StraightenTool, CropTool, ResizeTool).map { it.manifest.id },
    "Colour & markup" to listOf(AdjustTool, FilterTool, MarkupTool).map { it.manifest.id },
    "Timeline & cover" to listOf(TrimTool, SoundTool, CoverTool).map { it.manifest.id }
)

/**
 * [tools] in [TOOL_GROUPS], each group in its listed order and only when it has a
 * member; a tool no group names goes to a trailing [OTHER_TOOLS], which appears only
 * when there is one (the author, 2026-12-04).
 */
internal fun groupTools(tools: List<EditorTool>): List<Pair<String, List<EditorTool>>> {
    val byId = tools.associateBy { it.manifest.id }
    val grouped = TOOL_GROUPS.map { (name, ids) -> name to ids.mapNotNull { byId[it] } }
    val named = TOOL_GROUPS.flatMap { it.second }.toSet()
    val other = tools.filter { it.manifest.id !in named }
    return (grouped + (OTHER_TOOLS to other)).filter { it.second.isNotEmpty() }
}
