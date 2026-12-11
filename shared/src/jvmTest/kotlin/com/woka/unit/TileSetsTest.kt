package com.woka.unit

import androidx.compose.ui.graphics.ImageBitmap
import com.woka.feature.viewer.document.Tile
import com.woka.feature.viewer.document.TileSets
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private val bitmap = ImageBitmap(1, 1)

/** A sheet's two sets of tiles (R111-124): the last scale's stay until the new scale's cover the view. */
class TileSetsTest {

    @Test
    fun `a new scale puts the shown tiles behind and starts an empty front`() {
        val sets = TileSets(5.66f)
        sets.front.shown[Tile(0, 0)] = bitmap
        val shown = sets.front
        assertTrue(sets.aim(5.4f))
        assertSame(shown, sets.back)
        assertEquals(5.4f, sets.front.s)
        assertTrue(sets.front.shown.isEmpty())
    }

    @Test
    fun `an empty front aimed again keeps the back that showed something`() {
        val sets = TileSets(5.66f)
        sets.front.shown[Tile(0, 0)] = bitmap
        val shown = sets.front
        sets.aim(6.73f)
        assertTrue(sets.aim(8f))
        assertSame(shown, sets.back)
    }

    @Test
    fun `the same scale changes nothing`() {
        val sets = TileSets(5.66f)
        val front = sets.front
        assertFalse(sets.aim(5.66f))
        assertSame(front, sets.front)
        assertNull(sets.back)
    }

    @Test
    fun `the back goes once every visible tile is in the front, and not before`() {
        val sets = TileSets(5.66f)
        sets.front.shown[Tile(0, 0)] = bitmap
        sets.aim(5.4f)
        val visible = listOf(Tile(0, 0), Tile(1, 0))
        sets.front.shown[Tile(0, 0)] = bitmap
        sets.covered(visible)
        assertTrue(sets.back != null, "one visible tile has not landed")
        sets.front.shown[Tile(1, 0)] = bitmap
        sets.covered(visible)
        assertNull(sets.back)
    }
}
