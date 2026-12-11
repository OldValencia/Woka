package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfGlyph
import com.woka.core.pdf.PdfPageSize
import com.woka.core.pdf.PdfPageText
import com.woka.core.pdf.PdfPixels
import com.woka.core.pdf.PdfRegion
import com.woka.core.pdf.PdfRestriction
import java.io.DataInputStream
import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** No pixel format: a reply that carries no pixels. */
internal const val NO_PIXELS = -1

/** RGBA8, premultiplied, rows top-down: the only format hayro answers (`natives/pdf/README.md`). */
internal const val RGBA8_PREMULTIPLIED = 0

/**
 * One reply of the worker. A `RENDER` reply's format byte is read apart from its pixels, so the
 * pixels land in an array of their exact size, ready for `PdfPixels`, with no copy to strip it.
 */
internal class PdfReply(val tag: Int, val status: Int, val body: ByteArray, val pixelFormat: Int = NO_PIXELS) {

    /** The pixels [region] asked for, or `null` when the reply is not them. */
    fun pixels(region: PdfRegion): PdfPixels? {
        val expected = region.width.toLong() * region.height * 4
        if (pixelFormat != RGBA8_PREMULTIPLIED || body.size.toLong() != expected) return null
        return PdfPixels(region.width, region.height, body)
    }
}

/** What `HELLO` says: the protocol, how many requests it draws at once, the engine, its operations. */
internal data class PdfHello(val protocol: Int, val threads: Int, val engine: String, val ops: Set<Int>)

/** What an `OPEN` answers: each page's size, and what the owner restricted (R111-128). */
internal class PdfOpenedBody(val pages: List<PdfPageSize>, val restrictions: Set<PdfRestriction>)

/**
 * Reading the worker's replies, and believing nothing in one before it is checked: a body that
 * lies about its length or its page count is an answer the client refuses, never an exception in
 * a caller (`engine.md`, Errors) and never an allocation of the size the lie asks for.
 */
internal object PdfReplies {

    /** A reply larger than a 4096 × 4096 page and its header is the two sides out of step. */
    private const val MAX_REPLY = 4096 * 4096 * 4 + 64

    /**
     * The next reply; `null` when the stream ends between replies. [EOFException] when it ends
     * inside one, [IllegalStateException] when its length is impossible. [carriesPixels] says
     * whether a tag asked for pixels.
     */
    fun read(input: DataInputStream, carriesPixels: (tag: Int) -> Boolean): PdfReply? {
        val first = input.read()
        if (first < 0) return null
        val head = ByteArray(9)
        head[0] = first.toByte()
        input.readFully(head, 1, 8)
        val header = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN)
        val length = header.getInt()
        check(length in 5..MAX_REPLY) { "a reply of $length bytes: the worker is out of step" }
        val tag = header.getInt()
        val status = header.get().toInt() and 0xFF
        val bodySize = length - 5
        if (status == PdfWire.OK && bodySize > 0 && carriesPixels(tag)) {
            val format = input.readUnsignedByte()
            val pixels = ByteArray(bodySize - 1)
            input.readFully(pixels)
            return PdfReply(tag, status, pixels, format)
        }
        val body = ByteArray(bodySize)
        input.readFully(body)
        return PdfReply(tag, status, body)
    }

    fun hello(body: ByteArray): PdfHello? {
        val buffer = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        if (buffer.remaining() < 12) return null
        val protocol = buffer.getInt()
        val threads = buffer.getInt()
        val engine = text(buffer) ?: return null
        if (buffer.remaining() < 4) return null
        val count = buffer.getInt()
        if (count < 0 || count != buffer.remaining()) return null
        val ops = List(count) { buffer.get().toInt() and 0xFF }.toSet()
        return PdfHello(protocol, threads, engine, ops)
    }

    /**
     * An `OPEN` reply's body: `u32 pages`, each page's width and height in points, then
     * `u32 restrictions`, bit 0 printing, bit 1 copying text, bit 2 changes.
     */
    fun opened(body: ByteArray): PdfOpenedBody? {
        val buffer = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        if (buffer.remaining() < 4) return null
        val count = buffer.getInt()
        if (count < 0 || count.toLong() * 8 + 4 != buffer.remaining().toLong()) return null
        val pages = List(count) { PdfPageSize(buffer.getFloat(), buffer.getFloat()) }
        val bits = buffer.getInt()
        val restrictions = PdfRestriction.entries.filterIndexed { bit, _ -> bits and (1 shl bit) != 0 }.toSet()
        return PdfOpenedBody(pages, restrictions)
    }

    /** A `TEXT` reply's body: `u32 n` glyphs, each `u32 n` + UTF-8 text and four `f32` sides. */
    fun text(body: ByteArray): PdfPageText? {
        val buffer = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        if (buffer.remaining() < 4) return null
        val count = buffer.getInt()
        // Each glyph takes at least 20 bytes: a count that could not fit is a lie, refused unread.
        if (count < 0 || count.toLong() * 20 > buffer.remaining()) return null
        val glyphs = ArrayList<PdfGlyph>(count)
        repeat(count) {
            if (buffer.remaining() < 4) return null
            val glyph = text(buffer) ?: return null
            if (buffer.remaining() < 16) return null
            glyphs += PdfGlyph(glyph, buffer.getFloat(), buffer.getFloat(), buffer.getFloat(), buffer.getFloat())
        }
        return if (buffer.hasRemaining()) null else PdfPageText(glyphs)
    }

    /** `u32 n` + UTF-8; `null` when the count runs past the body. */
    fun text(buffer: ByteBuffer): String? {
        val size = buffer.getInt()
        if (size < 0 || size > buffer.remaining()) return null
        val bytes = ByteArray(size)
        buffer.get(bytes)
        return String(bytes, Charsets.UTF_8)
    }
}
