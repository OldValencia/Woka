package com.woka.probe

import java.io.File
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemoryLayout
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

/**
 * `FPDF_FILEACCESS` on Windows: `unsigned long` is 32 bits there, so the length is an int,
 * padded before the two pointers. The probe runs on Windows only; macOS would need 64 bits.
 */
private val FILE_ACCESS = MemoryLayout.structLayout(
    JAVA_INT.withName("m_FileLen"),
    MemoryLayout.paddingLayout(4),
    ADDRESS.withName("m_GetBlock"),
    ADDRESS.withName("m_Param")
)

private val GET_BLOCK = FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT)

/**
 * One document opened through `FPDF_LoadCustomDocument`, which reads blocks on demand from a
 * [FileChannel] — what Woka would ship: a Unicode path needs no UTF-8 round trip, and the file is
 * not loaded into memory whole, which `FPDF_LoadMemDocument` would do.
 *
 * The access struct and the upcall stay alive in [arena] until [close]: PDFium keeps the pointer.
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
        val reader = MethodHandles.lookup()
            .findVirtual(BlockReader::class.java, "read", READ_TYPE)
            .bindTo(BlockReader(channel))
        val stub = Linker.nativeLinker().upcallStub(reader, GET_BLOCK, arena)
        val access = arena.allocate(FILE_ACCESS)
        access.set(JAVA_INT, 0, channel.size().toInt())
        access.set(ADDRESS, 8, stub)
        access.set(ADDRESS, 16, MemorySegment.NULL)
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

        val READ_TYPE: MethodType = MethodType.methodType(
            Int::class.javaPrimitiveType,
            MemorySegment::class.java,
            Int::class.javaPrimitiveType,
            MemorySegment::class.java,
            Int::class.javaPrimitiveType
        )
    }
}

/**
 * `m_GetBlock`. An exception thrown through an upcall kills the JVM, so every failure becomes
 * PDFium's "0 = error".
 */
internal class BlockReader(private val channel: FileChannel) {
    @Suppress("unused")
    fun read(param: MemorySegment, position: Int, buffer: MemorySegment, size: Int): Int = try {
        val target = buffer.reinterpret(Integer.toUnsignedLong(size)).asByteBuffer()
        var offset = Integer.toUnsignedLong(position)
        var ok = 1
        while (target.hasRemaining() && ok == 1) {
            val read = channel.read(target, offset)
            if (read < 0) ok = 0 else offset += read
        }
        ok
    } catch (_: Throwable) {
        0
    }
}
