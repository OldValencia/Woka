package com.woka.feature.viewer.document

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap

/** The tiles of one sheet drawn at tile scale [s], as they land. */
class TileSet(val s: Float) {
    val shown = mutableStateMapOf<Tile, ImageBitmap>()
}

/**
 * A sheet's tiles (R111-124): the [front] set at the scale wanted now and the [back] set, the last
 * scale's that showed anything, kept on screen until the front covers the view. A zoom then never
 * shows the soft whole page where tiles were.
 */
class TileSets(s: Float) {

    var front: TileSet by mutableStateOf(TileSet(s))
        private set

    var back: TileSet? by mutableStateOf(null)
        private set

    /** Aims at tile scale [s]; true when the front changed, so the jobs drawing the old one are not wanted. */
    fun aim(s: Float): Boolean {
        if (s == front.s) return false
        // An empty front between two zoom steps showed nothing; the back it would replace did.
        if (front.shown.isNotEmpty()) back = front
        front = TileSet(s)
        return true
    }

    /** Drops the back once every tile of [visible] has landed in the front. */
    fun covered(visible: Collection<Tile>) {
        if (back != null && visible.all { it in front.shown }) back = null
    }
}
