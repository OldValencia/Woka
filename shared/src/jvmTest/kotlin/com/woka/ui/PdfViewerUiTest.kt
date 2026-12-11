package com.woka.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.woka.core.data.FrameKind
import com.woka.core.data.ImageFrame
import com.woka.core.data.MediaItem
import com.woka.feature.editor.EditorNoticeStatus
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.ViewerMedia
import com.woka.feature.viewer.shell.frames.FrameStripModel
import com.woka.feature.viewer.shell.viewerEditAction
import com.woka.support.ViewerUnderTest
import com.woka.support.onViewer
import com.woka.support.poster
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Two pages, as `PdfStillDecoder.frameSet` reports a two-page PDF: no primary, no clock. */
private val twoPages = FrameStripModel(frames = (0 until 2).map { ImageFrame(it, FrameKind.Sequence) })

/**
 * A PDF in the viewer (R111-119), at the level the user meets it: its pages are the frame
 * strip, and it has no Edit while the PDF editor waits for 1.1.2 (`PDF_EDITING_ENABLED`).
 *
 * The strip is supplied as `PdfStillDecoder` reports it, so no page is drawn here; what a
 * real file reports is `PdfStillDecoderTest`'s job.
 */
@OptIn(ExperimentalTestApi::class)
class PdfViewerUiTest {

    @BeforeTest
    fun reset() {
        EditorNoticeStatus.clear()
    }

    /** The harness's stills renamed to PDFs: the viewer never reads them, the fakes answer. */
    private fun documentsOf(images: List<MediaItem>): List<MediaItem> = images.map {
        MediaItem.Document(File(it.file.parentFile, "${it.file.nameWithoutExtension}.pdf"))
    }

    @Test
    fun `a two-page PDF shows a strip of two pages`() = onViewer(2) { images ->
        val items = documentsOf(images)
        val state = MediaViewerState(items[0].file.absolutePath)
        setContent { ViewerUnderTest(state, items, ViewerMedia.Still(poster()), strip = twoPages) }
        waitForIdle()

        (1..2).forEach { onAllNodesWithContentDescription("Frame $it").assertCountEquals(1) }
        onAllNodesWithContentDescription("Frame 3").assertCountEquals(0)
        assertEquals(2, state.frameCount)
    }

    @Test
    fun `choosing the second page shows it`() = onViewer(2) { images ->
        val items = documentsOf(images)
        val state = MediaViewerState(items[0].file.absolutePath)
        setContent { ViewerUnderTest(state, items, ViewerMedia.Still(poster()), strip = twoPages) }
        waitForIdle()

        onNodeWithContentDescription("Frame 2").performClick()
        assertEquals(1, state.frameIndex)
    }

    /** The viewer's Edit, as `MediaViewerScreen` wires it: none on a PDF, in the pill or the menu. */
    @Test
    fun `a PDF offers no Edit while its editor is not shipped`() {
        val document = MediaItem.Document(File("scan.pdf"))
        val state = MediaViewerState(document.file.absolutePath)

        assertNull(viewerEditAction(false, document, state, twoPages) {}, "a PDF offers Edit")
    }
}
