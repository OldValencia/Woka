package com.woka.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.woka.core.data.ResumeMode
import com.woka.core.data.SettingsRepository
import com.woka.core.data.WatchedWhen
import com.woka.core.data.WokaSettings

/**
 * `Viewing progress` (§4, R110-003): where playback resumes and everything fed by
 * it — where "watched" begins and the dimming of started videos. Clearing what it
 * saved moved to `Saved playback data` in [PlaybackSettingsPanel].
 *
 * Rows appear only in the mode that reads them, and a hidden value is kept as it was:
 * the minimum duration survives a trip through `Always` and back.
 */
@Composable
fun ResumeSettingsSection(settings: WokaSettings, repo: SettingsRepository) {
    SettingsSection("Viewing progress") {
        SettingsPickRow(
            label = "Resume playback",
            options = listOf(OFF, LONG_ONLY, ALWAYS),
            selected = when (settings.resumeMode) {
                ResumeMode.Off -> OFF
                ResumeMode.LongOnly -> LONG_ONLY
                ResumeMode.Always -> ALWAYS
            },
            onSelect = { selected ->
                repo.setResumeMode(
                    when (selected) {
                        LONG_ONLY -> ResumeMode.LongOnly
                        ALWAYS -> ResumeMode.Always
                        else -> ResumeMode.Off
                    }
                )
            },
            modifier = Modifier.testTag("settings-resume"),
            width = 250.dp
        )
        if (settings.resumeMode == ResumeMode.LongOnly) {
            SettingsRow(title = "Resume videos longer than") {
                MinutesStepper(minutes = settings.resumeMinDurationMinutes, onChange = { repo.setResumeMinDuration(it) })
            }
        }
        // Fed by resume: the marks are drawn from the records it writes, so with
        // resume off these would be controlling nothing.
        if (settings.resumeMode != ResumeMode.Off) {
            WatchedWhenRow(settings = settings, repo = repo)
            SettingsToggleRow(
                title = "Dim watched thumbnails",
                subtitle = "Dim videos you have already started.",
                checked = settings.dimWatchedVideos,
                onCheckedChange = { repo.setDimWatchedVideos(it) }
            )
        }
    }
}

/**
 * A segmented control rather than a percentage stepper: the choice is between two
 * *intentions*, and the share behind [WatchedWhen.MostOfIt] is a guess that the
 * player refines per file from the container's credits chapter. Exposing 95 % as a
 * number would promise a precision the threshold does not have — so the description
 * says what each choice means instead.
 */
@Composable
private fun WatchedWhenRow(settings: WokaSettings, repo: SettingsRepository) {
    SettingsPickRow(
        label = "Mark as watched",
        options = listOf(MOST_OF_IT, THE_VERY_END),
        selected = when (settings.watchedWhen) {
            WatchedWhen.MostOfIt -> MOST_OF_IT
            WatchedWhen.TheVeryEnd -> THE_VERY_END
        },
        onSelect = { selected ->
            repo.setWatchedWhen(if (selected == THE_VERY_END) WatchedWhen.TheVeryEnd else WatchedWhen.MostOfIt)
        },
        description = if (settings.watchedWhen == WatchedWhen.MostOfIt) {
            "95% of the file, or the start of its end credits when the file names them"
        } else {
            "The last moments of the file, so a video left in its credits stays unwatched"
        },
        width = 220.dp
    )
}

private const val OFF = "Off"
private const val LONG_ONLY = "Long videos"
private const val ALWAYS = "Always"
private const val MOST_OF_IT = "Most of it"
private const val THE_VERY_END = "The very end"
