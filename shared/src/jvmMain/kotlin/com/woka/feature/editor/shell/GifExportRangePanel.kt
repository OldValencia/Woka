package com.woka.feature.editor.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.woka.core.ui.theme.Theme
import com.woka.feature.editor.engine.video.GifExportSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Composable
internal fun GifExportRangePanel(
    source: GifExportSource,
    range: GifRangeState,
    state: GifExportState,
    request: GifExportRequest?,
    scrub: Long,
    modifier: Modifier = Modifier,
    onSeek: (Long) -> Unit
) {
    var image by remember(source) { mutableStateOf<ImageBitmap?>(null) }
    var at by remember(source) { mutableLongStateOf(scrub) }
    var encodedFrame by remember(source) { mutableStateOf(false) }
    val item = state.previewFor(request).takeIf { state.showGif }
    val busy = state.progress != null
    val display = gifPreviewSize(request?.options?.size ?: source.displaySize)
    val selection = range.range
    LaunchedEffect(item, selection, display, scrub, busy) {
        if (busy) return@LaunchedEffect
        val present: suspend (ImageBitmap, Long) -> Unit = { bitmap, atMs ->
            withContext(Dispatchers.Main) {
                image = bitmap
                at = atMs
                encodedFrame = item != null
            }
        }
        try {
            if (item == null) {
                delay(50)
                state.rangeReader.withLock { showGifRange(source, selection, display, scrub, { state.playing }, present) }
            } else {
                playEncodedGif(item, display, request?.options?.loop == true, { state.playing }, present) {
                    withContext(Dispatchers.Main) { state.playing = false }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            state.playbackFailed(failure.message)
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.fillMaxWidth().height(254.dp).clip(RoundedCornerShape(10.dp)).background(Theme.room.track)
                .testTag(if (item == null) "gif-range-preview" else "gif-encoded-preview"),
            contentAlignment = Alignment.Center
        ) {
            image?.let {
                val tag = if (item != null && encodedFrame) "gif-decoded-frame" else "gif-range-frame"
                Image(it, null, Modifier.fillMaxSize().testTag(tag), contentScale = ContentScale.Fit)
            }
        }
        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorDialogButton(if (state.playing) "Pause" else "Play", "gif-play", DialogButtonKind.Quiet,
                { state.playing = !state.playing }, enabled = !busy, compact = true)
            GifLabel(if (item == null) "Range preview" else "GIF preview", muted = true)
            GifLabel(range.time(at), muted = true)
        }
        GifRangePicker(source, range, at, onSeek)
    }
}
