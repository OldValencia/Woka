package com.woka.core.data

import kotlin.math.roundToLong

private const val GIF_TICK_MS = 10
private const val GIF_MAX_DELAY_TICKS = 65_535

/** Resolve the delays (R110-001) for both the playback clock and the GIF encoder. */
internal fun List<ImageFrame>.withGifTiming(speed: Float): List<ImageFrame> {
    var idealEnd = 0.0
    var encodedEnd = 0L
    return map { frame ->
        if (frame.kind == FrameKind.Motion) return@map frame
        val sourceDelay = frame.durationMs ?: frame.frameDelayMs()
        // Clamp before accumulating so a short frame cannot borrow time from a later frame.
        idealEnd += (sourceDelay.toDouble() / speed / GIF_TICK_MS)
            .coerceIn(MINIMUM_FRAME_MS.toDouble() / GIF_TICK_MS, GIF_MAX_DELAY_TICKS.toDouble())
        val nextEnd = idealEnd.roundToLong()
        val delayMs = ((nextEnd - encodedEnd) * GIF_TICK_MS).toInt()
        encodedEnd = nextEnd
        frame.copy(durationMs = delayMs)
    }
}
