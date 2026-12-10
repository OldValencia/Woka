package com.woka.feature.viewer.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.CarouselVisibility
import com.woka.core.data.SettingsRepository
import com.woka.app.shell.LocalTopBarAccessories
import com.woka.core.ui.components.OriginalCompare
import com.woka.feature.viewer.document.PagesAcrossControl
import java.io.File

@Composable
fun MediaViewerTopBarSetup(
    sizeMode: SizeMode,
    containerSize: IntSize,
    nativeSize: IntSize,
    onSizeModeChange: (SizeMode) -> Unit,
    onOffsetReset: () -> Unit,
    carouselMode: CarouselVisibility,
    settingsRepo: SettingsRepository,
    currentId: String,
    onClose: (String) -> Unit,
    onEdit: (() -> Unit)?,
    onInfo: () -> Unit,
    isInfoOpen: Boolean,
    /** See `MediaViewerNormalControls.showHdrMode` — false on an SDR picture and on a track. */
    showHdrMode: Boolean = true,
    /** See `MediaViewerNormalControls.showSizeControl` — false while a track is open. */
    showSizeControl: Boolean = true,
    /** See `MediaViewerNormalControls.original` — null while the file carries no edit. */
    original: OriginalCompare? = null,
    /** See `MediaViewerNormalControls.position`. */
    position: CarouselPosition? = null,
    /** See `MediaViewerNormalControls.opening`. */
    opening: SizeMode? = null,
    /** See `MediaViewerNormalControls.pagesAcross`. */
    pagesAcross: PagesAcrossControl? = null
) {
    val topBarAccessories = LocalTopBarAccessories.current

    // The accessory is registered ONCE and reads live values via rememberUpdatedState.
    // Re-registering on every sizeMode change (as a DisposableEffect key) would tear
    // down and recreate the indicator on each zoom step, making the hover popover
    // flicker and the reset click hard to land.
    val curSizeMode by rememberUpdatedState(sizeMode)
    val curContainerSize by rememberUpdatedState(containerSize)
    val curNativeSize by rememberUpdatedState(nativeSize)
    val curCarousel by rememberUpdatedState(carouselMode)
    val curCurrentId by rememberUpdatedState(currentId)
    val curIsInfoOpen by rememberUpdatedState(isInfoOpen)
    val curShowHdr by rememberUpdatedState(showHdrMode)
    val curShowSize by rememberUpdatedState(showSizeControl)
    val curOriginal by rememberUpdatedState(original)
    val curPosition by rememberUpdatedState(position)
    val curOpening by rememberUpdatedState(opening)
    val curPagesAcross by rememberUpdatedState(pagesAcross)
    val curOnSizeModeChange by rememberUpdatedState(onSizeModeChange)
    val curOnOffsetReset by rememberUpdatedState(onOffsetReset)
    val curOnClose by rememberUpdatedState(onClose)
    val curOnEdit by rememberUpdatedState(onEdit)
    val curOnInfo by rememberUpdatedState(onInfo)

    DisposableEffect(Unit) {
        // Saved and given back rather than cleared by key: the viewer is an overlay
        // over a screen that is still composed underneath, not a screen replacing it.
        val previousRight = topBarAccessories.rightAccessory
        val previousLeading = topBarAccessories.leadingAccessory

        topBarAccessories.backActionOverride = { curOnClose(curCurrentId) }
        // The grid's density control goes with the grid. Over a photograph, S/M/L
        // sets the size of tiles that are not on screen.
        topBarAccessories.rightAccessory = null
        // The file's name after Back (R110-003). The editor takes the slot for Cancel
        // and gives it back, as this gives back whatever the screen underneath had.
        topBarAccessories.leadingAccessory = { ViewerFileName(File(curCurrentId).name) }
        topBarAccessories.centerAccessory = {
            MediaViewerNormalControls(
                sizeMode = curSizeMode,
                containerSize = curContainerSize,
                nativeSize = curNativeSize,
                onSizeModeChange = { curOnSizeModeChange(it) },
                onOffsetReset = { curOnOffsetReset() },
                carouselMode = curCarousel,
                onToggleCarousel = {
                    val newMode = when (curCarousel) {
                        CarouselVisibility.AUTO -> CarouselVisibility.ALWAYS_ON
                        CarouselVisibility.ALWAYS_ON -> CarouselVisibility.HIDDEN
                        CarouselVisibility.HIDDEN -> CarouselVisibility.AUTO
                    }
                    settingsRepo.setCarouselMode(newMode)
                },
                onEdit = curOnEdit,
                onInfo = { curOnInfo() },
                isInfoOpen = curIsInfoOpen,
                showHdrMode = curShowHdr,
                showSizeControl = curShowSize,
                original = curOriginal,
                position = curPosition,
                opening = curOpening,
                pagesAcross = curPagesAcross
            )
        }
        onDispose {
            topBarAccessories.backActionOverride = null
            topBarAccessories.centerAccessory = null
            topBarAccessories.rightAccessory = previousRight
            topBarAccessories.leadingAccessory = previousLeading
        }
    }
}
