package com.woka.feature.viewer.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.woka.app.shell.LocalCanvasOverride
import com.woka.core.data.CarouselVisibility
import com.woka.core.ui.components.OriginalCompare
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.document.DocumentPillButtons
import com.woka.feature.viewer.document.PagesAcrossControl
import com.woka.feature.viewer.shell.zoom.SizeControl

@Composable
fun MediaViewerControlsContainer(
    modifier: Modifier = Modifier,
    /**
     * `spacedBy` puts a gap beside a child even when that child has measured itself to
     * nothing, so a pill with a retracting group keeps 8.dp of dead space at the edge
     * for the rest of the session. Those pills space themselves with [PillGap] instead.
     */
    arrangement: Arrangement.Horizontal = Arrangement.spacedBy(PILL_GAP),
    content: @Composable RowScope.() -> Unit
) {
    // In the editor's room the pill is a flat well — no hairline, no shadow (RD-201).
    val editing = LocalCanvasOverride.current.editing
    Row(
        modifier = modifier
            .shadow(if (editing) 0.dp else 12.dp, RoundedCornerShape(30.dp), spotColor = Color.Black.copy(alpha = 0.1f))
            .background(if (editing) Theme.room.well else Theme.colors.surface, RoundedCornerShape(30.dp))
            .border(1.dp, if (editing) Color.Transparent else Theme.colors.border, RoundedCornerShape(30.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = arrangement,
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

@Composable
fun MediaViewerNormalControls(
    sizeMode: SizeMode,
    containerSize: IntSize,
    nativeSize: IntSize,
    onSizeModeChange: (SizeMode) -> Unit,
    onOffsetReset: () -> Unit,
    carouselMode: CarouselVisibility,
    onToggleCarousel: () -> Unit,
    /** Null hides Edit — a video, while `VIDEO_EDITING_ENABLED` is false. */
    onEdit: (() -> Unit)?,
    onInfo: () -> Unit,
    isInfoOpen: Boolean,
    /**
     * Whether the HDR control belongs in the pill (ME-180).
     *
     * **False on an SDR picture and on a track** (ME-303): a control that moves nothing is
     * worse than no control. A film has it since ME-304 — its frames take the mode where
     * their colour is read, and its white point is the one the film declares (ME-301), so
     * the switch reaches every surface that draws it.
     */
    showHdrMode: Boolean = true,
    /** Fit/Fill and zoom; false for a track, whose cover is not a picture to size (AP-003). */
    showSizeControl: Boolean = true,
    /** `Original` for a file that carries an edit; null hides it (RD-502). */
    original: OriginalCompare? = null,
    /** The open file's place in the carousel's list, for the toggle's tooltip (R110-003). */
    position: CarouselPosition? = null,
    /** The size this file opened at: the zoom menu's magnet and Reset (R110-003). */
    opening: SizeMode? = null,
    /** A PDF's Pages across, after the size control (R111-120); null hides it. */
    pagesAcross: PagesAcrossControl? = null,
    modifier: Modifier = Modifier
) {
    val override = LocalCanvasOverride.current
    val zoom = override.zoom

    MediaViewerControlsContainer(modifier, arrangement = Arrangement.Start) {
        // The same control either way, pointed somewhere else: while the editor is up
        // it owns the picture, and the viewer underneath is frozen (see CanvasZoom).
        if (zoom != null) {
            CanvasZoomControl(zoom)
        } else if (showSizeControl) {
            // The two callbacks are the same lambda here and that is not an
            // oversight: for the viewer, "put the frame back" *is* zeroing the
            // offset, and no zoom rides along with it. Only the editor's pill has
            // a reset that means more than that.
            SizeControl(
                sizeMode, containerSize, nativeSize, onSizeModeChange, onOffsetReset,
                onRecentre = onOffsetReset,
                opening = opening
            )
        }

        pagesAcross?.let {
            PillGap()
            PillDivider()
            PillGap()
            DocumentPillButtons(it)
        }

        // **Outside the group below, which retracts while editing** (ME-179). How the
        // picture's colour is read is the one question that matters *more* in the editor,
        // not less — it decides what the adjustments are being applied to.
        if (showHdrMode) {
            PillGap()
            PillDivider()
            PillGap()
            HdrModeControl()
        }

        // A divider separates Info from something; with nothing before it, none.
        if (zoom != null || showSizeControl || showHdrMode) {
            PillGap()
            PillDivider()
            PillGap()
        }
        InfoButton(isInfoOpen, onInfo)

        // One group, so the pill narrows in a single movement rather than closing two
        // holes at once. Everything that goes with them — the gaps and the divider —
        // is inside, which is what lets the pill end flush against Info.
        AnimatedVisibility(visible = !override.editing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillGap()
                // First in the group, as `.viewer-actions` orders it: Original, carousel, | Edit.
                original?.let { compare ->
                    ViewerOriginalButton(compare)
                    PillGap()
                }
                ToggleCarouselButton(carouselMode, onToggleCarousel, position)
                if (onEdit != null) EditGroup(onEdit)
            }
        }
    }
}
