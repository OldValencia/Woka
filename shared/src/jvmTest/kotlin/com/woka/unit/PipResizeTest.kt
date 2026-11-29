package com.woka.unit

import com.woka.feature.viewer.pip.PipEdge
import com.woka.feature.viewer.pip.resizedBounds
import java.awt.Dimension
import java.awt.Point
import java.awt.Rectangle
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The PiP resize geometry (RD-601, "Resizing, specified"): which corner or side stays,
 * what the ratio does, where the minimum stops it, and that nothing caps growth.
 */
class PipResizeTest {

    private val start = Rectangle(1000, 600, 480, 270)
    private val min = Dimension(434, 244)
    private val film = 16f / 9f
    private val portrait = 9f / 16f

    private fun resize(edge: PipEdge, dx: Int, dy: Int, ratio: Float? = film) =
        resizedBounds(start, edge, dx, dy, ratio, min)

    private fun assertRatio(expected: Float, bounds: Rectangle) {
        val actual = bounds.width.toFloat() / bounds.height
        assertTrue(abs(actual - expected) < 0.01f, "ratio $actual, expected $expected, in $bounds")
    }

    @Test
    fun `each corner keeps the opposite corner`() {
        val se = resize(PipEdge.SE, 160, 0)
        assertEquals(start.location, se.location)
        val nw = resize(PipEdge.NW, -160, 0)
        assertEquals(start.x + start.width, nw.x + nw.width)
        assertEquals(start.y + start.height, nw.y + nw.height)
        val ne = resize(PipEdge.NE, 160, 0)
        assertEquals(start.x, ne.x)
        assertEquals(start.y + start.height, ne.y + ne.height)
        val sw = resize(PipEdge.SW, -160, 0)
        assertEquals(start.x + start.width, sw.x + sw.width)
        assertEquals(start.y, sw.y)
    }

    @Test
    fun `a vertical side keeps the opposite side and the top edge`() {
        val e = resize(PipEdge.E, 160, 40)
        assertEquals(start.location, e.location)
        assertEquals(Dimension(640, 360), e.size)
        val w = resize(PipEdge.W, -160, 40)
        assertEquals(start.x + start.width, w.x + w.width)
        assertEquals(start.y, w.y)
        assertEquals(Dimension(640, 360), w.size)
    }

    @Test
    fun `a horizontal side keeps the opposite side and the left edge`() {
        val s = resize(PipEdge.S, 40, 90)
        assertEquals(start.location, s.location)
        assertEquals(Dimension(640, 360), s.size)
        val n = resize(PipEdge.N, 40, -90)
        assertEquals(start.x, n.x)
        assertEquals(start.y + start.height, n.y + n.height)
        assertEquals(Dimension(640, 360), n.size)
    }

    @Test
    fun `locked, every edge returns the film's ratio`() {
        PipEdge.entries.forEach { edge ->
            assertRatio(film, resize(edge, 137, -53))
            assertRatio(portrait, resizedBounds(Rectangle(0, 0, 270, 480), edge, 61, 117, portrait, min))
        }
    }

    @Test
    fun `free, only the dragged axes move`() {
        assertEquals(Rectangle(1000, 600, 600, 270), resize(PipEdge.E, 120, 50, ratio = null))
        assertEquals(Rectangle(1000, 550, 480, 320), resize(PipEdge.N, 120, -50, ratio = null))
        assertEquals(Rectangle(1000, 600, 600, 320), resize(PipEdge.SE, 120, 50, ratio = null))
        assertEquals(Rectangle(880, 550, 600, 320), resize(PipEdge.NW, -120, -50, ratio = null))
    }

    @Test
    fun `free, the size stops at the minimum and the anchor holds`() {
        val nw = resize(PipEdge.NW, 400, 400, ratio = null)
        assertEquals(Dimension(434, 244), nw.size)
        assertEquals(start.x + start.width, nw.x + nw.width)
        assertEquals(start.y + start.height, nw.y + nw.height)
    }

    @Test
    fun `locked landscape stops at 434 x 244`() {
        val nw = resize(PipEdge.NW, 400, 0)
        assertEquals(Dimension(434, 244), nw.size)
        assertEquals(start.x + start.width, nw.x + nw.width)
        assertEquals(start.y + start.height, nw.y + nw.height)
        assertEquals(Dimension(434, 244), resize(PipEdge.S, 0, -400).size)
    }

    @Test
    fun `locked portrait stops at the smallest size covering 434 x 244`() {
        val tall = Rectangle(0, 0, 400, 711)
        PipEdge.entries.forEach { edge ->
            assertEquals(
                Dimension(434, 772),
                resizedBounds(tall, edge, if (edge.left) 900 else -900, if (edge.top) 900 else -900, portrait, min).size,
                "edge $edge"
            )
        }
    }

    @Test
    fun `nothing caps growth`() {
        val huge = resize(PipEdge.SE, 20_000, 0)
        assertEquals(Dimension(20_480, 11_520), huge.size)
        val free = resize(PipEdge.NW, -20_000, -20_000, ratio = null)
        assertEquals(Dimension(20_480, 20_270), free.size)
        assertEquals(Point(-19_000, -19_400), free.location)
    }
}
