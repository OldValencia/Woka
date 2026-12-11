package com.woka.core.pdf.worker

import com.woka.core.pdf.PdfRegion
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The worker's requests, byte for byte as `natives/pdf/README.md` states protocol 7: little-endian,
 * `u32 length · u8 op · u32 tag · body`. Pure — no process, no file — so `PdfWireTest` checks it
 * alone. The bounds the worker enforces are checked here first: a request the worker would refuse
 * by ending itself (a frame over 64 KiB) never leaves, and a width that does not fit its `u16` is
 * never cut silently to one that does.
 */
internal object PdfWire {
    const val PROTOCOL = 7

    const val OK = 0
    const val PASSWORD = 1
    const val INVALID = 2
    const val IO = 3
    const val BAD_REQUEST = 4
    const val PANIC = 5

    const val HELLO = 0
    const val OPEN = 1
    const val RENDER = 2
    const val CLOSE = 3
    const val TEXT = 4
    const val LINKS = 5
    const val OUTLINE = 6
    const val IMAGES = 7

    /** The worker's own bounds (`natives/pdf/README.md`). */
    const val MAX_SCALE = 64f
    private const val MAX_REQUEST = 64 * 1024

    fun hello(tag: Int): ByteArray = frame(HELLO, tag, 0) {}

    /** `null` when the path and the password do not fit one request: the worker would end on it. */
    fun open(tag: Int, doc: Int, path: String, password: String?): ByteArray? {
        val pathBytes = path.toByteArray(Charsets.UTF_8)
        val secret = password.orEmpty().toByteArray(Charsets.UTF_8)
        val bodySize = 12 + pathBytes.size + secret.size
        if (5 + bodySize > MAX_REQUEST) return null
        return frame(OPEN, tag, bodySize) {
            putInt(doc)
            putInt(pathBytes.size)
            put(pathBytes)
            putInt(secret.size)
            put(secret)
        }
    }

    /** Call only with a region that [fits]. */
    fun render(tag: Int, doc: Int, region: PdfRegion): ByteArray {
        require(fits(region)) { "a region the worker refuses: $region" }
        return frame(RENDER, tag, 24) {
            putInt(doc)
            putInt(region.page)
            putFloat(region.scale)
            putFloat(region.left)
            putFloat(region.top)
            putShort(region.width.toShort())
            putShort(region.height.toShort())
        }
    }

    fun close(tag: Int, doc: Int): ByteArray = frame(CLOSE, tag, 4) { putInt(doc) }

    fun text(tag: Int, doc: Int, page: Int): ByteArray = frame(TEXT, tag, 8) {
        putInt(doc)
        putInt(page)
    }

    fun links(tag: Int, doc: Int, page: Int): ByteArray = frame(LINKS, tag, 8) {
        putInt(doc)
        putInt(page)
    }

    fun outline(tag: Int, doc: Int): ByteArray = frame(OUTLINE, tag, 4) { putInt(doc) }

    fun images(tag: Int, doc: Int, page: Int): ByteArray = frame(IMAGES, tag, 8) {
        putInt(doc)
        putInt(page)
    }

    /** Whether the worker draws [region] at all: each side 1..4096, a finite scale up to 64. */
    fun fits(region: PdfRegion): Boolean {
        val sides = 1..PdfRegion.MAX_SIDE
        val scale = region.scale
        return region.page >= 0 &&
            region.width in sides &&
            region.height in sides &&
            scale.isFinite() &&
            scale > 0f &&
            scale <= MAX_SCALE &&
            region.left.isFinite() &&
            region.top.isFinite()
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
