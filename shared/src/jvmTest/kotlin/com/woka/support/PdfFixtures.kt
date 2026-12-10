package com.woka.support

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.encryption.AccessPermission
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import java.io.File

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
    val junk: File by lazy { File(folder, "junk.pdf").apply { writeText("not a PDF at all") } }
    val missing: File get() = File(folder, "missing.pdf")

    private fun write(name: String, protect: Boolean): File {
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
            document.save(target)
        }
        return target
    }
}
