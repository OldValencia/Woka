package com.woka.probe

import java.io.File
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.invoke.MethodHandle
import java.nio.charset.StandardCharsets.UTF_16LE
import java.nio.file.Path

/**
 * PDFium drawing straight into a printer's device context, as Chrome prints on Windows (R111-003,
 * printing path): `FPDF_RenderPage` with `FPDF_PRINTING`, no bitmap of the page in between. The
 * output file goes in `DOCINFOW.lpszOutput`, so "Microsoft Print to PDF" asks for no name.
 */
internal class PdfiumGdiPrint(dll: Path, private val pdfium: PdfiumProbeBinding) {

    private val linker = Linker.nativeLinker()
    private val gdi = SymbolLookup.libraryLookup("gdi32", Arena.global())
    private val lib = SymbolLookup.libraryLookup(dll, Arena.global())

    private fun bind(lookup: SymbolLookup, name: String, descriptor: FunctionDescriptor): MethodHandle =
        linker.downcallHandle(lookup.find(name).orElseThrow { error("no $name") }, descriptor)

    private val createDc = bind(gdi, "CreateDCW", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, ADDRESS, ADDRESS))
    private val deleteDc = bind(gdi, "DeleteDC", FunctionDescriptor.of(JAVA_INT, ADDRESS))
    private val startDoc = bind(gdi, "StartDocW", FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS))
    private val endDoc = bind(gdi, "EndDoc", FunctionDescriptor.of(JAVA_INT, ADDRESS))
    private val startPage = bind(gdi, "StartPage", FunctionDescriptor.of(JAVA_INT, ADDRESS))
    private val endPage = bind(gdi, "EndPage", FunctionDescriptor.of(JAVA_INT, ADDRESS))
    private val deviceCaps = bind(gdi, "GetDeviceCaps", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT))
    private val renderPage = bind(
        lib,
        "FPDF_RenderPage",
        FunctionDescriptor.ofVoid(ADDRESS, ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT)
    )

    /** Prints the first [pages] pages, each fitted to the printable area, centred. */
    fun print(file: File, printer: String, output: File, pages: Int) = Arena.ofConfined().use { arena ->
        val dc = createDc.invokeWithArguments(
            wide(arena, "WINSPOOL"), wide(arena, printer), MemorySegment.NULL, MemorySegment.NULL
        ) as MemorySegment
        check(dc != MemorySegment.NULL) { "CreateDCW failed for $printer" }
        try {
            check(startDoc.invokeWithArguments(dc, docInfo(arena, file.nameWithoutExtension, output)) as Int > 0) {
                "StartDocW failed"
            }
            PdfiumProbeDocument(pdfium, file, null).use { document ->
                val count = minOf(pages, pdfium.int(pdfium.pageCount, document.handle))
                for (index in 0 until count) printPage(dc, document.handle, index)
            }
            endDoc.invokeWithArguments(dc)
        } finally {
            deleteDc.invokeWithArguments(dc)
        }
    }

    private fun printPage(dc: MemorySegment, doc: MemorySegment, index: Int) {
        val page = pdfium.pointer(pdfium.loadPage, doc, index)
        try {
            startPage.invokeWithArguments(dc)
            val areaWidth = deviceCaps.invokeWithArguments(dc, HORZRES) as Int
            val areaHeight = deviceCaps.invokeWithArguments(dc, VERTRES) as Int
            val pointWidth = pdfium.call(pdfium.pageWidth, page) as Float
            val pointHeight = pdfium.call(pdfium.pageHeight, page) as Float
            val scale = minOf(areaWidth / pointWidth, areaHeight / pointHeight)
            val width = (pointWidth * scale).toInt()
            val height = (pointHeight * scale).toInt()
            renderPage.invokeWithArguments(
                dc, page, (areaWidth - width) / 2, (areaHeight - height) / 2, width, height, 0, PRINT_FLAGS
            )
            endPage.invokeWithArguments(dc)
        } finally {
            pdfium.call(pdfium.closePage, page)
        }
    }

    /** `DOCINFOW` on x64: an int and padding, three string pointers, a DWORD and padding. */
    private fun docInfo(arena: Arena, name: String, output: File): MemorySegment {
        val info = arena.allocate(DOC_INFO_BYTES, 8)
        info.set(JAVA_INT, 0, DOC_INFO_BYTES.toInt())
        info.set(ADDRESS, 8, wide(arena, name))
        info.set(ADDRESS, 16, wide(arena, output.absolutePath))
        info.set(ADDRESS, 24, MemorySegment.NULL)
        info.set(JAVA_INT, 32, 0)
        return info
    }

    private fun wide(arena: Arena, text: String): MemorySegment = arena.allocateFrom(text, UTF_16LE)

    private companion object {
        const val DOC_INFO_BYTES = 40L
        const val HORZRES = 8
        const val VERTRES = 10

        /** `FPDF_ANNOT | FPDF_PRINTING`. */
        const val PRINT_FLAGS = 0x01 or 0x800
    }
}
