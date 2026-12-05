package com.woka.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.woka.core.data.HdrViewMode
import com.woka.core.data.MediaKind
import com.woka.core.ui.components.formatFileSize
import com.woka.feature.editor.EditorRenderStatus
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditLayers
import com.woka.feature.editor.core.EditorEngine
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.engine.video.VideoGifOutput
import com.woka.feature.editor.engine.video.captureGifExportSource
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.editor.tools.trim.totalMs
import com.woka.integration.writeGifTestVideo
import com.woka.support.ExportingEngine
import com.woka.support.FixtureEngine
import com.woka.support.MainDispatcherRule
import com.woka.support.WaysOutHost
import com.woka.support.onEditor
import com.woka.support.onUi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class GifExportUiTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    @AfterTest
    fun clear() = EditorRenderStatus.clear()

    @Test
    fun `the menu opens a local range and Save GIF publishes exactly the measured preview`() {
        val hold = TrimTool.opFor(listOf(TrimClip("hold", 350, 350, holdMs = 32_000)))
        val initial = EditDocument(listOf(hold))
        val dir = Files.createTempDirectory("woka-gif-ui").toFile()
        try {
            val source = File(dir, "Source.mp4").also(::writeGifTestVideo)
            onEditor(listOf(TrimTool), initial = initial, file = source) { harness ->
                val engine = GifTestEngine(source, harness.registry)
                val saved = AtomicReference<String>()
                onUi {
                    setContent { WaysOutHost(harness, engine, onSaved = saved::set) }
                    onNodeWithTag("editor-export").performClick()
                    onNodeWithText("Export audio…").assertIsNotEnabled()
                    onNodeWithText("Export GIF…").assertIsEnabled().performClick()
                    waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("gif-start").fetchSemanticsNodes().isNotEmpty() }
                    onNodeWithTag("gif-start").assertTextEquals("00:02.000")
                    onNodeWithTag("gif-end").assertTextEquals("00:32.000")
                    onNodeWithTag("gif-file-size").assertTextEquals("Preview to see the file size")
                    onNodeWithTag("output-size-pixels").assertTextEquals("96 × 54 px")
                    onNodeWithTag("gif-rate").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "15 fps"))
                    onNodeWithTag("gif-colours").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "256"))
                    onNodeWithTag("gif-overview").performMouseInput {
                        moveTo(center.copy(x = width * 0.5f))
                        press()
                        moveTo(center.copy(x = width * 0.3f))
                        release()
                    }
                    onNodeWithTag("gif-start").assertTextEquals("00:00.000")
                    onNodeWithTag("gif-end").assertTextEquals("00:30.000")
                    onNodeWithTag("gif-strip").performMouseInput { click(center) }
                    onNodeWithTag("gif-end").assertTextEquals("00:30.000")
                    onNodeWithTag("gif-end").performTextReplacement("32")
                    onNodeWithTag("gif-start").performTextReplacement("0")
                    onNodeWithTag("gif-save").assertIsNotEnabled()
                    onNodeWithTag("gif-end").performTextReplacement("0.25")
                    onNodeWithTag("gif-save").assertIsEnabled()
                    onNodeWithTag("gif-generate").performClick()
                    waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("gif-decoded-frame").fetchSemanticsNodes().isNotEmpty() }
                    val first = dir.listFiles().orEmpty().single { it.extension == "tmp" }
                    onNodeWithTag("gif-file-size").assertTextEquals(formatFileSize(first.length()))
                    onNodeWithText("20 fps").performClick()
                    onNodeWithTag("gif-file-size").assertTextEquals("Preview again to update the size")
                    waitUntil(timeoutMillis = 10_000) { !first.exists() }
                    onNodeWithTag("gif-generate").performClick()
                    waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("gif-decoded-frame").fetchSemanticsNodes().isNotEmpty() }
                    val scratch = dir.listFiles().orEmpty().single { it.extension == "tmp" }
                    val bytes = scratch.readBytes()
                    onNodeWithTag("gif-name").performTextReplacement("My preview.gif")
                    onNodeWithTag("gif-save").performClick()
                    waitUntil(timeoutMillis = 10_000) { saved.get() != null && !scratch.exists() }
                    val output = File(assertNotNull(saved.get()))
                    assertEquals("My preview.gif", output.name)
                    assertContentEquals(bytes, output.readBytes())
                    assertEquals(initial, harness.session.document.value)
                    assertTrue(output.isFile)
                }
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    private class GifTestEngine(private val file: File, private val registry: EditorToolRegistry) :
        EditorEngine by ExportingEngine(FixtureEngine(kind = MediaKind.Video)), VideoGifOutput {

        override fun timelineMs(document: EditDocument): Long? = TrimTool.clipsIn(document)?.totalMs()
        override fun playHeadMs(): Long = 12_000L

        override suspend fun captureGifSource(layers: EditLayers, mode: HdrViewMode) =
            captureGifExportSource(file, layers.base, registry, mode, null) { { emptyList() } }
    }
}
