package com.woka.integration

import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_RGBA
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_YUV420P
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.bytedeco.javacv.FFmpegFrameRecorder
import org.bytedeco.javacv.Frame
import java.io.File
import java.nio.ByteBuffer
import java.util.zip.CRC32

internal fun writeGifTestVideo(file: File, turns: Double = 0.0, pq: Boolean = false, container: String = "mp4") {
    val recorder = FFmpegFrameRecorder(file, 96, 54, 0).apply {
        format = container
        videoCodecName = "libopenh264"
        pixelFormat = AV_PIX_FMT_YUV420P
        frameRate = 10.0
        gopSize = 8
        videoBitrate = 200_000
        setDisplayRotation(turns)
        if (pq) {
            setVideoOption("color_trc", "smpte2084")
            setVideoOption("color_primaries", "bt2020")
        }
    }
    try {
        recorder.start()
        Frame(96, 54, Frame.DEPTH_UBYTE, 4).use { frame ->
            val buffer = frame.image[0] as ByteBuffer
            repeat(20) { index ->
                buffer.rewind()
                repeat(frame.imageHeight) {
                    repeat(frame.imageStride / 4) {
                        buffer.put((24 + index * 9).toByte())
                        buffer.put(100.toByte())
                        buffer.put(40.toByte())
                        buffer.put(255.toByte())
                    }
                }
                buffer.rewind()
                recorder.record(frame, AV_PIX_FMT_RGBA)
            }
        }
        recorder.stop()
    } finally {
        recorder.release()
    }
}

internal data class ReadGif(val hasAudio: Boolean, val frames: List<ReadGifFrame>)
internal data class ReadGifFrame(val atUs: Long, val cornerRed: Int, val markedRed: Int, val crc: Long)

internal fun readGifFrames(file: File): ReadGif {
    val grabber = FFmpegFrameGrabber(file).apply {
        format = "gif"
        pixelFormat = AV_PIX_FMT_RGBA
        setOption("ignore_loop", "1")
    }
    try {
        grabber.start()
        val frames = generateSequence { grabber.grabImage() }.map { frame ->
            val pixels = frame.image[0] as ByteBuffer
            val crc = CRC32()
            for (y in 0 until frame.imageHeight) {
                for (x in 0 until frame.imageWidth * 4) crc.update(pixels.get(y * frame.imageStride + x).toInt())
            }
            val marked = pixels.get(17.coerceAtMost(frame.imageHeight - 1) * frame.imageStride +
                20.coerceAtMost(frame.imageWidth - 1) * 4).toInt() and 255
            ReadGifFrame(frame.timestamp, pixels.get(0).toInt() and 255, marked, crc.value)
        }.toList()
        return ReadGif(grabber.hasAudio(), frames)
    } finally {
        try {
            grabber.stop()
        } finally {
            grabber.release()
        }
    }
}

/** Whether [file] carries a global colour table, and how many of its images bring their own. */
internal data class GifColourTables(val global: Boolean, val localTables: Int, val images: Int)

internal fun gifColourTables(file: File): GifColourTables {
    val bytes = file.readBytes()
    val tableSize = { packed: Int -> if (packed and 0x80 != 0) 3 shl ((packed and 7) + 1) else 0 }
    var at = 13 + tableSize(bytes[10].toInt() and 255)
    var locals = 0
    var images = 0
    val skipBlocks = {
        while (bytes[at].toInt() != 0) at += (bytes[at].toInt() and 255) + 1
        at++
    }
    while (at < bytes.size && bytes[at].toInt() != 0x3B) {
        when (bytes[at].toInt() and 255) {
            0x21 -> {
                at += 2
                skipBlocks()
            }
            0x2C -> {
                val packed = bytes[at + 9].toInt() and 255
                images++
                if (packed and 0x80 != 0) locals++
                at += 10 + tableSize(packed) + 1
                skipBlocks()
            }
            else -> error("unexpected GIF block ${bytes[at]} at $at")
        }
    }
    return GifColourTables(bytes[10].toInt() and 0x80 != 0, locals, images)
}
