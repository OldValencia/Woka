package com.woka.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import com.woka.core.data.ScalePreset
import com.woka.core.system.BundledNatives
import com.woka.feature.viewer.document.DocumentOpening
import com.woka.feature.viewer.document.PDF_PRESENT_BAR_TAG
import com.woka.feature.viewer.document.PDF_PRESENT_TAG
import com.woka.feature.viewer.document.PageBitmaps
import com.woka.feature.viewer.document.PresentationContent
import com.woka.feature.viewer.document.PresentationZoom
import com.woka.feature.viewer.shell.SizeMode
import com.woka.feature.viewer.shell.percentIn
import com.woka.support.PdfFixtures
import com.woka.support.onViewer
import com.woka.support.presentationMarks
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.koin.core.context.GlobalContext
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Zoom in a presentation (1.1.2), through the real worker (skipped where it is not built), on `PdfFixtures.long`. */
@OptIn(ExperimentalTestApi::class)
class PdfPresentationZoomUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-present-zoom").toFile()
    private val fixtures = PdfFixtures(folder)
    private var page by mutableStateOf(0)
    private val zoom = PresentationZoom()

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    private fun ComposeUiTest.present() {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val bitmaps: PageBitmaps = GlobalContext.get().get()
        val sizes = (runBlocking { bitmaps.opening(fixtures.long) } as DocumentOpening.Pages).sizes
        val marks = presentationMarks()
        setContent {
            PresentationContent(fixtures.long, sizes, page, bitmaps, marks, zoom, onPage = { page = it }, onExit = {})
        }
        waitForIdle()
    }

    private fun percent() = zoom.mode.percentIn(zoom.container, zoom.native)

    @Test
    fun `it starts at Fit, and the pill's plus and Ctrl + wheel zoom in`() = onViewer(0) {
        present()
        assertEquals(SizeMode.Preset(ScalePreset.Fit), zoom.mode)
        onNodeWithText("Fit · ${percent()}%").assertExists()
        val fit = percent()
        onNodeWithText("+").performClick()
        waitForIdle()
        val stepped = percent()
        assertTrue(stepped > fit, "+ zooms in: $fit → $stepped")
        onNodeWithTag(PDF_PRESENT_TAG).performKeyInput { keyDown(Key.CtrlLeft) }
        onNodeWithTag(PDF_PRESENT_TAG).performMouseInput { scroll(-1f) }
        onNodeWithTag(PDF_PRESENT_TAG).performKeyInput { keyUp(Key.CtrlLeft) }
        waitForIdle()
        assertTrue(percent() > stepped, "Ctrl + wheel zooms in: $stepped → ${percent()}")
        assertEquals(0, page, "zooming turns nothing")
    }

    @Test
    fun `zoomed past the screen, a drag moves the page and a click still turns it`() = onViewer(0) {
        present()
        runOnIdle { zoom.mode = SizeMode.Zoom(400) }
        waitForIdle()
        onNodeWithTag(PDF_PRESENT_TAG).performMouseInput {
            moveTo(center)
            press()
            repeat(5) { moveBy(Offset(0f, -40f)) }
            release()
        }
        waitForIdle()
        assertEquals(0, page, "a drag turns nothing")
        onNodeWithTag(PDF_PRESENT_TAG).performMouseInput { click(center) }
        waitForIdle()
        assertEquals(1, page)
        assertEquals(SizeMode.Zoom(400), zoom.mode, "a new page keeps the zoom")
    }

    @Test
    fun `the controls stay while the zoom's menu is open`() = onViewer(0) {
        present()
        onNodeWithText("Fit · ${percent()}%").performClick()
        waitForIdle()
        assertTrue(zoom.menuOpen)
        mainClock.autoAdvance = false
        mainClock.advanceTimeBy(3_000)
        onNodeWithTag(PDF_PRESENT_BAR_TAG).assertExists()
    }
}
