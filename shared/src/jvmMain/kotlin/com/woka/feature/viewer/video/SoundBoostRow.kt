package com.woka.feature.viewer.video

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.woka.core.ui.theme.Theme
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.woka.core.ui.components.SliderSwitch
import com.woka.core.ui.components.SwitchDefaults
import kotlin.math.roundToInt

/** Where the boost switch is driven from, for the UI tests. */
internal const val SOUND_BOOST_SWITCH_TAG = "sound-boost-switch"

/**
 * "Boost", under the volume slider (asked for 2026-08-29; the word since R110-003).
 *
 * **In the popover rather than in player settings**, because it is read where the slider
 * is: the switch does not raise the level, it *permits* the level to go higher, and a
 * permission set two panels away would be a slider that silently stops in one session and
 * not in the next.
 *
 * **The word, not a glyph** (`.player-boost`, R110-003). A speaker with a bolt needed its
 * tooltip to be read at all; the column is 72 dp wide now, for the 100 % label beside the
 * bar, and "Boost" fits in it.
 *
 * `SwitchDefaults.onScrim` — the variant written for a switch drawn over media, which is
 * what this popover is.
 */
@Composable
internal fun SoundBoostRow(enabled: Boolean, onChange: (Boolean) -> Unit) {
    // **`IntrinsicSize.Max`, or the rule below eats the screen.** The popover sizes to its
    // content, so it is measured with the window's width as the maximum — and a
    // `fillMaxWidth` child takes the maximum it is offered, not the width of its siblings.
    // Without this the hairline stretched the whole popover across the picture.
    Column(modifier = Modifier.width(IntrinsicSize.Max).padding(top = 10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Theme.viewer.onScrimBorder)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(top = 10.dp)
        ) {
            BasicText("Boost", style = TextStyle(color = Theme.viewer.onScrimSecondary, fontSize = 11.sp))
            SliderSwitch(
                checked = enabled,
                onCheckedChange = onChange,
                modifier = Modifier.testTag(SOUND_BOOST_SWITCH_TAG),
                colors = SwitchDefaults.onScrim
            )
        }
    }
}

/**
 * `100%` beside the bar at the detent, while Boost lets the bar pass it
 * (`.player-volume-track i`, R110-003): the snap point read without trying it.
 * Measured to nothing and placed from the bar's bottom-left corner, so the label
 * hangs beside the 16 dp bar without widening it.
 */
@Composable
internal fun BoxScope.BoostDetentLabel(ceiling: Float) {
    Row(
        modifier = Modifier.align(Alignment.BottomStart).layout { measurable, _ ->
            val label = measurable.measure(Constraints())
            val rise = (VOLUME_BAR_HEIGHT.toPx() / ceiling).roundToInt()
            layout(0, 0) { label.place(VOLUME_BAR_WIDTH.roundToPx() - 2.dp.roundToPx(), -rise - label.height / 2) }
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(Modifier.width(5.dp).height(2.dp).background(Theme.viewer.onScrimSecondary))
        BasicText("100%", style = TextStyle(color = Theme.viewer.onScrimSecondary, fontSize = 9.sp))
    }
}

/** The volume bar's size, shared by the slider and the label hung beside it. */
internal val VOLUME_BAR_WIDTH = 16.dp
internal val VOLUME_BAR_HEIGHT = 80.dp
