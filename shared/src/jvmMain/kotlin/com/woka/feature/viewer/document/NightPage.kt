package com.woka.feature.viewer.document

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.woka.core.pdf.PdfPicture

/** `brightness(.9)`: what night reading's black ink comes out as, a share of white. */
private const val BRIGHTNESS = 0.9f

/** `hue-rotate(180deg)`, row by row: the filter spec's coefficients at cos −1, sin 0. */
private val HUE_HALF_TURN = floatArrayOf(
    -0.574f, 1.430f, 0.144f,
    0.426f, 0.430f, 0.144f,
    0.426f, 1.430f, -0.856f
)

/**
 * Night reading's colours (R111-132): the mockup's `invert(1) hue-rotate(180deg) brightness(.9)` as
 * one matrix. Each row of the hue turn sums to 1, so inverting first leaves an offset of 0.9 white.
 */
val NIGHT_MATRIX: ColorMatrix = ColorMatrix(
    FloatArray(20) { at ->
        val row = at / 5
        val column = at % 5
        when {
            row == 3 -> if (column == 3) 1f else 0f
            column == 4 -> BRIGHTNESS * 255f
            column == 3 -> 0f
            else -> -BRIGHTNESS * HUE_HALF_TURN[row * 3 + column]
        }
    }
)

private val NIGHT_FILTER = ColorFilter.colorMatrix(NIGHT_MATRIX)

/** [color] as night reading draws it: the sheet's paper before its first render lands. */
fun nightColor(color: Color): Color {
    val values = NIGHT_MATRIX.values
    val channels = floatArrayOf(color.red, color.green, color.blue)
    val out = FloatArray(3) { row ->
        val sum = (0..2).fold(values[row * 5 + 4] / 255f) { total, column -> total + values[row * 5 + column] * channels[column] }
        sum.coerceIn(0f, 1f)
    }
    return Color(out[0], out[1], out[2], color.alpha)
}

/**
 * [bitmap] over [size] at [offset] in a sheet. With [night], darkened, then each of [pictures] drawn
 * again as it is, cut to its rectangle at [pointsToPx]. Night reading draws nothing until the
 * pictures are read, so a photo never shows as its negative.
 */
internal fun DrawScope.drawPage(
    bitmap: ImageBitmap,
    offset: IntOffset,
    size: IntSize,
    night: Boolean,
    pictures: List<PdfPicture>?,
    pointsToPx: Float
) {
    if (!night) {
        drawImage(bitmap, dstOffset = offset, dstSize = size)
        return
    }
    if (pictures == null) return
    drawImage(bitmap, dstOffset = offset, dstSize = size, colorFilter = NIGHT_FILTER)
    for (picture in pictures) {
        clipRect(picture.left * pointsToPx, picture.top * pointsToPx, picture.right * pointsToPx, picture.bottom * pointsToPx) {
            drawImage(bitmap, dstOffset = offset, dstSize = size)
        }
    }
}

/** A page strip's thumbnail [bitmap] of a page [widthPt] wide, baked as night reading draws it. */
fun nightThumbnail(bitmap: ImageBitmap, pictures: List<PdfPicture>, widthPt: Float): ImageBitmap {
    val baked = ImageBitmap(bitmap.width, bitmap.height)
    val size = IntSize(bitmap.width, bitmap.height)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(baked), Size(size.width.toFloat(), size.height.toFloat())) {
        drawPage(bitmap, IntOffset.Zero, size, night = true, pictures, bitmap.width / widthPt)
    }
    return baked
}
