package com.woka.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.woka.feature.editor.EditorUndoToast
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.engine.video.CHAPTER_LANE_TAG
import com.woka.feature.editor.engine.video.CHAPTER_SAVE_TAG
import com.woka.feature.editor.engine.video.CHAPTER_START_TAG
import com.woka.feature.editor.engine.video.CHAPTER_TITLE_TAG
import com.woka.feature.editor.engine.video.chapterCellTag
import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.editor.tools.trim.WHOLE_SOURCE_ID
import com.woka.feature.editor.tools.trim.chapterFrameMs
import com.woka.feature.viewer.video.engine.frameRate
import com.woka.support.MainDispatcherRule
import com.woka.support.onTimeline
import com.woka.support.startKoinOnce
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A chapter's start typed in its `Starts at` field, Enter and `Save chapter` leaving the chapter,
 * and a chapter on the film's last frames (R110-004, reported 2026-12-05): one dragged there
 * vanished from the lane, out of reach, and the panel could only rename it.
 */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
class ChapterStartUiTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    @BeforeTest
    fun koin() = startKoinOnce()

    @AfterTest
    fun reset() = EditorUndoToast.dismiss()

    @Test
    fun `a typed start moves the chapter past its neighbour as one step, and Enter leaves the chapter`() =
        onChapterLane(twoChapters) { _, edits ->
            runOnIdle { edits.select("a") }
            waitForIdle()
            typeStart("2.25")
            assertEquals(2_250L, edits.startOf("a"))
            assertEquals(1, edits.commits)
            assertNull(edits.selectedId)
            onNodeWithTag(CHAPTER_START_TAG).assertDoesNotExist()
        }

    @Test
    fun `Enter in the title renames and leaves, and Save chapter leaves as Whole video does`() = onChapterLane(twoChapters) { _, edits ->
        runOnIdle { edits.select("b") }
        waitForIdle()
        onNodeWithTag(CHAPTER_TITLE_TAG).performClick()
        onNodeWithTag(CHAPTER_TITLE_TAG).performTextReplacement("Finale")
        onNodeWithTag(CHAPTER_TITLE_TAG).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("Finale", assertNotNull(TrimTool.chaptersIn(edits.document)).single { it.id == "b" }.title)
        assertNull(edits.selectedId)
        runOnIdle { edits.select("a") }
        waitForIdle()
        onNodeWithTag(CHAPTER_SAVE_TAG).performClick()
        waitForIdle()
        assertNull(edits.selectedId)
        assertEquals(1, edits.commits)
    }

    @Test
    fun `a start on another chapter is refused and the field keeps the old one`() = onChapterLane(twoChapters) { _, edits ->
        runOnIdle { edits.select("a") }
        waitForIdle()
        typeStart("1.5")
        assertEquals(0L, edits.startOf("a"))
        assertEquals(0, edits.commits)
        assertEquals("a", edits.selectedId, "a refused start left the chapter")
        onNodeWithTag(CHAPTER_START_TAG).assertTextEquals("00:00.0")
    }

    /** A lane so narrow that the last frames are under a pixel: the chapter there still shows, inside, and selects. */
    @Test
    fun `a chapter on the last frames is drawn inside the lane and can be picked`() {
        lateinit var marks: EditDocument
        onTimeline(width = { 150.dp }) { holder, _ ->
            val player = assertNotNull(holder.state)
            val at = player.durationMs - chapterFrameMs(player.frameRate()) - 1L
            marks = EditDocument(listOf(TrimTool.opFor(emptyList(), listOf(ChapterMark("end", WHOLE_SOURCE_ID, at, "End")))))
        }
        onTimeline(width = { 150.dp }, document = marks) { _, edits ->
            val cell = onNodeWithTag(chapterCellTag("end")).fetchSemanticsNode().boundsInRoot
            val lane = onNodeWithTag(CHAPTER_LANE_TAG).fetchSemanticsNode().boundsInRoot
            assertTrue(cell.width >= with(density) { 9.dp.toPx() } - 0.5f, "the chapter is ${cell.width} px wide")
            assertTrue(cell.right <= lane.right + 0.5f, "the chapter ends at ${cell.right}, past the lane's ${lane.right}")
            onNodeWithTag(chapterCellTag("end")).performClick()
            waitForIdle()
            assertEquals("end", edits.selectedId)
        }
    }
}

/** Focuses `Starts at`, types [time] over it and presses Enter. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.typeStart(time: String) {
    onNodeWithTag(CHAPTER_START_TAG).performClick()
    onNodeWithTag(CHAPTER_START_TAG).performTextReplacement(time)
    onNodeWithTag(CHAPTER_START_TAG).performKeyInput { pressKey(Key.Enter) }
    waitForIdle()
}
