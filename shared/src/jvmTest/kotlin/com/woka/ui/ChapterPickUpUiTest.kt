package com.woka.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import com.woka.feature.editor.EditorUndoToast
import com.woka.feature.editor.engine.video.CHAPTER_PICKUP_TAG
import com.woka.feature.editor.engine.video.chapterCellTag
import com.woka.support.MainDispatcherRule
import com.woka.support.startKoinOnce
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * `Move start…` on the chapter lane (R110-004, `chapters.js` `movePickup`): the one way a chapter
 * passes its neighbour — a click on the timeline places it as one step, Esc puts it back. Split
 * out of `ChapterLaneUiTest` for the size mandate; the lane is that test's.
 */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
class ChapterPickUpUiTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    @BeforeTest
    fun koin() = startKoinOnce()

    @AfterTest
    fun reset() = EditorUndoToast.dismiss()

    @Test
    fun `Move start places a chapter past its neighbour, and Esc puts it back`() = onChapterLane(twoChapters) { _, edits ->
        val b = onNodeWithTag(chapterCellTag("b")).fetchSemanticsNode().boundsInRoot
        pickUp("a")
        onNodeWithTag(CHAPTER_PICKUP_TAG).performMouseInput {
            moveTo(Offset(b.right - 4f, b.center.y))
            moveBy(Offset(-1f, 0f))
            press()
            release()
        }
        waitForIdle()
        assertTrue(edits.startOf("a") > edits.startOf("b"), "a did not pass b: ${edits.startOf("a")}")
        assertEquals(1, edits.commits)

        val placed = edits.startOf("a")
        pickUp("a")
        onNodeWithTag(CHAPTER_PICKUP_TAG).performMouseInput { moveTo(Offset(b.left + 20f, b.center.y)) }
        onNodeWithTag(CHAPTER_PICKUP_TAG).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithTag(CHAPTER_PICKUP_TAG).assertDoesNotExist()
        assertEquals(placed, edits.startOf("a"))
        assertEquals(1, edits.commits)
    }

    /** Right-clicks chapter [id]'s cell and picks `Move start…`. */
    private fun ComposeUiTest.pickUp(id: String) {
        onNodeWithTag(chapterCellTag(id)).performMouseInput { rightClick(center) }
        waitForIdle()
        onNodeWithText("Move start…").performClick()
        waitForIdle()
        onNodeWithTag(CHAPTER_PICKUP_TAG).assertExists()
    }
}
