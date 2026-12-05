package com.woka.unit

import com.woka.feature.editor.engine.video.parseChapterTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the `Starts at` field takes (R110-004): `h:mm:ss.f`, `m:ss.f` or seconds, to the millisecond. */
class ChapterTimeParseTest {

    @Test
    fun `the lane's own format and shorter forms read back`() {
        assertEquals(3_823_600L, parseChapterTime("1:03:43.6"))
        assertEquals(65_000L, parseChapterTime("1:05"))
        assertEquals(65_500L, parseChapterTime(" 65.5 "))
        assertEquals(12_345L, parseChapterTime("00:12.3456"))
        assertEquals(7_000L, parseChapterTime("7."))
    }

    @Test
    fun `anything else is no time`() {
        listOf("", "abc", "1:75", "1:60:00", "1:2:3:4", "-5", "1::2", ".5", "1e3").forEach {
            assertNull(parseChapterTime(it), "'$it' was read as a time")
        }
    }
}
