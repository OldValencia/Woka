package com.woka.unit

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.woka.core.pdf.PdfPageSize
import com.woka.feature.viewer.document.TILE_PX
import com.woka.feature.viewer.document.Tile
import com.woka.feature.viewer.document.regionInTiles
import com.woka.feature.viewer.document.tileOnScreen
import com.woka.feature.viewer.document.tileRegion
import com.woka.feature.viewer.document.tilesIn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 1200 × 600 px at tile scale 12: three columns, the last 176 px, and two rows, the last 88. */
private val PAGE = PdfPageSize(100f, 50f)
private const val S = 12f

/** A deep zoom's grid (R111-123): which tiles a region wants, what each asks the worker, where each lands. */
class PageTilesTest {

    @Test
    fun `a region inside one tile is that tile, and one across a corner is four`() {
        assertEquals(listOf(Tile(1, 0)), tilesIn(Rect(600f, 10f, 700f, 100f), PAGE, S))
        val corner = tilesIn(Rect(500f, 500f, 530f, 530f), PAGE, S)
        assertEquals(setOf(Tile(0, 0), Tile(1, 0), Tile(0, 1), Tile(1, 1)), corner.toSet())
    }

    @Test
    fun `a region ending on a tile's edge does not take the next one`() {
        assertEquals(listOf(Tile(0, 0)), tilesIn(Rect(0f, 0f, TILE_PX.toFloat(), TILE_PX.toFloat()), PAGE, S))
    }

    @Test
    fun `the ring adds the neighbours and stops at the page's edge`() {
        val ring = tilesIn(Rect(10f, 10f, 20f, 20f), PAGE, S, ring = 1)
        assertEquals(setOf(Tile(0, 0), Tile(1, 0), Tile(0, 1), Tile(1, 1)), ring.toSet())
        assertEquals(6, tilesIn(Rect(600f, 300f, 610f, 310f), PAGE, S, ring = 1).size)
    }

    @Test
    fun `the order starts at the region's centre`() {
        val tiles = tilesIn(Rect(1100f, 550f, 1190f, 590f), PAGE, S, ring = 2)
        assertEquals(Tile(2, 1), tiles.first())
        assertEquals(Tile(0, 0), tiles.last())
    }

    @Test
    fun `an empty region wants nothing`() {
        assertEquals(emptyList(), tilesIn(Rect.Zero, PAGE, S, ring = 1))
    }

    @Test
    fun `the last column and row are narrower and end at the page's edge`() {
        val region = tileRegion(3, PAGE, S, Tile(2, 1))
        assertEquals(3, region.page)
        assertEquals(1024f, region.left)
        assertEquals(512f, region.top)
        assertEquals(176, region.width)
        assertEquals(88, region.height)
        assertEquals(TILE_PX, tileRegion(3, PAGE, S, Tile(0, 0)).width)
    }

    @Test
    fun `neighbours share their edge on screen at any ratio`() {
        for (scale in listOf(7.3f, 9.99f, 11.2f, 12f)) {
            for (column in 0..1) {
                val left = tileOnScreen(Tile(column, 0), PAGE, S, scale)
                val right = tileOnScreen(Tile(column + 1, 0), PAGE, S, scale)
                assertEquals(left.right, right.left, "columns $column and ${column + 1} at $scale")
            }
            val top = tileOnScreen(Tile(0, 0), PAGE, S, scale)
            assertEquals(top.bottom, tileOnScreen(Tile(0, 1), PAGE, S, scale).top, "rows at $scale")
        }
    }

    @Test
    fun `the part of a sheet the stage shows, in tile px`() {
        val stage = Size(800f, 600f)
        val region = regionInTiles(Rect(-200f, 100f, 1000f, 700f), stage, ratio = 2f)
        assertEquals(Rect(400f, 0f, 2000f, 1000f), region)
        assertTrue(regionInTiles(Rect(900f, 0f, 1200f, 300f), stage, 2f).isEmpty)
    }
}
