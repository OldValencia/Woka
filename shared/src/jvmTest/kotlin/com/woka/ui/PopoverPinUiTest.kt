package com.woka.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.woka.feature.viewer.shell.HoverTarget
import com.woka.feature.viewer.shell.PopoverHoverEffect
import com.woka.feature.viewer.shell.PopoverHoverState
import com.woka.feature.viewer.shell.releasePinnedOnPress
import com.woka.support.onUi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The subtitle appearance panel, pinned (R110-003): opened by a click, it stays while
 * the pointer wanders — over other drop-ups' icons included — and a press outside it,
 * or Escape through `unpin`, lets the hover drop-ups work again.
 */
@OptIn(ExperimentalTestApi::class)
class PopoverPinUiTest {

    @Test
    fun `a pinned popover outlasts the pointer and the other icons`() = onUi {
        val hover = PopoverHoverState()
        setContent { PopoverHoverEffect(hover) }
        hover.setHovered(HoverTarget.Subtitle, true)
        hover.pin(HoverTarget.Subtitle)
        hover.setHovered(HoverTarget.Subtitle, false)
        hover.setHovered(HoverTarget.Volume, true)
        mainClock.advanceTimeBy(1_000L)
        waitForIdle()
        assertEquals(HoverTarget.Subtitle, hover.visibleTarget, "the pin gave way to the pointer")

        assertTrue(hover.unpin(), "unpin did not report the pin it released")
        waitForIdle()
        assertEquals(HoverTarget.Volume, hover.visibleTarget, "the hover drop-ups stayed shut after the pin")
        assertFalse(hover.unpin(), "Escape would stop at a pin that is no longer there")
    }

    @Test
    fun `a press outside releases the pin and a press on it does not`() = onUi {
        val hover = PopoverHoverState()
        setContent {
            PopoverHoverEffect(hover)
            Box(Modifier.size(200.dp).releasePinnedOnPress(hover).testTag(AREA))
        }
        hover.pin(HoverTarget.Subtitle)
        hover.overPinned = true
        onNodeWithTag(AREA).performClick()
        waitForIdle()
        assertEquals(HoverTarget.Subtitle, hover.pinned, "a press on the panel itself released it")

        hover.overPinned = false
        onNodeWithTag(AREA).performClick()
        waitForIdle()
        assertEquals(HoverTarget.None, hover.pinned, "a press outside left the panel pinned")
    }
}

private const val AREA = "pin-area"
