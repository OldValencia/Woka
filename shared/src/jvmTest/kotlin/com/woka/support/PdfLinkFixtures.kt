package com.woka.support

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageXYZDestination
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import java.io.File

/** Where [PdfLinkFixtures.links]' link to page 3 takes the reader: this height, in PDF points, up. */
const val LINK_TARGET_TOP = 700

/** The URI of [PdfLinkFixtures.links]' second link. */
const val LINK_URI = "https://example.com/woka"

/** The URI of its third link, one Woka does not open. */
const val FILE_URI = "file:///C:/Windows/System32/calc.exe"

/**
 * A document with links (R111-130), written by PDFBox into [folder]: three A4 pages; page 1 says
 * "See page 3" in 24 pt Helvetica from (60, 242) pt, y down, under a link to page 3 at
 * [LINK_TARGET_TOP], "example.com" from (60, 342) pt under a link to [LINK_URI], and "calc" from
 * (60, 442) pt under a link to [FILE_URI].
 */
class PdfLinkFixtures(private val folder: File) {

    val links: File by lazy { writeLinks("links.pdf") }

    /**
     * Three A4 pages with an outline (R111-131): "Summary" → page 1, "Details" → page 3, and under it
     * "Costs" → page 3 at 500 pt up.
     */
    val outlined: File by lazy { writeOutlined("outlined.pdf") }

    private fun writeOutlined(name: String): File {
        val target = File(folder, name)
        PDDocument().use { document ->
            val pages = List(3) { PDPage(PDRectangle.A4).also(document::addPage) }
            val outline = PDDocumentOutline()
            val details = entry("Details", at(pages[2], 800))
            outline.addLast(entry("Summary", PDPageFitDestination().apply { page = pages[0] }))
            outline.addLast(details)
            details.addLast(entry("Costs", at(pages[2], 500)))
            document.documentCatalog.documentOutline = outline
            document.save(target)
        }
        return target
    }

    /** [page] with [top], in PDF points up, at the top. */
    private fun at(page: PDPage, top: Int): PDPageXYZDestination {
        val place = PDPageXYZDestination()
        place.page = page
        place.top = top
        return place
    }

    private fun entry(title: String, place: PDPageDestination): PDOutlineItem {
        val item = PDOutlineItem()
        item.title = title
        item.destination = place
        return item
    }

    private fun writeLinks(name: String): File {
        val target = File(folder, name)
        val font = PDType1Font(Standard14Fonts.FontName.HELVETICA)
        PDDocument().use { document ->
            val pages = List(3) { PDPage(PDRectangle.A4).also(document::addPage) }
            val lines = mapOf(0 to listOf("See page 3" to 600f, "example.com" to 500f, "calc" to 400f), 2 to listOf("Costs" to 700f))
            for ((index, page) in pages.withIndex()) {
                PDPageContentStream(document, page).use { content ->
                    for ((text, y) in lines[index].orEmpty()) {
                        content.beginText()
                        content.setFont(font, 24f)
                        content.newLineAtOffset(60f, y)
                        content.showText(text)
                        content.endText()
                    }
                }
            }
            val toPage3 = PDPageXYZDestination()
            toPage3.page = pages[2]
            toPage3.top = LINK_TARGET_TOP
            val web = PDActionURI()
            web.uri = LINK_URI
            val local = PDActionURI()
            local.uri = FILE_URI
            pages[0].annotations.add(link(PDRectangle(55f, 590f, 145f, 35f)).apply { destination = toPage3 })
            pages[0].annotations.add(link(PDRectangle(55f, 490f, 165f, 35f)).apply { action = web })
            pages[0].annotations.add(link(PDRectangle(55f, 390f, 80f, 35f)).apply { action = local })
            document.save(target)
        }
        return target
    }

    /** A link over [area], drawn without a border. */
    private fun link(area: PDRectangle): PDAnnotationLink {
        val link = PDAnnotationLink()
        link.rectangle = area
        link.borderStyle = PDBorderStyleDictionary().apply { width = 0f }
        return link
    }
}
