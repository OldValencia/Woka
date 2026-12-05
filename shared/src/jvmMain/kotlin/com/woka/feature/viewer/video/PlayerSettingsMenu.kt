package com.woka.feature.viewer.video

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.woka.app.AppDependencies
import com.woka.core.data.SettingsRepository
import com.woka.core.data.WokaSettings
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.video.engine.decode.isAudioOnly
import com.woka.feature.viewer.video.PlayerSettingsPage.Chapters
import com.woka.feature.viewer.video.PlayerSettingsPage.Main
import com.woka.feature.viewer.video.PlayerSettingsPage.Sync
import com.woka.feature.viewer.video.PlayerSettingsPage.Tracks

/**
 * Contents of the Settings ⚙ popover (§2.4), in pages since R110-003: a compact first
 * page — Speed, Repeat, Shuffle, Time left, then the rows that open Chapters, Sync and
 * Tracks — and a detail page for each, headed by Back. The page is the overlay's, so
 * every opening starts on the first one.
 *
 * A track's ⚙ is how it plays and nothing else: no picture, no sync, no track memory
 * (AP-003, `audio-player.html`) — its first page is the whole menu.
 */
@Composable
internal fun PlayerSettingsMenuList(
    videoState: VideoPlayerState,
    page: PlayerSettingsPage = Main,
    onPage: (PlayerSettingsPage) -> Unit = {},
    isFullscreen: Boolean = false,
    onEditChapters: ((Long) -> Unit)? = null
) {
    val repo = remember { AppDependencies.settingsRepository }
    val settings by repo.settings.collectAsState()
    val audio = videoState.isAudioOnly
    // On the result, a cut film's included (R110-004): what the edit states, else the file's table.
    val hasChapters = rememberShownChapters(videoState).isNotEmpty()
    val clock = rememberResultClock(videoState)
    // Where the play head is on the result, read as the pencil is pressed.
    val editChapters = onEditChapters?.let { edit ->
        { edit(clock?.toTimeline(videoState.currentPositionMs) ?: videoState.currentPositionMs) }
    }
    val hasSync = videoState.tracks.hasAnySubtitle || videoState.hasAudio
    // A page whose subject has gone — another file, a cut — falls back to the first.
    val shown = when (page) {
        Main -> Main
        Chapters -> page.takeIf { hasChapters && !audio }
        Sync -> page.takeIf { hasSync && !audio }
        Tracks -> page.takeIf { !audio }
    } ?: Main

    Column(modifier = Modifier.fillMaxWidth()) {
        if (shown != Main) {
            PlayerMenuHeader(shown.title, onBack = { onPage(Main) }) {
                if (shown == Chapters) EditChaptersButton(editChapters)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(if (shown == Main) 3.dp else 2.dp)
        ) {
            when (shown) {
                Main -> {
                    PlayerSettingsMainPage(videoState, settings, repo)
                    if (!audio) {
                        PlayerMenuDivider()
                        if (hasChapters) PlayerSettingsLink(Chapters, onPage)
                        if (hasSync) PlayerSettingsLink(Sync, onPage)
                        PlayerSettingsLink(Tracks, onPage)
                        PictureRows(videoState, settings, repo, isFullscreen)
                    }
                }
                Chapters -> PlayerChapterSection(videoState)
                Sync -> PlayerSyncSection(videoState)
                Tracks -> PlayerTracksPage(videoState, settings)
            }
        }
    }
}

/** Speed first (`.player-settings-main`), then how the queue plays. */
@Composable
private fun PlayerSettingsMainPage(videoState: VideoPlayerState, settings: WokaSettings, repo: SettingsRepository) {
    PlayerSpeedSlider(
        speed = settings.playbackSpeed,
        onSpeedChange = { repo.setPlaybackSpeed(it) }
    )
    PlayerSpeedNotice(videoState, settings.playbackSpeed)
    PlaybackModeRows(
        repeat = settings.repeatMode,
        shuffle = settings.shuffle,
        showRemainingTime = settings.showRemainingTime,
        onRepeatCycle = { repo.setRepeatMode(settings.repeatMode.next()) },
        onShuffleToggle = { repo.setShuffle(!settings.shuffle) },
        onTimeLabelToggle = { repo.setShowRemainingTime(!settings.showRemainingTime) }
    )
}

/**
 * Deinterlace and Ambient fill, each only where it does something: Deinterlace on a
 * file whose frames are flagged interlaced (VF-106), Ambient fill in fullscreen, where
 * the bars it fills are. Both are the same global flags the Settings screen writes —
 * a second way in, not a per-file override.
 */
@Composable
private fun PictureRows(videoState: VideoPlayerState, settings: WokaSettings, repo: SettingsRepository, isFullscreen: Boolean) {
    val interlaced = videoState.pictureFilter.isInterlaced
    if (!interlaced && !isFullscreen) return
    PlayerMenuDivider()
    if (interlaced) {
        ValueRow(
            label = "Deinterlace",
            value = if (settings.deinterlace) "Auto" else "Off",
            active = settings.deinterlace,
            onClick = { repo.setDeinterlace(!settings.deinterlace) }
        )
    }
    if (isFullscreen) {
        ValueRow(
            label = "Ambient fill",
            value = if (settings.ambientFill) "On" else "Off",
            active = settings.ambientFill,
            onClick = { repo.setAmbientFill(!settings.ambientFill) }
        )
    }
}
