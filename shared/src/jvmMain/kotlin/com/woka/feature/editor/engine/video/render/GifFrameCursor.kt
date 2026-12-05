package com.woka.feature.editor.engine.video.render

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import com.woka.feature.viewer.video.engine.decode.FreshFrameGrabber
import com.woka.feature.viewer.video.engine.probe.scenePeak
import com.woka.feature.viewer.video.engine.sync.originUs
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_RGBA
import org.bytedeco.javacv.Frame
import org.bytedeco.javacv.FrameGrabber
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import java.io.File
import java.nio.ByteBuffer

internal fun gifVideoGrabber(file: File, stream: Int? = null) = FreshFrameGrabber(file).apply {
    stream?.let { videoStream = it }
    audioStream = Int.MAX_VALUE
    pixelFormat = AV_PIX_FMT_RGBA
}

internal fun FreshFrameGrabber.closeGifDecoder() {
    try {
        stop()
    } finally {
        release()
    }
}

/** Keeps one owned picture and the decoder's next picture. */
internal class GifFrameCursor(
    private val grabber: FreshFrameGrabber,
    private val checkActive: () -> Unit
) : AutoCloseable {
    private var pending: Frame? = null
    private var heldBytes = ByteArray(0)
    private var heldInfo: ImageInfo? = null
    private var heldStride = 0
    private var bitmap: Bitmap? = null
    private var bitmapStale = true
    private var hasHeldPicture = false
    private var span = -1
    private var previousTarget = Long.MIN_VALUE

    var scenePeak: Float? = null
        private set

    fun picture(clipIndex: Int, sourceMs: Long): ImageBitmap {
        val targetUs = sourceMs * 1000L
        if (clipIndex != span || targetUs < previousTarget) {
            span = clipIndex
            beginSpan(targetUs)
        }
        previousTarget = targetUs
        while (true) {
            val next = pending ?: break
            if (atUs(next) > targetUs && hasHeldPicture) break
            retain(next)
            pending = decode()
            if (atUsOfHeld > targetUs) break
        }
        check(hasHeldPicture) { "No video frame at ${sourceMs} ms." }
        if (bitmapStale) {
            bitmap?.close()
            val next = Bitmap()
            bitmap = next
            check(next.installPixels(checkNotNull(heldInfo), heldBytes, heldStride)) { "The video frame could not be drawn." }
            next.setImmutable()
            bitmapStale = false
        }
        return checkNotNull(bitmap).asComposeImageBitmap()
    }

    private var atUsOfHeld = Long.MIN_VALUE

    private fun beginSpan(targetUs: Long) {
        hasHeldPicture = false
        checkActive()
        // JavaCV's seek accepts time relative to the container. Leave room for the
        // preceding presentation frame, then walk to the sample on the decoded clock.
        val seekUs = (targetUs - 500_000L).coerceAtLeast(0)
        val sought = try {
            grabber.setTimestamp(seekUs)
            true
        } catch (_: FrameGrabber.Exception) {
            false
        }
        pending = if (sought) decode() else null
        if (pending == null || atUs(checkNotNull(pending)) > targetUs) {
            checkActive()
            grabber.restart()
            pending = decode()
        }
    }

    private fun atUs(frame: Frame): Long = frame.timestamp - grabber.formatContext.originUs

    private fun decode(): Frame? {
        checkActive()
        return grabber.grabImage()
    }

    private fun retain(frame: Frame) {
        val byteCount = frame.imageStride * frame.imageHeight
        if (heldBytes.size != byteCount) heldBytes = ByteArray(byteCount)
        if (heldInfo?.width != frame.imageWidth || heldInfo?.height != frame.imageHeight) {
            heldInfo = ImageInfo(frame.imageWidth, frame.imageHeight, ColorType.RGBA_8888, ColorAlphaType.OPAQUE)
        }
        heldStride = frame.imageStride
        val input = (frame.image[0] as ByteBuffer).duplicate()
        input.position(0)
        input.limit(byteCount)
        input.get(heldBytes)
        scenePeak = grabber.lastPicture?.scenePeak()
        atUsOfHeld = atUs(frame)
        hasHeldPicture = true
        bitmapStale = true
    }

    override fun close() {
        bitmap?.close()
    }
}
