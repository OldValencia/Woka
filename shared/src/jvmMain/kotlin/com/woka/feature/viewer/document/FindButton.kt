package com.woka.feature.viewer.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.PillGap
import com.woka.feature.viewer.shell.ViewerTooltip
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** The pill's Find, Contents, Night reading and Present buttons, for tests. */
const val PDF_FIND_TAG = "pdf-find"
const val PDF_CONTENTS_TAG = "pdf-contents"
const val PDF_NIGHT_TAG = "pdf-night"
const val PDF_PRESENT_BUTTON_TAG = "pdf-present-button"

/**
 * A PDF's buttons in the pill: Pages across, Contents, Find, Night reading, then Present
 * (`#pdf-across`, `#pdf-contents`, `#pdf-find`, `#pdf-night`, `#pdf-present-button`). Find opens its bar or focuses its field again
 * (R111-103); Contents opens and closes the outline panel (R111-131); Night reading darkens the
 * pages (R111-132); Present shows them one at a time on the whole screen (R111-133). Each is tinted
 * while what it opens, or turns on, is.
 */
@Composable
fun DocumentPillButtons(control: PagesAcrossControl) {
    PagesAcrossButton(control)
    PillGap()
    // A PDF without an outline offers no Contents (the author, 2026-12-11).
    if (control.hasContents) {
        PillIconButton("Contents", Icons.Static.Contents, control.contents, PDF_CONTENTS_TAG, control.onContents)
        PillGap()
    }
    PillIconButton("Find (Ctrl+F)", Icons.Static.Search, control.finding, PDF_FIND_TAG, control.onFind)
    PillGap()
    val night = if (control.night) "Night reading: on" else "Night reading"
    PillIconButton(night, Icons.Static.Moon, control.night, PDF_NIGHT_TAG, control.onNight)
    PillGap()
    PillIconButton("Present (F5)", Icons.Static.Presentation, false, PDF_PRESENT_BUTTON_TAG, control.onPresent)
}

@Composable
private fun PillIconButton(title: String, icon: DrawableResource, pressed: Boolean, tag: String, onClick: () -> Unit) {
    ViewerTooltip(title) {
        Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).pointerHoverIcon(PointerIcon.Hand)
                .clickable(onClick = onClick)
                .testTag(tag),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(icon),
                contentDescription = title,
                modifier = Modifier.size(16.dp),
                colorFilter = ColorFilter.tint(if (pressed) Theme.colors.accentFolders else Theme.colors.textPrimary)
            )
        }
    }
}
