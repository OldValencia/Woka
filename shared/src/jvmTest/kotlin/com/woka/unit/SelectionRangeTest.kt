package com.woka.unit

import com.woka.feature.viewer.document.DocumentSelection
import com.woka.feature.viewer.document.edgePull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A selection over pages (1.1.2): what each page holds of it, and the drag's pull at the edge. */
class SelectionRangeTest {

    @Test
    fun `a selection on one page holds its run, either way it was dragged`() {
        val selection = DocumentSelection()
        selection.start(2, 40)
        selection.moveTo(2, 10)
        assertEquals(2..2, selection.pages)
        assertEquals(10..40, selection.rangeOn(2, 100))
        assertNull(selection.rangeOn(1, 100))
    }

    @Test
    fun `over pages, the first runs to its end, the last from its start, those between whole`() {
        val selection = DocumentSelection()
        selection.start(5, 30)
        selection.moveTo(2, 70)
        assertEquals(2..5, selection.pages)
        assertEquals(70..99, selection.rangeOn(2, 100))
        assertEquals(0..49, selection.rangeOn(3, 50))
        assertNull(selection.rangeOn(4, 0), "a page without text holds nothing")
        assertEquals(0..30, selection.rangeOn(5, 100))
        assertNull(selection.rangeOn(6, 100))
    }

    @Test
    fun `cleared, it is on no page`() {
        val selection = DocumentSelection()
        selection.select(1, 3..8)
        selection.clear()
        assertTrue(selection.pages.isEmpty())
        assertNull(selection.rangeOn(1, 100))
    }

    @Test
    fun `the pull grows into the edge and stops at the most`() {
        assertEquals(0f, edgePull(y = 300f, height = 600f, edge = 32f, most = 24f))
        assertEquals(-12f, edgePull(y = 16f, height = 600f, edge = 32f, most = 24f))
        assertEquals(-24f, edgePull(y = -200f, height = 600f, edge = 32f, most = 24f))
        assertEquals(12f, edgePull(y = 584f, height = 600f, edge = 32f, most = 24f))
        assertEquals(24f, edgePull(y = 900f, height = 600f, edge = 32f, most = 24f))
    }
}
