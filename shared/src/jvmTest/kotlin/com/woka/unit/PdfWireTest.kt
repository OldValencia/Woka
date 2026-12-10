package com.woka.unit

import com.woka.feature.viewer.pdf.PdfPageSize
import com.woka.feature.viewer.pdf.PdfWire
import java.io.ByteArrayInputStream
import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** The PDF worker's framing (R111-122), byte for byte as `natives/pdf/README.md` states it. */
class PdfWireTest {

    private fun little(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    private fun reply(tag: Int, status: Int, body: ByteArray, length: Int = 5 + body.size): ByteArray {
        val frame = little(9 + body.size)
        frame.putInt(length)
        frame.putInt(tag)
        frame.put(status.toByte())
        frame.put(body)
        return frame.array()
    }

    @Test
    fun `an open request carries the document, the path and the password`() {
        val expected = little(4 + 5 + 12 + 5 + 2)
        expected.putInt(5 + 12 + 5 + 2)
        expected.put(1)
        expected.putInt(7)
        expected.putInt(3)
        expected.putInt(5)
        expected.put("a.pdf".toByteArray())
        expected.putInt(2)
        expected.put("pw".toByteArray())
        assertContentEquals(expected.array(), PdfWire.open(7, 3, "a.pdf", "pw"))
    }

    @Test
    fun `a render request carries its region and pixel size`() {
        val expected = little(4 + 5 + 24)
        expected.putInt(5 + 24)
        expected.put(2)
        expected.putInt(9)
        expected.putInt(3)
        expected.putInt(1)
        expected.putFloat(2f)
        expected.putFloat(10f)
        expected.putFloat(20f)
        expected.putShort(300)
        expected.putShort(200)
        assertContentEquals(expected.array(), PdfWire.render(9, 3, 1, 2f, 10f, 20f, 300, 200))
    }

    @Test
    fun `hello and close are a header and a document`() {
        assertEquals(9, PdfWire.hello(1).size)
        assertEquals(13, PdfWire.close(1, 4).size)
    }

    @Test
    fun `a reply is read with its tag, status and body`() {
        val bytes = reply(tag = 42, status = PdfWire.PASSWORD, body = byteArrayOf(1, 2, 3))
        val read = PdfWire.readReply(ByteArrayInputStream(bytes))!!
        assertEquals(42, read.tag)
        assertEquals(PdfWire.PASSWORD, read.status)
        assertContentEquals(byteArrayOf(1, 2, 3), read.body)
    }

    @Test
    fun `a stream that ends between replies is the end, inside one an error`() {
        assertNull(PdfWire.readReply(ByteArrayInputStream(ByteArray(0))))
        val cut = reply(tag = 1, status = PdfWire.OK, body = ByteArray(8)).copyOf(12)
        assertFailsWith<EOFException> { PdfWire.readReply(ByteArrayInputStream(cut)) }
        val headless = ByteArray(4)
        assertFailsWith<EOFException> { PdfWire.readReply(ByteArrayInputStream(headless)) }
    }

    @Test
    fun `a length out of bounds is the two sides out of step`() {
        val short = reply(tag = 1, status = PdfWire.OK, body = ByteArray(0), length = 4)
        assertFailsWith<IllegalStateException> { PdfWire.readReply(ByteArrayInputStream(short)) }
        val huge = reply(tag = 1, status = PdfWire.OK, body = ByteArray(0), length = Int.MAX_VALUE)
        assertFailsWith<IllegalStateException> { PdfWire.readReply(ByteArrayInputStream(huge)) }
    }

    @Test
    fun `an open reply lists each page in points`() {
        val body = little(4 + 16)
        body.putInt(2)
        body.putFloat(595f)
        body.putFloat(842f)
        body.putFloat(842f)
        body.putFloat(595f)
        val pages = PdfWire.pageSizes(body.array())
        assertEquals(listOf(PdfPageSize(595f, 842f), PdfPageSize(842f, 595f)), pages)
    }
}
