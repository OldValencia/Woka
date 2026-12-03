package com.woka.feature.viewer.video

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.PopoverAnchor
import com.woka.feature.viewer.shell.ToolbarPopover
import com.woka.feature.viewer.video.engine.VideoPlayerState

/**
 * Standalone Settings ⚙ popover docked above its toolbar icon (§2.4). The scaffold
 * it used to carry — fade, alignment box, scrim card, hover reporting — is shared
 * with the Volume (§2.1) and Subtitle (§2.2) overlays as [ToolbarPopover].
 *
 * Holds the menu's page (R110-003) so that every opening starts on the first one.
 * Reset as it opens rather than as it closes: a reset on close would swap the page
 * under the fade-out, and an opening fades in from nothing.
 */
@Composable
fun PlayerSettingsOverlay(
    isVisible: Boolean,
    bottomPadding: Dp,
    alignment: Alignment = Alignment.BottomEnd,
    player: VideoPlayerState,
    onHover: (Boolean) -> Unit,
    /** Ambient fill is offered only where the bars it fills are. */
    isFullscreen: Boolean = false,
    /** Opens the clip-based chapter editor (R110-004); null keeps the pencil disabled. */
    onEditChapters: (() -> Unit)? = null
) {
    var page by remember { mutableStateOf(PlayerSettingsPage.Main) }
    LaunchedEffect(isVisible) {
        if (isVisible) page = PlayerSettingsPage.Main
    }
    ToolbarPopover(
        isVisible = isVisible,
        endPadding = PopoverAnchor.Settings,
        bottomPadding = bottomPadding,
        alignment = alignment,
        onHover = onHover,
        scrim = Theme.viewer.dropUpScrim
    ) {
        PlayerSettingsMenuList(
            videoState = player,
            page = page,
            onPage = { page = it },
            isFullscreen = isFullscreen,
            onEditChapters = onEditChapters
        )
    }
}
