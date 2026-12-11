package com.woka.feature.viewer

import androidx.compose.runtime.Composable
import com.woka.core.data.MediaItem
import com.woka.core.ui.image.ImageBitmapCache
import com.woka.feature.editor.EditorTarget
import com.woka.feature.viewer.shell.MediaThumbnails
import com.woka.feature.viewer.shell.MediaViewerScreen
import com.woka.feature.viewer.shell.ViewerThumbnails
import com.woka.feature.viewer.shell.loadOriginalStill

/** The real decoders. Tests substitute their own — see `ViewerHarness`. */
private object RealViewerThumbnails : ViewerThumbnails {
    override suspend fun full(item: MediaItem, frameIndex: Int) =
        MediaThumbnails.loadThumbnail(item, frameIndex)
    override suspend fun preview(item: MediaItem, frameIndex: Int) =
        MediaThumbnails.loadPreview(item, frameIndex)
    override suspend fun sourceSize(item: MediaItem) = MediaThumbnails.sourceSize(item)
    override suspend fun sourceSize(item: MediaItem, frameIndex: Int) = MediaThumbnails.sourceSize(item, frameIndex)
    override suspend fun stillColor(item: MediaItem) = MediaThumbnails.stillColor(item)
    override suspend fun original(item: MediaItem, frameIndex: Int) = loadOriginalStill(item, frameIndex)
    override fun cachedFull(item: MediaItem, frameIndex: Int) =
        ImageBitmapCache[ImageBitmapCache.key(item.file.absolutePath, frameIndex)]
}

@Composable
actual fun NativeMediaViewer(
    initialId: String,
    mediaItems: List<MediaItem>,
    onClose: (String) -> Unit,
    onEdit: (EditorTarget) -> Unit,
    isFrozen: Boolean
) {
    MediaViewerScreen(
        initialMediaId = initialId,
        mediaItems = mediaItems,
        onClose = onClose,
        onEdit = onEdit,
        thumbnails = RealViewerThumbnails,
        isFrozen = isFrozen
    )
}
