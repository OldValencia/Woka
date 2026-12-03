package com.woka.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.woka.core.data.ScalePreset
import com.woka.core.data.SettingsRepository
import com.woka.core.data.WokaSettings

/**
 * How a file first appears (RD-701): the size a picture and a video open at, and
 * whether a small picture is stretched to it. The zoom menu of an open file pulls
 * toward the size chosen here and resets to it (R110-003).
 *
 * Two labelled rows rather than one full-width control under a heading each, as the
 * prototype's `pick` row draws them: the two are one question asked of two kinds, and
 * reading them side by side is the point. No `Actual` — on a large file it opens at an
 * absurd zoom; the zoom menu of an open file keeps it.
 */
@Composable
fun ViewerOpeningSection(settings: WokaSettings, repo: SettingsRepository) {
    SettingsSection("Opening size") {
        SettingsPickRow(
            label = "Pictures",
            options = SIZES,
            selected = settings.pictureSize.label(),
            onSelect = { repo.setPictureSize(presetOf(it)) },
            modifier = Modifier.testTag("settings-pictures-size")
        )
        SettingsPickRow(
            label = "Videos",
            options = SIZES,
            selected = settings.videoSize.label(),
            onSelect = { repo.setVideoSize(presetOf(it)) },
            modifier = Modifier.testTag("settings-videos-size")
        )
        SettingsToggleRow(
            title = "Enlarge small pictures",
            subtitle = "Scale pictures up when they are smaller than the viewer.",
            checked = settings.enlargeSmallPictures,
            onCheckedChange = { repo.setEnlargeSmallPictures(it) }
        )
    }
}

private const val FIT = "Fit"
private const val FILL = "Fill"
private val SIZES = listOf(FIT, FILL)

private fun ScalePreset.label(): String = if (this == ScalePreset.Fill) FILL else FIT

private fun presetOf(label: String): ScalePreset = if (label == FILL) ScalePreset.Fill else ScalePreset.Fit
