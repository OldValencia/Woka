package com.woka.feature.editor.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.theme.Theme
import com.woka.feature.editor.engine.video.GifExportSource
import java.util.Locale

/** The `−` / `+` buttons step the strip's zoom by this much. */
private const val ZOOM_STEP = 1.6

@Composable
internal fun GifRangePicker(source: GifExportSource, state: GifRangeState, playhead: Long, onSeek: (Long) -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier.fillMaxWidth().background(Theme.room.well, shape).border(1.dp, Theme.room.line, shape).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GifLegend("Export range", Modifier.weight(1f))
            GifZoomButton("−", "Zoom out", "gif-zoom-out", state.canZoomOut) { state.zoom(ZOOM_STEP) }
            GifZoomButton("+", "Zoom in", "gif-zoom-in", state.canZoomIn) { state.zoom(1 / ZOOM_STEP) }
        }
        GifTimelineOverview(source, state, onSeek)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            GifLabel(state.time(state.view.startMs), Modifier.testTag("gif-view-start"), muted = true)
            GifLabel(state.time(state.view.endMs), Modifier.testTag("gif-view-end"), muted = true)
        }
        GifTimelineStrip(source, state, playhead, onSeek)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GifTextField("Start", state.start, "gif-start", Modifier.weight(1f)) {
                state.type(true, it)?.let(onSeek)
            }
            GifTextField("End", state.end, "gif-end", Modifier.weight(1f)) {
                state.type(false, it)?.let(onSeek)
            }
            GifLabel(
                String.format(Locale.ROOT, "%.1f s of 30 s", state.range.durationMs / 1000.0),
                Modifier.padding(top = 18.dp).testTag("gif-range-length"), muted = true
            )
        }
        if (!state.valid) {
            BasicText(
                "Enter a range within the video of up to 30 seconds, such as ${state.time(2_500)}.",
                style = TextStyle(color = Theme.room.danger, fontSize = 12.sp)
            )
        }
    }
}

@Composable
private fun GifZoomButton(glyph: String, label: String, tag: String, enabled: Boolean, onClick: () -> Unit) {
    val room = Theme.room
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        Modifier.size(width = 26.dp, height = 22.dp)
            .background(if (hovered && enabled) room.hoverStrong else Color.Transparent, RoundedCornerShape(6.dp))
            .hoverable(interaction)
            .clickable(interaction, indication = null, enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        BasicText(glyph, style = TextStyle(color = if (enabled) room.text else room.muted.copy(alpha = 0.45f), fontSize = 15.sp))
    }
}
