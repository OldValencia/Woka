package com.woka.core.utils

import androidx.compose.ui.graphics.ImageBitmap
import com.woka.core.data.MediaItem
import com.woka.core.data.MediaKind
import com.woka.core.data.mediaKind
import com.woka.feature.viewer.image.PdfStillDecoder
import com.woka.feature.viewer.shell.MediaThumbnails
import java.io.File

/** A PDF that needs a password shows no page in the grid, before or after it is opened (R111-127). */
private suspend fun File.isProtectedPdf(): Boolean =
    mediaKind() == MediaKind.Document && PdfStillDecoder.isProtected(this)

actual suspend fun loadStillCover(file: File): ImageBitmap? =
    if (file.isProtectedPdf()) null else MediaThumbnails.loadPreview(MediaItem.Image(file))

actual suspend fun countFrames(file: File): Int =
    if (file.isProtectedPdf()) 1 else MediaThumbnails.frameSet(MediaItem.Image(file)).frames.size.coerceAtLeast(1)
