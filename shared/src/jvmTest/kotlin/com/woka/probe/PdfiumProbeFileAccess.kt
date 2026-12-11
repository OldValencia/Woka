package com.woka.probe

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemoryLayout
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.nio.channels.FileChannel

/**
 * C's `unsigned long` as this platform's ABI has it: 32 bits on Windows (LLP64), 64 bits on Linux
 * and macOS (LP64). `FPDF_FILEACCESS.m_FileLen` and both integer arguments of `m_GetBlock` are
 * `unsigned long`, so the struct and the upcall change shape per platform (R111-003, macOS).
 */
private val NATIVE_LONG = Linker.nativeLinker().canonicalLayouts()["long"] as ValueLayout

private val WIDE = NATIVE_LONG.byteSize() == 8L

/** On Windows the 32-bit length is padded so the pointers stay 8-aligned; elsewhere it fills 8 bytes. */
private val FILE_ACCESS = if (WIDE) {
    MemoryLayout.structLayout(
        JAVA_LONG.withName("m_FileLen"),
        ADDRESS.withName("m_GetBlock"),
        ADDRESS.withName("m_Param")
    )
} else {
    MemoryLayout.structLayout(
        JAVA_INT.withName("m_FileLen"),
        MemoryLayout.paddingLayout(4),
        ADDRESS.withName("m_GetBlock"),
        ADDRESS.withName("m_Param")
    )
}

private val GET_BLOCK = FunctionDescriptor.of(JAVA_INT, ADDRESS, NATIVE_LONG, ADDRESS, NATIVE_LONG)

private const val GET_BLOCK_OFFSET = 8L
private const val PARAM_OFFSET = 16L

/**
 * An `FPDF_FILEACCESS` over [channel], allocated in [arena] with its upcall. Both must outlive the
 * document: PDFium keeps the pointer and reads through it on demand.
 *
 * On Windows the length is the low 32 bits, so a file over 4 GB cannot be opened this way there.
 */
internal fun pdfiumFileAccess(arena: Arena, channel: FileChannel): MemorySegment {
    val stub = Linker.nativeLinker().upcallStub(blockReaderHandle(channel), GET_BLOCK, arena)
    val access = arena.allocate(FILE_ACCESS)
    if (WIDE) {
        access.set(JAVA_LONG, 0, channel.size())
    } else {
        access.set(JAVA_INT, 0, channel.size().toInt())
    }
    access.set(ADDRESS, GET_BLOCK_OFFSET, stub)
    access.set(ADDRESS, PARAM_OFFSET, MemorySegment.NULL)
    return access
}

/**
 * [BlockReader.read] shaped as `m_GetBlock` on this platform. The reader takes 64-bit values; on
 * Windows the two 32-bit arguments are widened as unsigned on the way in.
 */
private fun blockReaderHandle(channel: FileChannel): MethodHandle {
    val lookup = MethodHandles.lookup()
    val read = lookup.findVirtual(BlockReader::class.java, "read", READ_TYPE).bindTo(BlockReader(channel))
    if (WIDE) return read
    val unsigned = lookup.findStatic(
        Integer::class.java,
        "toUnsignedLong",
        MethodType.methodType(Long::class.javaPrimitiveType, Int::class.javaPrimitiveType)
    )
    return MethodHandles.filterArguments(read, 1, unsigned, null, unsigned)
}

private val READ_TYPE: MethodType = MethodType.methodType(
    Int::class.javaPrimitiveType,
    MemorySegment::class.java,
    Long::class.javaPrimitiveType,
    MemorySegment::class.java,
    Long::class.javaPrimitiveType
)

/**
 * `m_GetBlock`. An exception thrown through an upcall kills the JVM, so every failure becomes
 * PDFium's "0 = error".
 */
internal class BlockReader(private val channel: FileChannel) {
    @Suppress("unused")
    fun read(param: MemorySegment, position: Long, buffer: MemorySegment, size: Long): Int = try {
        val target = buffer.reinterpret(size).asByteBuffer()
        var offset = position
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
