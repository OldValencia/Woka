package com.woka.ui

import androidx.compose.ui.test.ExperimentalTestApi
import com.woka.app.navigation.Router
import com.woka.app.navigation.Screen
import com.woka.app.shell.RevealSavedFileEffect
import com.woka.feature.editor.EditorRenderStatus
import com.woka.feature.editor.shell.EditorRevealEffect
import com.woka.support.onUi
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** `Show in Woka` (ME-296 rework): an open editor leaves first, then the folder shows the file. */
@OptIn(ExperimentalTestApi::class)
class RevealSavedFileUiTest {
    @AfterTest
    fun clear() {
        EditorRenderStatus.dropReveal()
        EditorRenderStatus.openEditors = 0
    }

    @Test
    fun `the folder opens on the saved file once no editor is left`() {
        val router = Router()
        val saved = File("D:/Movies/Clip edited.gif").absoluteFile
        var leaves = 0
        EditorRenderStatus.openEditors = 1
        onUi {
            setContent {
                RevealSavedFileEffect(router)
                EditorRevealEffect { leaves++ }
            }
            EditorRenderStatus.reveal(saved.path)
            waitForIdle()
            assertEquals(1, leaves)
            assertEquals(listOf<Screen>(Screen.Welcome), router.stack.value)
            EditorRenderStatus.openEditors = 0
            waitForIdle()
            val shown = router.stack.value.single() as Screen.Folder
            assertEquals(saved.parent, shown.path)
            assertEquals("Clip edited.gif", shown.highlightFile)
            assertNull(EditorRenderStatus.revealing)
        }
    }
}
