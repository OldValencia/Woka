package com.woka.ui

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.woka.app.AppDependencies
import com.woka.core.data.MediaItem
import com.woka.feature.editor.EditorSaveStatus
import com.woka.feature.viewer.shell.VideoHandoff
import com.woka.feature.viewer.shell.rememberMediaViewerState
import com.woka.feature.viewer.shell.rememberViewerVideoState
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.video.engine.seek
import com.woka.probe.generateClip
import com.woka.support.onUi
import com.woka.support.startKoinOnce
import java.io.File
import java.nio.file.Files
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Where the film stands when Edit is pressed, well inside the 4 s fixture. */
private const val ENTRY_MS = 1_500L

/** A real decode, on real threads: every wait is on the clock. */
private const val WAIT_MS = 20_000L

/**
 * The viewer's film let go under a covering editor and built again after it (R110-002), on
 * the real `rememberViewerVideoState` and a generated clip; the threshold is lowered so a
 * 640 × 360 fixture counts as big — and raised for the film that must stay.
 */
@OptIn(ExperimentalTestApi::class)
class ViewerReleaseUnderEditorUiTest {

    private var covered by mutableStateOf(false)
    private var shown: VideoPlayerState? = null

    private fun withFilm(handoff: VideoHandoff, block: ComposeUiTest.() -> Unit) {
        startKoinOnce()
        val dir = Files.createTempDirectory("woka-release-under-editor").toFile()
        try {
            val film = File(dir, "clip.mp4")
            generateClip(film, "libopenh264", seconds = 4, gop = 30)
            onUi {
                setContent {
                    val item = remember { MediaItem.Video(film) }
                    val state = rememberMediaViewerState(film.absolutePath)
                    val settings by AppDependencies.settingsRepository.settings.collectAsState()
                    shown = rememberViewerVideoState(item, true, 0f, state, settings, listOf(item), handoff, covered)
                }
                block()
                covered = false
                setContent {}
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    /** The film open at [ENTRY_MS], playing or not, its frame there on screen. */
    private fun ComposeUiTest.openAt(playing: Boolean): VideoPlayerState {
        waitUntil(timeoutMillis = WAIT_MS) { shown?.let { it.durationMs > 0L && it.currentFrame != null } == true }
        val player = assertNotNull(shown)
        player.isPlaying = false
        player.seek(ENTRY_MS)
        waitUntil(timeoutMillis = WAIT_MS) { abs(player.edit.shownMs - ENTRY_MS) <= 100L }
        player.isPlaying = playing
        return player
    }

    /** Edit, then back: the player the viewer has after it. */
    private fun ComposeUiTest.roundTrip(handoff: VideoHandoff): VideoPlayerState {
        covered = true
        waitUntil(timeoutMillis = WAIT_MS) { shown == null && handoff.snapshot?.teardown?.isCompleted == true }
        covered = false
        waitUntil(timeoutMillis = WAIT_MS) { shown != null && handoff.snapshot == null }
        return assertNotNull(shown)
    }

    @Test
    fun `a paused film is let go and comes back paused where it was`() {
        val handoff = VideoHandoff(releaseFromPx = 0L)
        withFilm(handoff) {
            val first = openAt(playing = false)
            val back = roundTrip(handoff)
            assertTrue(back !== first, "the covered player was kept")
            assertFalse(back.isPlaying, "a film paused before Edit came back playing")
            assertTrue(abs(back.edit.shownMs - ENTRY_MS) <= 250L, "came back at ${back.edit.shownMs}, left at $ENTRY_MS")
        }
    }

    @Test
    fun `a playing film comes back playing from where it was`() {
        val handoff = VideoHandoff(releaseFromPx = 0L)
        withFilm(handoff) {
            openAt(playing = true)
            val back = roundTrip(handoff)
            assertTrue(back.isPlaying, "the film did not play on after the editor")
            assertTrue(back.edit.shownMs >= ENTRY_MS - 250L, "came back at ${back.edit.shownMs}, left after $ENTRY_MS")
        }
    }

    @Test
    fun `a film below the threshold stays as it was`() {
        val handoff = VideoHandoff(releaseFromPx = Long.MAX_VALUE)
        withFilm(handoff) {
            val first = openAt(playing = false)
            covered = true
            waitForIdle()
            assertSame(first, shown, "a small film was let go")
            assertNull(handoff.snapshot)
        }
    }

    @Test
    fun `the way back waits for the old decoder and for a save in flight`() {
        val handoff = VideoHandoff(releaseFromPx = 0L)
        withFilm(handoff) {
            openAt(playing = false)
            covered = true
            waitUntil(timeoutMillis = WAIT_MS) { shown == null }
            val teardown = assertNotNull(handoff.snapshot).teardown
            EditorSaveStatus.started()
            try {
                covered = false
                Thread.sleep(400L)
                waitForIdle()
                assertNull(shown, "the film was rebuilt before Done had written")
            } finally {
                EditorSaveStatus.finished()
            }
            waitUntil(timeoutMillis = WAIT_MS) { shown != null }
            assertTrue(teardown.isCompleted, "the file was opened again beside a release still running")
        }
    }
}
