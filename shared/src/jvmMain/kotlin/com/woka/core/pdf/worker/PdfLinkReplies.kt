package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfLink
import com.woka.core.pdf.PdfLinkTarget
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val PLACE = 0
private const val URI = 1

/** The smallest link: four sides, a kind, and a URI's empty length. */
private const val SMALLEST_LINK = 21

/**
 * A `LINKS` reply's body (R111-130): `u32 n` links, each four `f32` sides and a `u8` kind, then
 * `u32 page` `f32 top` (NaN for none) for a place, or `u32 n` + UTF-8 for a URI. `null` for a
 * kind it does not know, or a body that does not end with its last link.
 */
internal fun PdfReplies.links(body: ByteArray): List<PdfLink>? {
    val buffer = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
    if (buffer.remaining() < 4) return null
    val count = buffer.getInt()
    // A count that could not fit is a lie, refused unread.
    if (count < 0 || count.toLong() * SMALLEST_LINK > buffer.remaining()) return null
    val links = ArrayList<PdfLink>(count)
    repeat(count) {
        if (buffer.remaining() < SMALLEST_LINK) return null
        val left = buffer.getFloat()
        val top = buffer.getFloat()
        val right = buffer.getFloat()
        val bottom = buffer.getFloat()
        val target = when (buffer.get().toInt()) {
            PLACE -> place(buffer) ?: return null
            URI -> PdfLinkTarget.Uri(text(buffer) ?: return null)
            else -> return null
        }
        links += PdfLink(left, top, right, bottom, target)
    }
    return if (buffer.hasRemaining()) null else links
}

private fun place(buffer: ByteBuffer): PdfLinkTarget.Place? {
    if (buffer.remaining() < 8) return null
    val page = buffer.getInt()
    val top = buffer.getFloat()
    if (page < 0) return null
    return PdfLinkTarget.Place(page, top.takeUnless { it.isNaN() })
}
