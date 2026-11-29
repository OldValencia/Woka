package com.woka.core.data

import androidx.compose.runtime.Immutable

/**
 * A still's colour description — the still-side twin of `HdrInfo`.
 *
 * It exists because colour was a video-only concept: `HdrInfo` is derived from
 * FFmpeg stream ids inside the player, and `MediaViewerFrame` picks its painter
 * from `video.player.currentFrameHdrInfo`. A photograph had no path to that
 * decision at all, so a PQ still rendered as SDR.
 *
 * **The defaults are the common case.** The overwhelming majority of stills are
 * SDR sRGB, so every existing construction site that does not say otherwise
 * keeps exactly the behaviour it has.
 *
 * Filled from the FFmpeg path and **never** from skia: measured 2026-08-07,
 * skia describes a PNG carrying a valid PQ `cICP` chunk as "gamma close to
 * sRGB". `ColorSpace` exposes three booleans and no transfer function, so the
 * question cannot be asked there — see Phase 0 of
 * `docs/features/implemented/media-viewer/rare-image-formats-and-frame-sets.md`.
 */
@Immutable
data class StillColorInfo(
    val transfer: TransferKind = TransferKind.SDR,
    val isWideGamut: Boolean = false,
    /**
     * What a **video frame** peaks at, in units of SDR white — the film's declared peak, or its
     * scene's (ME-301, ME-305). Null for a still, whose white point is measured at its decode
     * (ME-120) and never travels here, and for a film that declared nothing.
     */
    val whitePoint: Float? = null
) {
    val needsColorManagement: Boolean
        get() = needsColorManagement(transfer, isWideGamut)

    companion object {
        /** What a file that never said anything about its colour is taken to be. */
        val Sdr = StillColorInfo()
    }
}
