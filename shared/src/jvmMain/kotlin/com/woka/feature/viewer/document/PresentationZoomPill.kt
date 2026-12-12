package com.woka.feature.viewer.document

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.zoom.SizeControl

/**
 * The viewer's zoom pill in the presentation's bar (1.1.2, `.pdf-present-size`): −, the size and its
 * menu (Fit, Fill, Actual, the slider, the percentage), +; after a divider, before Exit's. Drawn in
 * the dark look whatever the app's, as the bar is. A size picked puts the page back at its top.
 */
@Composable
internal fun PresentationZoomPill(zoom: PresentationZoom) {
    Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.2f)))
    Theme(darkTheme = true) {
        SizeControl(
            sizeMode = zoom.mode,
            containerSize = zoom.container,
            nativeSize = zoom.native,
            onSizeModeChange = { zoom.mode = it },
            onOffsetReset = { zoom.recentred++ },
            onRecentre = { zoom.recentred++ },
            onMenuOpen = { zoom.menuOpen = it }
        )
    }
}
