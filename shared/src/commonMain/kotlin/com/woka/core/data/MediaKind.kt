package com.woka.core.data

import java.io.File

/**
 * What kind of media a file is — the single answer in the app.
 *
 * The sets (`MediaExtensions.kt`) used to be written out six times across four files and disagreed
 * with each other: `.gif`/`.heic` were filtered and counted but never returned by
 * [LocalMediaRepository], and `.bmp` was returned but not counted, so a folder of
 * `.bmp` files read "0 items" and still opened non-empty. Nothing else may declare
 * an extension list.
 */
enum class MediaKind { Image, Video, Audio, Document }

/**
 * Image formats that Woka can only display in read-only mode (composite view),
 * without any editing capabilities.
 */
private val READONLY_IMAGE_EXTENSIONS = setOf("psd", "psdt", "pdd", "psb", "paint", "ai")

/** A read-only image, or any document: no document is editable before R111-104. */
val File.isReadOnlyMedia: Boolean
    get() = extension.lowercase() in READONLY_IMAGE_EXTENSIONS || mediaKind() == MediaKind.Document

fun File.mediaKind(): MediaKind? = when (extension.lowercase()) {
    in IMAGE_EXTENSIONS -> MediaKind.Image
    in VIDEO_EXTENSIONS -> MediaKind.Video
    in AUDIO_EXTENSIONS -> MediaKind.Audio
    in DOCUMENT_EXTENSIONS -> MediaKind.Document
    else -> null
}

val File.isMedia: Boolean
    get() = mediaKind() != null

/**
 * True when a grid tile must be drawn by Woka's own decoders rather than by
 * Coil — see [COIL_BLIND_EXTENSIONS]. Not a question about the viewer, which
 * opens every listed format; ask `stillDecoderFor` about that one.
 */
val File.needsWokaCover: Boolean
    get() = extension.lowercase() in COIL_BLIND_EXTENSIONS

/**
 * Formats that *can* hold more than one picture — a burst, an animation, pages.
 *
 * Deliberately by name and not by opening the file: this decides whether a
 * context menu offers "Export Frames", and a grid would otherwise open every
 * HEIC in the folder to draw one menu. A file that turns out to hold a single
 * picture exports a single PNG, which is the honest answer rather than an error.
 */
private val FRAME_CAPABLE_EXTENSIONS =
    setOf("heic", "heif", "hif", "avif", "gif", "webp", "tif", "tiff", "ico", "cur", "jxl")

val File.mayHoldFrames: Boolean
    get() = extension.lowercase() in FRAME_CAPABLE_EXTENSIONS

/** A file the player plays, as opposed to a picture the viewer shows. */
val MediaItem.isPlayable: Boolean
    get() = this is MediaItem.Video || this is MediaItem.Audio

/** The only place a [MediaItem] learns whether it is an image, a video, audio or a document. */
fun mediaItemOrNull(file: File): MediaItem? = when (file.mediaKind()) {
    MediaKind.Image -> MediaItem.Image(file)
    MediaKind.Video -> MediaItem.Video(file)
    MediaKind.Audio -> MediaItem.Audio(file)
    MediaKind.Document -> MediaItem.Document(file)
    null -> null
}
