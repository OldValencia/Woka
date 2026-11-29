package com.woka.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import com.woka.feature.viewer.video.MediaViewerVideoControls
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
 * PiP's compact transport (RD-601, `.pip-view .viewer-playback`): ±5 s, subtitles and
 * settings go; play, seek and volume stay.
 *
 * `textsubs.mkv` because it is the one film in the corpus that both carries subtitles and
 * runs past the 6 s below which the skip buttons never show — the rest were cut to 3–4 s.
 */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTestApi::class)
class CompactTransportUiTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    /** The decode loop reads `AppDependencies.settingsRepository` for playback resume. */
    @BeforeTest
    fun koin() = startKoinOnce()

    @Test
    fun `the compact bar drops skip, subtitles and settings and keeps play, seek and volume`() =
        onOpenPlayer(SampleMedia.file(TEXT_SUBS)) { player ->
            awaitTrue("the subtitle tracks to be probed", timeoutMs = 20_000L) { player.tracks.hasAnySubtitle }
            var compact by mutableStateOf(false)

            onUi {
                setContent {
                    MediaViewerVideoControls(
                        videoState = player,
                        mediaVolume = 0f,
                        onVolumeChange = { },
                        onVolumeHoverChange = { },
                        isFullscreen = true,
                        onToggleFullscreen = { },
                        compact = compact
                    )
                }
                waitForIdle()
                listOf("viewer-skip-back", "viewer-skip-forward", "viewer-subtitles", "viewer-settings").forEach {
                    onAllNodesWithTag(it).assertCountEquals(1)
                }

                compact = true
                waitForIdle()
                listOf("viewer-skip-back", "viewer-skip-forward", "viewer-subtitles", "viewer-settings").forEach {
                    onAllNodesWithTag(it).assertCountEquals(0)
                }
                listOf("viewer-transport-play", "viewer-seek").forEach {
                    onAllNodesWithTag(it).assertCountEquals(1)
                }
                onAllNodesWithContentDescription("Volume").assertCountEquals(1)
            }
        }
}
