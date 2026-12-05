package com.woka.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.woka.feature.viewer.video.PLAYER_SETTINGS_BACK_TAG
import com.woka.feature.viewer.video.PLAYER_SETTINGS_TAG
import com.woka.feature.viewer.video.PlayerSettingsOverlay
import com.woka.feature.viewer.video.PlayerSettingsPage
import com.woka.feature.viewer.video.playerSettingsLinkTag
import com.woka.fixtures.CHAPTERS
import com.woka.fixtures.SampleMedia
import com.woka.support.MainDispatcherRule
import com.woka.support.awaitTrue
import com.woka.support.onOpenPlayer
import com.woka.support.onUi
import com.woka.support.startKoinOnce
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The ⚙ menu keeps its height while open (reported 2026-12-05): docked by its bottom, a shorter
 * page dropped its top under the pointer that had just clicked, and the Exit closed the menu.
 */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
class PlayerSettingsHeightUiTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    @BeforeTest
    fun koin() = startKoinOnce()

    @Test
    fun `a shorter page keeps the menu's top where it was, and the next opening fits the first page again`() =
        onOpenPlayer(SampleMedia.file(CHAPTERS)) { player ->
            awaitTrue("the chapters to be probed", timeoutMs = 20_000L) { player.tracks.chapters.isNotEmpty() }
            // Opened from hidden, as the viewer opens it: a reset run after the first measure lost it.
            var visible by mutableStateOf(false)
            onUi {
                setContent { PlayerSettingsOverlay(isVisible = visible, bottomPadding = 0.dp, player = player, onHover = {}) }
                waitForIdle()
                visible = true
                waitForIdle()
                val first = onNodeWithTag(PLAYER_SETTINGS_TAG).fetchSemanticsNode().boundsInRoot
                onNodeWithTag(playerSettingsLinkTag(PlayerSettingsPage.Chapters)).performClick()
                waitForIdle()
                onNodeWithTag(PLAYER_SETTINGS_BACK_TAG).assertExists()
                assertEquals(first.top, onNodeWithTag(PLAYER_SETTINGS_TAG).fetchSemanticsNode().boundsInRoot.top, "the top moved")
                visible = false
                waitForIdle()
                visible = true
                waitForIdle()
                assertEquals(first, onNodeWithTag(PLAYER_SETTINGS_TAG).fetchSemanticsNode().boundsInRoot)
            }
        }
}
