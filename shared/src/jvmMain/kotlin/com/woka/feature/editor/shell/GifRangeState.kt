package com.woka.feature.editor.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.woka.feature.editor.core.GIF_RANGE_LIMIT_MS
import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.core.initialGifRange

/** The closest the strip zooms: five seconds across, or the whole result if shorter. */
private const val MIN_VIEW_MS = 5_000L

/** What the strip opens on: at least a minute, so the 30-second limit is always in reach. */
private const val OPEN_VIEW_MS = 60_000L

/**
 * The export range and the stretch of the result the strip shows (ME-296 rework).
 *
 * **The view is its own state.** It used to be derived from the selection (×1.3 around it), so
 * an edge dragged to the strip's end could gain 15 % and the view re-centred on release: ten
 * drags from 20 to 30 seconds (author, 2026-12-01). Now the view opens wide enough for the
 * limit, zooms and pans on its own, and follows an edge dragged past its side ([scrollTowards]).
 */
internal class GifRangeState(val resultMs: Long, playheadMs: Long) {
    val withHours = resultMs >= 3_600_000L

    var range by mutableStateOf(initialGifRange(resultMs, playheadMs))
        private set
    var start by mutableStateOf(gifTime(range.startMs, withHours))
        private set
    var end by mutableStateOf(gifTime(range.endMs, withHours))
        private set
    var view by mutableStateOf(openView(range))
        private set

    val valid: Boolean get() = parsedRange()?.fits(resultMs) == true
    val canZoomIn: Boolean get() = view.durationMs > minOf(MIN_VIEW_MS, resultMs)
    val canZoomOut: Boolean get() = view.durationMs < resultMs

    fun time(ms: Long): String = gifTime(ms, withHours)

    /** Typed into `Start` or `End`; a valid pair becomes the range. Answers where to scrub to. */
    fun type(isStart: Boolean, text: String): Long? {
        if (isStart) start = text else end = text
        val edited = parsedRange()?.takeIf { it.fits(resultMs) } ?: return null
        range = edited
        reveal()
        return if (isStart) edited.startMs else edited.endMs - 1
    }

    /** An edge to [at], held to the result and the limit. Answers where to scrub to. */
    fun moveEdge(isStart: Boolean, at: Long): Long {
        val (from, to) = range
        return if (isStart) {
            val next = at.coerceIn((to - GIF_RANGE_LIMIT_MS).coerceAtLeast(0), to - 1)
            select(next, to)
            next
        } else {
            val next = at.coerceIn(from + 1, minOf(resultMs, from + GIF_RANGE_LIMIT_MS))
            select(from, next)
            next - 1
        }
    }

    /** The whole range to start at [to], its length kept. */
    fun moveRange(to: Long): Long {
        val length = range.durationMs
        val from = to.coerceIn(0, resultMs - length)
        select(from, from + length)
        return from
    }

    /** [factor] above one zooms out; [aroundMs] stays under the pointer. */
    fun zoom(factor: Double, aroundMs: Long = range.startMs + range.durationMs / 2) {
        val share = (aroundMs - view.startMs).toDouble() / view.durationMs
        val span = (view.durationMs * factor).toLong()
        setView(aroundMs - (span * share).toLong(), span)
    }

    fun pan(deltaMs: Long) = setView(view.startMs + deltaMs, view.durationMs)

    /** An edge held past the strip's side: the view steps that way, [overshoot] views per step. */
    fun scrollTowards(overshoot: Float) = pan((view.durationMs * overshoot.coerceIn(-1f, 1f) * 0.06f).toLong())

    /** Pans just enough to show the whole range, when it fits. */
    fun reveal() {
        val (from, to) = range
        when {
            from < view.startMs -> setView(from, view.durationMs)
            to > view.endMs -> setView(to - view.durationMs, view.durationMs)
        }
    }

    private fun setView(from: Long, span: Long) {
        val length = span.coerceIn(minOf(MIN_VIEW_MS, resultMs), resultMs)
        val start = from.coerceIn(0, resultMs - length)
        view = GifExportRange(start, start + length)
    }

    private fun select(from: Long, to: Long) {
        range = GifExportRange(from, to)
        start = time(from)
        end = time(to)
    }

    private fun parsedRange(): GifExportRange? {
        val from = parseGifTime(start) ?: return null
        val to = parseGifTime(end) ?: return null
        return GifExportRange(from, to)
    }

    private fun openView(selection: GifExportRange): GifExportRange {
        val span = maxOf(OPEN_VIEW_MS, selection.durationMs * 2).coerceAtMost(resultMs)
        val from = (selection.startMs - (span - selection.durationMs) / 2).coerceIn(0, resultMs - span)
        return GifExportRange(from, from + span)
    }
}
