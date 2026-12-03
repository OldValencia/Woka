package com.woka.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.woka.feature.viewer.video.EDIT_CHAPTERS_TAG
import com.woka.feature.viewer.video.PLAYER_SETTINGS_BACK_TAG
import com.woka.feature.viewer.video.PlayerSettingsOverlay
import com.woka.feature.viewer.video.PlayerSettingsPage
import com.woka.feature.viewer.video.playerSettingsLinkTag
import com.woka.fixtures.CHAPTERS
import com.woka.fixtures.SampleMedia
import com.woka.fixtures.TEXT_SUBS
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

/**
 * The ⚙ menu in pages (R110-003): a compact first page, a detail page per drill-in row
 * headed by Back, and every opening back on the first page.
 *
 * Over a real opened film, because which rows the first page offers is read off the
 * file — its subtitles open Sync, its chapters open Chapters.
 */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
class PlayerSettingsPagesUiTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    /** The menu reads `AppDependencies.settingsRepository`. */
    @BeforeTest
    fun koin() = startKoinOnce()

    @Test
    fun `the first page drills into Sync and Tracks, goes Back, and reopens on itself`() =
        onOpenPlayer(SampleMedia.file(TEXT_SUBS)) { player ->
            awaitTrue("the subtitle tracks to be probed", timeoutMs = 20_000L) { player.tracks.hasAnySubtitle }
            var visible by mutableStateOf(true)
            var fullscreen by mutableStateOf(false)
            onUi {
                setContent {
                    PlayerSettingsOverlay(
                        isVisible = visible,
                        bottomPadding = 0.dp,
                        player = player,
                        onHover = {},
                        isFullscreen = fullscreen
                    )
                }
                waitForIdle()
                assertFirstPage()
                onNodeWithText("Ambient fill").assertDoesNotExist()

                link(PlayerSettingsPage.Sync)
                onNodeWithText("Reset sync").assertExists()
                onNodeWithText("Repeat").assertDoesNotExist()
                onNodeWithTag(PLAYER_SETTINGS_BACK_TAG).performClick()
                waitForIdle()
                assertFirstPage()

                link(PlayerSettingsPage.Tracks)
                onNodeWithText("Reset tracks for this file").assertExists()
                visible = false
                waitForIdle()
                visible = true
                waitForIdle()
                assertFirstPage()
                onNodeWithText("Reset tracks for this file").assertDoesNotExist()

                fullscreen = true
                waitForIdle()
                onNodeWithText("Ambient fill").assertExists()
            }
        }

    @Test
    fun `Chapters lists each start time beside a pencil that waits for the editor`() =
        onOpenPlayer(SampleMedia.file(CHAPTERS)) { player ->
            awaitTrue("the chapters to be probed", timeoutMs = 20_000L) { player.tracks.chapters.isNotEmpty() }
            onUi {
                setContent {
                    PlayerSettingsOverlay(isVisible = true, bottomPadding = 0.dp, player = player, onHover = {})
                }
                waitForIdle()
                link(PlayerSettingsPage.Chapters)
                // Three chapters at 0, 0.8 and 2.0 s: the third starts at 0:02.
                onNodeWithText("00:02").assertExists()
                onNodeWithTag(EDIT_CHAPTERS_TAG).assertIsNotEnabled()
                onNodeWithTag(PLAYER_SETTINGS_BACK_TAG).performClick()
                waitForIdle()
                assertFirstPage()
            }
        }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.assertFirstPage() {
    listOf("Repeat", "Shuffle", "Time left").forEach { onNodeWithText(it).assertExists() }
    onNodeWithTag(playerSettingsLinkTag(PlayerSettingsPage.Tracks)).assertExists()
    onNodeWithTag(PLAYER_SETTINGS_BACK_TAG).assertDoesNotExist()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.link(page: PlayerSettingsPage) {
    onNodeWithTag(playerSettingsLinkTag(page)).performClick()
    waitForIdle()
}
