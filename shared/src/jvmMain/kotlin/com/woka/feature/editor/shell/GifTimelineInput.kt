package com.woka.feature.editor.shell

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.engine.video.GifExportSource
import kotlin.math.roundToLong

internal fun GifExportRange.fractionAt(ms: Long): Float =
    ((ms - startMs).toDouble() / durationMs).coerceIn(0.0, 1.0).toFloat()

internal fun GifExportRange.timeAt(fraction: Float): Long =
    startMs + (durationMs * fraction.toDouble()).roundToLong()

internal fun DrawScope.drawGifClipMarks(source: GifExportSource, view: GifExportRange, cut: Color, freeze: Color) {
    var at = 0L
    for (clip in source.clips) {
        if (at in view.startMs until view.endMs && (at != 0L || clip.isFreeze)) {
            val x = view.fractionAt(at) * size.width
            drawLine(if (clip.isFreeze) freeze else cut, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
        }
        at += clip.lengthMs
    }
}

internal fun Modifier.gifTimelineKeys(label: String, onMove: (Long) -> Unit): Modifier =
    semantics { contentDescription = label }
        .onKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
            val direction = when (event.key) {
                Key.DirectionLeft, Key.DirectionDown -> -1
                Key.DirectionRight, Key.DirectionUp -> 1
                else -> return@onKeyEvent false
            }
            onMove(direction * if (event.isShiftPressed) 1000L else 100L)
            true
        }
        .focusable()

@Composable
internal fun Modifier.gifDrag(onEnd: () -> Unit, begin: (Float, Int) -> (Float) -> Unit): Modifier {
    val currentBegin by rememberUpdatedState(begin)
    val currentEnd by rememberUpdatedState(onEnd)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val width = size.width.coerceAtLeast(1)
            val move = currentBegin((down.position.x / width).coerceIn(0f, 1f), width)
            down.consume()
            try {
                do {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (change.position.x != change.previousPosition.x) move((change.position.x / width).coerceIn(0f, 1f))
                    change.consume()
                } while (change.pressed)
            } finally {
                currentEnd()
            }
        }
    }
}
