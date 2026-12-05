package com.woka.feature.viewer.video

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.PopoverAnchor
import com.woka.feature.viewer.shell.ToolbarPopover
import com.woka.feature.viewer.video.engine.subtitle.SUBTITLE_FILE_EXTENSIONS
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.video.engine.track.addExternalSubtitle
import com.woka.feature.viewer.video.engine.track.hideExternalSubtitle
import com.woka.feature.viewer.video.engine.track.selectSubtitle
import com.woka.core.utils.openFilePicker

/**
 * Subtitle popover docked above the toolbar icon (§2.2): the quick hover list, and
 * the wider appearance panel that Customize opens (R110-003).
 *
 * **The panel is pinned, the list is not.** The list comes and goes with the pointer
 * like Volume and ⚙; the panel is opened by a click and stays while the pointer
 * leaves it or crosses another control — choosing a colour while watching the line
 * on screen means looking away from the card. Back returns to the list; Escape and a
 * press outside release it (`PopoverHoverState.pin`). [customizing] is that pin, held
 * by the caller's hover state so the two windows' keys and presses can reach it.
 */
@Composable
fun SubtitleVerticalOverlay(
    isVisible: Boolean,
    bottomPadding: Dp,
    alignment: Alignment = Alignment.BottomEnd,
    player: VideoPlayerState,
    onHover: (Boolean) -> Unit,
    customizing: Boolean = false,
    onCustomizeChange: (Boolean) -> Unit = {}
) {
    // Before the early return: a pin outlives neither its file nor this window.
    val release by rememberUpdatedState(onCustomizeChange)
    DisposableEffect(player) { onDispose { release(false) } }
    // Stays here, not in the caller: "has no subtitles at all" is a property of
    // this video, not of what kind of media the viewer is showing.
    if (!player.tracks.hasAnySubtitle) return
    val tracks = player.tracks.mediaTracks.subtitle
    val external = player.tracks.externalSubtitles
    val selection = player.tracks.subtitleSelection

    ToolbarPopover(
        isVisible = isVisible,
        endPadding = PopoverAnchor.Subtitles,
        bottomPadding = bottomPadding,
        alignment = alignment,
        onHover = onHover,
        width = if (customizing) Theme.viewer.subtitlePanelWidth else Theme.viewer.popoverWidth,
        scrim = Theme.viewer.dropUpScrim
    ) {
        AnimatedContent(
            targetState = customizing,
            transitionSpec = {
                if (targetState) {
                    (slideInHorizontally { it } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it } + fadeOut())
                } else {
                    (slideInHorizontally { -it } + fadeIn()) togetherWith
                        (slideOutHorizontally { it } + fadeOut())
                }
            },
            label = "subtitleView"
        ) { customize ->
            if (customize) {
                SubtitleCustomizePanel(onBack = { onCustomizeChange(false) })
            } else {
                SubtitlePopoverList(
                    tracks = tracks,
                    external = external,
                    selection = selection,
                    onSelect = { player.selectSubtitle(it) },
                    onAddFile = {
                        openFilePicker(
                            title = "Choose a subtitle file",
                            extensions = SUBTITLE_FILE_EXTENSIONS,
                            initialDirectory = player.file.parent
                        )?.let { player.addExternalSubtitle(it) }
                    },
                    onRemoveFile = { player.hideExternalSubtitle(it) },
                    onCustomize = { onCustomizeChange(true) }
                )
            }
        }
    }
}
