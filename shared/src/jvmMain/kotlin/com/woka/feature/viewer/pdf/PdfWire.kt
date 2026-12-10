package com.woka.feature.viewer.pdf

import java.io.EOFException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** One reply of the worker: the request's [tag], a [status] (`PdfWire.OK`…) and its body. */
class PdfReply(val tag: Int, val status: Int, val body: ByteArray)

/**
 * The PDF worker's framing, byte for byte as `natives/pdf/README.md` states it: little-endian, a
 * request is `u32 length · u8 op · u32 tag · body`, a reply `u32 length · u32 tag · u8 status ·
 * body`. Pure: no process, no file, so `PdfWireTest` checks it alone.
 */
object PdfWire {
    const val OK = 0
    const val PASSWORD = 1
    const val INVALID = 2
    const val IO = 3
    const val BAD_REQUEST = 4
    const val PANIC = 5

    private const val HELLO = 0
    private const val OPEN = 1
    private const val RENDER = 2
    private const val CLOSE = 3

    /** A reply larger than a 4096 × 4096 page and its header is the two sides out of step. */
    private const val MAX_REPLY = 4096 * 4096 * 4 + 64

    fun hello(tag: Int): ByteArray = frame(HELLO, tag, 0) {}

    fun open(tag: Int, doc: Int, path: String, password: String?): ByteArray {
        val pathBytes = path.toByteArray(Charsets.UTF_8)
        val secret = password.orEmpty().toByteArray(Charsets.UTF_8)
        return frame(OPEN, tag, 12 + pathBytes.size + secret.size) {
            putInt(doc)
            putInt(pathBytes.size)
            put(pathBytes)
            putInt(secret.size)
            put(secret)
        }
    }

    fun render(tag: Int, doc: Int, page: Int, scale: Float, left: Float, top: Float, width: Int, height: Int): ByteArray =
        frame(RENDER, tag, 24) {
            putInt(doc)
            putInt(page)
            putFloat(scale)
            putFloat(left)
            putFloat(top)
            putShort(width.toShort())
            putShort(height.toShort())
        }

    fun close(tag: Int, doc: Int): ByteArray = frame(CLOSE, tag, 4) { putInt(doc) }

    /** The next reply; `null` when the stream ends between replies, [EOFException] inside one. */
    fun readReply(input: InputStream): PdfReply? {
        val head = input.readNBytes(9)
        if (head.isEmpty()) return null
        if (head.size < 9) throw EOFException("the worker's reply ended inside its header")
        val header = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN)
        val length = header.getInt()
        check(length in 5..MAX_REPLY) { "a reply of $length bytes: the worker is out of step" }
        val tag = header.getInt()
        val status = header.get().toInt() and 0xFF
        val body = input.readNBytes(length - 5)
        if (body.size < length - 5) throw EOFException("the worker's reply ended inside its body")
        return PdfReply(tag, status, body)
    }

    /** An `OPEN` reply's body: the page count, then each page's width and height in points. */
    fun pageSizes(body: ByteArray): List<PdfPageSize> {
        val buffer = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        return List(buffer.getInt()) { PdfPageSize(buffer.getFloat(), buffer.getFloat()) }
    }

    private fun frame(op: Int, tag: Int, bodySize: Int, body: ByteBuffer.() -> Unit): ByteArray {
        val buffer = ByteBuffer.allocate(4 + 5 + bodySize).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(5 + bodySize)
        buffer.put(op.toByte())
        buffer.putInt(tag)
        buffer.body()
        return buffer.array()
    }
}
