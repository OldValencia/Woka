package com.woka.feature.viewer.shell

import com.woka.core.data.MediaItem
import com.woka.core.data.WokaSettings
import com.woka.core.data.isReadOnlyMedia
import com.woka.feature.editor.EditorNoticeStatus
import com.woka.feature.editor.EditorTarget
import com.woka.feature.editor.FrameClockStart
import com.woka.feature.editor.PDF_EDITING_ENABLED
import com.woka.feature.viewer.shell.frames.FrameStripModel
import java.io.File

/**
 * Was a stub that closed the viewer; the editor now opens *over* it, so the
 * viewer stays mounted and Cancel returns to this exact zoom and frame (§4.1).
 * The frame goes with the path: editing what is on screen means *this* picture,
 * and a strip stopped on frame 5 of an animation was handing over frame 0.
 *
 * A read-only format (PSD family) never reaches the editor: it raises the notice. A PDF has no
 * Edit while [PDF_EDITING_ENABLED] is false.
 */
internal fun viewerEditAction(
    isVideo: Boolean,
    activeItem: MediaItem?,
    state: MediaViewerState,
    strip: FrameStripModel,
    onEdit: (EditorTarget) -> Unit
): (() -> Unit)? = if (activeItem is MediaItem.Audio || (activeItem is MediaItem.Document && !PDF_EDITING_ENABLED)) null else editActionOf(isVideo) {
    val file = activeItem?.file ?: File(state.currentId)
    if (file.isReadOnlyMedia) {
        EditorNoticeStatus.show()
    } else {
        // An animation's clock goes with it, all but its speed (RD-501).
        val clock = FrameClockStart(state.isFramePlaying, state.isFrameLooping, state.showFrameNumbers)
        // The editor opens on the edit, and the viewer comes back to it (`setViewer`, RD-502).
        state.original.end()
        onEdit(EditorTarget(state.currentId, strip.editableFrameOf(state.frameIndex), clock))
    }
}

/**
 * The Chapters page's pencil (R110-004): the viewer's [edit], opened on the chapter at a result
 * millisecond — and null wherever that Edit is, an audio track's or a disabled video editor's.
 */
internal fun viewerEditChapters(
    edit: (() -> Unit)?,
    state: MediaViewerState,
    onEdit: (EditorTarget) -> Unit
): ((Long) -> Unit)? = edit?.let {
    { atMs ->
        state.original.end()
        onEdit(EditorTarget(state.currentId, chapterAtMs = atMs))
    }
}

/**
 * Applies a size change to the file on screen and writes nothing (RD-701): it lasts
 * while this file is shown, and the next one opens at its kind's default.
 */
internal fun sizeModeSetter(
    state: MediaViewerState,
    item: MediaItem?,
    settings: WokaSettings
): (SizeMode) -> Unit = { mode ->
    state.sizeMode = mode.forItem(item, settings)
}
