package com.woka.feature.editor.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.components.SegmentedControl
import com.woka.core.ui.theme.Theme
import com.woka.feature.editor.core.ExportFormats

internal const val EXPORT_FORMAT_TAG = "editor-copy-format"
internal const val EXPORT_FORMAT_NOTE_TAG = "editor-copy-format-note"

/**
 * The Export video dialog's Format group (R110-004, `dialogs.js` `aviFormatGroup`): an AVI with
 * chapters picks the container its copy is written in, under Size and framed as Size is, the
 * picked one's note below.
 *
 * **Only a copy picks** ([copied]): a size other than Original encodes, which writes MP4 with
 * its chapters whatever was picked, so the row dims to `.45` and takes no press, and the note
 * says why. [picked] stays as it was, so returning to Original restores it.
 */
@Composable
internal fun ExportFormatGroup(formats: ExportFormats, picked: String, copied: Boolean, onPick: (String) -> Unit) {
    val tokens = EditorDialogTokens.Group
    val room = Theme.room
    val shape = RoundedCornerShape(tokens.radius)
    val labels = formats.choices.map { it.label }
    val chosen = formats.choices.firstOrNull { it.key == picked } ?: formats.choices.first()
    Column(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(room.well)
            .border(1.dp, room.line, shape)
            .padding(tokens.padding)
            .semantics {
                stateDescription = chosen.key
                if (!copied) disabled()
            }
            .testTag(EXPORT_FORMAT_TAG)
    ) {
        BasicText(
            "Format",
            Modifier.padding(start = 5.dp, bottom = 6.dp),
            style = TextStyle(color = room.text, fontSize = tokens.legendSize, fontWeight = FontWeight.SemiBold)
        )
        Box(Modifier.alpha(if (copied) 1f else 0.45f)) {
            SegmentedControl(
                options = labels,
                selected = chosen.label,
                onSelect = { label -> if (copied) onPick(formats.choices[labels.indexOf(label)].key) },
                colors = RoomControls.segmented,
                height = tokens.segmentHeight + 6.dp,
                textSize = tokens.labelSize
            )
        }
        BasicText(
            if (copied) chosen.note else formats.resizedNote,
            Modifier.padding(start = 5.dp, top = 10.dp).testTag(EXPORT_FORMAT_NOTE_TAG),
            style = TextStyle(color = room.muted, fontSize = 12.sp)
        )
    }
}
