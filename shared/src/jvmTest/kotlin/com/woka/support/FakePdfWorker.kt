package com.woka.support

import com.woka.core.pdf.worker.PdfWire
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.exitProcess

/**
 * A stand-in for `woka_pdf` that speaks protocol 3 (`natives/pdf/README.md`) with a pool of
 * threads, and misbehaves on cue by the file's name: `open-crash`, `open-hang`, `open-panic`,
 * `open-locked` on `OPEN` (opened by `PDF_FIXTURE_PASSWORD`); `draw-crash`, `draw-hang`, `draw-slow` on `RENDER`, and
 * `draw-once-slow`, slow (2 s) only the first time any worker draws it. A file's text `pages=N`
 * gives it N pages of 100 × 50 pt (one without it), `restricted` all three restrictions; a missing
 * file answers `IO`. Stricter than the real one: more requests at once than it has threads, or a
 * `RENDER` of a document it does not hold, answers `BAD_REQUEST`, so a test sees the client break
 * its window. Requests are logged to stderr (`woka_pdf.log`): `OPEN <doc>`, `RENDER <doc>`, `CLOSE <doc>`.
 */
fun main() {
    val threads = System.getProperty("woka.fake.threads")?.toInt() ?: 2
    val protocol = System.getProperty("woka.fake.protocol")?.toInt() ?: PdfWire.PROTOCOL
    val input = DataInputStream(BufferedInputStream(System.`in`))
    FakePdfWorker(threads, protocol, BufferedOutputStream(System.out)).serve(input)
}

private class FakePdfWorker(private val threads: Int, private val protocol: Int, private val output: OutputStream) {
    private val pool = Executors.newFixedThreadPool(threads)
    private val open = ConcurrentHashMap<Int, String>()
    private val busy = AtomicInteger()

    fun serve(input: DataInputStream) {
        while (true) {
            val header = input.readNBytes(4)
            if (header.size < 4) exitProcess(0)
            val frame = ByteArray(little(header).getInt())
            input.readFully(frame)
            val request = little(frame)
            val op = request.get().toInt()
            val tag = request.getInt()
            when (op) {
                PdfWire.HELLO -> reply(tag, PdfWire.OK, hello())
                PdfWire.CLOSE -> close(tag, request.getInt())
                PdfWire.OPEN -> pooled(tag) { open(tag, request) }
                PdfWire.RENDER -> pooled(tag) { render(tag, request) }
                else -> reply(tag, PdfWire.BAD_REQUEST, ByteArray(0))
            }
        }
    }

    private fun pooled(tag: Int, work: () -> Unit) {
        if (busy.incrementAndGet() > threads) {
            System.err.println("OVER $tag")
            answered(tag, PdfWire.BAD_REQUEST, ByteArray(0))
            return
        }
        pool.execute(work)
    }

    private fun hello(): ByteArray {
        val engine = "fake".toByteArray()
        val body = little(ByteArray(20 + engine.size))
        body.putInt(protocol)
        body.putInt(threads)
        body.putInt(engine.size)
        body.put(engine)
        body.putInt(4)
        listOf(PdfWire.HELLO, PdfWire.OPEN, PdfWire.RENDER, PdfWire.CLOSE).forEach { body.put(it.toByte()) }
        return body.array()
    }

    private fun open(tag: Int, request: ByteBuffer) {
        val doc = request.getInt()
        val path = ByteArray(request.getInt())
        request.get(path)
        val file = File(String(path, Charsets.UTF_8))
        val secret = ByteArray(request.getInt())
        request.get(secret)
        System.err.println("OPEN $doc")
        val name = file.name
        if (name.contains("open-crash")) exitProcess(9)
        if (name.contains("open-hang")) Thread.sleep(Long.MAX_VALUE)
        if (name.contains("open-panic")) return answered(tag, PdfWire.PANIC, ByteArray(0))
        val unlocked = String(secret, Charsets.UTF_8) == PDF_FIXTURE_PASSWORD
        if (name.contains("open-locked") && !unlocked) return answered(tag, PdfWire.PASSWORD, ByteArray(0))
        if (!file.isFile) return answered(tag, PdfWire.IO, ByteArray(0))
        val pages = Regex("pages=(\\d+)").find(file.readText())?.groupValues?.get(1)?.toInt() ?: 1
        open[doc] = file.path
        val body = little(ByteArray(4 + pages * 8 + 4))
        body.putInt(pages)
        repeat(pages) {
            body.putFloat(100f)
            body.putFloat(50f)
        }
        body.putInt(if (name.contains("restricted")) 0b111 else 0)
        answered(tag, PdfWire.OK, body.array())
    }

    private fun render(tag: Int, request: ByteBuffer) {
        val doc = request.getInt()
        System.err.println("RENDER $doc")
        val path = open[doc] ?: return answered(tag, PdfWire.BAD_REQUEST, ByteArray(0))
        val name = File(path).name
        if (name.contains("draw-crash")) exitProcess(9)
        if (name.contains("draw-hang")) Thread.sleep(Long.MAX_VALUE)
        if (name.contains("draw-slow")) Thread.sleep(300)
        if (name.contains("draw-once-slow") && File("$path.slept").createNewFile()) Thread.sleep(2_000)
        // page, scale, left, top: four bytes each, none of them used here.
        request.position(request.position() + 16)
        val width = request.getShort().toInt() and 0xFFFF
        val height = request.getShort().toInt() and 0xFFFF
        // Byte 0 is the pixel format, RGBA8 premultiplied; then opaque grey.
        val body = ByteArray(1 + width * height * 4)
        for (at in 1 until body.size) {
            body[at] = if (at % 4 == 0) 0xFF.toByte() else 0x80.toByte()
        }
        answered(tag, PdfWire.OK, body)
    }

    private fun close(tag: Int, doc: Int) {
        System.err.println("CLOSE $doc")
        open.remove(doc)
        reply(tag, PdfWire.OK, ByteArray(0))
    }

    /** A pooled request's reply: its thread counts as free before the client can send another. */
    private fun answered(tag: Int, status: Int, body: ByteArray) {
        busy.decrementAndGet()
        reply(tag, status, body)
    }

    @Synchronized
    private fun reply(tag: Int, status: Int, body: ByteArray) {
        val head = little(ByteArray(9))
        head.putInt(5 + body.size)
        head.putInt(tag)
        head.put(status.toByte())
        output.write(head.array())
        output.write(body)
        output.flush()
    }

    private fun little(bytes: ByteArray): ByteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
}
