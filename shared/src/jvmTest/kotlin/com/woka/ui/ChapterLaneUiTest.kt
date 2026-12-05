package com.woka.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import com.woka.feature.editor.EditorUndoToast
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.engine.video.CHAPTER_PLACEHOLDER_TAG
import com.woka.feature.editor.engine.video.CHAPTER_TITLE_TAG
import com.woka.feature.editor.engine.video.CLIPS_OVERVIEW_TAG
import com.woka.feature.editor.engine.video.ClipPanel
import com.woka.feature.editor.engine.video.VideoPlayerHolder
import com.woka.feature.editor.engine.video.chapterCellTag
import com.woka.feature.editor.engine.video.chapterRowTag
import com.woka.feature.editor.engine.video.clipRowTag
import com.woka.feature.editor.engine.video.timelineKey
import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.editor.tools.trim.WHOLE_SOURCE_ID
import com.woka.feature.editor.tools.trim.chapterFrameMs
import com.woka.feature.viewer.video.engine.frameRate
import com.woka.support.FixtureTimeline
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

/** Two chapters on the uncut 3 s film: `a` from 0, `b` from 1.5 s. */
internal val twoChapters = EditDocument(
    listOf(TrimTool.opFor(emptyList(), listOf(ChapterMark("a", WHOLE_SOURCE_ID, 0L, "A"), ChapterMark("b", WHOLE_SOURCE_ID, 1_500L, "B"))))
)

/** The lane over the 3 s film, with the Clips tab beside it on the same holder. */
@OptIn(ExperimentalTestApi::class)
internal fun onChapterLane(document: EditDocument, block: ComposeUiTest.(VideoPlayerHolder, FixtureTimeline) -> Unit) =
    onTimeline(document = document, panel = { holder, edits -> ClipPanel(holder, edits.document, edits.selectedId) }, block = block)

/** Where chapter [id] starts, in source time, as the document states it. */
internal fun FixtureTimeline.startOf(id: String): Long = assertNotNull(TrimTool.chaptersIn(document)).single { it.id == id }.sourceMs

/**
 * The chapter lane and the Clips tab over a real player (R110-004, `#editor/video`): the tab
 * with nothing selected lists clips and chapters, the placeholder adds one at 0, a drag stops a
 * frame short of a neighbour, and Del removes one behind an Undo. `Move start…`: `ChapterPickUpUiTest`.
 */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
class ChapterLaneUiTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    @BeforeTest
    fun koin() = startKoinOnce()

    @AfterTest
    fun reset() = EditorUndoToast.dismiss()

    @Test
    fun `with nothing selected the Clips tab lists every clip and chapter`() {
        val clips = listOf(TrimClip("x", 0L, 1_500L), TrimClip("y", 1_500L, 3_000L, key = 1))
        val marks = listOf(ChapterMark("intro", "x", 0L, "Intro"), ChapterMark("end", "y", 2_000L))
        onChapterLane(EditDocument(listOf(TrimTool.opFor(clips, marks)))) { _, _ ->
            onNodeWithTag(CLIPS_OVERVIEW_TAG).assertExists()
            listOf(clipRowTag("x"), clipRowTag("y"), chapterRowTag("intro"), chapterRowTag("end")).forEach { onNodeWithTag(it).assertExists() }
        }
    }

    @Test
    fun `the placeholder adds an untitled chapter at 0 and focuses its title`() {
        val late = EditDocument(listOf(TrimTool.opFor(emptyList(), listOf(ChapterMark("late", WHOLE_SOURCE_ID, 1_000L, "Late")))))
        onChapterLane(late) { _, edits ->
            onNodeWithTag(CHAPTER_PLACEHOLDER_TAG).performClick()
            waitForIdle()
            val added = assertNotNull(TrimTool.chaptersIn(edits.document)).single { it.id != "late" }
            assertEquals(0L to "", added.sourceMs to added.title)
            assertEquals(added.id, edits.selectedId)
            assertEquals(1, edits.commits)
            onNodeWithTag(CHAPTER_TITLE_TAG).assertIsFocused()
        }
    }

    @Test
    fun `a dragged start stops a frame short of the chapter before it`() = onChapterLane(twoChapters) { holder, edits ->
        val frame = chapterFrameMs(holder.state?.frameRate())
        onNodeWithTag(chapterCellTag("b")).performMouseInput {
            moveTo(Offset(2f, centerY))
            press()
            repeat(20) { moveBy(Offset(-60f, 0f)) }
            release()
        }
        waitForIdle()
        assertEquals(frame, edits.startOf("b"))
        assertEquals(1, edits.commits)
    }

    @Test
    fun `Del removes the selected chapter, and the toast's Undo asks for the step back`() = onChapterLane(twoChapters) { holder, edits ->
        runOnIdle { edits.select("b") }
        waitForIdle()
        assertTrue(runOnIdle { holder.timelineKey(Key.Delete) })
        waitForIdle()
        assertEquals(listOf("a"), assertNotNull(TrimTool.chaptersIn(edits.document)).map { it.id })
        assertNull(edits.selectedId)
        runOnIdle { EditorUndoToast.undo() }
        assertEquals(1, edits.undos)
    }
}
