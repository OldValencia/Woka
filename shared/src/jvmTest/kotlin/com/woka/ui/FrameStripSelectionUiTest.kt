package com.woka.ui

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.core.ui.components.frames.FrameStrip
import com.woka.support.onUi
import java.io.File
import kotlin.test.Test

private val forty = (0 until 40).map { ImageFrame(it, FrameKind.Sequence) }
private val document = MediaItem.Document(File("forty.pdf"))

/** The strip as the reader uses it (R111-120): a row of pages selected, and followed. */
@OptIn(ExperimentalTestApi::class)
class FrameStripSelectionUiTest {

    @Test
    fun `a row of two selects two frames`() = onUi {
        setContent {
            FrameStrip(document, forty, selectedIndex = 2, loadPreview = { _, _ -> null }, onSelectFrame = {}, selectedCount = 2)
        }
        onNodeWithContentDescription("Frame 2").assertIsNotSelected()
        onNodeWithContentDescription("Frame 3").assertIsSelected()
        onNodeWithContentDescription("Frame 4").assertIsSelected()
        onNodeWithContentDescription("Frame 5").assertIsNotSelected()
    }

    @Test
    fun `a selection past the strip's edge is brought into view`() = onUi {
        var selected by mutableStateOf(0)
        setContent {
            FrameStrip(
                document, forty, selectedIndex = selected, loadPreview = { _, _ -> null }, onSelectFrame = {},
                modifier = Modifier.height(300.dp)
            )
        }
        selected = 29
        waitForIdle()
        onNodeWithContentDescription("Frame 30").assertIsDisplayed().assertIsSelected()
    }
}
