package com.woka.probe

import java.io.File
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemoryLayout.PathElement
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.invoke.MethodHandle
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.Test

/**
 * Why PDFium answered a locked document with error 0, not `FPDF_ERR_PASSWORD` (R111-003, d05).
 *
 * The suspicion: on Windows `FPDF_GetLastError` returns the thread's Win32 last error, which PDFium
 * sets with `SetLastError` — and the JVM's own work between two downcalls overwrites it. FFM's
 * `captureCallState("GetLastError")` reads it the moment the load returns. Each case prints both
 * values side by side; a difference confirms it.
 *
 * Off Windows there is no OS last error to capture: PDFium keeps the code in its own global, so only
 * `FPDF_GetLastError` is read and the captured column shows "—".
 *
 * - `WOKA_PDFIUM_DLL` — the library; without it the probe does nothing.
 * - `WOKA_PDF_LOCKED` — an encrypted document of the author's (optional).
 * - `WOKA_PDF_PASSWORD` — its password, typed by the author into their own shell; never printed.
 * - `WOKA_PDF_OUT` — the folder the report is written to.
 */
class PdfPasswordProbe {

    @Test
    fun report() {
        val dll = System.getenv("WOKA_PDFIUM_DLL") ?: return
        val out = File(System.getenv("WOKA_PDF_OUT") ?: error("WOKA_PDF_OUT is required")).apply { mkdirs() }
        PdfiumProbeBinding(Path.of(dll))
        val pdfium = LoadErrors(Path.of(dll))
        val fixture = PdfProbeFixtures.generate(createTempDirectory("woka-pdf-pw").toFile())[1].file
        val lines = mutableListOf("case\topened\tcaptured\tFPDF_GetLastError")
        lines += pdfium.row("fixture, no password", fixture, null)
        lines += pdfium.row("fixture, wrong password", fixture, "0")
        lines += pdfium.row("fixture, its password", fixture, FIXTURE_PASSWORD)
        System.getenv("WOKA_PDF_LOCKED")?.let { locked ->
            lines += pdfium.row("d05, no password", File(locked), null)
            lines += pdfium.row("d05, wrong password", File(locked), "0")
            System.getenv("WOKA_PDF_PASSWORD")?.let { lines += pdfium.row("d05, its password", File(locked), it) }
        }
        File(out, "password-probe.tsv").writeText(lines.joinToString("\n"))
    }
}

/**
 * `FPDF_LoadDocument` bound twice over: with the Win32 last error captured, and the plain getter.
 * `captureCallState("GetLastError")` exists on Windows only; elsewhere the load is bound plain.
 */
private class LoadErrors(dll: Path) {

    private val windows = System.getProperty("os.name").lowercase().startsWith("windows")
    private val linker = Linker.nativeLinker()
    private val lookup = SymbolLookup.libraryLookup(dll, Arena.global())
    private val stateLayout = Linker.Option.captureStateLayout()
    private val load: MethodHandle = linker.downcallHandle(
        lookup.find("FPDF_LoadDocument").orElseThrow(),
        FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS),
        *captureOptions()
    )

    private fun captureOptions(): Array<Linker.Option> =
        if (windows) arrayOf(Linker.Option.captureCallState("GetLastError")) else emptyArray()

    private val lastError: MethodHandle = linker.downcallHandle(
        lookup.find("FPDF_GetLastError").orElseThrow(),
        FunctionDescriptor.of(JAVA_INT)
    )
    private val close: MethodHandle = linker.downcallHandle(
        lookup.find("FPDF_CloseDocument").orElseThrow(),
        FunctionDescriptor.ofVoid(ADDRESS)
    )

    fun row(label: String, file: File, password: String?): String = Arena.ofConfined().use { arena ->
        val state = arena.allocate(stateLayout)
        val path = arena.allocateFrom(file.absolutePath)
        val secret = password?.let { arena.allocateFrom(it) } ?: MemorySegment.NULL
        val arguments = if (windows) listOf(state, path, secret) else listOf(path, secret)
        val document = load.invokeWithArguments(arguments) as MemorySegment
        val captured = if (windows) {
            state.get(JAVA_INT, stateLayout.byteOffset(PathElement.groupElement("GetLastError"))).toString()
        } else {
            "—"
        }
        val later = lastError.invokeWithArguments() as Int
        val opened = document != MemorySegment.NULL
        if (opened) close.invokeWithArguments(document)
        "$label\t$opened\t$captured\t$later"
    }
}
