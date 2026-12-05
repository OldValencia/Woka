package com.woka.unit

import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.core.GifFrameRate
import com.woka.feature.editor.core.GifSample
import com.woka.feature.editor.core.gifSampleSchedule
import com.woka.feature.editor.core.initialGifRange
import com.woka.feature.editor.shell.gifTime
import com.woka.feature.editor.shell.parseGifTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GifExportTimingTest {
    @Test
    fun `a long result selects thirty seconds at the playhead or before the end`() {
        assertEquals(GifExportRange(51_000, 81_000), initialGifRange(90_000, 51_000))
        assertEquals(GifExportRange(60_000, 90_000), initialGifRange(90_000, 88_000))
        assertEquals(GifExportRange(0, 13_000), initialGifRange(13_000, 5_000))
        assertTrue(GifExportRange(42, 30_042).fits(30_042))
        assertFalse(GifExportRange(42, 30_043).fits(40_000))
        assertFalse(GifExportRange(42, 30_042).fits(30_041))
        assertFalse(GifExportRange(42, 42).fits(30_042))
    }

    @Test
    fun `centiseconds preserve a retimed timeline and absorb a ten millisecond tail`() {
        val range = GifExportRange(510, 721)
        val samples = gifSampleSchedule(range, GifFrameRate.Fps15)
        assertEquals(listOf(510L, 580L, 640L), samples.map { it.atMs })
        assertEquals(listOf(70, 60, 80), samples.map { it.delayMs })
        assertEquals(listOf(GifSample(40, 20)), gifSampleSchedule(GifExportRange(40, 41), GifFrameRate.Fps20))
    }

    @Test
    fun `halving twenty fps drops every other sample at the same duration`() {
        val range = GifExportRange(5_000, 35_000)
        val full = gifSampleSchedule(range, GifFrameRate.Fps20)
        val half = gifSampleSchedule(range, GifFrameRate.Fps10)
        assertEquals(full.filterIndexed { i, _ -> i % 2 == 0 }.map { it.atMs }, half.map { it.atMs })
        assertEquals(30_000, half.sumOf { it.delayMs })
    }

    @Test
    fun `time fields accept seconds minutes or hours with milliseconds`() {
        assertEquals(62_305L, parseGifTime("01:02.305"))
        assertEquals(2_300L, parseGifTime("2.3"))
        assertEquals(4_876_581L, parseGifTime("1:21:16.581"))
        assertEquals(4_876_581L, parseGifTime("81:16.581"))
        assertNull(parseGifTime("01:60"))
        assertNull(parseGifTime("1:60:00"))
        assertNull(parseGifTime("2.1234"))
    }

    @Test
    fun `a film longer than an hour writes its times with hours`() {
        assertEquals("1:21:16.581", gifTime(4_876_581L, withHours = true))
        assertEquals("0:00:02.500", gifTime(2_500L, withHours = true))
        assertEquals("00:02.500", gifTime(2_500L))
    }
}
