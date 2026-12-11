package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfPicture
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A rectangle's four `f32`s. */
private const val PICTURE_BYTES = 16

/**
 * An `IMAGES` reply's body (R111-132): `u32 n` rectangles, each `f32 left top right bottom` in the
 * page's points. `null` for a body that does not end with its last rectangle.
 */
internal fun PdfReplies.images(body: ByteArray): List<PdfPicture>? {
    val buffer = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
    if (buffer.remaining() < 4) return null
    val count = buffer.getInt()
    if (count < 0 || count.toLong() * PICTURE_BYTES != buffer.remaining().toLong()) return null
    return List(count) { PdfPicture(buffer.getFloat(), buffer.getFloat(), buffer.getFloat(), buffer.getFloat()) }
}
