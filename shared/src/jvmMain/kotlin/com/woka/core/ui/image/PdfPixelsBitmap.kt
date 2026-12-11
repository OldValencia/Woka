package com.woka.core.ui.image

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import com.woka.core.pdf.PdfPixels
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

/**
 * A drawn PDF region as a bitmap for the UI (R111-122). The worker already writes RGBA8,
 * premultiplied, rows top-down, which is Skia's own layout: the bytes are copied in once, never
 * converted.
 */
fun PdfPixels.toImageBitmap(): ImageBitmap {
    val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
    val bitmap = Bitmap()
    check(bitmap.installPixels(info, rgba, width * 4)) { "The PDF page could not be drawn." }
    bitmap.setImmutable()
    return bitmap.asComposeImageBitmap()
}
