package com.woka.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.woka.core.data.ViewLayout
import com.woka.feature.folder.FolderActions
import com.woka.feature.folder.FolderFocus
import com.woka.feature.folder.FolderKeyContext
import com.woka.feature.folder.FolderOverlayState
import com.woka.feature.folder.FolderOverlays
import com.woka.feature.folder.FolderViewModel
import com.woka.feature.folder.folderKey
import com.woka.feature.folder.rememberFolderZoom
import com.woka.support.MainDispatcherRule
import com.woka.support.awaitTrue
import com.woka.support.onUiWithFolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Delete asks first (R110-008): the `Delete` key opens the question, Cancel keeps the files
 * and the selection, and the yes removes them and ends select mode. The Trash is swapped for
 * a plain delete, so a run leaves the user's own alone.
 */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
class FolderDeleteConfirmUiTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    private val trash = FolderActions.moveToTrash
    private val yes = if (FolderActions.trashAvailable) "Move to Trash" else "Delete"

    @BeforeTest
    fun plainDelete() {
        FolderActions.moveToTrash = { it.delete() }
    }

    @AfterTest
    fun realTrash() {
        FolderActions.moveToTrash = trash
    }

    /** The grid's key handler and the folder's overlays, with both files selected. */
    private fun ComposeUiTest.selectedBoth(viewModel: FolderViewModel, dir: File) {
        val overlays = FolderOverlayState()
        val path = dir.absolutePath
        val focus = FocusRequester()
        setContent {
            val zoom = rememberFolderZoom(ViewLayout.Grid, path, viewModel.settingsRepository)
            Box(Modifier.size(80.dp).testTag("grid").focusRequester(focus).focusable().onKeyEvent { event ->
                event.type == KeyEventType.KeyDown && folderKey(event, keys(viewModel, overlays, path))
            })
            FolderOverlays(overlays, viewModel, path, zoom, viewModel.settingsRepository)
        }
        dir.listFiles().orEmpty().forEach { viewModel.toggleSelection(it.absolutePath) }
        focus.requestFocus()
        onNodeWithTag("grid").performKeyInput { pressKey(Key.Delete) }
        waitForIdle()
    }

    private fun keys(viewModel: FolderViewModel, overlays: FolderOverlayState, path: String) = FolderKeyContext(
        viewModel.state.value, FolderFocus(), LazyGridState(), viewModel.scope, viewModel,
        listOf(path), path, {}, {}, overlays
    )

    @Test
    fun `Cancel keeps the files and the selection`() = onUiWithFolder(listOf("a.jpg", "b.jpg")) { viewModel, dir ->
        selectedBoth(viewModel, dir)
        onNodeWithText("2 items", substring = true).assertExists()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        onNodeWithText(yes).assertDoesNotExist()
        assertEquals(2, dir.listFiles().orEmpty().size, "a file went without a yes")
        assertTrue(viewModel.state.value.isSelectMode)
        assertEquals(2, viewModel.state.value.selectedPaths.size)
    }

    @Test
    fun `the yes removes the files and ends select mode`() = onUiWithFolder(listOf("a.jpg", "b.jpg")) { viewModel, dir ->
        selectedBoth(viewModel, dir)
        onNodeWithText(yes).performClick()
        waitForIdle()
        awaitTrue("both files to go") { dir.listFiles().orEmpty().isEmpty() }
        assertTrue(!viewModel.state.value.isSelectMode)
    }
}
