package com.woka.probe

import java.awt.image.BufferedImage
import java.io.File
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_CHAR
import java.lang.foreign.ValueLayout.JAVA_INT
import kotlin.math.floor
import kotlin.math.max

/** PDFium through [PdfiumProbeBinding]; pixel sizes rounded as PDFBox rounds them, so pages compare. */
internal class PdfiumProbeEngine(private val pdfium: PdfiumProbeBinding) : ProbeEngine {

    override val name = "PDFium"

    /** The open document's form environment; the probe measures one document at a time. */
    private var form: MemorySegment = MemorySegment.NULL

    override fun measure(file: File, password: String?, renderPages: Int, through: Boolean): EngineReport {
        val (document, openMs) = try {
            timed { PdfiumProbeDocument(pdfium, file, password) }
        } catch (failure: Exception) {
            return EngineReport(name, failure = failure.message)
        }
        return document.use {
            form = it.form
            measureOpen(it.handle, openMs, renderPages, through)
        }
    }

    private fun measureOpen(doc: MemorySegment, openMs: Long, renderPages: Int, through: Boolean): EngineReport {
        val count = pdfium.int(pdfium.pageCount, doc)
        val rendered = minOf(renderPages, count)
        val times = mutableListOf<Long>()
        var first: BufferedImage? = null
        var last: BufferedImage? = null
        for (index in 0 until rendered) {
            val keep = index == 0 || index == rendered - 1
            val (image, ms) = timed { render(doc, index, keep) { _, _ -> RENDER_SCALE } }
            times += ms
            if (index == 0) first = image
            if (index == rendered - 1) last = image
        }
        val (_, thumbMs) = timed { render(doc, 0, keep = false, scale = ::thumbScale) }
        val (text, textMs) = timed { (0 until rendered).joinToString("\n") { pageText(doc, it) } }
        return EngineReport(
            engine = name,
            openMs = openMs,
            pages = count,
            renderMs = times,
            thumbMs = thumbMs,
            textMs = textMs,
            text = text,
            links = (0 until count).sumOf { links(doc, it) },
            outline = outline(doc, MemorySegment.NULL),
            firstPage = first,
            lastPage = last,
            throughMs = if (through) thumbnailsThrough(doc, count) else null
        )
    }

    /** Every page as a strip thumbnail — the page strip's cost on a long document. */
    private fun thumbnailsThrough(doc: MemorySegment, count: Int): Long = timed {
        for (index in 0 until count) render(doc, index, keep = false, scale = ::thumbScale)
    }.second

    /** Renders on white, as a reader shows a page; converts to an image only when [keep]. */
    private fun render(doc: MemorySegment, index: Int, keep: Boolean, scale: (Float, Float) -> Float): BufferedImage? =
        onPage(doc, index) { page ->
            val widthPt = pdfium.call(pdfium.pageWidth, page) as Float
            val heightPt = pdfium.call(pdfium.pageHeight, page) as Float
            val factor = scale(widthPt, heightPt)
            val width = max(floor(widthPt * factor).toInt(), 1)
            val height = max(floor(heightPt * factor).toInt(), 1)
            val bitmap = pdfium.pointer(pdfium.bitmapCreate, width, height, 1)
            try {
                pdfium.call(pdfium.bitmapFillRect, bitmap, 0, 0, width, height, -1)
                pdfium.call(pdfium.renderPageBitmap, bitmap, page, 0, 0, width, height, 0, pdfium.renderFlags)
                pdfium.call(pdfium.formDraw, form, bitmap, page, 0, 0, width, height, 0, pdfium.renderFlags)
                if (keep) toImage(bitmap, width, height) else null
            } finally {
                pdfium.call(pdfium.bitmapDestroy, bitmap)
            }
        }

    /** BGRA bytes on a little-endian machine read as ARGB ints. */
    private fun toImage(bitmap: MemorySegment, width: Int, height: Int): BufferedImage {
        val stride = pdfium.int(pdfium.bitmapStride, bitmap)
        val pixels = pdfium.pointer(pdfium.bitmapBuffer, bitmap).reinterpret(stride.toLong() * height)
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val row = IntArray(width)
        for (y in 0 until height) {
            for (x in 0 until width) row[x] = pixels.get(JAVA_INT, y.toLong() * stride + x * 4L)
            image.setRGB(0, y, width, 1, row, 0, width)
        }
        return image
    }

    private fun pageText(doc: MemorySegment, index: Int): String = onPage(doc, index) { page ->
        val textPage = pdfium.pointer(pdfium.textLoadPage, page)
        try {
            val chars = pdfium.int(pdfium.textCountChars, textPage)
            Arena.ofConfined().use { arena ->
                val buffer = arena.allocate((chars + 1) * 2L)
                val written = pdfium.int(pdfium.textGetText, textPage, 0, chars, buffer)
                String(buffer.asSlice(0, max(written - 1, 0) * 2L).toArray(JAVA_CHAR))
            }
        } finally {
            pdfium.call(pdfium.textClosePage, textPage)
        }
    }

    private fun links(doc: MemorySegment, index: Int): Int = onPage(doc, index) { page ->
        Arena.ofConfined().use { arena ->
            val position = arena.allocate(JAVA_INT)
            val link = arena.allocate(ADDRESS)
            var found = 0
            while (pdfium.int(pdfium.linkEnumerate, page, position, link) != 0) found++
            found
        }
    }

    private fun outline(doc: MemorySegment, parent: MemorySegment): Int {
        var count = 0
        var child = pdfium.pointer(pdfium.bookmarkFirstChild, doc, parent)
        while (child != MemorySegment.NULL) {
            count += 1 + outline(doc, child)
            child = pdfium.pointer(pdfium.bookmarkNextSibling, doc, child)
        }
        return count
    }

    private fun <T> onPage(doc: MemorySegment, index: Int, block: (MemorySegment) -> T): T {
        val page = pdfium.pointer(pdfium.loadPage, doc, index)
        pdfium.call(pdfium.formAfterLoadPage, page, form)
        try {
            return block(page)
        } finally {
            pdfium.call(pdfium.formBeforeClosePage, page, form)
            pdfium.call(pdfium.closePage, page)
        }
    }
}
