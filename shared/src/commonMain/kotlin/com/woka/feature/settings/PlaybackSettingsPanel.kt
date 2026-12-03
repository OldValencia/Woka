package com.woka.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.woka.core.data.SettingsRepository
import com.woka.core.data.WokaSettings

/**
 * Playing a file (R110-003, `Playback` in the prototype's settings): the player's own
 * controls, where playback resumes and what counts as watched, the tracks a folder
 * remembers, and — closed by default — the way to clear what all of that saved.
 *
 * Split from [ViewerSettingsPanel], which held these under the opening size and the
 * filmstrip until one category answered two questions. The values, setters and the
 * two clear actions with their confirmations are the ones that panel had.
 *
 * Time display and System media controls are the same stored flags the video bar's
 * time label and the ⚙ menu write: one state, several ways in.
 */
@Composable
fun PlaybackSettingsPanel(settings: WokaSettings, repo: SettingsRepository) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SettingsSection("Player controls") {
            SettingsPickRow(
                label = "Time display",
                options = listOf(TOTAL, REMAINING),
                selected = if (settings.showRemainingTime) REMAINING else TOTAL,
                onSelect = { repo.setShowRemainingTime(it == REMAINING) },
                modifier = Modifier.testTag("settings-time-display"),
                width = 180.dp
            )
            SettingsToggleRow(
                title = "System media controls",
                subtitle = "Use media keys and the system Now Playing panel.",
                checked = settings.systemMediaControls,
                onCheckedChange = { repo.setSystemMediaControls(it) }
            )
        }

        ResumeSettingsSection(settings = settings, repo = repo)

        SettingsSection("Audio & subtitles") {
            SettingsToggleRow(
                title = "Remember tracks per folder",
                subtitle = "Reuse audio and subtitle choices when opening another file in that folder.",
                checked = settings.carryTracksAcrossFolder,
                onCheckedChange = { repo.setCarryTracksAcrossFolder(it) }
            )
        }

        // Each clear keeps its own confirmation and its own reason to be enabled; a
        // file configured once keeps its choice for good, so this is the way out that
        // is not "visit every file".
        SettingsDisclosure("Saved playback data") {
            SettingsDangerRow(
                label = "Clear watch history",
                confirmLabel = "Clear history",
                hint = "Reset watched marks and saved positions.",
                enabled = settings.watchRecords.isNotEmpty(),
                onConfirm = { repo.clearAllWatchRecords() }
            )
            SettingsDangerRow(
                label = "Clear saved track choices",
                confirmLabel = "Clear choices",
                hint = "Restore the default audio and subtitle selections.",
                enabled = settings.trackPrefsPerFile.isNotEmpty() || settings.trackPrefsPerFolder.isNotEmpty(),
                onConfirm = { repo.clearAllTrackPrefs() }
            )
        }
    }
}

private const val TOTAL = "Total"
private const val REMAINING = "Remaining"
