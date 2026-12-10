package com.woka.feature.viewer.pdf

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

/**
 * The worker's pixels — RGBA8, premultiplied, rows packed top-down — as a bitmap the viewer
 * draws. Through `installPixels`, as `AmbientSampler` does, rather than `makeRaster`, which
 * allocates a second bitmap and blits into it. The page is opaque paper, so premultiplied and
 * straight alpha are the same bytes.
 */
internal fun pdfBitmap(rgba: ByteArray, width: Int, height: Int): ImageBitmap {
    check(rgba.size == width * height * 4) { "the worker sent ${rgba.size} bytes for $width × $height" }
    val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
    val bitmap = Bitmap()
    check(bitmap.installPixels(info, rgba, width * 4)) { "a $width × $height page could not be installed" }
    bitmap.setImmutable()
    return bitmap.asComposeImageBitmap()
}
