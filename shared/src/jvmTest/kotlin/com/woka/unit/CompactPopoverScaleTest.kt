package com.woka.unit

import androidx.compose.ui.unit.dp
import com.woka.feature.viewer.shell.compactPopoverScale
import kotlin.test.Test
import kotlin.test.assertEquals

/** How large a popover draws over PiP's compact bar (RD-601, the author's check 2026-11-29). */
class CompactPopoverScaleTest {

    @Test
    fun `full size from 480 dp up`() {
        assertEquals(1f, compactPopoverScale(480.dp), 0.001f)
        assertEquals(1f, compactPopoverScale(1080.dp), 0.001f)
    }

    @Test
    fun `0_65 at the minimum window and below`() {
        assertEquals(0.65f, compactPopoverScale(180.dp), 0.001f)
        assertEquals(0.65f, compactPopoverScale(0.dp), 0.001f)
    }

    @Test
    fun `the default 270 dp PiP draws it smaller than full size`() {
        assertEquals(0.755f, compactPopoverScale(270.dp), 0.001f)
    }
}
