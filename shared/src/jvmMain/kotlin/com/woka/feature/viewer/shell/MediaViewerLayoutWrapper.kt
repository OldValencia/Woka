package com.woka.feature.viewer.shell

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.CarouselVisibility
import com.woka.core.data.SettingsRepository
import com.woka.core.ui.components.OriginalCompare
import com.woka.feature.viewer.document.PagesAcrossControl

@Composable
fun MediaViewerLayoutWrapper(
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
    /** See `MediaViewerNormalControls.showHdrMode`. */
    showHdrMode: Boolean = true,
    /** See `MediaViewerNormalControls.showSizeControl`. */
    showSizeControl: Boolean = true,
    /** See `MediaViewerNormalControls.original`. */
    original: OriginalCompare? = null,
    /** See `MediaViewerNormalControls.position`. */
    position: CarouselPosition? = null,
    /** See `MediaViewerNormalControls.opening`. */
    opening: SizeMode? = null,
    /** See `MediaViewerNormalControls.pagesAcross`. */
    pagesAcross: PagesAcrossControl? = null,
    playerContent: @Composable () -> Unit
) {
    MediaViewerTopBarSetup(
        sizeMode = sizeMode,
        containerSize = containerSize,
        nativeSize = nativeSize,
        onSizeModeChange = onSizeModeChange,
        onOffsetReset = onOffsetReset,
        carouselMode = carouselMode,
        settingsRepo = settingsRepo,
        currentId = currentId,
        onClose = onClose,
        onEdit = onEdit,
        onInfo = onInfo,
        isInfoOpen = isInfoOpen,
        showHdrMode = showHdrMode,
        showSizeControl = showSizeControl,
        original = original,
        position = position,
        opening = opening,
        pagesAcross = pagesAcross
    )
    playerContent()
}
