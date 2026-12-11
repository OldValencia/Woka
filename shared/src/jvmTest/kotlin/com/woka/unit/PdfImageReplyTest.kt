package com.woka.unit

import com.woka.core.pdf.PdfPicture
import com.woka.core.pdf.worker.PdfReplies
import com.woka.core.pdf.worker.PdfWire
import com.woka.core.pdf.worker.images
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The worker's `IMAGES` request and reply, protocol 7 (`natives/pdf/README.md`, R111-132). */
class PdfImageReplyTest {

    private fun little(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    private fun twoPictures(): ByteArray {
        val body = little(4 + 2 * 16)
        body.putInt(2)
        listOf(10f, 15f, 60f, 40f, 100f, 15f, 125f, 40f).forEach { body.putFloat(it) }
        return body.array()
    }

    @Test
    fun `an images request carries the document and the page`() {
        val expected = little(4 + 5 + 8)
        expected.putInt(5 + 8)
        expected.put(PdfWire.IMAGES.toByte())
        expected.putInt(3)
        expected.putInt(7)
        expected.putInt(2)
        assertContentEquals(expected.array(), PdfWire.images(3, 7, 2))
    }

    @Test
    fun `an images reply gives each picture's rectangle`() {
        val expected = listOf(PdfPicture(10f, 15f, 60f, 40f), PdfPicture(100f, 15f, 125f, 40f))
        assertEquals(expected, PdfReplies.images(twoPictures()))
        assertEquals(emptyList(), PdfReplies.images(little(4).array()), "a page without pictures")
    }

    @Test
    fun `a reply cut short, overlong or lying is refused`() {
        val body = twoPictures()
        assertNull(PdfReplies.images(body.copyOf(body.size - 1)), "cut short")
        assertNull(PdfReplies.images(body.copyOf(body.size + 1)), "bytes left over")
        val lying = body.copyOf()
        ByteBuffer.wrap(lying).order(ByteOrder.LITTLE_ENDIAN).putInt(0, -1)
        assertNull(PdfReplies.images(lying), "a negative count")
        assertNull(PdfReplies.images(ByteArray(2)), "no count")
    }
}
