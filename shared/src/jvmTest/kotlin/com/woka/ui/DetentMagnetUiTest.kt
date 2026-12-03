package com.woka.ui

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.dp
import com.woka.core.ui.components.DetentMagnet
import com.woka.core.ui.components.DetentSlider
import com.woka.core.ui.components.DetentSliderColors
import com.woka.core.ui.theme.Theme
import com.woka.support.onUi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The zoom track's pull toward the size the file opened at (R110-003,
 * `.zoom-rail i.opening`): a press within the magnet's radius lands on the opening
 * size itself, anything further hands on its fraction as before.
 */
@OptIn(ExperimentalTestApi::class)
class DetentMagnetUiTest {

    @Test
    fun `the radius is measured along the track, in pixels`() {
        val magnet = DetentMagnet(at = 0.5f, onSnap = {})
        assertTrue(magnet.holds(0.52f, usablePx = 200f, radiusPx = 6f), "4 px off the mark")
        assertFalse(magnet.holds(0.54f, usablePx = 200f, radiusPx = 6f), "8 px off the mark")
    }

    @Test
    fun `a press beside the opening mark snaps onto it`() = onUi {
        var snapped = 0
        var tapped: Float? = null
        track(onSnap = { snapped++ }, onTap = { tapped = it })
        pressAt { width / 2f + 3f }
        assertEquals(1, snapped, "the press near the mark was not pulled onto it")
        assertNull(tapped, "the pulled press also handed on a fraction")
    }

    @Test
    fun `a press away from the opening mark is an ordinary tap`() = onUi {
        var snapped = 0
        var tapped: Float? = null
        track(onSnap = { snapped++ }, onTap = { tapped = it })
        pressAt { width * 0.9f }
        assertEquals(0, snapped, "a press far from the mark snapped to it")
        assertTrue((tapped ?: 0f) > 0.8f, "the tap was not handed on: $tapped")
    }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.track(onSnap: () -> Unit, onTap: (Float) -> Unit) {
    setContent {
        DetentSlider(
            fraction = 0.2f,
            colors = DetentSliderColors(
                track = Theme.colors.border,
                detent = Theme.colors.border,
                knob = Theme.colors.textPrimary
            ),
            onTap = onTap,
            modifier = Modifier.width(200.dp).testTag(TRACK),
            magnet = DetentMagnet(at = 0.5f, onSnap = onSnap)
        )
    }
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.pressAt(x: MouseInjectionScope.() -> Float) {
    onNodeWithTag(TRACK).performMouseInput {
        moveTo(Offset(x(), height / 2f))
        press()
        release()
    }
    waitForIdle()
}

private const val TRACK = "magnet-track"
