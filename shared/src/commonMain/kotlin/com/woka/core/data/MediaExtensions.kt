package com.woka.core.data

// The extension half of `MediaKind.kt`: every list of names a kind is read from. Split out when
// R111-119 added documents and the file would have passed 150 lines; nothing else may declare an
// extension list (`MediaKind`).

/**
 * Camera RAW, all read by LibRaw — public because the decoder routing needs the
 * same set, and a second copy of 32 names is how the two would drift. Absent:
 * `rwz` (Rawzor), which LibRaw has no decoder for, and `ari` (ARRI), which the
 * bundled LibRaw 0.21.2 refuses as "Unsupported file format" (measured on an
 * Alexa Mini sample, 2026-10-24).
 */
val RAW_IMAGE_EXTENSIONS = setOf(
    "dng", "cr2", "cr3", "crw", "nef", "nrw", "arw", "sr2", "raf", "orf", "ori",
    "rw2", "pef", "ptx", "3fr", "fff", "iiq", "cap", "rwl", "bay", "dcr", "dcs",
    "drf", "k25", "kdc", "erf", "mef", "mos", "mrw", "mdc", "pxn", "raw"
)

internal val IMAGE_EXTENSIONS = setOf(
    "jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif", "avif", "tif", "tiff", "svg",
    "tga", "qoi", "jp2", "pcx", "ppm",
    "psd", "psdt", "pdd",
    "jfif", "jpe", "dib", "rle",
    "hif", "pgm", "pbm",
    "exr", "dds", "xbm", "xpm", "pnm",
    "psb", "ico", "cur",
    "paint", "hdr", "ai", "jxl", "jxr", "wdp"
) + RAW_IMAGE_EXTENSIONS


internal val VIDEO_EXTENSIONS = setOf(
    "mp4", "mkv", "avi", "mov", "webm",
    "m4v", "3gp", "mpg", "mpeg", "m2ts", "mts", "wmv", "flv",
    "asf", "divx", "3g2", "mpeg1", "mpeg2", "mpeg4", "mpg4", "mpv", "mpv2",
    "ts", "vob", "vro", "mxf", "f4v", "mk3d", "tod", "tp", "rec", "evo",
    "gvi", "drc", "dv",
    "ogv", "ogm", "ogx", "rm", "rmvb", "nsv", "bik", "thp", "rpl",
    "amv", "mtv", "gxf", "xesc", "dav"
)

/**
 * Audio the player plays (AP-001, measured 2026-11-01 through the player's own
 * grabbers; `vqf`, `oma`, `aob` and `mp1` measured on downloaded samples for AP-009).
 * `ape` and `mpc` are not here: their frames carry no timestamps, and the player's
 * audio loop follows timestamps.
 */
internal val AUDIO_EXTENSIONS = setOf(
    "mp3", "mpga", "mp1", "wav", "wave", "flac", "aac", "wma", "m4a", "m4b", "m4r",
    "aiff", "aif", "tta", "w64", "caf", "ac3", "a52", "eac3", "dts", "mlp", "aob",
    "opus", "ogg", "oga", "spx", "amr", "3ga", "voc", "vqf", "oma"
)

/**
 * Documents of pages (R111-119): a kind of their own, `MediaKind.Document`, not a many-frame image,
 * so the reader's scroll and the documents converted later share one stage (the umbrella, "The
 * viewer").
 */
internal val DOCUMENT_EXTENSIONS = setOf("pdf")

/** The complete set of image, video, audio and document file extensions supported by Woka. */
val ALL_SUPPORTED_MEDIA_EXTENSIONS: Set<String>
    get() = IMAGE_EXTENSIONS + VIDEO_EXTENSIONS + AUDIO_EXTENSIONS + DOCUMENT_EXTENSIONS

/**
 * Formats **Coil** cannot read, and the grid draws with `AsyncImage`.
 *
 * The set has meant three different things in three days, and only the last one
 * is true: first "no decoder anywhere in the app", then "the grid cannot show
 * these at all", and now — since the grid falls back to `loadStillCover` for
 * them — simply "Coil is blind to this one, use ours". Nothing is hidden from
 * the grid any more; these just take a different road to the same tile.
 *
 * `.gif` and `.webp` are absent because Coil reads both, animation included.
 */
internal val COIL_BLIND_EXTENSIONS =
    setOf(
        "heic", "heif", "avif", "tif", "tiff", "svg", "tga", "qoi", "jp2", "pcx", "ppm",
        "psd", "psdt", "pdd",
        "hif", "pgm", "pbm",
        "exr", "dds", "xbm", "xpm", "pnm",
        "psb", "ico", "cur",
        "paint", "hdr", "ai", "jxl", "jxr", "wdp"
    ) + RAW_IMAGE_EXTENSIONS + DOCUMENT_EXTENSIONS
