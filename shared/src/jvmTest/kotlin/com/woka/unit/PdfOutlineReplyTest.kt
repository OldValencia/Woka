package com.woka.unit

import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.pdf.PdfOutlineEntry
import com.woka.core.pdf.worker.PdfReplies
import com.woka.core.pdf.worker.PdfWire
import com.woka.core.pdf.worker.outline
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The worker's `OUTLINE` request and reply, protocol 6 (`natives/pdf/README.md`, R111-131). */
class PdfOutlineReplyTest {

    private fun little(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    private val messy = "Cubic\tBézier  curves ".toByteArray(Charsets.UTF_8)

    /** An entry with a place and a top, and a child without a place whose title needs cleaning. */
    private fun twoEntries(): ByteArray {
        val body = little(4 + 1 + 4 + 7 + 8 + 1 + 4 + messy.size + 8)
        body.putInt(2)
        body.put(0)
        body.putInt(7)
        body.put("Summary".toByteArray())
        body.putInt(2)
        body.putFloat(80f)
        body.put(1)
        body.putInt(messy.size)
        body.put(messy)
        body.putInt(-1)
        body.putFloat(Float.NaN)
        return body.array()
    }

    @Test
    fun `an outline request carries the document`() {
        val expected = little(4 + 5 + 4)
        expected.putInt(5 + 4)
        expected.put(PdfWire.OUTLINE.toByte())
        expected.putInt(3)
        expected.putInt(7)
        assertContentEquals(expected.array(), PdfWire.outline(3, 7))
    }

    @Test
    fun `an outline reply gives each entry's level, cleaned title and place`() {
        val expected = listOf(
            PdfOutlineEntry(0, "Summary", PdfLinkTarget.Place(2, 80f)),
            PdfOutlineEntry(1, "Cubic Bézier curves", null)
        )
        assertEquals(expected, PdfReplies.outline(twoEntries()))
        assertEquals(emptyList(), PdfReplies.outline(little(4).array()), "a document without an outline")
    }

    @Test
    fun `a reply cut short, overlong or lying is refused`() {
        val body = twoEntries()
        assertNull(PdfReplies.outline(body.copyOf(body.size - 1)), "cut short")
        assertNull(PdfReplies.outline(body.copyOf(body.size + 1)), "bytes left over")
        val lying = body.copyOf()
        ByteBuffer.wrap(lying).order(ByteOrder.LITTLE_ENDIAN).putInt(0, 1_000_000)
        assertNull(PdfReplies.outline(lying), "a count that cannot fit")
        val long = body.copyOf()
        ByteBuffer.wrap(long).order(ByteOrder.LITTLE_ENDIAN).putInt(5, 9999)
        assertNull(PdfReplies.outline(long), "a title longer than the body")
    }
}
