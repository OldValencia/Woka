package com.woka.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.IntSize
import com.woka.app.shell.LocalTopBarAccessories
import com.woka.app.shell.TopBarAccessoriesState
import com.woka.core.data.CarouselVisibility
import com.woka.core.data.MediaItem
import com.woka.core.data.ScalePreset
import com.woka.feature.viewer.shell.CarouselPosition
import com.woka.feature.viewer.shell.MediaViewerTopBarSetup
import com.woka.feature.viewer.shell.SizeMode
import com.woka.feature.viewer.shell.ToggleCarouselButton
import com.woka.feature.viewer.shell.VIEWER_FILE_NAME_TAG
import com.woka.feature.viewer.shell.carouselPosition
import com.woka.feature.viewer.shell.splitExtension
import com.woka.support.onUi
import com.woka.support.onUiWithSettings
import java.io.File
import java.text.NumberFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The windowed viewer's header (R110-003): the open file's name after Back, and its
 * place in the folder on the carousel toggle.
 */
@OptIn(ExperimentalTestApi::class)
class ViewerTopBarUiTest {

    @Test
    fun `the viewer names its file after Back and gives the slot back on the way out`() =
        onUiWithSettings { repository ->
            val accessories = TopBarAccessoriesState()
            var open by mutableStateOf(true)
            var currentId by mutableStateOf(File("holiday.jpg").absolutePath)
            accessories.leadingAccessory = { BasicText("underneath") }
            setContent {
                CompositionLocalProvider(LocalTopBarAccessories provides accessories) {
                    if (open) {
                        MediaViewerTopBarSetup(
                            sizeMode = SizeMode.Preset(ScalePreset.Fit),
                            containerSize = IntSize(800, 600),
                            nativeSize = IntSize(800, 600),
                            onSizeModeChange = {},
                            onOffsetReset = {},
                            carouselMode = CarouselVisibility.HIDDEN,
                            settingsRepo = repository,
                            currentId = currentId,
                            onClose = {},
                            onEdit = null,
                            onInfo = {},
                            isInfoOpen = false
                        )
                    }
                    accessories.leadingAccessory?.invoke()
                }
            }
            waitForIdle()
            onNodeWithTag(VIEWER_FILE_NAME_TAG).assertContentDescriptionEquals("holiday.jpg")
            onNodeWithText("underneath").assertDoesNotExist()

            // Registered once and read live: the next file renames the slot in place.
            currentId = File("beach.png").absolutePath
            waitForIdle()
            onNodeWithTag(VIEWER_FILE_NAME_TAG).assertContentDescriptionEquals("beach.png")

            open = false
            waitForIdle()
            onNodeWithTag(VIEWER_FILE_NAME_TAG).assertDoesNotExist()
            onNodeWithText("underneath").assertExists()
        }

    @Test
    fun `the extension stays when the base name gives way`() {
        assertEquals("holiday-in-the-mountains" to ".jpg", splitExtension("holiday-in-the-mountains.jpg"))
        assertEquals("archive.tar" to ".gz", splitExtension("archive.tar.gz"))
        assertEquals(".gitignore" to "", splitExtension(".gitignore"))
        assertEquals("README" to "", splitExtension("README"))
    }

    @Test
    fun `the position counts from one, in the user's digits, and is absent off the list`() {
        val items = listOf("a.jpg", "b.jpg", "c.jpg").map { MediaItem.Image(File(it)) }
        assertEquals(CarouselPosition(2, 3), carouselPosition(items[2].file.absolutePath, items))
        assertNull(carouselPosition(File("elsewhere.jpg").absolutePath, items))
        val format = NumberFormat.getIntegerInstance()
        assertEquals("3 of ${format.format(1204)}", CarouselPosition(2, 1204).label())
    }

    @Test
    fun `the carousel toggle carries the position as its state and keeps its name`() {
        onUi {
            setContent {
                ToggleCarouselButton(CarouselVisibility.AUTO, onToggleCarousel = {}, position = CarouselPosition(2, 12))
            }
            onNodeWithContentDescription("Toggle Carousel")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "3 of 12"))
        }
    }
}
