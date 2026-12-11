package com.woka.unit

import androidx.compose.ui.input.key.Key
import com.woka.feature.viewer.document.presentationMove
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A presentation's turning keys (R111-133), on 24 pages counted from 0. */
class PresentationKeysTest {

    private fun move(key: Key, page: Int, shift: Boolean = false) = presentationMove(key, shift, page, 24)

    @Test
    fun `forward keys go on, and past the last page stay`() {
        for (key in listOf(Key.DirectionRight, Key.DirectionDown, Key.Spacebar, Key.PageDown)) {
            assertEquals(1, move(key, 0), "$key on the first page")
            assertEquals(11, move(key, 10), "$key in the middle")
            assertEquals(23, move(key, 23), "$key on the last page")
        }
    }

    @Test
    fun `back keys go back, and before the first page stay`() {
        for (key in listOf(Key.DirectionLeft, Key.DirectionUp, Key.PageUp)) {
            assertEquals(0, move(key, 0), "$key on the first page")
            assertEquals(9, move(key, 10), "$key in the middle")
            assertEquals(22, move(key, 23), "$key on the last page")
        }
        assertEquals(9, move(Key.Spacebar, 10, shift = true), "Shift+Space goes back")
    }

    @Test
    fun `Home and End go to the ends`() {
        for (page in listOf(0, 10, 23)) {
            assertEquals(0, move(Key.MoveHome, page))
            assertEquals(23, move(Key.MoveEnd, page))
        }
    }

    @Test
    fun `a key it does not take is null`() {
        assertNull(move(Key.A, 10))
        assertNull(move(Key.Escape, 10), "Esc is the window's")
    }
}
