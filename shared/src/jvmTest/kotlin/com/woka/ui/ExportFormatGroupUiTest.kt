package com.woka.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.woka.feature.editor.engine.video.render.aviFormats
import com.woka.feature.editor.shell.EXPORT_FORMAT_NOTE_TAG
import com.woka.feature.editor.shell.EXPORT_FORMAT_TAG
import com.woka.feature.editor.shell.ExportFormatGroup
import com.woka.support.MainDispatcherRule
import com.woka.support.onUi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals

private const val KEEPS = "Keeps the chapters. Video and sound are copied as they are."

/**
 * The Export video dialog's Format group for an AVI with chapters (R110-004, `dialogs.js`
 * `aviFormatGroup`): MKV first, MP4 only where its codecs copy, AVI without chapters; a resize
 * rules the choice out and keeps it for the way back.
 */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
class ExportFormatGroupUiTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    @Test
    fun `MKV is picked first, and each choice says what it keeps`() = onUi {
        var picked by mutableStateOf("mkv")
        setContent { ExportFormatGroup(aviFormats(mp4 = true), picked, copied = true) { picked = it } }
        waitForIdle()
        onNodeWithTag(EXPORT_FORMAT_TAG).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "mkv"))
        onNodeWithTag(EXPORT_FORMAT_NOTE_TAG).assertTextEquals(KEEPS)
        onNodeWithText("AVI").performClick()
        waitForIdle()
        assertEquals("avi", picked)
        onNodeWithTag(EXPORT_FORMAT_NOTE_TAG).assertTextEquals("AVI cannot hold chapters, so this copy has none.")
    }

    @Test
    fun `MP4 is offered only where its codecs copy`() = onUi {
        setContent { ExportFormatGroup(aviFormats(mp4 = false), "mkv", copied = true) {} }
        waitForIdle()
        onNodeWithText("MKV").assertExists()
        onNodeWithText("MP4").assertDoesNotExist()
    }

    @Test
    fun `a resize disables the group and keeps the choice for Original`() = onUi {
        var picked by mutableStateOf("avi")
        var copied by mutableStateOf(false)
        setContent { ExportFormatGroup(aviFormats(mp4 = true), picked, copied) { picked = it } }
        waitForIdle()
        onNodeWithTag(EXPORT_FORMAT_TAG).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
        onNodeWithTag(EXPORT_FORMAT_NOTE_TAG).assertTextEquals("A resized video is encoded to MP4, which keeps the chapters.")
        onNodeWithText("MKV").performClick()
        waitForIdle()
        assertEquals("avi", picked, "a disabled group took a pick")
        copied = true
        waitForIdle()
        onNodeWithTag(EXPORT_FORMAT_NOTE_TAG).assertTextEquals("AVI cannot hold chapters, so this copy has none.")
    }
}
