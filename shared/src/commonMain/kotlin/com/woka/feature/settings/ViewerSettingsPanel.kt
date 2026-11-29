package com.woka.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.woka.core.data.CarouselVisibility
import com.woka.core.data.SettingsRepository
import com.woka.core.data.WokaSettings
import com.woka.core.ui.components.SegmentedControl

/**
 * Everything about viewing a file, in the order a file meets it (RD-701): how it
 * opens, the carousel under it, where playback resumes, the seek bar's time, its
 * tracks, the system's media keys, and the two windows outside the main one.
 *
 * Replaces `Media Viewer`, `Video Player` and `PiP`, which read as three places for
 * what the user knows as one window — and `PiP` held a single switch. Takes its value
 * and repository like the old `PipSettingsPanel` did rather than reaching for
 * `AppDependencies` as `VideoPlayerSettingsPanel` did, so it composes over a throwaway
 * repository in a UI test; that panel had none for exactly that reason.
 */
@Composable
fun ViewerSettingsPanel(settings: WokaSettings, repo: SettingsRepository) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ViewerOpeningSection(settings = settings, repo = repo)

        Spacer(modifier = Modifier.height(20.dp))
        SectionLabel("Carousel")
        Spacer(modifier = Modifier.height(10.dp))
        SegmentedControl(
            options = listOf(AUTO_HIDE, ALWAYS_ON, HIDDEN),
            selected = when (settings.mediaViewerCarouselMode) {
                CarouselVisibility.AUTO -> AUTO_HIDE
                CarouselVisibility.ALWAYS_ON -> ALWAYS_ON
                CarouselVisibility.HIDDEN -> HIDDEN
            },
            onSelect = { selected ->
                repo.setCarouselMode(when (selected) {
                    ALWAYS_ON -> CarouselVisibility.ALWAYS_ON
                    HIDDEN -> CarouselVisibility.HIDDEN
                    else -> CarouselVisibility.AUTO
                })
            }
        )

        Spacer(modifier = Modifier.height(20.dp))
        ResumeSettingsSection(settings = settings, repo = repo)

        Spacer(modifier = Modifier.height(20.dp))
        SectionLabel("Time")
        Spacer(modifier = Modifier.height(6.dp))
        // The same flag the label writes when clicked, offered here for anyone who
        // never discovers that it is clickable at all.
        PanelHint("What the right-hand number beside the seek bar shows")
        Spacer(modifier = Modifier.height(10.dp))
        SegmentedControl(
            options = listOf(TOTAL, REMAINING),
            selected = if (settings.showRemainingTime) REMAINING else TOTAL,
            onSelect = { repo.setShowRemainingTime(it == REMAINING) }
        )

        Spacer(modifier = Modifier.height(20.dp))
        SectionLabel("Tracks")
        Spacer(modifier = Modifier.height(10.dp))
        SettingsToggleRow(
            title = "Carry tracks across a folder",
            subtitle = "Open a video with the audio and subtitle tracks last used in its folder",
            checked = settings.carryTracksAcrossFolder,
            onCheckedChange = { repo.setCarryTracksAcrossFolder(it) }
        )
        Spacer(modifier = Modifier.height(12.dp))
        // A file that was ever configured by hand keeps that choice for good, which
        // is the point — but it means changing your mind library-wide needs a way
        // out that is not "visit every file".
        SettingsDangerRow(
            label = "Forget saved tracks for all files",
            confirmLabel = "Forget them",
            hint = "Every video goes back to its container defaults",
            enabled = settings.trackPrefsPerFile.isNotEmpty() ||
                settings.trackPrefsPerFolder.isNotEmpty(),
            onConfirm = { repo.clearAllTrackPrefs() }
        )

        Spacer(modifier = Modifier.height(20.dp))
        SectionLabel("System")
        Spacer(modifier = Modifier.height(10.dp))
        SettingsToggleRow(
            title = "System media controls",
            subtitle = "Use the keyboard's media keys and show Woka in the system Now Playing panel",
            checked = settings.systemMediaControls,
            onCheckedChange = { repo.setSystemMediaControls(it) }
        )

        Spacer(modifier = Modifier.height(20.dp))
        FullscreenPipSettingsSection(settings = settings, repo = repo)
    }
}

private const val AUTO_HIDE = "Auto Hide"
private const val ALWAYS_ON = "Always On"
private const val HIDDEN = "Hidden"
private const val TOTAL = "Total"
private const val REMAINING = "Remaining"
