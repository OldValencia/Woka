package com.woka.unit

import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.playFrames
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The clock against a streamed GIF (R110-005): it waits for the picture, keeps its schedule
 * through a few milliseconds of decode, and after a seek that took longer than a frame gives
 * the arrived picture its whole slot instead of skipping past it.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FrameClockReadyTest {

    private val frames = (0 until 6).map {
        ImageFrame(it, if (it == 0) FrameKind.Primary else FrameKind.Sequence, durationMs = 40)
    }
    private val shownAt = mutableListOf<Pair<Int, Long>>()
    private var index = 0

    private fun TestScope.launchClock(ready: suspend () -> Unit) = launch {
        playFrames(
            frames = frames,
            repeatCount = -1,
            frameAt = { index },
            show = {
                index = it
                shownAt += it to currentTime
            },
            ready = ready,
            timeSource = testScheduler.timeSource
        )
    }

    @Test
    fun `a few milliseconds of decode keep the forty millisecond schedule`() = runTest {
        val job = launchClock { delay(5) }
        advanceTimeBy(130)
        job.cancel()
        assertEquals(listOf(1 to 40L, 2 to 80L, 3 to 120L), shownAt)
    }

    @Test
    fun `after a slow seek the time stands with the picture and the frame keeps its slot`() = runTest {
        val decoded = CompletableDeferred<Unit>()
        var seeking = false
        val job = launchClock { if (seeking) decoded.await() }
        advanceTimeBy(50)
        // A seek back to frame 0 that decodes for two seconds.
        index = 0
        seeking = true
        advanceTimeBy(2_000)
        assertEquals(listOf(1 to 40L), shownAt)
        seeking = false
        decoded.complete(Unit)
        advanceTimeBy(45)
        job.cancel()
        // Frame 0 arrived at 2 050 ms and is shown its full 40 ms before frame 1.
        assertEquals(listOf(1 to 40L, 1 to 2_090L), shownAt)
    }
}
