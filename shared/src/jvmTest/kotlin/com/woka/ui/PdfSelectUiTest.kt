package com.woka.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import com.woka.feature.viewer.document.PAGE_SHEET_TAG
import com.woka.feature.viewer.document.PDF_FIND_COUNT_TAG
import com.woka.feature.viewer.document.PDF_SELECTION_MENU_TAG
import com.woka.feature.viewer.document.PDF_SELECTION_TAG
import com.woka.support.PdfFixtures
import com.woka.support.VIEWER
import com.woka.support.WORDS_READ_MS
import com.woka.support.onViewer
import com.woka.support.pointOnPage1
import com.woka.support.selectOnPage1
import org.junit.Assume.assumeFalse
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Selecting a PDF's text (R111-129), through the real worker (skipped where it is not built), on
 * find's three pages: page 1 is "Revenue grew this quarter" in 24 pt Helvetica from (60, 242) pt.
 */
@OptIn(ExperimentalTestApi::class)
class PdfSelectUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-select").toFile()
    private val fixtures = PdfFixtures(folder)

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    @Test
    fun `a drag over two words selects them and draws the selection`() = onViewer(0) {
        assertEquals("Revenue grew", selectOnPage1(fixtures).selectedText)
        onNodeWithTag("${PDF_SELECTION_TAG}1").assertIsDisplayed()
    }

    @Test
    fun `a double-click selects a word`() = onViewer(0) {
        val state = selectOnPage1(fixtures, to = Offset(100f, 235f))
        val word = pointOnPage1(Offset(303f, 235f))
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { doubleClick(word) }
        waitForIdle()
        assertEquals("quarter", state.selectedText)
    }

    @Test
    fun `a drag in the margin selects nothing`() = onViewer(0) {
        val state = selectOnPage1(fixtures)
        val margin = pointOnPage1(Offset(20f, 500f))
        val inside = pointOnPage1(Offset(300f, 520f))
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput {
            moveTo(margin)
            press()
            moveTo(inside)
            release()
        }
        waitForIdle()
        assertNull(state.selectedText)
        onNodeWithTag("${PDF_SELECTION_TAG}1").assertDoesNotExist()
    }

    @Test
    fun `the menu's Find searches for the selection and clears it`() = onViewer(0) {
        val state = selectOnPage1(fixtures)
        val inside = pointOnPage1(Offset(100f, 235f))
        onNodeWithTag("${PAGE_SHEET_TAG}1").performMouseInput { rightClick(inside) }
        waitForIdle()
        onNodeWithTag(PDF_SELECTION_MENU_TAG).assertIsDisplayed()
        onNodeWithText("Copy").assertIsDisplayed()

        onNodeWithText("Find “Revenue grew”").performClick()
        waitUntil(timeoutMillis = WORDS_READ_MS) { runCatching { onNodeWithTag(PDF_FIND_COUNT_TAG).assertTextEquals("1 of 1") }.isSuccess }
        assertNull(state.selectedText)
        onNodeWithTag(PDF_SELECTION_MENU_TAG).assertDoesNotExist()
    }

    @Test
    fun `Esc clears the selection and leaves the viewer open`() = onViewer(0) {
        val state = selectOnPage1(fixtures)
        onNodeWithTag(VIEWER).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertNull(state.selectedText)
        onNodeWithTag("${PDF_SELECTION_TAG}1").assertDoesNotExist()
        onNodeWithTag("${PAGE_SHEET_TAG}1").assertIsDisplayed()
    }

    @Test
    fun `Ctrl+C puts the selection on the clipboard`() = onViewer(0) {
        assumeFalse("no clipboard without a display", GraphicsEnvironment.isHeadless())
        selectOnPage1(fixtures)
        onNodeWithTag(VIEWER).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        waitForIdle()
        assertEquals("Revenue grew", Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor))
    }
}
