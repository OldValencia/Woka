package com.woka.probe

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemoryLayout
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_FLOAT
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.invoke.MethodHandle
import java.nio.file.Path

/**
 * The handful of PDFium calls R111-001 measures, bound through FFM to a `pdfium.dll` from
 * `bblanchon/pdfium-binaries`, loaded from a path rather than bundled: the spike decides whether
 * PDFium ships at all. Signatures from that release's `fpdfview.h`, `fpdf_text.h`, `fpdf_doc.h`.
 *
 * PDFium is not thread-safe; the probe calls it from one thread only.
 */
internal class PdfiumProbeBinding(dll: Path) {

    private val lookup = SymbolLookup.libraryLookup(dll, Arena.global())
    private val linker = Linker.nativeLinker()

    private fun bind(name: String, descriptor: FunctionDescriptor): MethodHandle =
        linker.downcallHandle(lookup.find(name).orElseThrow { error("pdfium has no $name") }, descriptor)

    private fun returning(result: MemoryLayout, vararg arguments: MemoryLayout): FunctionDescriptor =
        FunctionDescriptor.of(result, *arguments)

    private fun void(vararg arguments: MemoryLayout): FunctionDescriptor =
        FunctionDescriptor.ofVoid(*arguments)

    val initLibrary = bind("FPDF_InitLibrary", void())
    val loadCustomDocument = bind("FPDF_LoadCustomDocument", returning(ADDRESS, ADDRESS, ADDRESS))
    val lastError = bind("FPDF_GetLastError", returning(JAVA_INT))
    val closeDocument = bind("FPDF_CloseDocument", void(ADDRESS))
    val pageCount = bind("FPDF_GetPageCount", returning(JAVA_INT, ADDRESS))
    val loadPage = bind("FPDF_LoadPage", returning(ADDRESS, ADDRESS, JAVA_INT))
    val closePage = bind("FPDF_ClosePage", void(ADDRESS))
    val pageWidth = bind("FPDF_GetPageWidthF", returning(JAVA_FLOAT, ADDRESS))
    val pageHeight = bind("FPDF_GetPageHeightF", returning(JAVA_FLOAT, ADDRESS))

    val bitmapCreate = bind("FPDFBitmap_Create", returning(ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT))
    val bitmapFillRect = bind(
        "FPDFBitmap_FillRect",
        returning(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT)
    )
    val bitmapBuffer = bind("FPDFBitmap_GetBuffer", returning(ADDRESS, ADDRESS))
    val bitmapStride = bind("FPDFBitmap_GetStride", returning(JAVA_INT, ADDRESS))
    val bitmapDestroy = bind("FPDFBitmap_Destroy", void(ADDRESS))
    val renderPageBitmap = bind(
        "FPDF_RenderPageBitmap",
        void(ADDRESS, ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT)
    )

    val formInit = bind("FPDFDOC_InitFormFillEnvironment", returning(ADDRESS, ADDRESS, ADDRESS))
    val formExit = bind("FPDFDOC_ExitFormFillEnvironment", void(ADDRESS))
    val formAfterLoadPage = bind("FORM_OnAfterLoadPage", void(ADDRESS, ADDRESS))
    val formBeforeClosePage = bind("FORM_OnBeforeClosePage", void(ADDRESS, ADDRESS))
    val formDraw = bind(
        "FPDF_FFLDraw",
        void(ADDRESS, ADDRESS, ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT)
    )

    val textLoadPage = bind("FPDFText_LoadPage", returning(ADDRESS, ADDRESS))
    val textCountChars = bind("FPDFText_CountChars", returning(JAVA_INT, ADDRESS))
    val textGetText = bind("FPDFText_GetText", returning(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS))
    val textClosePage = bind("FPDFText_ClosePage", void(ADDRESS))

    val linkEnumerate = bind("FPDFLink_Enumerate", returning(JAVA_INT, ADDRESS, ADDRESS, ADDRESS))
    val bookmarkFirstChild = bind("FPDFBookmark_GetFirstChild", returning(ADDRESS, ADDRESS, ADDRESS))
    val bookmarkNextSibling = bind("FPDFBookmark_GetNextSibling", returning(ADDRESS, ADDRESS, ADDRESS))

    /**
     * `FPDF_ANNOT`: draw annotations' appearance streams, as a reader shows them. Form widgets are
     * not among them: `FPDF_FFLDraw` draws those, over a form-fill environment — without it a
     * signature card or a filled field is missing (measured, 2026-12-10).
     */
    val renderFlags = 0x01

    init {
        initLibrary.invokeWithArguments()
    }

    fun call(handle: MethodHandle, vararg arguments: Any?): Any? = handle.invokeWithArguments(*arguments)

    fun pointer(handle: MethodHandle, vararg arguments: Any?): MemorySegment =
        handle.invokeWithArguments(*arguments) as MemorySegment

    fun int(handle: MethodHandle, vararg arguments: Any?): Int = handle.invokeWithArguments(*arguments) as Int
}
