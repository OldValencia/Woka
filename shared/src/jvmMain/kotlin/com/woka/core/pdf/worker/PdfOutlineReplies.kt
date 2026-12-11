package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.pdf.PdfOutlineEntry
import com.woka.core.pdf.cleanTitle
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** An entry without a page. */
private const val NO_PAGE = -1

/** The smallest entry: a level, an empty title's length, a page and a top. */
private const val SMALLEST_ENTRY = 13

/**
 * An `OUTLINE` reply's body (R111-131): `u32 n` entries, each `u8 level`, `u32 n` + UTF-8 title,
 * `u32 page` (`0xFFFFFFFF` for none) and `f32 top` (NaN for none). The titles are cleaned for the
 * panel. `null` for a body that does not end with its last entry.
 */
internal fun PdfReplies.outline(body: ByteArray): List<PdfOutlineEntry>? {
    val buffer = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
    if (buffer.remaining() < 4) return null
    val count = buffer.getInt()
    // A count that could not fit is a lie, refused unread.
    if (count < 0 || count.toLong() * SMALLEST_ENTRY > buffer.remaining()) return null
    val entries = ArrayList<PdfOutlineEntry>(count)
    repeat(count) {
        if (buffer.remaining() < SMALLEST_ENTRY) return null
        val level = buffer.get().toInt() and 0xFF
        val title = text(buffer) ?: return null
        if (buffer.remaining() < 8) return null
        val page = buffer.getInt()
        val top = buffer.getFloat()
        val place = if (page == NO_PAGE) null else PdfLinkTarget.Place(page, top.takeUnless { it.isNaN() })
        entries += PdfOutlineEntry(level, cleanTitle(title), place)
    }
    return if (buffer.hasRemaining()) null else entries
}
