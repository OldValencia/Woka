package com.woka.feature.editor.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.components.SegmentedControl
import com.woka.core.ui.theme.Theme

@Composable
internal fun GifLabel(text: String, modifier: Modifier = Modifier, muted: Boolean = false) {
    BasicText(text, modifier, style = TextStyle(color = if (muted) Theme.room.muted else Theme.room.text, fontSize = 12.sp))
}

/** A settings section's heading, as `OutputSizeControls` titles its own `Size`. */
@Composable
internal fun GifLegend(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text, modifier,
        style = TextStyle(color = Theme.room.text, fontSize = EditorDialogTokens.Group.legendSize, fontWeight = FontWeight.SemiBold)
    )
}

@Composable
internal fun GifTextField(
    label: String,
    value: String,
    tag: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit
) {
    val room = Theme.room
    val shape = RoundedCornerShape(7.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        GifLabel(label, muted = true)
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = TextStyle(color = room.text, fontSize = 13.sp),
            cursorBrush = SolidColor(room.text),
            modifier = Modifier.fillMaxWidth().background(room.panel, shape).border(1.dp, room.line, shape)
                .padding(horizontal = 9.dp, vertical = 8.dp).testTag(tag)
        )
    }
}

/**
 * A titled row of choices, every one in view: the prototype's `.gif-segments`. It replaced
 * the dropdowns, whose `Advanced` fold did not read as something that opens (ME-296 rework).
 */
@Composable
internal fun <T> GifSegments(
    title: String,
    choices: List<T>,
    selected: T,
    labelOf: (T) -> String,
    tag: String,
    onChange: (T) -> Unit
) {
    val labels = choices.map(labelOf)
    Column(
        Modifier.semantics { stateDescription = labelOf(selected) }.testTag(tag),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GifLegend(title, Modifier.padding(start = 5.dp))
        SegmentedControl(
            options = labels,
            selected = labelOf(selected),
            onSelect = { label -> onChange(choices[labels.indexOf(label)]) },
            colors = RoomControls.segmented,
            height = EditorDialogTokens.Group.segmentHeight,
            textSize = 12.sp
        )
    }
}
