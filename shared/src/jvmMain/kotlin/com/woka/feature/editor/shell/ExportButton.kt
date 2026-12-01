package com.woka.feature.editor.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.woka.core.ui.components.DropdownItem
import com.woka.core.ui.components.MenuSurface
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.ViewerTooltip
import org.jetbrains.compose.resources.painterResource

/** The quiet Export pill beside Done, with format selection for video. */
@Composable
internal fun ExportButton(
    video: Boolean,
    menuOpen: Boolean,
    onMenuChange: (Boolean) -> Unit,
    onExportGif: (() -> Unit)? = null,
    onExport: () -> Unit
) {
    Box {
        ExportPill(video, menuOpen) {
            if (video) onMenuChange(!menuOpen) else onExport()
        }
        if (video && menuOpen) {
            ExportMenu(onDismiss = { onMenuChange(false) }, onGif = onExportGif, onVideo = {
                onMenuChange(false)
                onExport()
            })
        }
    }
}

@Composable
private fun ExportPill(video: Boolean, menuOpen: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val room = Theme.room
    val shape = RoundedCornerShape(EditorTokens.TopBar.doneRadius)
    ViewerTooltip("Make a separate file with your edits applied, ready for other apps.") {
        Row(
            modifier = Modifier
                .height(EditorTokens.TopBar.controlHeight)
                .clip(shape)
                .background(if (hovered || menuOpen) room.hoverStrong else Color.Transparent)
                .border(1.dp, room.line, shape)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
                .padding(horizontal = 14.dp)
                .testTag("editor-export"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                text = if (video) "Export" else "Export…",
                style = TextStyle(color = room.text, fontSize = EditorTokens.TopBar.labelSize)
            )
            if (video) {
                Image(
                    painter = painterResource(Icons.Static.ChevronDown),
                    contentDescription = null,
                    modifier = Modifier.size(10.dp),
                    colorFilter = ColorFilter.tint(room.text)
                )
            }
        }
    }
}

@Composable
private fun ExportMenu(onDismiss: () -> Unit, onGif: (() -> Unit)?, onVideo: () -> Unit) {
    val offset = with(LocalDensity.current) { (EditorTokens.TopBar.controlHeight + 6.dp).roundToPx() }
    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, offset),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        val colors = RoomControls.menu
        MenuSurface(colors = colors, width = 216.dp) {
            DropdownItem("Export video…", colors = colors, onClick = onVideo)
            DropdownItem("Export GIF…", enabled = onGif != null, colors = colors) {
                onDismiss()
                onGif?.invoke()
            }
            DropdownItem("Export audio…", enabled = false, colors = colors) {}
        }
    }
}
