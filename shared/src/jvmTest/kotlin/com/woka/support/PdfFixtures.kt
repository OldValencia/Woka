package com.woka.support

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.encryption.AccessPermission
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import java.io.File

/** How many pages [PdfFixtures.long] has. */
const val LONG_PAGES = 40

/** The password that opens [PdfFixtures.locked]. */
const val PDF_FIXTURE_PASSWORD = "woka"

/**
 * Documents for the PDF engine's tests, written by PDFBox into [folder]: two pages, 200 × 100 pt
 * then 100 × 200 pt, each with its left half filled black, so a render can be checked by two
 * pixels; the same pages behind AES-256; and a file that only claims to be a PDF.
 */
class PdfFixtures(private val folder: File) {

    val plain: File by lazy { write("two-pages.pdf", protect = false) }
    val locked: File by lazy { write("locked.pdf", protect = true) }

    /** Opens without a password; its owner restricted printing, copying text and changes (R111-128). */
    val restricted: File by lazy { write("restricted.pdf", protect = false, restrict = true) }
    val junk: File by lazy { File(folder, "junk.pdf").apply { writeText("not a PDF at all") } }
    val missing: File get() = File(folder, "missing.pdf")

    /** [LONG_PAGES] A4 pages, each with its number printed large: a document to scroll (R111-120). */
    val long: File by lazy { writeLong("forty-pages.pdf") }

    /**
     * Find's pages (R111-103), A4: "revenue" on pages 1 and 3, page 2 only a picture with no text,
     * and two lines on page 3, "Costs fell" over "and revenue rose".
     */
    val words: File by lazy { writeWords("words.pdf") }

    /** One A4 page of 12 pt lines from top to bottom, so any part of it has text (R111-124). */
    val dense: File by lazy { writeDense("dense.pdf") }

    private fun writeDense(name: String): File {
        val target = File(folder, name)
        PDDocument().use { document ->
            val page = PDPage(PDRectangle.A4)
            document.addPage(page)
            PDPageContentStream(document, page).use { content ->
                content.beginText()
                content.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA), 12f)
                content.setLeading(13f)
                content.newLineAtOffset(10f, 830f)
                repeat(63) {
                    content.showText("Woka reads every page one to one, line $it, ".repeat(3))
                    content.newLine()
                }
                content.endText()
            }
            document.save(target)
        }
        return target
    }

    private fun writeWords(name: String): File {
        val target = File(folder, name)
        val font = PDType1Font(Standard14Fonts.FontName.HELVETICA)
        val lines = listOf(listOf("Revenue grew this quarter"), emptyList(), listOf("Costs fell", "and revenue rose"))
        PDDocument().use { document ->
            for (text in lines) {
                val page = PDPage(PDRectangle.A4)
                document.addPage(page)
                PDPageContentStream(document, page).use { content ->
                    if (text.isEmpty()) {
                        content.addRect(100f, 300f, 300f, 300f)
                        content.fill()
                        return@use
                    }
                    content.beginText()
                    content.setFont(font, 24f)
                    content.setLeading(30f)
                    content.newLineAtOffset(60f, 600f)
                    text.forEach {
                        content.showText(it)
                        content.newLine()
                    }
                    content.endText()
                }
            }
            document.save(target)
        }
        return target
    }

    private fun writeLong(name: String): File {
        val target = File(folder, name)
        val font = PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD)
        PDDocument().use { document ->
            repeat(LONG_PAGES) { index ->
                val page = PDPage(PDRectangle.A4)
                document.addPage(page)
                PDPageContentStream(document, page).use { content ->
                    content.beginText()
                    content.setFont(font, 96f)
                    content.newLineAtOffset(200f, 400f)
                    content.showText("${index + 1}")
                    content.endText()
                }
            }
            document.save(target)
        }
        return target
    }

    private fun write(name: String, protect: Boolean, restrict: Boolean = false): File {
        val target = File(folder, name)
        PDDocument().use { document ->
            listOf(PDRectangle(200f, 100f), PDRectangle(100f, 200f)).forEach { size ->
                val page = PDPage(size)
                document.addPage(page)
                PDPageContentStream(document, page).use { content ->
                    content.setNonStrokingColor(0f, 0f, 0f)
                    content.addRect(0f, 0f, size.width / 2, size.height)
                    content.fill()
                }
            }
            if (protect) {
                val policy = StandardProtectionPolicy("owner", PDF_FIXTURE_PASSWORD, AccessPermission())
                policy.encryptionKeyLength = 256
                document.protect(policy)
            }
            if (restrict) {
                val permissions = AccessPermission()
                permissions.setCanPrint(false)
                permissions.setCanExtractContent(false)
                permissions.setCanModify(false)
                val policy = StandardProtectionPolicy("owner", "", permissions)
                policy.encryptionKeyLength = 256
                document.protect(policy)
            }
            document.save(target)
        }
        return target
    }
}
