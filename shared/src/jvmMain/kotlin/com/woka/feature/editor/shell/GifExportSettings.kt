package com.woka.feature.editor.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.components.SliderSwitch
import com.woka.core.ui.theme.Theme
import com.woka.feature.editor.core.GifColours
import com.woka.feature.editor.core.GifEncodingOptions
import com.woka.feature.editor.core.GifFrameRate
import com.woka.feature.editor.tools.resize.ORIGINAL_KEY
import com.woka.feature.editor.tools.resize.SizeChoice
import com.woka.feature.editor.tools.resize.SizeLimits
import com.woka.feature.editor.tools.resize.SizePreset
import kotlin.math.roundToInt

/** Long sides offered, smallest first; 480 is the default, as on GIF sites (author, 2026-12-01). */
private val GIF_SIDES = listOf(320, 480, 640)
private const val DEFAULT_SIDE = 480

internal class GifSettings(frame: IntSize) {
    private val original = IntSize(evenSide(frame.width), evenSide(frame.height))
    private val longSide = maxOf(original.width, original.height)
    private val presets = GIF_SIDES.filter { it < longSide }.map { side ->
        val fit = fitSide(original, side)
        SizePreset(side.toString(), "$side px", fit, SizeChoice.Custom(fit.width, fit.height, keepProportions = true))
    }

    val size = OutputSizeState(
        frame = original,
        presets = presets + SizePreset(ORIGINAL_KEY, "Original", original, SizeChoice.Original),
        limits = SizeLimits.Video,
        saved = presets.firstOrNull { it.key == DEFAULT_SIDE.toString() }?.choice ?: SizeChoice.Original
    )

    var rate by mutableStateOf(GifFrameRate.Fps15)
    var colours by mutableStateOf(GifColours.C256)
    var loop by mutableStateOf(true)

    val options: GifEncodingOptions?
        get() = size.size?.takeIf(SizeLimits.Video::accepts)?.let { GifEncodingOptions(it, rate, colours, loop) }
}

private fun evenSide(side: Int): Int = (side - side % 2).coerceAtLeast(2)

private fun fitSide(frame: IntSize, side: Int): IntSize {
    val scale = side.toDouble() / maxOf(frame.width, frame.height)
    return IntSize(evenSide((frame.width * scale).roundToInt()), evenSide((frame.height * scale).roundToInt()))
}

@Composable
internal fun GifExportSettings(
    settings: GifSettings,
    name: String,
    destination: String?,
    onNameChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val room = Theme.room
    val shape = RoundedCornerShape(11.dp)
    Column(modifier.background(room.well, shape).border(1.dp, room.line, shape)) {
        GifSettingsSection {
            OutputSizeControls(settings.size, framed = false, fieldsOnlyForCustom = true)
        }
        GifSettingsSection {
            GifSegments("Frame rate", GifFrameRate.entries, settings.rate, GifFrameRate::label, "gif-rate") { settings.rate = it }
            GifLabel("Fewer frames per second: smaller file, choppier motion.", muted = true)
        }
        GifSettingsSection {
            GifSegments("Colours", GifColours.entries, settings.colours, GifColours::label, "gif-colours") { settings.colours = it }
            GifLabel("Fewer colours: smaller file, visible banding.", muted = true)
        }
        GifSettingsSection {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    GifLegend("Loop")
                    GifLabel(if (settings.loop) "Plays again from the start." else "Plays once and stops on the last frame.", muted = true)
                }
                SliderSwitch(
                    checked = settings.loop, onCheckedChange = { settings.loop = it },
                    colors = RoomControls.switch, modifier = Modifier.testTag("gif-loop")
                )
            }
        }
        GifSettingsSection(last = true) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GifTextField("File name", name, "gif-name", Modifier.weight(1f), onNameChange)
                GifLabel(".gif", Modifier.padding(top = 18.dp), muted = true)
            }
            if (destination != null) GifLabel("Saves to $destination", Modifier.testTag("gif-destination"), muted = true)
            else BasicText("Enter a valid file name.", style = TextStyle(color = room.danger, fontSize = 12.sp))
        }
    }
}

@Composable
private fun GifSettingsSection(last: Boolean = false, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
    }
    if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(Theme.room.line))
}
