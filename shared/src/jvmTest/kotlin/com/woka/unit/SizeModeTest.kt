package com.woka.unit

import androidx.compose.ui.unit.IntSize
import com.woka.core.data.MediaItem
import com.woka.core.data.ScalePreset
import com.woka.core.data.WokaSettings
import com.woka.feature.viewer.shell.SizeMode
import com.woka.feature.viewer.shell.computeGraphicsScale
import com.woka.feature.viewer.shell.forItem
import com.woka.feature.viewer.shell.percentIn
import com.woka.feature.viewer.shell.presetPercent
import com.woka.feature.viewer.shell.sizeModeFor
import com.woka.feature.viewer.shell.startSizeMode
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

private val PANEL = IntSize(1000, 1000)
private val LANDSCAPE = IntSize(500, 250)

/** 64 px in a 1000 px panel: Fit is 1563 %, and the fitted image is 15.625 × native. */
private val ICON = IntSize(64, 64)

/** Larger than the panel: Fit is 25 %, Fill 50 %. */
private val BIG = IntSize(4000, 2000)

private val PHOTO = MediaItem.Image(File("photo.png"))
private val FILM = MediaItem.Video(File("film.mp4"))
private val TRACK = MediaItem.Audio(File("track.flac"))

/** Opening sizes per kind and the `Enlarge small pictures` cap (RD-701). */
class SizeModeTest {

    @Test
    fun `a picture opens at the pictures default with the switch's enlarge`() {
        val settings = WokaSettings(pictureSize = ScalePreset.Fill, videoSize = ScalePreset.Fit)
        assertEquals(SizeMode.Preset(ScalePreset.Fill, enlarge = false), startSizeMode(settings, PHOTO))
        val enlarged = settings.copy(enlargeSmallPictures = true)
        assertEquals(SizeMode.Preset(ScalePreset.Fill, enlarge = true), startSizeMode(enlarged, PHOTO))
    }

    @Test
    fun `a video and a track open at the videos default and always stretch`() {
        val settings = WokaSettings(pictureSize = ScalePreset.Fit, videoSize = ScalePreset.Fill)
        assertEquals(SizeMode.Preset(ScalePreset.Fill), startSizeMode(settings, FILM))
        assertEquals(SizeMode.Preset(ScalePreset.Fill), startSizeMode(settings, TRACK))
    }

    @Test
    fun `the shipped defaults open everything at Fit`() {
        assertEquals(SizeMode.Preset(ScalePreset.Fit, enlarge = false), startSizeMode(WokaSettings(), PHOTO))
        assertEquals(SizeMode.Preset(ScalePreset.Fit), startSizeMode(WokaSettings(), FILM))
    }

    @Test
    fun `a capped preset on a picture smaller than the panel shows it at actual size`() {
        val fit = SizeMode.Preset(ScalePreset.Fit, enlarge = false)
        assertEquals(SizeMode.ACTUAL_PERCENT, fit.percentIn(PANEL, ICON))
        assertEquals(1f / 15.625f, computeGraphicsScale(fit, PANEL, ICON), 1e-6f)
        val fill = SizeMode.Preset(ScalePreset.Fill, enlarge = false)
        assertEquals(SizeMode.ACTUAL_PERCENT, fill.percentIn(PANEL, ICON))
        assertEquals(1f / 15.625f, computeGraphicsScale(fill, PANEL, ICON), 1e-6f)
    }

    @Test
    fun `a capped preset on a picture larger than the panel is still the fit and the fill`() {
        val fit = SizeMode.Preset(ScalePreset.Fit, enlarge = false)
        assertEquals(25, fit.percentIn(PANEL, BIG))
        assertEquals(1f, computeGraphicsScale(fit, PANEL, BIG))
        val fill = SizeMode.Preset(ScalePreset.Fill, enlarge = false)
        assertEquals(50, fill.percentIn(PANEL, BIG))
        assertEquals(2f, computeGraphicsScale(fill, PANEL, BIG))
    }

    @Test
    fun `with enlarge the fit stretches a small picture to the panel`() {
        val fit = SizeMode.Preset(ScalePreset.Fit)
        assertEquals(1563, fit.percentIn(PANEL, ICON))
        assertEquals(1f, computeGraphicsScale(fit, PANEL, ICON))
    }

    @Test
    fun `forItem caps a picture and leaves a video stretching`() {
        val settings = WokaSettings()
        val fit = SizeMode.Preset(ScalePreset.Fit)
        assertEquals(SizeMode.Preset(ScalePreset.Fit, enlarge = false), fit.forItem(PHOTO, settings))
        assertEquals(fit, fit.forItem(FILM, settings))
        assertEquals(fit, fit.forItem(PHOTO, settings.copy(enlargeSmallPictures = true)))
    }

    @Test
    fun `forItem keeps a free zoom's percentage`() {
        val zoom = SizeMode.Zoom(250)
        assertEquals(zoom, zoom.forItem(FILM, WokaSettings()))
        val onPhoto = zoom.forItem(PHOTO, WokaSettings())
        assertEquals(SizeMode.Zoom(250, enlarge = false), onPhoto)
        assertEquals(250, onPhoto.percentIn(PANEL, ICON))
    }

    @Test
    fun `zooming a capped small picture past its uncapped fit does not snap back to Fit`() {
        // The bug of RD-701 as first drawn: the wheel reached ~1563 %, snapped onto an
        // uncapped Fit, and the cap threw the picture back to 100 % (author, 2026-11-29).
        assertEquals(SizeMode.Zoom(1563, enlarge = false), sizeModeFor(1563, PANEL, ICON, enlarge = false))
        assertEquals(SizeMode.Preset(ScalePreset.Original, enlarge = false), sizeModeFor(100, PANEL, ICON, enlarge = false))
        // The zoom menu labels each preset with the percentage a click lands on.
        assertEquals(SizeMode.ACTUAL_PERCENT, presetPercent(ScalePreset.Fit, PANEL, ICON, enlarge = false))
    }

    @Test
    fun `a free zoom reports itself and ignores the panel`() {
        assertEquals(150, SizeMode.Zoom(150).percentIn(PANEL, LANDSCAPE))
        assertEquals(150, SizeMode.Zoom(150).percentIn(IntSize.Zero, LANDSCAPE))
    }

    @Test
    fun `a preset re-resolves against the panel`() {
        val fit = SizeMode.Preset(ScalePreset.Fit)
        assertEquals(200, fit.percentIn(PANEL, LANDSCAPE))
        assertEquals(100, fit.percentIn(IntSize(500, 500), LANDSCAPE))
        assertEquals(400, SizeMode.Preset(ScalePreset.Fill).percentIn(PANEL, LANDSCAPE))
    }

    @Test
    fun `actual is the same percentage in every panel`() {
        val actual = SizeMode.Preset(ScalePreset.Original)
        assertEquals(SizeMode.ACTUAL_PERCENT, actual.percentIn(PANEL, LANDSCAPE))
        assertEquals(SizeMode.ACTUAL_PERCENT, actual.percentIn(IntSize(37, 91), LANDSCAPE))
    }
}
