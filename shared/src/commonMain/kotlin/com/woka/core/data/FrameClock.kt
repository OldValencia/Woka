package com.woka.core.data

import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * A frame that declares no duration, or declares nothing sensible, still has to advance —
 * a GIF written with a zero delay means "as fast as is reasonable", and every browser
 * reads that as about ten frames a second rather than as a busy loop.
 */
private const val DEFAULT_FRAME_MS = 100

/** Below this, GIFs in the wild mean "the shortest you will actually draw". */
internal const val MINIMUM_FRAME_MS = 20

/** A guard, not a range: the slider stops at 0.5×, and a zero must never divide. */
private const val MINIMUM_SPEED = 0.1f

/**
 * The clock an animation runs on, as a suspend loop over nothing but frames.
 *
 * **It owns no state and knows no UI.** The viewer drives `MediaViewerState.frameIndex`
 * with it and the editor drives a local index; both were about to hold a copy of the
 * repeat arithmetic, which is one rule with two places to drift. What is left in each
 * caller is where the number lives and what redraws when it moves.
 *
 * [frameAt] is read rather than passed, because the caller's index can move underneath
 * this — a frame chosen by hand in the viewer's strip — and the loop has to see it.
 * [onFinished] fires only for an animation whose passes are numbered and spent.
 *
 * Returns immediately for anything that is not an animation: a photograph, a HEIC burst
 * and a multi-page TIFF have frames and no timings, so they never get a clock at all.
 *
 * [speed] is read before every delay rather than once, so the transport's speed slider
 * (RD-501) takes effect from the next frame instead of from the next play.
 *
 * **The wait counts from when a frame was shown**, not from when the loop got round to it:
 * waiting a full delay after each step lost 2–3 ms a tick, a 25 fps GIF played at 23
 * (R110-005 log, 2026-12-01). [ready] is awaited before each wait — the viewer's GIF stream
 * answers once the frame on screen is the one the clock named, so after a seek that has to
 * decode from the first frame the time stands with the picture instead of running ahead.
 */
suspend fun playFrames(
    frames: List<ImageFrame>,
    repeatCount: Int?,
    frameAt: () -> Int,
    show: (Int) -> Unit,
    onFinished: () -> Unit = {},
    frameDelay: (ImageFrame) -> Int = ImageFrame::frameDelayMs,
    speed: () -> Float = { 1f },
    ready: suspend () -> Unit = {},
    /** The clock the waits are measured on; a test hands in its virtual one. */
    timeSource: TimeSource = TimeSource.Monotonic
) {
    // A Live Photo's motion entry sits at the end of the strip carrying no duration,
    // and running the clock into it would try to play a `.mov` as a still. Frames that
    // declare nothing are not in the loop at all.
    val playable = frames.filter { (it.durationMs ?: 0) > 0 }
    if (playable.size < 2) return

    var passesLeft = repeatCount ?: -1
    // A pass-limited animation stops on its last frame. Starting *there* is a request
    // to see it again, so it rewinds first — without this the clock wraps on its very
    // first step, spends its last pass and stops without having moved.
    if (passesLeft >= 0 && frameAt() >= playable.last().index) show(playable.first().index)

    var shownAt = timeSource.markNow()
    while (true) {
        val current = playable.firstOrNull { it.index == frameAt() } ?: return
        ready()
        val wait = (frameDelay(current) / speed().coerceAtLeast(MINIMUM_SPEED)).toLong().milliseconds
        // A picture that came later than its whole slot (a seek decoding from the first frame)
        // gets its full slot from now; a few milliseconds late keeps the schedule.
        if (shownAt.elapsedNow() > wait) shownAt = timeSource.markNow()
        delay(wait - shownAt.elapsedNow())
        // Moved by hand while it waited — a seek: that frame is the one to wait for and show.
        if (frameAt() != current.index) {
            shownAt = timeSource.markNow()
            continue
        }

        val next = playable.nextAfter(frameAt())
        if (next.index <= frameAt()) {
            // A pass ended. `-1` is forever; anything else is spent one at a time and
            // stops on the **last** frame, which is where a non-looping animation ends.
            if (passesLeft == 0) {
                onFinished()
                return
            }
            if (passesLeft > 0) passesLeft--
        }
        show(next.index)
        shownAt = timeSource.markNow()
    }
}

/**
 * How long this frame stays on screen at 1× — the one rule the clock waits by and the
 * transport's time labels count with (RD-501), so the label and the picture agree.
 */
fun ImageFrame.frameDelayMs(): Int =
    (durationMs ?: DEFAULT_FRAME_MS).coerceAtLeast(MINIMUM_FRAME_MS)

/**
 * The next frame after [index], wrapping to the first. Called on a list that is
 * already only the playable frames and never empty, so it always answers.
 */
private fun List<ImageFrame>.nextAfter(index: Int): ImageFrame =
    firstOrNull { it.index > index } ?: first()
