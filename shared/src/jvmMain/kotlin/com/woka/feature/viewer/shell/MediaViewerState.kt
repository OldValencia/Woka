package com.woka.feature.viewer.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.unit.IntSize
import com.woka.core.data.ScalePreset
import com.woka.core.data.StillColorInfo
import com.woka.core.ui.components.OriginalCompare
import com.woka.core.ui.components.frames.FrameTransport
import com.woka.core.utils.openInBrowser

@Stable
class MediaViewerState(initialId: String) {
    var currentId by mutableStateOf(initialId)
    var animationDirection by mutableStateOf(0)
    var imageBitmap by mutableStateOf<ImageBitmap?>(null)
    // A big still let go to its preview while the editor covers it (R110-002, `StillHandoffEffect`).
    var stillReleased by mutableStateOf(false)
    // Which picture inside the current file is shown. Zero for the overwhelming
    // majority of files, which contain exactly one; reset on every file change,
    // because a burst's frame 4 means nothing in the photograph after it.
    var frameIndex by mutableStateOf(0)
    // Whether an animation is running. True by default: a GIF opens playing, which is
    // what every viewer that shows one does — and it is inert for a photograph, whose
    // frame set declares no durations and so has no clock (animated-stills).
    var isFramePlaying by mutableStateOf(true)
    // How many pictures the current file holds, published by the frame strip so
    // PageUp/PageDown can stop at the ends without the key handler having to
    // know how a frame set is read.
    var frameCount by mutableStateOf(1)
    // An animation's transport (RD-501). Loop opens On and speed at 1× for every file, reset
    // with `isFramePlaying`; the label's frame-number mode lasts while animations follow one
    // another. `frameTransport` is published with `frameCount`, for `,` and `.`.
    var isFrameLooping by mutableStateOf(true)
    var frameSpeed by mutableStateOf(1f)
    var showFrameNumbers by mutableStateOf(false)
    var frameTransport by mutableStateOf<FrameTransport?>(null)
    // A PDF's reader (R111-120): pages to a row, picked in the pill, and how far PageUp/PageDown
    // step — a row while the stage is up, one frame otherwise. ↑/↓ raise [lineEvent] on a PDF.
    var pagesAcross by mutableStateOf(1)
    var pageStride by mutableStateOf(1)
    // A PDF waiting for its password (R111-102): the pill has nothing to size until it opens.
    var documentLocked by mutableStateOf(false)
    // A text field on the stage has focus: the viewer's window-wide keys stand aside.
    var typing by mutableStateOf(false)
    // Find in a PDF (R111-103): the bar is open; the shown file is pages it can search; Ctrl+F
    // raises [findEvent] to focus the field again.
    var finding by mutableStateOf(false)
    var findable by mutableStateOf(false)
    val findEvent = ViewerEvent()
    // A PDF's Contents panel is open (R111-131); the page strip stands aside for it. Offered only
    // once the shown PDF's outline is read and found to hold entries.
    var contents by mutableStateOf(false)
    var hasContents by mutableStateOf(false)
    // The open panel's keys, ahead of the viewer's while a row has the keyboard (Contents keys, 1.1.2).
    var contentsKey: ((KeyEvent) -> Boolean)? = null
    // A PDF's pages with any part on screen: Contents marks a picked entry while its page is one.
    var pagesShown by mutableStateOf(IntRange.EMPTY)
    // What find's bar should search for when it opens: a selection's text (R111-129).
    var findSeed by mutableStateOf<String?>(null)
    // A PDF's selected text (R111-129), or its start while its pages are not all read (1.1.2): null
    // with none. [selectionCleared] asks the stage to drop it.
    var selectedText by mutableStateOf<String?>(null)
    val selectionCleared = ViewerEvent()
    // Ctrl+C with nothing selected: the stage copies the page in the position label (R111-110).
    val pageCopy = ViewerEvent()
    // Ctrl+A on a PDF's pages, and Copy of the selection, read page by page however long (1.1.2).
    val selectAll = ViewerEvent()
    val selectionCopy = ViewerEvent()
    // A PDF's way back after a jump is offered (R111-134); Alt+← raises [goBack] while it is.
    var canGoBack by mutableStateOf(false)
    val goBack = ViewerEvent()
    // A PDF shown one page at a time on the whole screen (R111-133); ended when the file changes.
    var presenting by mutableStateOf(false)
    // How a PDF's link to a web page or a mail address is opened (R111-130); a test swaps it.
    var browse: (String) -> Unit = ::openInBrowser
    val lineEvent = ViewerEvent()
    var lineDirection by mutableStateOf(1)
    // A playing GIF's pictures come from one forward decode (`StreamedFramesEffect`, R110-005)
    // rather than from the per-frame still load, which stands aside while this is true.
    var framesStreaming by mutableStateOf(false)
    // The frame the stream last put on screen, which the clock waits for (`playFrames` `ready`).
    var streamedFrame by mutableStateOf(-1)
    // `Original` (RD-502): offered only for a file that carries an edit, outside fullscreen,
    // which `MediaViewerPlayer` publishes; ended wherever the file or the screen changes.
    val original = OriginalCompare()
    var canShowOriginal by mutableStateOf(false)
    // Semantic size state (drives the indicator, clicks, Ctrl+Scroll).
    var sizeMode by mutableStateOf<SizeMode>(SizeMode.Preset(ScalePreset.Fit))
    // Derived graphics-layer scale published by MediaViewerContent, consumed by the
    // blurred carousel background in MediaViewerToolbar. Do not mutate directly.
    var scale by mutableStateOf(1f)
    var offsetX by mutableStateOf(0f)
    var offsetY by mutableStateOf(0f)
    // Panel and media geometry, published by MediaViewerContent. The size control
    // lives in the top bar and needs them to resolve a preset into a percentage.
    var containerSize by mutableStateOf(IntSize.Zero)
    var nativeSize by mutableStateOf(IntSize.Zero)
    // The file's own dimensions, read from the decoder before it decodes. Flows
    // the other way to `nativeSize` above: this comes in from the loader so the
    // zoom presets mean native pixels even while a preview stands in for the
    // picture, that one is published outward once the media exists.
    var sourceSize by mutableStateOf(IntSize.Zero)
    // How the current still's pixels are encoded, so the frame can be drawn
    // through the right colour path. A video carries its own per-frame answer.
    var stillColor by mutableStateOf(StillColorInfo.Sdr)
    // Raised when the wheel or the keyboard changes the zoom, to flash the HUD.
    val zoomHudEvent = ViewerEvent()
    var activeItemPath by mutableStateOf<String?>(null)

    val playPauseEvent = ViewerEvent()
    val skipEvent = ViewerEvent()
    var skipDirection by mutableStateOf(1)

    // Also opens the volume popover for a moment; see rememberEventFlag.
    val volumeEvent = ViewerEvent()
    // Single source of truth for the Volume/Subtitle hover popovers (see
    // PopoverHoverState) — replaces the four separate hover booleans that used to
    // reset each other and caused the popover flicker loop.
    val hover = PopoverHoverState()
    var isUiVisible by mutableStateOf(true)
    var lastInteractionTime by mutableStateOf(System.currentTimeMillis())
}

@Composable
fun rememberMediaViewerState(initialId: String): MediaViewerState {
    return remember(initialId) { MediaViewerState(initialId) }
}
