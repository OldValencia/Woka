package com.woka.integration

import com.woka.core.data.MediaKind
import com.woka.core.data.RAW_IMAGE_EXTENSIONS
import com.woka.core.data.needsWokaCover
import com.woka.core.data.mediaKind
import com.woka.feature.viewer.image.FfmpegStillDecoder
import com.woka.feature.viewer.image.GifStillDecoder
import com.woka.feature.viewer.image.IllustratorStillDecoder
import com.woka.feature.viewer.image.ImageIoStillDecoder
import com.woka.feature.viewer.image.JxlStillDecoder
import com.woka.feature.viewer.image.JxrStillDecoder
import com.woka.feature.viewer.image.PaintStillDecoder
import com.woka.feature.viewer.image.PdfStillDecoder
import com.woka.feature.viewer.image.RadianceStillDecoder
import com.woka.feature.viewer.image.RawStillDecoder
import com.woka.feature.viewer.image.SkiaFrameDecoder
import com.woka.feature.viewer.image.SvgStillDecoder
import com.woka.feature.viewer.image.StillDecoder
import com.woka.feature.viewer.image.stillDecoderFor
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Routing is by name only — nothing here opens a file. */
private fun named(name: String) = File("routing-fixture", name)

/**
 * Which library reads which format.
 *
 * `MediaKind` decides what the app lists and `StillDecoders` decides what reads
 * it, and the two can silently disagree: an extension added to one and forgotten
 * in the other falls through to skia, which answers `Unsupported format` and
 * looks like a corrupt file. This is the test that stops that.
 */
class StillDecoderRoutingTest {

    private val expected: Map<String, StillDecoder> = mapOf(
        "heic" to FfmpegStillDecoder,
        "heif" to FfmpegStillDecoder,
        "avif" to FfmpegStillDecoder,
        "tif" to ImageIoStillDecoder,
        "tiff" to ImageIoStillDecoder,
        "jpg" to SkiaFrameDecoder,
        "jpeg" to SkiaFrameDecoder,
        "png" to SkiaFrameDecoder,
        "bmp" to SkiaFrameDecoder,
        "gif" to GifStillDecoder,
        "webp" to SkiaFrameDecoder,
        "svg" to SvgStillDecoder,
        "tga" to FfmpegStillDecoder,
        "qoi" to FfmpegStillDecoder,
        "jp2" to FfmpegStillDecoder,
        "pcx" to FfmpegStillDecoder,
        "ppm" to FfmpegStillDecoder,
        "psd" to FfmpegStillDecoder,
        "psdt" to FfmpegStillDecoder,
        "pdd" to FfmpegStillDecoder,
        "jfif" to SkiaFrameDecoder,
        "jpe" to SkiaFrameDecoder,
        "dib" to SkiaFrameDecoder,
        "rle" to SkiaFrameDecoder,
        "hif" to FfmpegStillDecoder,
        "pgm" to FfmpegStillDecoder,
        "pbm" to FfmpegStillDecoder,
        "exr" to FfmpegStillDecoder,
        "dds" to FfmpegStillDecoder,
        "xbm" to FfmpegStillDecoder,
        "xpm" to FfmpegStillDecoder,
        "pnm" to FfmpegStillDecoder,
        "psb" to ImageIoStillDecoder,
        "ico" to ImageIoStillDecoder,
        "cur" to ImageIoStillDecoder,
        "paint" to PaintStillDecoder,
        "hdr" to RadianceStillDecoder,
        "ai" to IllustratorStillDecoder,
        "pdf" to PdfStillDecoder,
        "jxl" to JxlStillDecoder,
        "jxr" to JxrStillDecoder,
        "wdp" to JxrStillDecoder
    ) + RAW_IMAGE_EXTENSIONS.associateWith { RawStillDecoder }

    @Test
    fun `each extension reaches the decoder that can read it`() {
        expected.forEach { (extension, decoder) ->
            assertSame(decoder, stillDecoderFor(named("photo.$extension")), extension)
        }
    }

    @Test
    fun `every routed extension is one the app actually lists`() {
        expected.keys.forEach { extension ->
            // A PDF is a document whose pages travel the still path (R111-119).
            val kinds = setOf(MediaKind.Image, MediaKind.Document)
            assertTrue(named("photo.$extension").mediaKind() in kinds, extension)
        }
    }

    @Test
    fun `the extension is matched case-insensitively`() {
        assertSame(FfmpegStillDecoder, stillDecoderFor(named("PHOTO.HEIC")))
        assertSame(ImageIoStillDecoder, stillDecoderFor(named("Scan.TIFF")))
    }

    /**
     * Animated `.webp` is skia's alone. FFmpeg opens the container and grabs
     * `0 frames, 0×0` from an animated one — measured on both the 6.1.1 and
     * 8.0.1 builds — so routing it there on the strength of the static case
     * would trade eight frames for none.
     */
    @Test
    fun `webp is not routed to FFmpeg despite FFmpeg opening a static one`() {
        assertSame(SkiaFrameDecoder, stillDecoderFor(named("anim.webp")))
    }

    /**
     * The formats only Woka's decoders can open are exactly the ones the grid
     * has to draw for itself. If the two lists drift, a tile goes grey again.
     */
    @Test
    fun `the formats only Woka can open are the ones the grid draws itself`() {
        // A GIF left skia for the viewer's memory, not because skia cannot read it (R110-005):
        // the grid still draws its cover as it always did.
        val wokaOnly = expected.filterValues { it != SkiaFrameDecoder && it != GifStillDecoder }.keys
        wokaOnly.forEach { extension ->
            assertTrue(named("photo.$extension").needsWokaCover, extension)
        }
    }
}
