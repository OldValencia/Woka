package com.woka.probe

import java.io.File
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout.JAVA_INT
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

/**
 * One document opened through `FPDF_LoadCustomDocument`, which reads blocks on demand from a
 * [FileChannel] — what Woka would ship: a Unicode path needs no UTF-8 round trip, and the file is
 * not loaded into memory whole, which `FPDF_LoadMemDocument` would do.
 *
 * The access struct and the upcall ([pdfiumFileAccess]) stay alive in [arena] until [close]: PDFium
 * keeps the pointer.
 */
internal class PdfiumProbeDocument(
    private val pdfium: PdfiumProbeBinding,
    file: File,
    password: String?
) : AutoCloseable {

    private val arena = Arena.ofConfined()
    private val channel = FileChannel.open(file.toPath(), StandardOpenOption.READ)
    val handle: MemorySegment

    /** The form-fill environment `FPDF_FFLDraw` draws widgets through; null when the document failed. */
    val form: MemorySegment

    init {
        val access = pdfiumFileAccess(arena, channel)
        val secret = password?.let { arena.allocateFrom(it) } ?: MemorySegment.NULL
        handle = pdfium.pointer(pdfium.loadCustomDocument, access, secret)
        if (handle == MemorySegment.NULL) {
            val code = pdfium.int(pdfium.lastError)
            form = MemorySegment.NULL
            close()
            error("FPDF_LoadCustomDocument failed, error $code")
        }
        form = pdfium.pointer(pdfium.formInit, handle, formFillInfo())
    }

    /** `FPDF_FORMFILLINFO`, version 1, every callback null: drawing needs none of them. */
    private fun formFillInfo(): MemorySegment {
        val info = arena.allocate(FORM_FILL_INFO_BYTES)
        info.set(JAVA_INT, 0, 1)
        return info
    }

    override fun close() {
        if (form != MemorySegment.NULL) pdfium.call(pdfium.formExit, form)
        if (handle != MemorySegment.NULL) pdfium.call(pdfium.closeDocument, handle)
        channel.close()
        arena.close()
    }

    private companion object {
        /** Larger than any version of the struct; PDFium reads only what version 1 defines. */
        const val FORM_FILL_INFO_BYTES = 1024L
    }
}
