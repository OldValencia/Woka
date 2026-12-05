package com.woka.feature.viewer.image

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.ImageFrameSet
import com.woka.core.data.frameDelayMs
import java.io.File

/**
 * GIF, without ever holding the file (R110-005, 2026-12-01).
 *
 * [SkiaFrameDecoder] answered every question about a GIF — its size, its frames, any one
 * frame — by reading the whole file onto the heap. The carousel asks a visible tile's frame
 * set to put `GIF` on it; three large GIFs beside each other were read at once and the
 * 1.5 GB heap ran out, and before it did, the collections were the playing GIF's stutter.
 *
 * Here the canvas is the header's ten bytes, the frame set a walk over the blocks
 * ([readGifStructure]) and a frame a forward decode through ffmpeg ([GifFrameStream]),
 * whose composited frames matched skia's to the pixel on every fixture compared. The answers
 * are skia's: one frame per image, a delay where a Graphic Control Extension gave one, the
 * NETSCAPE loop count read as skia reads it — 0 forever, absent once.
 */
internal object GifStillDecoder : StillDecoder {

    override fun nativeSize(file: File, frameIndex: Int): IntSize = gifCanvas(file)

    override fun frameSet(file: File): ImageFrameSet = frameSetOf(readGifStructure(file))

    /** Frame [frameIndex], decoded forward from the first: a GIF has no other way in. */
    override fun frame(file: File, frameIndex: Int): ImageBitmap = GifFrameStream(file).use { stream ->
        checkNotNull(stream.frameAt(frameIndex)) { "${file.name} has no frame $frameIndex" }
    }

    /** Whether there is a second picture, read no further than it: the carousel chip's question. */
    fun isAnimated(file: File): Boolean = readGifStructure(file, stopAfter = 2).delaysMs.size > 1
}

internal fun frameSetOf(gif: GifStructure): ImageFrameSet {
    if (gif.delaysMs.size <= 1) return ImageFrameSet.Single
    val frames = gif.delaysMs.mapIndexed { index, delay ->
        val frame = ImageFrame(
            index = index,
            kind = if (index == 0) FrameKind.Primary else FrameKind.Sequence,
            durationMs = delay?.takeIf { it > 0 }
        )
        // A GIF frame with no declared delay still belongs in the animation.
        if (frame.durationMs == null) frame.copy(durationMs = frame.frameDelayMs()) else frame
    }
    val repeats = when (val loops = gif.loops) {
        null -> 0
        0 -> -1
        else -> loops
    }
    return ImageFrameSet(frames, repeatCount = repeats)
}
