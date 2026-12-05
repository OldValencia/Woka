package com.woka.feature.editor.engine.video

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.editor.shell.EditorTokens
import com.woka.feature.editor.shell.GroupLabel
import com.woka.feature.editor.shell.WellButton
import com.woka.feature.editor.tools.trim.ChapterRange
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.UNTITLED_CHAPTER
import com.woka.feature.viewer.shell.ViewerTooltip
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

internal const val CLIPS_OVERVIEW_TAG = "editor-clips-overview"
internal const val ADD_CHAPTER_TAG = "editor-add-chapter"

internal fun clipRowTag(id: String) = "editor-clips-row-$id"

internal fun chapterRowTag(id: String?) = "editor-chapters-row-${id ?: "lead"}"

/**
 * The Clips tab with nothing selected (R110-004, `chapters.js` `clipsOverview`): every clip with
 * its length, then every chapter with its start, each row selecting what it names — a chapter's
 * with its title focused. `Split at playhead` and `Add chapter at playhead` under them. The lists
 * are the document's, as `ClipPanel` reads them; the buttons act on the strip.
 */
@Composable
internal fun ClipsOverview(holder: VideoPlayerHolder, clips: List<TrimClip>, ranges: List<ChapterRange>, withHours: Boolean) {
    val strip = holder.strip ?: return
    Column(Modifier.fillMaxWidth().testTag(CLIPS_OVERVIEW_TAG), verticalArrangement = Arrangement.spacedBy(EditorTokens.Panel.sectionGap)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GroupLabel("Clips")
            OverviewList {
                clips.forEachIndexed { index, clip ->
                    OverviewRow(if (clip.isFreeze) "Still frame" else "Clip ${index + 1}", clipName(clip), clipRowTag(clip.id)) {
                        strip.edits.pick(clip.id, clip.key)
                    }
                }
            }
            ViewerTooltip("Split the clip under the playhead (S)") {
                WellButton("Split at playhead", Icons.Static.Trim, CLIP_SPLIT_TAG) { strip.splitAtPlayHead() }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GroupLabel("Chapters")
            if (ranges.isEmpty()) {
                BasicText(
                    "No chapters yet. Add one where a part of the video begins.",
                    Modifier.padding(horizontal = 2.dp),
                    style = TextStyle(color = Theme.room.muted, fontSize = 12.sp, lineHeight = 17.sp)
                )
            } else {
                OverviewList {
                    ranges.forEach { range ->
                        val time = chapterTime(range.startMs, withHours)
                        val id = range.markId
                        if (id == null) OverviewRow("Add chapter", time, chapterRowTag(null), ghost = true, icon = Icons.Static.Add) { strip.addChapterAt(0L) }
                        else OverviewRow(range.title.ifEmpty { UNTITLED_CHAPTER }, time, chapterRowTag(id), muted = range.title.isEmpty()) {
                            strip.selectChapter(id, focusTitle = true)
                        }
                    }
                }
            }
            WellButton("Add chapter at playhead", Icons.Static.Add, ADD_CHAPTER_TAG) { strip.addChapterAt(strip.playHeadMs) }
        }
    }
}

/** `.overview-list`: the rows on the room's well, 3 dp in, 1 dp apart. */
@Composable
private fun OverviewList(rows: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(Theme.room.well, RoundedCornerShape(11.dp))
            .border(1.dp, Theme.room.line, RoundedCornerShape(11.dp))
            .padding(3.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) { rows() }
}

/** `.overview-row`: a name, then its time in mono; [muted] italics for an untitled chapter, [ghost] for the lead. */
@Composable
private fun OverviewRow(
    label: String,
    meta: String,
    tag: String,
    muted: Boolean = false,
    ghost: Boolean = false,
    icon: DrawableResource? = null,
    onClick: () -> Unit
) {
    val room = Theme.room
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val ink = if (muted || ghost) room.muted else room.text
    Row(
        Modifier.fillMaxWidth().heightIn(min = 32.dp)
            .background(if (hovered) room.well2 else Color.Transparent, RoundedCornerShape(8.dp))
            .hoverable(hover)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        icon?.let { Image(painterResource(it), null, Modifier.size(12.dp), colorFilter = ColorFilter.tint(ink)) }
        BasicText(
            label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(color = ink, fontSize = 13.sp, fontStyle = if (muted) FontStyle.Italic else FontStyle.Normal)
        )
        BasicText(meta, style = TimelineTokens.badge.copy(color = room.muted))
    }
}
