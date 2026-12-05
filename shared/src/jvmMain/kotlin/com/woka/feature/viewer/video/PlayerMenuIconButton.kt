package com.woka.feature.viewer.video

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.SimpleTooltip
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

internal const val EDIT_CHAPTERS_TAG = "player-edit-chapters"

/**
 * The pencil beside the Chapters heading: the editor, on the chapter the play head is in
 * (R110-004). Disabled — drawn, never clickable — while [onEdit] is null: where the viewer
 * offers no Edit, the fullscreen and PiP window among them.
 */
@Composable
internal fun EditChaptersButton(onEdit: (() -> Unit)?) {
    SimpleTooltip("Edit chapters") {
        MenuIconButton(Icons.Static.PencilLine, "Edit chapters", onEdit, Modifier.testTag(EDIT_CHAPTERS_TAG))
    }
}

/** A 26 dp glyph button (`.player-menu-icon`); inert and dimmed while [onClick] is null. */
@Composable
internal fun MenuIconButton(icon: DrawableResource, label: String, onClick: (() -> Unit)?, modifier: Modifier) {
    val enabled = onClick != null
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .then(
                if (onClick != null) {
                    Modifier.pointerHoverIcon(PointerIcon.Hand).clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .semantics {
                contentDescription = label
                role = Role.Button
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            colorFilter = ColorFilter.tint(if (enabled) Theme.viewer.onScrim else Theme.viewer.onScrimDisabled)
        )
    }
}
