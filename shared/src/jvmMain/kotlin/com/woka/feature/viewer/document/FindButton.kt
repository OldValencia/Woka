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
import org.jetbrains.compose.resources.painterResource

/** The pill's Find button, for tests. */
const val PDF_FIND_TAG = "pdf-find"

private const val TITLE = "Find (Ctrl+F)"

/** A PDF's buttons in the pill: Pages across, then Find (`#pdf-across`, `#pdf-find`). */
@Composable
fun DocumentPillButtons(control: PagesAcrossControl) {
    PagesAcrossButton(control)
    PillGap()
    FindButton(control.finding, control.onFind)
}

/** Opens find's bar, or focuses its field again; pressed while the bar is open (R111-103). */
@Composable
private fun FindButton(finding: Boolean, onFind: () -> Unit) {
    ViewerTooltip(TITLE) {
        Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).pointerHoverIcon(PointerIcon.Hand)
                .clickable(onClick = onFind)
                .testTag(PDF_FIND_TAG),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(Icons.Static.Search),
                contentDescription = TITLE,
                modifier = Modifier.size(16.dp),
                colorFilter = ColorFilter.tint(if (finding) Theme.colors.accentFolders else Theme.colors.textPrimary)
            )
        }
    }
}
