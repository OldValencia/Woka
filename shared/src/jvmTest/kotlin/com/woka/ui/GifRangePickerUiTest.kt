package com.woka.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import com.woka.core.data.HdrViewMode
import com.woka.core.data.SettingsRepositoryImpl
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.engine.video.captureGifExportSource
import com.woka.feature.editor.shell.GifRangePicker
import com.woka.feature.editor.shell.GifRangeState
import com.woka.feature.editor.tools.trim.TrimClip
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.integration.writeGifTestVideo
import com.woka.support.onUi
import com.woka.support.withTempStorageRoot
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

/** The range picker's hand (ME-296 rework): moving the selection whole, and the zoom buttons. */
@OptIn(ExperimentalTestApi::class)
class GifRangePickerUiTest {
    @Test
    fun `a drag inside the selection moves it whole and the buttons zoom the strip`() = withTempStorageRoot {
        val dir = Files.createTempDirectory("woka-gif-range").toFile()
        try {
            val file = File(dir, "Source.mp4").also(::writeGifTestVideo)
            val registry = EditorToolRegistry(listOf(TrimTool), SettingsRepositoryImpl())
            val hold = EditDocument(listOf(TrimTool.opFor(listOf(TrimClip("hold", 350, 350, holdMs = 120_000)))))
            val source = runBlocking { captureGifExportSource(file, hold, registry, HdrViewMode.Auto, null) { { emptyList() } } }
            val state = GifRangeState(source.resultMs, playheadMs = 0)
            onUi {
                setContent { GifRangePicker(source, state, playhead = 0, onSeek = {}) }
                assertEquals(GifExportRange(0, 60_000), state.view)
                onNodeWithTag("gif-strip").performMouseInput {
                    moveTo(centerLeft.copy(x = width * 0.25f))
                    press()
                    moveTo(centerLeft.copy(x = width * 0.4f))
                    moveTo(centerLeft.copy(x = width * 0.5f))
                    release()
                }
                assertEquals(GifExportRange(15_000, 45_000), state.range)
                onNodeWithTag("gif-start").assertTextEquals("00:15.000")
                onNodeWithTag("gif-range-length").assertTextEquals("30.0 s of 30 s")
                onNodeWithTag("gif-zoom-in").performClick()
                assertEquals(37_500, state.view.durationMs)
                onNodeWithTag("gif-zoom-out").performClick()
                onNodeWithTag("gif-zoom-out").performClick()
                assertEquals(96_000, state.view.durationMs)
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
