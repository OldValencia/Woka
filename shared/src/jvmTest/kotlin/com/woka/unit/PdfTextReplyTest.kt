package com.woka.unit

import com.woka.core.pdf.PdfGlyph
import com.woka.core.pdf.worker.PdfReplies
import com.woka.core.pdf.worker.PdfWire
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The worker's `TEXT` request and reply, protocol 4 (`natives/pdf/README.md`, R111-103). */
class PdfTextReplyTest {

    private fun little(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    /** "H" and "é", each with its four sides. */
    private fun twoGlyphs(): ByteArray {
        val e = "é".toByteArray(Charsets.UTF_8)
        val body = little(4 + 4 + 1 + 16 + 4 + e.size + 16)
        body.putInt(2)
        body.putInt(1)
        body.put('H'.code.toByte())
        listOf(10f, 44f, 24f, 64f).forEach { body.putFloat(it) }
        body.putInt(e.size)
        body.put(e)
        listOf(24f, 44f, 35f, 64f).forEach { body.putFloat(it) }
        return body.array()
    }

    @Test
    fun `a text request carries the document and the page`() {
        val expected = little(4 + 5 + 8)
        expected.putInt(5 + 8)
        expected.put(PdfWire.TEXT.toByte())
        expected.putInt(3)
        expected.putInt(7)
        expected.putInt(2)
        assertContentEquals(expected.array(), PdfWire.text(3, 7, 2))
    }

    @Test
    fun `a text reply lists each glyph with its box`() {
        val text = PdfReplies.text(twoGlyphs())
        assertEquals(listOf(PdfGlyph("H", 10f, 44f, 24f, 64f), PdfGlyph("é", 24f, 44f, 35f, 64f)), text?.glyphs)
        assertEquals(emptyList(), PdfReplies.text(little(4).array())?.glyphs, "a page without text")
    }

    @Test
    fun `a count or a length that overruns the body is refused`() {
        val body = twoGlyphs()
        assertNull(PdfReplies.text(body.copyOf(body.size - 1)), "cut short")
        assertNull(PdfReplies.text(body.copyOf(body.size + 1)), "bytes left over")
        val lying = body.copyOf()
        ByteBuffer.wrap(lying).order(ByteOrder.LITTLE_ENDIAN).putInt(0, 1_000_000)
        assertNull(PdfReplies.text(lying))
        val long = body.copyOf()
        ByteBuffer.wrap(long).order(ByteOrder.LITTLE_ENDIAN).putInt(4, 9999)
        assertNull(PdfReplies.text(long), "a text longer than the body")
        assertNull(PdfReplies.text(ByteArray(2)))
    }
}
