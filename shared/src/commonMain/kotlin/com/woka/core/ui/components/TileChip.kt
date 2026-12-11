package com.woka.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.theme.Theme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** The chip a grid tile names its format with — see [TileChip]. */
const val TILE_CHIP_TAG = "tile-chip"

/** What a [TileChip] says: `PDF`, `GIF`, `0:32`, or a frame count beside [glyph]. */
@Immutable
data class TileChipLabel(val text: String, val glyph: DrawableResource? = null)

/**
 * Top-left on a tile's cover, what the picture alone would not say (R111-119): a PDF's page reads
 * as a photograph of paper, a GIF or a burst as one still, a video's poster says nothing of its
 * length. The carousel's chip says the same of the same file (`tileChipOf`).
 *
 * The carousel's `.media-chip` grown for a tile the size of the grid's (18 dp, 10 sp, a 10 dp
 * glyph, 6 dp in), on the same scrim. Top-left, because the check circle has the top-right and
 * the caption the bottom.
 */
@Composable
internal fun TileChip(label: TileChipLabel, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .padding(6.dp)
            .height(18.dp)
            .background(Theme.viewer.hudScrim, RoundedCornerShape(5.dp))
            .padding(horizontal = 6.dp)
            .testTag(TILE_CHIP_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        label.glyph?.let {
            Image(
                painter = painterResource(it),
                contentDescription = null,
                modifier = Modifier.size(10.dp),
                colorFilter = ColorFilter.tint(Theme.viewer.onScrim)
            )
        }
        BasicText(
            text = label.text,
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
