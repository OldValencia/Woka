package com.woka.unit

import androidx.compose.ui.graphics.Color
import com.woka.feature.viewer.document.nightColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Night reading's colour matrix (R111-132), the mockup's `invert(1) hue-rotate(180deg) brightness(.9)`. */
class NightMatrixTest {

    private fun assertNear(expected: Float, actual: Float, what: String) =
        assertEquals(expected, actual, 0.01f, what)

    @Test
    fun `white paper turns black`() {
        val night = nightColor(Color.White)
        listOf(night.red, night.green, night.blue).forEach { assertNear(0f, it, "white → black") }
    }

    @Test
    fun `black ink turns 90 percent white`() {
        val night = nightColor(Color.Black)
        listOf(night.red, night.green, night.blue).forEach { assertNear(0.9f, it, "black → 90 % white") }
    }

    @Test
    fun `a red keeps its hue`() {
        val night = nightColor(Color.Red)
        assertTrue(night.red > night.green && night.red > night.blue, "red stays red-dominant: $night")
    }
}
