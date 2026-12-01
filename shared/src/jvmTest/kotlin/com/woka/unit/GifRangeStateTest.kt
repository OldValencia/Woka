package com.woka.unit

import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.shell.GifRangeState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GifRangeStateTest {
    @Test
    fun `the strip opens on a minute around the selection so the limit is in reach`() {
        val state = GifRangeState(resultMs = 600_000, playheadMs = 100_000)
        assertEquals(GifExportRange(100_000, 130_000), state.range)
        assertEquals(60_000, state.view.durationMs)
        assertTrue(state.view.startMs <= 100_000 && state.view.endMs >= 130_000)
        assertEquals(GifExportRange(0, 20_000), GifRangeState(resultMs = 20_000, playheadMs = 5_000).view)
    }

    @Test
    fun `an edge held past the strip scrolls the view and still stops at thirty seconds`() {
        val state = GifRangeState(resultMs = 600_000, playheadMs = 100_000)
        state.moveEdge(isStart = false, at = 110_000)
        repeat(200) {
            state.scrollTowards(0.5f)
            state.moveEdge(isStart = false, at = state.view.endMs)
        }
        assertEquals(GifExportRange(100_000, 130_000), state.range)
        assertTrue(state.view.endMs > 130_000, "${state.view}")
    }

    @Test
    fun `zoom keeps the pointer's moment in place and stays within five seconds and the whole result`() {
        val state = GifRangeState(resultMs = 600_000, playheadMs = 100_000)
        val before = state.view
        val at = before.startMs + before.durationMs / 4
        state.zoom(0.5, at)
        assertEquals(before.durationMs / 2, state.view.durationMs)
        assertEquals(at, state.view.startMs + state.view.durationMs / 4)
        repeat(20) { state.zoom(0.5) }
        assertEquals(5_000, state.view.durationMs)
        assertFalse(state.canZoomIn)
        repeat(20) { state.zoom(2.0) }
        assertEquals(GifExportRange(0, 600_000), state.view)
        assertFalse(state.canZoomOut)
    }

    @Test
    fun `moving the whole range keeps its length and reveal brings it into view`() {
        val state = GifRangeState(resultMs = 600_000, playheadMs = 100_000)
        state.moveEdge(isStart = false, at = 112_000)
        state.moveRange(500_000)
        assertEquals(GifExportRange(500_000, 512_000), state.range)
        state.reveal()
        assertTrue(state.view.startMs <= 500_000 && state.view.endMs >= 512_000)
        assertEquals("00:00.000", state.time(0))
        assertEquals("0:00:00.000", GifRangeState(resultMs = 4_000_000, playheadMs = 0).time(0))
    }
}
