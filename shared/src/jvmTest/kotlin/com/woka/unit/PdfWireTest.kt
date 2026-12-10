package com.woka.unit

import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfRegion
import com.woka.core.pdf.worker.PdfReplies
import com.woka.core.pdf.worker.PdfWire
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The PDF worker's protocol 2 (R111-122), byte for byte as `natives/pdf/README.md` states it. */
class PdfWireTest {

    private fun little(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    private fun reply(tag: Int, status: Int, body: ByteArray, length: Int = 5 + body.size): DataInputStream {
        val frame = little(9 + body.size)
        frame.putInt(length)
        frame.putInt(tag)
        frame.put(status.toByte())
        frame.put(body)
        return DataInputStream(ByteArrayInputStream(frame.array()))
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
    fun `hello and close are a header and a document, and an overlong path is never framed`() {
        assertEquals(9, PdfWire.hello(1).size)
        assertEquals(13, PdfWire.close(1, 4).size)
        assertNull(PdfWire.open(1, 1, "a".repeat(70_000), null))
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
        expected.putShort(4096.toShort())
        expected.putShort(200)
        assertContentEquals(expected.array(), PdfWire.render(9, 3, PdfRegion(1, 2f, 10f, 20f, 4096, 200)))
    }

    @Test
    fun `a region outside the worker's bounds does not fit`() {
        assertTrue(PdfWire.fits(PdfRegion(0, 64f, 0f, 0f, 4096, 1)))
        assertFalse(PdfWire.fits(PdfRegion(0, 1f, 0f, 0f, 4097, 1)))
        assertFalse(PdfWire.fits(PdfRegion(0, 1f, 0f, 0f, 0, 1)))
        assertFalse(PdfWire.fits(PdfRegion(-1, 1f, 0f, 0f, 1, 1)))
        assertFalse(PdfWire.fits(PdfRegion(0, 65f, 0f, 0f, 1, 1)))
        assertFalse(PdfWire.fits(PdfRegion(0, Float.NaN, 0f, 0f, 1, 1)))
        assertFalse(PdfWire.fits(PdfRegion(0, 1f, Float.POSITIVE_INFINITY, 0f, 1, 1)))
    }

    @Test
    fun `a reply is read with its tag, status and body`() {
        val read = assertNotNull(PdfReplies.read(reply(42, PdfWire.PASSWORD, byteArrayOf(1, 2, 3))) { false })
        assertEquals(42, read.tag)
        assertEquals(PdfWire.PASSWORD, read.status)
        assertContentEquals(byteArrayOf(1, 2, 3), read.body)
    }

    @Test
    fun `a render reply's format byte is split from its pixels`() {
        val body = byteArrayOf(0) + ByteArray(2 * 1 * 4) { 7 }
        val read = assertNotNull(PdfReplies.read(reply(5, PdfWire.OK, body)) { it == 5 })
        val pixels = assertNotNull(read.pixels(PdfRegion(0, 1f, 0f, 0f, 2, 1)))
        assertEquals(8, pixels.rgba.size)
        assertNull(read.pixels(PdfRegion(0, 1f, 0f, 0f, 1, 1)))
        val unknown = byteArrayOf(9) + ByteArray(8)
        assertNull(PdfReplies.read(reply(5, PdfWire.OK, unknown)) { true }!!.pixels(PdfRegion(0, 1f, 0f, 0f, 2, 1)))
    }

    @Test
    fun `a stream that ends between replies is the end, inside one an error`() {
        assertNull(PdfReplies.read(DataInputStream(ByteArrayInputStream(ByteArray(0)))) { false })
        val head = little(9 + 3)
        head.putInt(5 + 8)
        val cut = DataInputStream(ByteArrayInputStream(head.array()))
        assertFailsWith<EOFException> { PdfReplies.read(cut) { false } }
    }

    @Test
    fun `a length out of bounds is the two sides out of step`() {
        assertFailsWith<IllegalStateException> { PdfReplies.read(reply(1, PdfWire.OK, ByteArray(0), length = 4)) { false } }
        val huge = reply(1, PdfWire.OK, ByteArray(0), length = Int.MAX_VALUE)
        assertFailsWith<IllegalStateException> { PdfReplies.read(huge) { false } }
    }

    @Test
    fun `an open reply lists each page in points and a lying count is refused`() {
        val body = little(4 + 16)
        body.putInt(2)
        body.putFloat(595f)
        body.putFloat(842f)
        body.putFloat(842f)
        body.putFloat(595f)
        assertEquals(listOf(PdfPageSize(595f, 842f), PdfPageSize(842f, 595f)), PdfReplies.pageSizes(body.array()))
        body.putInt(0, 1_000_000)
        assertNull(PdfReplies.pageSizes(body.array()))
        assertNull(PdfReplies.pageSizes(ByteArray(2)))
    }

    @Test
    fun `hello names the protocol, the threads, the engine and the operations`() {
        val body = little(4 + 4 + 4 + 5 + 4 + 4)
        body.putInt(2)
        body.putInt(4)
        body.putInt(5)
        body.put("hayro".toByteArray())
        body.putInt(4)
        body.put(byteArrayOf(0, 1, 2, 3))
        val hello = assertNotNull(PdfReplies.hello(body.array()))
        assertEquals(2, hello.protocol)
        assertEquals(4, hello.threads)
        assertEquals("hayro", hello.engine)
        assertEquals(setOf(0, 1, 2, 3), hello.ops)
        // The operations' count, after the engine's 5 bytes, claims more than the body holds.
        body.putInt(17, 99)
        assertNull(PdfReplies.hello(body.array()))
    }
}
