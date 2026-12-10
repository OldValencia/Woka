package com.woka.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.theme.Theme

/** The chip a grid tile names its format with — see [TileChip]. */
const val TILE_CHIP_TAG = "tile-chip"

/**
 * The format, top-left on a tile's cover, where a picture alone would not say it: a PDF's page
 * reads as a photograph of paper, a GIF as its first frame (R111-119).
 *
 * The carousel's `.media-chip` grown for a tile the size of the grid's (18 dp, 10 sp, 6 dp in),
 * on the same scrim. Top-left, because the check circle has the top-right and the caption the
 * bottom.
 */
@Composable
internal fun TileChip(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(6.dp)
            .height(18.dp)
            .background(Theme.viewer.hudScrim, RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp)
            .testTag(TILE_CHIP_TAG),
        contentAlignment = Alignment.Center
    ) {
        BasicText(
            text = text,
            style = TextStyle(
                color = Theme.viewer.onScrim,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            ),
            maxLines = 1
        )
    }
}
