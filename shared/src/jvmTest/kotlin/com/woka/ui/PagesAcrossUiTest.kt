package com.woka.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.CarouselVisibility
import com.woka.core.data.MediaItem
import com.woka.core.data.ScalePreset
import com.woka.feature.viewer.document.PAGES_ACROSS_MENU_TAG
import com.woka.feature.viewer.document.PAGES_ACROSS_TAG
import com.woka.feature.viewer.document.PDF_CONTENTS_TAG
import com.woka.feature.viewer.document.PDF_PRESENT_BUTTON_TAG
import com.woka.feature.viewer.document.PagesAcrossControl
import com.woka.feature.viewer.document.pagesAcrossFor
import com.woka.feature.viewer.shell.MediaViewerNormalControls
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.SizeMode
import com.woka.support.onUi
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The pill's Pages across (R111-120), Contents (R111-131) and Present (R111-133), mounted as `CanvasPillUiTest` mounts the pill. */
@OptIn(ExperimentalTestApi::class)
class PagesAcrossUiTest {

    @Composable
    private fun Pill(pagesAcross: PagesAcrossControl?) {
        MediaViewerNormalControls(
            sizeMode = SizeMode.Preset(ScalePreset.Fit),
            containerSize = IntSize(800, 600),
            nativeSize = IntSize(794, 1123),
            onSizeModeChange = {},
            onOffsetReset = {},
            carouselMode = CarouselVisibility.AUTO,
            onToggleCarousel = {},
            onEdit = {},
            onInfo = {},
            isInfoOpen = false,
            showHdrMode = false,
            pagesAcross = pagesAcross
        )
    }

    @Test
    fun `the button is there with a control`() = onUi {
        setContent { Pill(PagesAcrossControl(1) {}) }
        onNodeWithTag(PAGES_ACROSS_TAG).assertIsDisplayed()
    }

    @Test
    fun `without one, as for anything but a PDF, there is no button`() = onUi {
        setContent { Pill(null) }
        onAllNodesWithTag(PAGES_ACROSS_TAG).assertCountEquals(0)
    }

    @Test
    fun `its popover offers one to four and a pick is passed on and closes it`() = onUi {
        var picked = 0
        setContent { Pill(PagesAcrossControl(2) { picked = it }) }
        onNodeWithTag(PAGES_ACROSS_TAG).performClick()
        onNodeWithTag(PAGES_ACROSS_MENU_TAG).assertIsDisplayed()
        onNodeWithText("Pages across").assertIsDisplayed()
        (1..4).forEach { onNodeWithText("$it").assertIsDisplayed() }

        onNodeWithText("3").performClick()
        assertEquals(3, picked)
        onAllNodesWithTag(PAGES_ACROSS_MENU_TAG).assertCountEquals(0)
    }

    @Test
    fun `Contents is beside Pages across, and a click on it is passed on`() = onUi {
        var toggled = 0
        setContent { Pill(PagesAcrossControl(1, hasContents = true, onContents = { toggled++ }) {}) }
        onNodeWithTag(PDF_CONTENTS_TAG).assertIsDisplayed()
        onNodeWithTag(PDF_CONTENTS_TAG).performClick()
        assertEquals(1, toggled)
    }

    @Test
    fun `a PDF without an outline offers no Contents`() = onUi {
        setContent { Pill(PagesAcrossControl(1) {}) }
        onNodeWithTag(PAGES_ACROSS_TAG).assertIsDisplayed()
        onAllNodesWithTag(PDF_CONTENTS_TAG).assertCountEquals(0)
    }

    @Test
    fun `Present starts a presentation of the PDF`() = onUi {
        val state = MediaViewerState("a.pdf")
        setContent { Pill(pagesAcrossFor(state, MediaItem.Document(File("a.pdf")))) }
        onNodeWithTag(PDF_PRESENT_BUTTON_TAG).performClick()
        assertTrue(state.presenting)
    }
}
