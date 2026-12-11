package com.woka.core.ui.components

import com.woka.core.data.mediaItemOrNull
import com.woka.core.ui.icons.Icons
import com.woka.feature.viewer.shell.CarouselChip
import com.woka.feature.viewer.shell.chipFor
import com.woka.feature.viewer.video.formatTime
import java.io.File

/**
 * The carousel's chip, as a tile draws it. A film's says its length only: the tile's play badge
 * already says it plays. A track says nothing: its cover is the music glyph.
 */
actual suspend fun tileChipOf(file: File): TileChipLabel? {
    val item = mediaItemOrNull(file) ?: return null
    return when (val chip = chipFor(item)) {
        is CarouselChip.Pdf -> TileChipLabel("PDF", Icons.Static.Lock.takeIf { chip.locked })
        is CarouselChip.Animation -> TileChipLabel(chip.format)
        is CarouselChip.Frames -> TileChipLabel(chip.count.toString(), Icons.Static.FramesStack)
        is CarouselChip.Film -> chip.lengthMs.takeIf { it > 0 }?.let { TileChipLabel(formatTime(it)) }
        CarouselChip.Music, CarouselChip.None -> null
    }
}
