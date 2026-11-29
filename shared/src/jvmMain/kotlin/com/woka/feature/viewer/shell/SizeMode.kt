package com.woka.feature.viewer.shell

import com.woka.core.data.MediaItem
import com.woka.core.data.ScalePreset
import com.woka.core.data.WokaSettings

/**
 * Semantic source of truth for the media size state. Both variants are points on
 * the one zoom scale (see `ZoomScale.kt`), measured in percent of native 1:1:
 * [Zoom] is a free value, [Preset] is one that stays stuck to Fit / Fill / Actual
 * and is re-resolved whenever the panel changes size. There are no modes — the
 * distinction is only whether the value follows the panel or stands still.
 */
sealed interface SizeMode {
    /**
     * Whether Fit and Fill may stretch the media past actual size. False only on a
     * picture while `Enlarge small pictures` is off (RD-701): both then stop at
     * 100 %, as Photos shows a small icon. **Carried by both variants**, not by
     * [Preset] alone as RD-701 first drew it: the snap points come from the same
     * capped percentages, and a [Zoom] that did not know the cap snapped onto the
     * uncapped Fit — a 64 px icon wheeled up to ~1000 % fell back to 100 % and
     * could zoom no further, while the menu read `Fit · 1000%` (author, 2026-11-29).
     */
    val enlarge: Boolean

    data class Zoom(val percent: Int, override val enlarge: Boolean = true) : SizeMode
    data class Preset(val preset: ScalePreset, override val enlarge: Boolean = true) : SizeMode

    companion object {
        /** Native 1:1, i.e. [ScalePreset.Original] expressed as a percentage. */
        const val ACTUAL_PERCENT = 100
    }
}

/**
 * The size a freshly opened file starts in: its kind's default from Settings
 * (RD-701). Nothing is carried from the file before — by arrow, from the grid or
 * from `Woka.exe <path>` alike. A track follows Videos: it is played, not looked at.
 */
fun startSizeMode(settings: WokaSettings, item: MediaItem?): SizeMode {
    val preset = if (item is MediaItem.Image) settings.pictureSize else settings.videoSize
    return SizeMode.Preset(preset).forItem(item, settings)
}

/**
 * This size on [item]: a picture takes `Enlarge small pictures`, anything else
 * always stretches (RD-701). Every viewer control reaches the state through this,
 * so Fit from the menu, the double tap back to Fit and `Reset` all land where the
 * file opened rather than blowing a small picture up.
 */
fun SizeMode.forItem(item: MediaItem?, settings: WokaSettings): SizeMode {
    val enlarge = item !is MediaItem.Image || settings.enlargeSmallPictures
    return when (this) {
        is SizeMode.Zoom -> copy(enlarge = enlarge)
        is SizeMode.Preset -> copy(enlarge = enlarge)
    }
}
