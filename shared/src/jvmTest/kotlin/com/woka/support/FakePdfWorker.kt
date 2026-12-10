package com.woka.support

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.system.exitProcess

/** The class `main` below compiles into, started by [fakePdfWorkerCommand]. */
private const val MAIN_CLASS = "com.woka.support.FakePdfWorkerKt"

/**
 * A stand-in for `woka_pdf` that speaks its protocol (`natives/pdf/README.md`) and misbehaves on
 * cue, so `PdfWorkerFailureTest` can make a worker die or hang at a chosen request: an `OPEN` of
 * a path containing `crash` ends the process, one containing `hang` never answers. Every other
 * document has one page of 100 × 50 pt and draws as opaque grey.
 */
fun main() {
    FakePdfWorker(BufferedInputStream(System.`in`), BufferedOutputStream(System.out)).serve()
}

/** The command that starts [main] in a JVM of its own, on this test run's class path. */
fun fakePdfWorkerCommand(): List<String> {
    val java = ProcessHandle.current().info().command().orElse(File(System.getProperty("java.home"), "bin/java").path)
    return listOf(java, "-cp", System.getProperty("java.class.path"), MAIN_CLASS)
}

private class FakePdfWorker(input: InputStream, private val output: OutputStream) {

    private val input = DataInputStream(input)

    fun serve() {
        while (true) {
            val header = input.readNBytes(4)
            if (header.size < 4) return
            val length = little(header).getInt()
            val frame = ByteArray(length)
            input.readFully(frame)
            val request = little(frame)
            val op = request.get().toInt()
            val tag = request.getInt()
            when (op) {
                0 -> reply(tag, hello())
                1 -> reply(tag, open(request))
                2 -> reply(tag, render(request))
                else -> reply(tag, ByteArray(0))
            }
        }
    }

    private fun hello(): ByteArray {
        val engine = "fake".toByteArray()
        val body = little(ByteArray(8 + engine.size))
        body.putInt(1)
        body.putInt(engine.size)
        body.put(engine)
        return body.array()
    }

    private fun open(request: ByteBuffer): ByteArray {
        request.getInt()
        val path = ByteArray(request.getInt())
        request.get(path)
        val name = String(path)
        if (name.contains("crash")) exitProcess(9)
        if (name.contains("hang")) Thread.sleep(Long.MAX_VALUE)
        val body = little(ByteArray(12))
        body.putInt(1)
        body.putFloat(100f)
        body.putFloat(50f)
        return body.array()
    }

    private fun render(request: ByteBuffer): ByteArray {
        // doc, page, scale, left, top: four bytes each, none of them used here.
        request.position(request.position() + 20)
        val width = request.getShort().toInt()
        val height = request.getShort().toInt()
        val pixels = ByteArray(width * height * 4)
        for (at in pixels.indices) {
            pixels[at] = if (at % 4 == 3) 0xFF.toByte() else 0x80.toByte()
        }
        return pixels
    }

    private fun reply(tag: Int, body: ByteArray) {
        val head = little(ByteArray(9))
        head.putInt(5 + body.size)
        head.putInt(tag)
        head.put(0)
        output.write(head.array())
        output.write(body)
        output.flush()
    }

    private fun little(bytes: ByteArray): ByteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
}
