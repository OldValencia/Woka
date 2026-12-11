package com.woka.unit

import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfRestriction
import com.woka.core.pdf.worker.PdfReplies
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The worker's `OPEN` reply, protocol 3 (`natives/pdf/README.md`): each page in points, then what
 * the owner restricted (R111-128). Out of `PdfWireTest`, which stood at the 150-line bound.
 */
class PdfOpenReplyTest {

    /** Two pages, A4 upright and on its side, then [restrictions]. */
    private fun twoPages(restrictions: Int): ByteBuffer {
        val body = ByteBuffer.allocate(4 + 16 + 4).order(ByteOrder.LITTLE_ENDIAN)
        body.putInt(2)
        body.putFloat(595f)
        body.putFloat(842f)
        body.putFloat(842f)
        body.putFloat(595f)
        body.putInt(restrictions)
        return body
    }

    @Test
    fun `an open reply lists each page in points and a lying count is refused`() {
        val body = twoPages(0)
        val opened = PdfReplies.opened(body.array())
        assertEquals(listOf(PdfPageSize(595f, 842f), PdfPageSize(842f, 595f)), opened?.pages)
        assertEquals(emptySet(), opened?.restrictions)
        body.putInt(0, 1_000_000)
        assertNull(PdfReplies.opened(body.array()))
        assertNull(PdfReplies.opened(ByteArray(2)))
    }

    @Test
    fun `its last word says what the owner restricted`() {
        assertEquals(
            setOf(PdfRestriction.Printing, PdfRestriction.Changes),
            PdfReplies.opened(twoPages(0b101).array())?.restrictions
        )
        assertEquals(PdfRestriction.entries.toSet(), PdfReplies.opened(twoPages(0b111).array())?.restrictions)
    }

    @Test
    fun `a reply without the restrictions, or with more after them, is refused`() {
        val body = twoPages(0).array()
        assertNull(PdfReplies.opened(body.copyOf(body.size - 4)), "a protocol-2 body")
        assertNull(PdfReplies.opened(body.copyOf(body.size + 4)))
    }
}
