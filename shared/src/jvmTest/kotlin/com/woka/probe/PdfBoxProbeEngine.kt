package com.woka.probe

import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import org.apache.pdfbox.rendering.ImageType
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import java.awt.image.BufferedImage
import java.io.File

/** PDFBox 3, as Woka already bundles it for `.ai` (`IllustratorStillDecoder`). */
internal object PdfBoxProbeEngine : ProbeEngine {

    override val name = "PDFBox"

    override fun measure(file: File, password: String?, renderPages: Int, through: Boolean): EngineReport {
        val (document, openMs) = try {
            timed { Loader.loadPDF(file, password ?: "") }
        } catch (failure: Exception) {
            return EngineReport(name, failure = failure.javaClass.simpleName + ": " + failure.message)
        }
        return document.use { measureOpen(it, openMs, renderPages, through) }
    }

    private fun measureOpen(document: PDDocument, openMs: Long, renderPages: Int, through: Boolean): EngineReport {
        val renderer = PDFRenderer(document)
        val count = document.numberOfPages
        val rendered = minOf(renderPages, count)
        val times = mutableListOf<Long>()
        var first: BufferedImage? = null
        var last: BufferedImage? = null
        for (index in 0 until rendered) {
            val (image, ms) = timed { renderer.renderImage(index, RENDER_SCALE, ImageType.ARGB) }
            times += ms
            if (index == 0) first = image
            if (index == rendered - 1) last = image
        }
        val box = document.getPage(0).cropBox
        val (_, thumbMs) = timed { renderer.renderImage(0, thumbScale(box.width, box.height), ImageType.ARGB) }
        val (text, textMs) = timed {
            PDFTextStripper().apply {
                startPage = 1
                endPage = rendered
            }.getText(document)
        }
        return EngineReport(
            engine = name,
            openMs = openMs,
            pages = count,
            renderMs = times,
            thumbMs = thumbMs,
            textMs = textMs,
            text = text,
            links = document.pages.sumOf { page -> page.annotations.count { it is PDAnnotationLink } },
            outline = document.documentCatalog.documentOutline?.let(::countOutline) ?: 0,
            firstPage = first,
            lastPage = last,
            throughMs = if (through) thumbnailsThrough(document, renderer) else null
        )
    }

    /** Every page as a strip thumbnail — the page strip's cost on a long document. */
    private fun thumbnailsThrough(document: PDDocument, renderer: PDFRenderer): Long = timed {
        for (index in 0 until document.numberOfPages) {
            val box = document.getPage(index).cropBox
            renderer.renderImage(index, thumbScale(box.width, box.height), ImageType.ARGB)
        }
    }.second

    private fun countOutline(node: PDOutlineNode): Int =
        node.children().sumOf { 1 + countOutline(it) }
}
