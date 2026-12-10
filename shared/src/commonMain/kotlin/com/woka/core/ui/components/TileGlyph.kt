package com.woka.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.woka.core.ui.theme.Theme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * What a tile shows when it has no picture to show: a folder its own outline, a PDF whose page
 * cannot be drawn a torn page (R111-119). The format is the [TileChip]'s to name, not the glyph's.
 */
@Composable
internal fun TileGlyph(icon: DrawableResource, tag: String, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = modifier.size(64.dp).testTag(tag),
        alpha = 0.5f,
        colorFilter = ColorFilter.tint(Theme.colors.textPrimary)
    )
}
