package com.woka.feature.viewer.image

import androidx.compose.ui.unit.IntSize
import java.io.BufferedInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream

/**
 * What a GIF says about itself without decoding a pixel: its canvas, each frame's delay and
 * its loop count — read block by block from disk, one small buffer, never the whole file.
 *
 * **Why** (R110-005, 2026-12-01): skia answered these by reading the whole file onto the heap.
 * Three of the author's GIFs side by side in a folder — 421, 388 and 42 MiB — were read at
 * once while the carousel looked at its neighbours, and the 1.5 GB heap ran out.
 *
 * [delaysMs] holds one entry per image, null where no Graphic Control Extension gave one.
 * [loops] is the NETSCAPE count as written — 0 forever — or null without the extension.
 * Read with a [readGifStructure] `stopAfter`, the list ends there.
 */
internal data class GifStructure(val size: IntSize, val delaysMs: List<Int?>, val loops: Int?)

/** The canvas alone, from the first ten bytes. */
internal fun gifCanvas(file: File): IntSize = file.inputStream().use { input ->
    val head = input.readExactly(10)
    check(String(head, 0, 3, Charsets.US_ASCII) == "GIF") { "${file.name} is not a GIF" }
    IntSize(head.le16(6), head.le16(8))
}

/**
 * The structure, walking images up to [stopAfter]: the carousel's chip asks only whether there
 * is a second picture, which sits a few kilobytes in, not 400 MB.
 */
internal fun readGifStructure(file: File, stopAfter: Int = Int.MAX_VALUE): GifStructure = file.blocks().use { input ->
    val head = input.readExactly(13)
    check(String(head, 0, 3, Charsets.US_ASCII) == "GIF") { "${file.name} is not a GIF" }
    input.skipExactly(colourTable(head[10].toInt()))
    val delays = mutableListOf<Int?>()
    var pending: Int? = null
    var loops: Int? = null
    while (delays.size < stopAfter) {
        when (input.read()) {
            0x21 -> when (input.read()) {
                0xF9 -> {
                    val block = input.readExactly(input.read())
                    pending = block.le16(1) * 10
                    input.skipBlocks()
                }
                0xFF -> {
                    val id = String(input.readExactly(input.read()), Charsets.US_ASCII)
                    if (id.startsWith("NETSCAPE") || id.startsWith("ANIMEXTS")) {
                        val data = input.readExactly(input.read())
                        if (data.size >= 3 && data[0].toInt() == 1) loops = data.le16(1)
                    }
                    input.skipBlocks()
                }
                else -> input.skipBlocks()
            }
            0x2C -> {
                val descriptor = input.readExactly(9)
                input.skipExactly(colourTable(descriptor[8].toInt()) + 1)
                input.skipBlocks()
                delays += pending
                pending = null
            }
            // The trailer, a truncated file, or bytes after the last image: what was read stands.
            else -> break
        }
    }
    GifStructure(IntSize(head.le16(6), head.le16(8)), delays, loops)
}

/** 64 KiB at a time: the walk skips image data, but a skip over a sub-block still reads it. */
private fun File.blocks(): InputStream = BufferedInputStream(inputStream(), 1 shl 16)

private fun colourTable(packed: Int): Long = if (packed and 0x80 != 0) 3L shl ((packed and 7) + 1) else 0L

private fun ByteArray.le16(at: Int): Int = (this[at].toInt() and 255) or ((this[at + 1].toInt() and 255) shl 8)

private fun InputStream.readExactly(count: Int): ByteArray {
    val bytes = ByteArray(count.coerceAtLeast(0))
    var read = 0
    while (read < bytes.size) {
        val n = read(bytes, read, bytes.size - read)
        if (n < 0) throw EOFException()
        read += n
    }
    return bytes
}

private fun InputStream.skipExactly(count: Long) {
    var left = count
    while (left > 0) {
        val skipped = skip(left)
        if (skipped <= 0) {
            if (read() < 0) throw EOFException()
            left--
        } else {
            left -= skipped
        }
    }
}

/** Data sub-blocks up to and including their zero-length terminator. */
private fun InputStream.skipBlocks() {
    while (true) {
        val length = read()
        if (length <= 0) return
        skipExactly(length.toLong())
    }
}
