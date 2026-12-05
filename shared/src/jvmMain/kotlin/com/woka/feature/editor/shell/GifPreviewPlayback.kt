package com.woka.feature.editor.shell

import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.IntSize
import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.engine.video.GifExportSource
import com.woka.feature.editor.engine.video.render.PreparedGif
import com.woka.feature.editor.engine.video.render.withGifPictures
import com.woka.feature.viewer.image.GifFrameStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

internal fun gifPreviewSize(size: IntSize): IntSize {
    val scale = minOf(1.0, 640.0 / maxOf(size.width, size.height).coerceAtLeast(1))
    return IntSize((size.width * scale).roundToInt().coerceAtLeast(1), (size.height * scale).roundToInt().coerceAtLeast(1))
}

/**
 * The finished GIF, decoded from its own file the way the viewer plays one ([GifFrameStream]):
 * what is seen here is what was written. Paced by the encoded delays on a wall clock, so a slow
 * decode shortens the wait rather than stretching the animation.
 */
internal suspend fun playEncodedGif(
    item: PreparedGif,
    size: IntSize,
    loop: Boolean,
    playing: () -> Boolean,
    present: suspend (ImageBitmap, Long) -> Unit,
    ended: suspend () -> Unit
) = item.reader.withLock {
    withContext(Dispatchers.IO) {
        GifFrameStream(item.file, size).use { stream ->
            while (true) {
                var nextFrameAt = TimeSource.Monotonic.markNow()
                item.samples.forEachIndexed { index, sample ->
                    if (!playing()) {
                        snapshotFlow(playing).first { it }
                        nextFrameAt = TimeSource.Monotonic.markNow()
                    }
                    val frame = checkNotNull(stream.frameAt(index)) { "The encoded GIF could not be read." }
                    present(frame, sample.atMs)
                    nextFrameAt += sample.delayMs.milliseconds
                    delay(-nextFrameAt.elapsedNow())
                }
                if (!loop || item.samples.size == 1) {
                    ended()
                    snapshotFlow(playing).first { it }
                }
            }
        }
    }
}

/**
 * The edited frames of the range, before any GIF exists. Playing walks the result clock in real
 * time — the frame due now, not the next one after a fixed 50 ms nap plus the decode — and
 * loops within the range.
 */
internal suspend fun showGifRange(
    source: GifExportSource,
    range: GifExportRange,
    size: IntSize,
    scrubMs: Long,
    playing: () -> Boolean,
    present: suspend (ImageBitmap, Long) -> Unit
) = withContext(Dispatchers.IO) {
    source.checkSource()
    val context = currentCoroutineContext()
    withGifPictures(source, size, { context.ensureActive() }, preview = true) { draw ->
        var atMs = scrubMs.coerceIn(0, source.resultMs - 1)
        while (true) {
            present(draw(atMs).use { it.toComposeImageBitmap() }, atMs)
            if (!playing()) {
                snapshotFlow(playing).first { it }
                if (atMs !in range.startMs until range.endMs - RANGE_STEP_MS) atMs = range.startMs
                continue
            }
            val shownAt = TimeSource.Monotonic.markNow()
            delay(RANGE_STEP_MS)
            val next = atMs + shownAt.elapsedNow().inWholeMilliseconds
            atMs = if (next in range.startMs until range.endMs) next else range.startMs
        }
    }
}

/** The range preview's pace: about 25 pictures a second, each the one due at its moment. */
private const val RANGE_STEP_MS = 40L
