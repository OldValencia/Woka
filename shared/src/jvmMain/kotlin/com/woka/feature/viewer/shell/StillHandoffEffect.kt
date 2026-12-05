package com.woka.feature.viewer.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.woka.app.shell.EditorPresence
import com.woka.core.data.MediaItem
import com.woka.core.ui.image.ImageBitmapCache
import com.woka.feature.editor.EditorSaveStatus
import kotlinx.coroutines.flow.first

/**
 * A covered still is let go from 24 MP up (the author, 2026-12-05): a 36 MP picture held
 * ~1 GiB in the viewer under the editor (R110-007), and a phone's 12 MP one comes back in no
 * time where it is.
 */
internal const val RELEASE_STILL_PX = 24_000_000L

/**
 * The viewer's big still swapped for its preview while the editor covers it, and decoded again
 * on the way out (R110-002).
 *
 * **Not before the editor has its own picture** ([EditorPresence.pictureOf]): until then it
 * draws the viewer's decode from `ImageBitmapCache`, the author's no-blink rule of 2026-11-25.
 * The preview stands in rather than the editor's proxy, which carries no stored edit.
 *
 * **On the way out** the loader decodes the full picture again ([MediaViewerState.stillReleased]
 * keys it), from the preview already on screen, ~0.3 s for 36 MP — after any `Done` has
 * written, so it never reads a file half rewritten. Zoom, pan and the frame stay: only the
 * pixels go.
 */
@Composable
internal fun StillHandoffEffect(
    state: MediaViewerState,
    activeItem: MediaItem?,
    covered: Boolean,
    thumbnails: ViewerThumbnails,
    releaseFromPx: Long = RELEASE_STILL_PX
) {
    val path = activeItem?.file?.absolutePath
    LaunchedEffect(covered, path, EditorPresence.pictureOf) {
        if (!covered) {
            if (!state.stillReleased) return@LaunchedEffect
            snapshotFlow { EditorSaveStatus.inFlight }.first { it == 0 }
            state.stillReleased = false
            return@LaunchedEffect
        }
        if (activeItem !is MediaItem.Image || path == null || state.stillReleased || state.framesStreaming) return@LaunchedEffect
        if (state.sourceSize.width.toLong() * state.sourceSize.height < releaseFromPx) return@LaunchedEffect
        if (EditorPresence.pictureOf != path) return@LaunchedEffect
        val frame = state.frameIndex
        val preview = thumbnails.preview(activeItem, frame) ?: return@LaunchedEffect
        state.imageBitmap = preview
        ImageBitmapCache.remove(ImageBitmapCache.key(path, frame))
        state.stillReleased = true
    }
}
