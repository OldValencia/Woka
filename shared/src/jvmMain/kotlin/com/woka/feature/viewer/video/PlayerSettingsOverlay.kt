package com.woka.feature.viewer.video

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.PopoverAnchor
import com.woka.feature.viewer.shell.ToolbarPopover
import com.woka.feature.viewer.video.engine.VideoPlayerState

const val PLAYER_SETTINGS_TAG = "player-settings-menu"

/**
 * Standalone Settings ⚙ popover docked above its toolbar icon (§2.4). The scaffold
 * it used to carry — fade, alignment box, scrim card, hover reporting — is shared
 * with the Volume (§2.1) and Subtitle (§2.2) overlays as [ToolbarPopover].
 *
 * Holds the menu's page (R110-003) so that every opening starts on the first one: in the
 * popover's content, which each opening composes afresh and the fade-out keeps until it ends,
 * so the page is not swapped under the fade-out either.
 *
 * **It never shrinks while open** (the author, 2026-12-05): it is docked by its bottom, so a
 * page shorter than the one before — Chapters with one row — dropped its top below the pointer
 * that had just clicked, and the Exit that followed closed it. Each opening keeps the height of
 * the tallest page it has shown, the shorter page at the top.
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
    /** Opens the editor on the chapter at a result millisecond (R110-004); null keeps the pencil disabled. */
    onEditChapters: ((Long) -> Unit)? = null
) {
    ToolbarPopover(
        isVisible = isVisible,
        endPadding = PopoverAnchor.Settings,
        bottomPadding = bottomPadding,
        alignment = alignment,
        onHover = onHover,
        scrim = Theme.viewer.dropUpScrim
    ) {
        // Held inside the popover's content, which each opening composes afresh — not reset by an
        // effect, which runs after the first measure: it drew a frame of the last page and lost
        // the height it had measured (reported 2026-12-05).
        var page by remember { mutableStateOf(PlayerSettingsPage.Main) }
        var tallestPx by remember { mutableStateOf(0) }
        Box(
            Modifier
                .heightIn(min = with(LocalDensity.current) { tallestPx.toDp() })
                .onSizeChanged { tallestPx = maxOf(tallestPx, it.height) }
                .testTag(PLAYER_SETTINGS_TAG)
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
}
