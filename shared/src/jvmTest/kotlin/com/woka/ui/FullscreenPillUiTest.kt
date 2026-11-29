package com.woka.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.ScalePreset
import com.woka.feature.viewer.shell.MediaViewerFullscreenControls
import com.woka.feature.viewer.shell.SizeMode
import com.woka.support.onUi
import com.woka.support.startKoinOnce
import kotlin.test.BeforeTest
import kotlin.test.Test

/**
 * The fullscreen window's pill (RD-601, `#viewer/fullscreen`, `#viewer/pip`): size | PiP in
 * fullscreen, the PiP button alone in PiP, and never the inert carousel eye.
 */
@OptIn(ExperimentalTestApi::class)
class FullscreenPillUiTest {

    @BeforeTest
    fun koin() = startKoinOnce()

    @Test
    fun `fullscreen shows size and PiP, PiP shows only PiP, neither shows the carousel`() = onUi {
        var isPip by mutableStateOf(false)
        setContent {
            MediaViewerFullscreenControls(
                sizeMode = SizeMode.Preset(ScalePreset.Fit),
                containerSize = IntSize(1920, 1080),
                nativeSize = IntSize(1920, 1080),
                onSizeModeChange = { },
                onOffsetReset = { },
                isPipWindow = isPip,
                onTogglePipWindow = { }
            )
        }
        waitForIdle()
        onAllNodesWithTag("viewer-size").assertCountEquals(1)
        onAllNodesWithTag("viewer-pip").assertCountEquals(1)
        onAllNodesWithContentDescription("Toggle Carousel").assertCountEquals(0)

        isPip = true
        waitForIdle()
        onAllNodesWithTag("viewer-size").assertCountEquals(0)
        onAllNodesWithTag("viewer-pip").assertCountEquals(1)
        onAllNodesWithContentDescription("Toggle Carousel").assertCountEquals(0)
    }
}
