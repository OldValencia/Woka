package com.woka.unit

import com.woka.feature.editor.engine.video.render.RenderAudio
import org.bytedeco.javacv.FFmpegFrameRecorder
import org.bytedeco.javacv.Frame
import java.io.File
import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.ShortBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A render's sound reaches the recorder only in buffers of its own (F5): JavaCV's recorder
 * keeps a pointer to the last buffer it was given and writes the next one into it, so a
 * decoder's direct buffer handed over once was later overwritten after the decoder freed it.
 */
class RenderAudioTest {

    /** A recorder that keeps what it is handed, as it was at the call, instead of encoding it. */
    private class Seen : FFmpegFrameRecorder(File("unused.mp4"), CHANNELS) {
        val arrayBacked = mutableListOf<Boolean>()
        val blocks = mutableListOf<List<Short>>()

        override fun recordSamples(sampleRate: Int, audioChannels: Int, vararg samples: Buffer): Boolean {
            val pcm = samples.first() as ShortBuffer
            arrayBacked += pcm.hasArray()
            blocks += List(pcm.remaining()) { pcm.get(pcm.position() + it) }
            return true
        }
    }

    /** Eight interleaved samples in native memory, as a grabber returns them. */
    private fun decoded(): Frame {
        val pcm = ByteBuffer.allocateDirect(8 * Short.SIZE_BYTES).order(ByteOrder.nativeOrder()).asShortBuffer()
        repeat(8) { pcm.put((it + 1).toShort()) }
        pcm.flip()
        return Frame().apply { samples = arrayOf(pcm) }
    }

    @Test
    fun `a decoded block reaches the recorder as a copy, sample for sample`() {
        val recorder = Seen()
        val audio = RenderAudio(recorder, RATE, CHANNELS)
        audio.record(null, decoded())
        audio.padTo(1_000L)
        audio.record(null, decoded())
        assertTrue(recorder.arrayBacked.all { it }, "a direct buffer reached the recorder")
        assertEquals((1..8).map { it.toShort() }, recorder.blocks[0])
        assertEquals(44 * CHANNELS, recorder.blocks[1].size, "the silence up to 1 ms after four sample frames")
        assertTrue(recorder.blocks[1].all { it == 0.toShort() })
        assertEquals(recorder.blocks[0], recorder.blocks[2])
    }

    private companion object {
        const val RATE = 48_000
        const val CHANNELS = 2
    }
}
