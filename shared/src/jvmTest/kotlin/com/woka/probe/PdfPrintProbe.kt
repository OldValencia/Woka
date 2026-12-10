package com.woka.probe

import org.apache.pdfbox.Loader
import org.apache.pdfbox.printing.PDFPageable
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.image.BufferedImage
import java.awt.print.PageFormat
import java.awt.print.Printable
import java.awt.print.PrinterJob
import java.io.File
import java.lang.foreign.ValueLayout.JAVA_INT
import java.nio.file.Path
import javax.print.PrintServiceLookup
import javax.print.attribute.HashPrintRequestAttributeSet
import javax.print.attribute.standard.Destination
import javax.print.attribute.standard.PageRanges
import kotlin.test.Test

/**
 * How a PDF reaches a printer on Windows (R111-003, printing path), three ways, each printed to
 * "Microsoft Print to PDF" so the spool ends as a file whose size and pages can be read:
 * - `gdi` — PDFium draws into the printer's DC (`FPDF_RenderPage`), as Chrome prints;
 * - `bitmap` — Java's `PrinterJob` draws PDFium's page rendered at [BITMAP_DPI];
 * - `pdfbox` — Java's `PrinterJob` over PDFBox's own `PDFPageable` (Java2D, vector).
 *
 * - `WOKA_PDFIUM_DLL` — the library; without it the probe does nothing.
 * - `WOKA_PRINT_DOCS` — documents, `;`-separated; labelled `p01`… in the output.
 * - `WOKA_PRINT_PAGES` — pages per document, 20 by default.
 * - `WOKA_PDF_OUT` — where the printed files and `print-probe.tsv` go.
 */
class PdfPrintProbe {

    @Test
    fun report() {
        val dll = System.getenv("WOKA_PDFIUM_DLL") ?: return
        // GDI and "Microsoft Print to PDF" exist on Windows only; macOS (CUPS) is a probe of its own.
        if (!System.getProperty("os.name").lowercase().startsWith("windows")) return
        val out = File(System.getenv("WOKA_PDF_OUT") ?: error("WOKA_PDF_OUT is required")).apply { mkdirs() }
        val pages = System.getenv("WOKA_PRINT_PAGES")?.toInt() ?: 20
        val docs = System.getenv("WOKA_PRINT_DOCS").orEmpty().split(';').filter { it.isNotBlank() }.map(::File)
        val pdfium = PdfiumProbeBinding(Path.of(dll))
        val gdi = PdfiumGdiPrint(Path.of(dll), pdfium)
        val lines = mutableListOf("doc\tpath\tms\tbytes\tprinted pages\tfailure")
        docs.forEachIndexed { index, doc ->
            val label = "p%02d".format(index + 1)
            lines += measure(label, "gdi", out) { gdi.print(doc, PRINTER, it, pages) }
            lines += measure(label, "bitmap", out) { printBitmaps(pdfium, doc, it, pages) }
            lines += measure(label, "pdfbox", out) { printPdfBox(doc, it, pages) }
        }
        File(out, "print-probe.tsv").writeText(lines.joinToString("\n"))
        File(out, "print-labels.txt").writeText(docs.mapIndexed { i, d -> "p%02d\t${d.name}".format(i + 1) }.joinToString("\n"))
    }

    private fun measure(label: String, path: String, out: File, print: (File) -> Unit): String {
        val target = File(out, "$label-$path.pdf").apply { delete() }
        val (failure, ms) = timed { runCatching { print(target) }.exceptionOrNull() }
        val printed = runCatching { Loader.loadPDF(target).use { it.numberOfPages } }.getOrNull()
        return "$label\t$path\t$ms\t${target.length()}\t$printed\t${failure?.message ?: ""}"
    }

    private fun job(): PrinterJob = PrinterJob.getPrinterJob().apply {
        printService = PrintServiceLookup.lookupPrintServices(null, null).first { it.name == PRINTER }
    }

    private fun attributes(target: File, pages: Int) = HashPrintRequestAttributeSet().apply {
        add(Destination(target.toURI()))
        add(PageRanges(1, pages))
    }

    private fun printPdfBox(doc: File, target: File, pages: Int) = Loader.loadPDF(doc).use { pdf ->
        val job = job()
        job.setPageable(PDFPageable(pdf))
        job.print(attributes(target, minOf(pages, pdf.numberOfPages)))
    }

    private fun printBitmaps(pdfium: PdfiumProbeBinding, doc: File, target: File, pages: Int) =
        PdfiumProbeDocument(pdfium, doc, null).use { document ->
            val count = minOf(pages, pdfium.int(pdfium.pageCount, document.handle))
            val job = job()
            job.setPrintable(BitmapPages(pdfium, document, count))
            job.print(attributes(target, count))
        }

    private companion object {
        const val PRINTER = "Microsoft Print to PDF"
    }
}

/** Each page rendered by PDFium at [BITMAP_DPI] and drawn into the printable area, fitted. */
private class BitmapPages(
    private val pdfium: PdfiumProbeBinding,
    private val document: PdfiumProbeDocument,
    private val count: Int
) : Printable {

    override fun print(graphics: Graphics, format: PageFormat, index: Int): Int {
        if (index >= count) return Printable.NO_SUCH_PAGE
        val image = render(index)
        val scale = minOf(format.imageableWidth / image.width, format.imageableHeight / image.height)
        val g = graphics as Graphics2D
        g.translate(format.imageableX, format.imageableY)
        g.scale(scale, scale)
        g.drawImage(image, 0, 0, null)
        return Printable.PAGE_EXISTS
    }

    private fun render(index: Int): BufferedImage {
        val page = pdfium.pointer(pdfium.loadPage, document.handle, index)
        try {
            val factor = BITMAP_DPI / 72f
            val width = ((pdfium.call(pdfium.pageWidth, page) as Float) * factor).toInt()
            val height = ((pdfium.call(pdfium.pageHeight, page) as Float) * factor).toInt()
            val bitmap = pdfium.pointer(pdfium.bitmapCreate, width, height, 0)
            try {
                pdfium.call(pdfium.bitmapFillRect, bitmap, 0, 0, width, height, -1)
                pdfium.call(pdfium.renderPageBitmap, bitmap, page, 0, 0, width, height, 0, PRINT_FLAGS)
                pdfium.call(pdfium.formDraw, document.form, bitmap, page, 0, 0, width, height, 0, PRINT_FLAGS)
                val stride = pdfium.int(pdfium.bitmapStride, bitmap)
                val pixels = pdfium.pointer(pdfium.bitmapBuffer, bitmap).reinterpret(stride.toLong() * height)
                val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
                val row = IntArray(width)
                for (y in 0 until height) {
                    for (x in 0 until width) row[x] = pixels.get(JAVA_INT, y.toLong() * stride + x * 4L)
                    image.setRGB(0, y, width, 1, row, 0, width)
                }
                return image
            } finally {
                pdfium.call(pdfium.bitmapDestroy, bitmap)
            }
        } finally {
            pdfium.call(pdfium.closePage, page)
        }
    }

    private companion object {
        const val BITMAP_DPI = 300
        const val PRINT_FLAGS = 0x01 or 0x800
    }
}
