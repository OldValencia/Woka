package com.woka.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.data.ScalePreset
import com.woka.core.data.SettingsRepository
import com.woka.core.data.WokaSettings
import com.woka.core.ui.components.SegmentedControl
import com.woka.core.ui.theme.Theme

/**
 * How a file first appears (RD-701): the size a picture and a video open at, and
 * whether a small picture is stretched to it.
 *
 * Two labelled rows rather than one full-width control under a heading each, as the
 * prototype's `pick` row draws them: the two are one question asked of two kinds, and
 * reading them side by side is the point. No `Actual` — on a large file it opens at an
 * absurd zoom; the zoom menu of an open file keeps it.
 */
@Composable
fun ViewerOpeningSection(settings: WokaSettings, repo: SettingsRepository) {
    SectionLabel("Opening")
    Spacer(modifier = Modifier.height(6.dp))
    PanelHint("How a file first appears. A zoom you change applies to that file only")
    Spacer(modifier = Modifier.height(10.dp))
    SettingsPickRow(
        label = "Pictures",
        options = SIZES,
        selected = settings.pictureSize.label(),
        onSelect = { repo.setPictureSize(presetOf(it)) },
        modifier = Modifier.testTag("settings-pictures-size")
    )
    Spacer(modifier = Modifier.height(10.dp))
    SettingsPickRow(
        label = "Videos",
        options = SIZES,
        selected = settings.videoSize.label(),
        onSelect = { repo.setVideoSize(presetOf(it)) },
        modifier = Modifier.testTag("settings-videos-size")
    )
    Spacer(modifier = Modifier.height(10.dp))
    SettingsToggleRow(
        title = "Enlarge small pictures",
        subtitle = "Stretch pictures smaller than the window to fit it. Off shows them at actual size",
        checked = settings.enlargeSmallPictures,
        onCheckedChange = { repo.setEnlargeSmallPictures(it) }
    )
}

/**
 * The prototype's `.set-pick`: the label at 13 sp on the left, the control in a
 * 160 dp box on the right. A test tag on [modifier] tells the two rows' identical
 * segments apart.
 */
@Composable
private fun SettingsPickRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = label,
            style = TextStyle(color = Theme.colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.width(160.dp)) {
            SegmentedControl(options = options, selected = selected, onSelect = onSelect)
        }
    }
}

private const val FIT = "Fit"
private const val FILL = "Fill"
private val SIZES = listOf(FIT, FILL)

private fun ScalePreset.label(): String = if (this == ScalePreset.Fill) FILL else FIT

private fun presetOf(label: String): ScalePreset = if (label == FILL) ScalePreset.Fill else ScalePreset.Fit
