package com.woka.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import com.woka.app.shell.ToolbarSearchField
import com.woka.feature.search.SearchState
import com.woka.support.onUi
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Ctrl+F's target, the toolbar's search box (SIDE-008). The viewer and the editor take the toolbar,
 * and the box with it: Ctrl+F there asked a `FocusRequester` with no box behind it, which logged a
 * warning on every press (2026-12-11). It now focuses the box only while one is on screen.
 */
@OptIn(ExperimentalTestApi::class)
class SearchBoxFocusUiTest {

    @Test
    fun `Ctrl+F's focus lands in the box while it is on screen`() = onUi {
        setContent { ToolbarSearchField() }
        runOnIdle { SearchState.focusBox() }
        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun `the box counts itself on screen, and off again when it leaves`() = onUi {
        var shown by mutableStateOf(true)
        setContent { if (shown) ToolbarSearchField() }
        runOnIdle { assertEquals(1, SearchState.boxes) }
        shown = false
        runOnIdle { assertEquals(0, SearchState.boxes) }
        // No box to take it: nothing is asked of the requester, so nothing is logged.
        runOnIdle { SearchState.focusBox() }
    }
}
