package com.woka.unit

import androidx.compose.ui.unit.IntSize
import com.woka.core.ui.image.EditedClock
import com.woka.core.ui.image.SourceRange
import com.woka.feature.viewer.shell.VideoSnapshot
import com.woka.feature.viewer.shell.pastEnd
import com.woka.feature.viewer.shell.startIn
import kotlinx.coroutines.Job
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Where a film let go under the editor starts again (R110-002): the place on the result's
 * clock, read on the result `Done` left — and clamped inside it when `Done` cut it shorter.
 */
class VideoSnapshotTest {

    private fun leftAt(resultMs: Long) =
        VideoSnapshot(File("film.mp4"), resultMs, playing = true, poster = null, posterHdr = null, IntSize.Zero, Job())

    /** 0–4 s and 10–14 s kept: an 8 s result. */
    private val cut = EditedClock(listOf(SourceRange(0L, 4_000L), SourceRange(10_000L, 14_000L)))

    @Test
    fun `an uncut film starts where it was left`() {
        assertEquals(3_000L, leftAt(3_000L).startIn(null, durationMs = 60_000L))
        assertFalse(leftAt(3_000L).pastEnd(null))
    }

    @Test
    fun `a place on the result maps to the source through the kept ranges`() {
        assertEquals(11_000L, leftAt(5_000L).startIn(cut, durationMs = 60_000L))
        assertFalse(leftAt(5_000L).pastEnd(cut))
    }

    @Test
    fun `a Done that cut the result shorter than the place clamps it and does not resume`() {
        val snapshot = leftAt(20_000L)
        assertEquals(13_999L, snapshot.startIn(cut, durationMs = 60_000L))
        assertTrue(snapshot.pastEnd(cut), "a film past the new end would play on into nothing")
    }
}
