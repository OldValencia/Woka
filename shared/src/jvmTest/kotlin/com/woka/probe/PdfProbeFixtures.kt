package com.woka.probe

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.encryption.AccessPermission
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import java.io.File

/** A generated document for the probe, with the password that opens it. */
internal data class ProbeFixture(val file: File, val password: String?, val label: String)

internal const val FIXTURE_PASSWORD = "woka"

/**
 * The two cases the author's documents lack (R111-001): pages of different sizes and
 * orientations, and a password needed to open. Helvetica is not embedded, so rendering these is
 * also the first time PDFBox maps a font to the system — the font scan [fontScanMs] measures.
 */
internal object PdfProbeFixtures {

    /** PDFBox's first font lookup: the system-font scan when its cache is empty. */
    var fontScanMs = 0L
        private set

    private val sizes = listOf(
        PDRectangle.A4,
        PDRectangle(PDRectangle.LETTER.height, PDRectangle.LETTER.width),
        PDRectangle.A3,
        PDRectangle(216f, 360f)
    )

    fun generate(folder: File): List<ProbeFixture> {
        folder.mkdirs()
        val (font, scanMs) = timed { PDType1Font(Standard14Fonts.FontName.HELVETICA) }
        fontScanMs = scanMs
        val mixed = File(folder, "fixture-mixed-sizes.pdf")
        val locked = File(folder, "fixture-password.pdf")
        write(mixed, font, protect = false)
        write(locked, font, protect = true)
        return listOf(
            ProbeFixture(mixed, null, "gen: mixed sizes"),
            ProbeFixture(locked, FIXTURE_PASSWORD, "gen: password")
        )
    }

    private fun write(target: File, font: PDType1Font, protect: Boolean) {
        PDDocument().use { document ->
            sizes.forEachIndexed { index, size ->
                val page = PDPage(size)
                document.addPage(page)
                PDPageContentStream(document, page).use { content ->
                    content.addRect(36f, 36f, size.width - 72f, size.height - 72f)
                    content.stroke()
                    content.beginText()
                    content.setFont(font, 18f)
                    content.newLineAtOffset(54f, size.height - 72f)
                    content.showText("Page ${index + 1}: ${size.width.toInt()} x ${size.height.toInt()} pt")
                    content.endText()
                }
            }
            if (protect) {
                val policy = StandardProtectionPolicy("owner", FIXTURE_PASSWORD, AccessPermission())
                policy.encryptionKeyLength = 256
                document.protect(policy)
            }
            document.save(target)
        }
    }
}
