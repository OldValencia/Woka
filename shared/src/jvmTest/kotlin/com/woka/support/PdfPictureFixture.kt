package com.woka.support

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File

/** Where [writePictured] draws its red picture, in points from the A4 page's top-left corner. */
const val PICTURE_LEFT = 100f
const val PICTURE_TOP = 300f
const val PICTURE_WIDTH = 200f
const val PICTURE_HEIGHT = 100f

/**
 * One A4 page of black text on white paper with a red raster image of 200 × 100 pt below it, for
 * night reading (R111-132): the paper darkens, the picture stays red.
 */
fun writePictured(folder: File): File {
    val target = File(folder, "pictured.pdf")
    val red = BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB)
    val paint = red.createGraphics()
    paint.color = Color.RED
    paint.fillRect(0, 0, red.width, red.height)
    paint.dispose()
    PDDocument().use { document ->
        val page = PDPage(PDRectangle.A4)
        document.addPage(page)
        val image = LosslessFactory.createFromImage(document, red)
        PDPageContentStream(document, page).use { content ->
            content.beginText()
            content.setFont(PDType1Font(Standard14Fonts.FontName.HELVETICA), 24f)
            content.newLineAtOffset(60f, 760f)
            content.showText("Revenue grew this quarter")
            content.endText()
            val bottom = PDRectangle.A4.height - PICTURE_TOP - PICTURE_HEIGHT
            content.drawImage(image, PICTURE_LEFT, bottom, PICTURE_WIDTH, PICTURE_HEIGHT)
        }
        document.save(target)
    }
    return target
}
