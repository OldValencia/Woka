package com.woka.feature.editor.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.woka.core.ui.theme.Theme
import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.engine.video.GifExportSource
import com.woka.feature.editor.engine.video.rememberFilmstrip
import com.woka.feature.editor.tools.trim.atTimeline

/** Thumbnails across the strip, at any zoom. */
private const val STRIP_CELLS = 10

/**
 * The whole result in a thin bar: the clips, the stretch the strip shows (outlined), and the
 * selection, which a drag moves along the film. Pans the strip to keep the selection in view.
 */
@Composable
internal fun GifTimelineOverview(source: GifExportSource, state: GifRangeState, onSeek: (Long) -> Unit) {
    val room = Theme.room
    val whole = GifExportRange(0, source.resultMs)
    Canvas(
        Modifier.fillMaxWidth().height(12.dp).background(room.track, RoundedCornerShape(4.dp))
            .testTag("gif-overview")
            .gifTimelineKeys("Move selection") {
                onSeek(state.moveRange(state.range.startMs + it))
                state.reveal()
            }
            .gifDrag({}) { fraction, _ ->
                val at = whole.timeAt(fraction)
                val range = state.range
                val offset = if (at in range.startMs..range.endMs) at - range.startMs else range.durationMs / 2
                val move: (Float) -> Unit = {
                    onSeek(state.moveRange(whole.timeAt(it) - offset))
                    state.reveal()
                }
                move(fraction)
                move
            }
    ) {
        drawGifClipMarks(source, whole, room.hoverStrong, room.sound)
        val from = whole.fractionAt(state.range.startMs) * size.width
        val to = whole.fractionAt(state.range.endMs) * size.width
        drawRect(room.accentFill, Offset(from, 0f), Size(to - from, size.height))
        drawRect(room.accent, Offset(from, 0f), Size(to - from, size.height), style = Stroke(1.dp.toPx()))
        val viewFrom = whole.fractionAt(state.view.startMs) * size.width
        val viewTo = whole.fractionAt(state.view.endMs) * size.width
        drawRoundRect(
            room.muted, Offset(viewFrom, 0f), Size(viewTo - viewFrom, size.height),
            CornerRadius(3.dp.toPx()), style = Stroke(1.dp.toPx())
        )
    }
}

@Composable
internal fun GifTimelineStrip(source: GifExportSource, state: GifRangeState, playhead: Long, onSeek: (Long) -> Unit) {
    val room = Theme.room
    val view = state.view
    val cells = rememberFilmstrip(source.file, source.sourceMs, source.sourceSize, maxCached = 48, videoStream = source.stream)
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(5.dp)).background(room.track).testTag("gif-strip")
            .gifStripInput(state, onSeek)
    ) {
        Row(Modifier.fillMaxSize()) {
            repeat(STRIP_CELLS) { index ->
                val at = view.timeAt((index + 0.5f) / STRIP_CELLS)
                val bitmap = source.clips.atTimeline(at)?.sourceMs?.let { cells?.stillAt(it) }
                if (bitmap == null) Box(Modifier.weight(1f)) else
                    Image(bitmap, null, Modifier.weight(1f).fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        val from = view.fractionAt(state.range.startMs)
        val to = view.fractionAt(state.range.endMs)
        Canvas(Modifier.fillMaxSize()) {
            val left = from * size.width
            val right = to * size.width
            drawGifClipMarks(source, view, room.track, room.sound)
            drawRect(Color.Black.copy(alpha = 0.6f), size = Size(left, size.height))
            drawRect(Color.Black.copy(alpha = 0.6f), Offset(right, 0f), Size(size.width - right, size.height))
            drawLine(room.accent, Offset(left, 1f), Offset(right, 1f), 2.dp.toPx())
            drawLine(room.accent, Offset(left, size.height - 1), Offset(right, size.height - 1), 2.dp.toPx())
            if (playhead in view.startMs..view.endMs) {
                val x = view.fractionAt(playhead) * size.width
                drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            }
        }
        listOf(true to state.range.startMs, false to state.range.endMs).forEach { (isStart, ms) ->
            if (ms !in view.startMs..view.endMs) return@forEach
            Box(
                Modifier.offset(x = (maxWidth * view.fractionAt(ms) - 5.dp).coerceIn(0.dp, (maxWidth - 10.dp).coerceAtLeast(0.dp)))
                    .width(10.dp).height(50.dp).background(room.accent, RoundedCornerShape(4.dp))
                    .testTag(if (isStart) "gif-start-handle" else "gif-end-handle")
                    .gifTimelineKeys(if (isStart) "Start time" else "End time") { delta ->
                        onSeek(state.moveEdge(isStart, ms + delta))
                        state.reveal()
                    }
            )
        }
    }
}
