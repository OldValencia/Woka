package com.woka.feature.editor.engine.video

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.editor.tools.trim.ChapterRange
import com.woka.feature.editor.tools.trim.UNTITLED_CHAPTER
import org.jetbrains.compose.resources.painterResource
import java.awt.Cursor
import kotlin.math.roundToInt

internal const val CHAPTER_PLACEHOLDER_TAG = "editor-chapter-placeholder"

internal fun chapterCellTag(markId: String) = "editor-chapter-$markId"

/** `.chapter`'s left padding, after the 7 dp start handle. */
private val TITLE_START = 11.dp

/**
 * One chapter on the lane (`.chapter`, R110-004): its title — or "Untitled" in muted italics —
 * on the room's raised well, its start handle at the left edge, the room's orange ring and fill
 * while selected. Draws only; the lane's one pointer handler acts on it. [shown] is the part
 * of the chapter on screen.
 */
@Composable
internal fun ChapterCell(range: ChapterRange, shown: ClipSpan, selected: Boolean, startOnScreen: Boolean) {
    val room = Theme.room
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Box(
        Modifier
            .cellAt(shown)
            .clip(TimelineTokens.chapterShape)
            .background(if (selected) room.accentFill else room.well2)
            .border(1.dp, if (selected) room.accent else if (hovered) room.muted else room.line, TimelineTokens.chapterShape)
            .hoverable(hover)
            .testTag(chapterCellTag(range.markId.orEmpty())),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicText(
            range.title.ifEmpty { UNTITLED_CHAPTER },
            Modifier.padding(start = TITLE_START, end = 8.dp),
            style = TextStyle(
                color = if (range.title.isEmpty()) room.muted else room.text,
                fontSize = 11.sp,
                fontStyle = if (range.title.isEmpty()) FontStyle.Italic else FontStyle.Normal
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        // The start is drawn only where it is on screen: a chapter scrolled in from the left has none.
        if (startOnScreen) {
            Box(
                Modifier
                    .width(TimelineTokens.chapterHandleWidth)
                    .fillMaxHeight()
                    .background(room.accent.copy(alpha = if (selected || hovered) 1f else 0.55f))
                    .pointerHoverIcon(PointerIcon(Cursor(Cursor.E_RESIZE_CURSOR)))
            )
        }
    }
}

/** `.chapter-ghost`: "+ Add chapter" on a dashed outline, over the stretch no chapter names yet. */
@Composable
internal fun ChapterPlaceholder(shown: ClipSpan) {
    val room = Theme.room
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val tint = if (hovered) room.text else room.muted
    Row(
        Modifier
            .cellAt(shown)
            .drawBehind {
                val radius = CornerRadius(6.dp.toPx())
                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                drawRoundRect(if (hovered) room.muted else room.line, cornerRadius = radius, style = Stroke(1.dp.toPx(), pathEffect = dash))
            }
            .hoverable(hover)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(start = TITLE_START, end = 8.dp)
            .testTag(CHAPTER_PLACEHOLDER_TAG),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(painterResource(Icons.Static.Add), null, Modifier.size(12.dp), colorFilter = ColorFilter.tint(tint))
        BasicText("Add chapter", style = TextStyle(color = tint, fontSize = 11.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A cell placed at [shown] on the lane, the lane's full height. */
@Composable
private fun Modifier.cellAt(shown: ClipSpan): Modifier {
    val density = LocalDensity.current
    return offset { IntOffset(shown.left.roundToInt(), 0) }
        .width(with(density) { shown.width.toDp() })
        .height(TimelineTokens.chapterLaneHeight)
}

/** The drag's badge — the start it would land on, or why it cannot — above the pointer. */
@Composable
internal fun LaneBadge(text: String, x: Float, y: Float) {
    BasicText(
        text,
        Modifier
            .offset { IntOffset(x.roundToInt() - 20.dp.roundToPx(), y.roundToInt() - 38.dp.roundToPx()) }
            .background(Theme.room.tip, TimelineTokens.chapterShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = TimelineTokens.badge.copy(color = Theme.room.tipText)
    )
}
