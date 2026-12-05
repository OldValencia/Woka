package com.woka.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.engine.video.chapterCellTag
import com.woka.feature.editor.engine.video.codedChapters
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.fixtures.CHAPTERS
import com.woka.fixtures.SampleMedia
import com.woka.support.MainDispatcherRule
import com.woka.support.onTimeline
import com.woka.support.startKoinOnce
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A film's own chapters on the lane (R110-004), read as the editor opens: `chapters.mkv` holds
 * three, from 0, 0.8 s and 2 s. They are laid on the clips each time and **never written**, so
 * opening pushes no step and `Cancel` has nothing to leave behind.
 */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
class ChapterImportUiTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    @BeforeTest
    fun koin() = startKoinOnce()

    private val film = SampleMedia.file(CHAPTERS)

    @Test
    fun `the file's chapters open on the lane with no step and nothing written`() =
        onTimeline(file = film, embedded = codedChapters(film)) { _, edits ->
            listOf("embedded-0", "embedded-1", "embedded-2").forEach { onNodeWithTag(chapterCellTag(it)).assertExists() }
            assertEquals(0, edits.commits)
            assertNull(TrimTool.chaptersIn(edits.document))
            assertNull(edits.document.pending)
        }

    /** A recipe from before chapters, cut to seconds 1–3: the first two land on its edge, the later shows. */
    @Test
    fun `a legacy recipe with a cut keeps its cut, and its chapters land by the rule`() {
        val legacy = EditDocument(listOf(TrimTool.opFor(listOf(TrimClip("x", 1_000L, 3_000L)))))
        onTimeline(document = legacy, file = film, embedded = codedChapters(film)) { _, edits ->
            onNodeWithTag(chapterCellTag("embedded-0")).assertDoesNotExist()
            onNodeWithTag(chapterCellTag("embedded-1")).assertExists()
            onNodeWithTag(chapterCellTag("embedded-2")).assertExists()
            assertEquals(listOf(TrimClip("x", 1_000L, 3_000L)), TrimTool.clipsIn(edits.document))
            assertEquals(0, edits.commits)
            assertNull(TrimTool.chaptersIn(edits.document))
        }
    }
}
