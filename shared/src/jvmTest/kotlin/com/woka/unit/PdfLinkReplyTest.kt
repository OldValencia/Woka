package com.woka.unit

import com.woka.core.pdf.PdfLink
import com.woka.core.pdf.PdfLinkTarget
import com.woka.core.pdf.worker.PdfReplies
import com.woka.core.pdf.worker.PdfWire
import com.woka.core.pdf.worker.links
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The worker's `LINKS` request and reply, protocol 5 (`natives/pdf/README.md`, R111-130). */
class PdfLinkReplyTest {

    private fun little(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    private val uri = "https://example.com/é".toByteArray(Charsets.UTF_8)

    /** A place with a top, a place without one, and a URI. */
    private fun threeLinks(): ByteArray {
        val body = little(4 + 3 * 17 + 8 + 8 + 4 + uri.size)
        body.putInt(3)
        listOf(10f, 70f, 50f, 90f).forEach { body.putFloat(it) }
        body.put(0)
        body.putInt(2)
        body.putFloat(20f)
        listOf(60f, 70f, 100f, 90f).forEach { body.putFloat(it) }
        body.put(0)
        body.putInt(0)
        body.putFloat(Float.NaN)
        listOf(160f, 70f, 190f, 90f).forEach { body.putFloat(it) }
        body.put(1)
        body.putInt(uri.size)
        body.put(uri)
        return body.array()
    }

    @Test
    fun `a links request carries the document and the page`() {
        val expected = little(4 + 5 + 8)
        expected.putInt(5 + 8)
        expected.put(PdfWire.LINKS.toByte())
        expected.putInt(3)
        expected.putInt(7)
        expected.putInt(2)
        assertContentEquals(expected.array(), PdfWire.links(3, 7, 2))
    }

    @Test
    fun `a links reply gives each rectangle and where it goes`() {
        val expected = listOf(
            PdfLink(10f, 70f, 50f, 90f, PdfLinkTarget.Place(2, 20f)),
            PdfLink(60f, 70f, 100f, 90f, PdfLinkTarget.Place(0, null)),
            PdfLink(160f, 70f, 190f, 90f, PdfLinkTarget.Uri("https://example.com/é"))
        )
        assertEquals(expected, PdfReplies.links(threeLinks()))
        assertEquals(emptyList(), PdfReplies.links(little(4).array()), "a page without links")
    }

    @Test
    fun `a reply cut short, overlong, lying or of an unknown kind is refused`() {
        val body = threeLinks()
        assertNull(PdfReplies.links(body.copyOf(body.size - 1)), "cut short")
        assertNull(PdfReplies.links(body.copyOf(body.size + 1)), "bytes left over")
        val lying = body.copyOf()
        ByteBuffer.wrap(lying).order(ByteOrder.LITTLE_ENDIAN).putInt(0, 1_000_000)
        assertNull(PdfReplies.links(lying), "a count that cannot fit")
        val unknown = body.copyOf()
        unknown[4 + 16] = 7
        assertNull(PdfReplies.links(unknown), "a kind it does not know")
        val negative = body.copyOf()
        ByteBuffer.wrap(negative).order(ByteOrder.LITTLE_ENDIAN).putInt(4 + 17, -1)
        assertNull(PdfReplies.links(negative), "a page before the first")
    }
}
