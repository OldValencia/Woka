package com.woka.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.document.PDF_PAGE_MENU_TAG
import com.woka.feature.viewer.document.PDF_SELECTION_MENU_TAG
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.support.PdfFixtures
import com.woka.support.VIEWER
import com.woka.support.onViewer
import com.woka.support.pointOnPage1
import com.woka.support.selectOnPage1
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Copy a page (R111-110), through the real worker (skipped where it is not built), on find's three
 * pages: a page's right-click menu, Copy page in the selection's menu, and Ctrl+C with nothing
 * selected. What reaches the clipboard is `PdfPageCopyTest`'s.
 */
@OptIn(ExperimentalTestApi::class)
class PdfPageMenuUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-page-menu").toFile()
    private val fixtures = PdfFixtures(folder)

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    /** The words PDF in the viewer, page 1's text read, and nothing selected. */
    private fun ComposeUiTest.nothingSelected(): MediaViewerState {
        val state = selectOnPage1(fixtures)
        onNodeWithTag(VIEWER).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertNull(state.selectedText)
        return state
    }

    private fun ComposeUiTest.rightClickPage1(at: Offset) {
        val point = pointOnPage1(at)
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { rightClick(point) }
        waitForIdle()
    }

    @Test
    fun `a right click on a page with nothing selected opens its menu, Copy page`() = onViewer(0) {
        nothingSelected()
        rightClickPage1(Offset(300f, 500f))

        onNodeWithTag(PDF_PAGE_MENU_TAG).assertIsDisplayed()
        onNodeWithText("Copy page").assertIsDisplayed()
        onNodeWithText("Ctrl+C").assertIsDisplayed()
        onNodeWithText("Copy page").performClick()
        waitForIdle()
        onNodeWithTag(PDF_PAGE_MENU_TAG).assertDoesNotExist()
    }

    @Test
    fun `the selection's menu ends with Copy page`() = onViewer(0) {
        selectOnPage1(fixtures)
        rightClickPage1(Offset(100f, 235f))

        onNodeWithTag(PDF_SELECTION_MENU_TAG).assertIsDisplayed()
        onNodeWithText("Copy").assertIsDisplayed()
        onNodeWithText("Copy page").assertIsDisplayed()
        onNodeWithTag(PDF_PAGE_MENU_TAG).assertDoesNotExist()
    }

    @Test
    fun `Ctrl+C with a selection copies its text, and with nothing selected asks for the page`() = onViewer(0) {
        val state = selectOnPage1(fixtures)
        val before = state.pageCopy.seq
        onNodeWithTag(VIEWER).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        waitForIdle()
        assertEquals(before, state.pageCopy.seq)

        onNodeWithTag(VIEWER).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithTag(VIEWER).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        waitForIdle()
        assertEquals(before + 1, state.pageCopy.seq)
    }
}
