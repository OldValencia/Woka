package com.woka.feature.editor.core

import androidx.compose.ui.unit.IntSize

internal const val GIF_RANGE_LIMIT_MS = 30_000L

internal data class GifExportRange(val startMs: Long, val endMs: Long) {
    val durationMs: Long get() = endMs - startMs

    fun fits(resultMs: Long): Boolean =
        startMs >= 0 && endMs > startMs && endMs <= resultMs && durationMs <= GIF_RANGE_LIMIT_MS
}

internal fun initialGifRange(resultMs: Long, playheadMs: Long): GifExportRange {
    val length = resultMs.coerceIn(0L, GIF_RANGE_LIMIT_MS)
    val start = playheadMs.coerceIn(0L, (resultMs - length).coerceAtLeast(0L))
    return GifExportRange(start, start + length)
}

/** Twice the rate, so every rate is a whole number; 15 fps is the default (ME-296 rework). */
internal enum class GifFrameRate(val label: String, val twiceFps: Int) {
    Fps10("10 fps", 20), Fps15("15 fps", 30), Fps20("20 fps", 40), Fps25("25 fps", 50)
}

/** The size of the one palette every frame shares. Fewer colours: a smaller file, visible banding. */
internal enum class GifColours(val label: String, val count: Int) {
    C256("256", 256), C128("128", 128), C64("64", 64)
}

internal data class GifEncodingOptions(
    val size: IntSize,
    val rate: GifFrameRate = GifFrameRate.Fps15,
    val colours: GifColours = GifColours.C256,
    val loop: Boolean = true
)

internal data class GifSample(val atMs: Long, val delayMs: Int)

internal fun gifSampleSchedule(range: GifExportRange, rate: GifFrameRate): List<GifSample> {
    require(range.startMs >= 0 && range.durationMs in 1..GIF_RANGE_LIMIT_MS)
    val endTick = ((range.durationMs + 5) / 10).toInt().coerceAtLeast(2)
    val starts = buildList {
        add(0)
        var index = 1
        while (true) {
            val tick = (index * 200 + rate.twiceFps / 2) / rate.twiceFps
            if (tick >= endTick - 1 || tick * 10L >= range.durationMs) break
            add(tick)
            index++
        }
    }
    return starts.mapIndexed { index, tick ->
        GifSample(range.startMs + tick * 10L, ((starts.getOrNull(index + 1) ?: endTick) - tick) * 10)
    }
}
