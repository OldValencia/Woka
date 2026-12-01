package com.woka.feature.editor.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.theme.Theme
import com.woka.feature.editor.engine.video.GifExportSource
import com.woka.feature.editor.engine.video.render.gifBasename
import com.woka.feature.editor.engine.video.render.gifNameWithoutExtension
import com.woka.feature.editor.engine.video.render.proposedGifDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun GifExportDialog(source: GifExportSource, playhead: Long, dismiss: () -> Unit, saved: (File) -> Unit) {
    val range = remember(source) { GifRangeState(source.resultMs, playhead) }
    val settings = remember(source) { GifSettings(source.displaySize) }
    val scope = rememberCoroutineScope()
    val state = remember(source) { GifExportState(source, scope) }
    DisposableEffect(state) { onDispose(state::close) }
    var name by remember(source) { mutableStateOf("${source.file.nameWithoutExtension} edited") }
    var scrub by remember(source) { mutableLongStateOf(range.range.startMs) }
    val options = settings.options
    val request = options?.takeIf { range.valid }?.let { GifExportRequest(range.range, it) }
    val basename = gifBasename(name)
    val destination by produceState<String?>(null, source.file, basename) {
        value = basename?.let { withContext(Dispatchers.IO) { proposedGifDestination(source.file, it).path } }
    }
    LaunchedEffect(request) {
        state.update(request)
    }

    EditorDialogFrame("Export GIF", "editor-gif-export", { if (!state.publishing) dismiss() }, compact = true, maxWidth = 970.dp) {
        Column(Modifier.heightIn(max = 650.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val left: @Composable (Modifier) -> Unit = { modifier ->
                    GifExportRangePanel(source, range, state, request, scrub, modifier) {
                        scrub = it
                        state.playing = false
                        state.showGif = false
                    }
                }
                val right: @Composable (Modifier) -> Unit = { modifier ->
                    GifExportSettings(
                        settings, name, destination ?: basename?.let { "$it.gif" },
                        { name = gifNameWithoutExtension(it) }, modifier
                    )
                }
                if (maxWidth >= 680.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        left(Modifier.weight(2f))
                        right(Modifier.weight(1.2f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        left(Modifier.fillMaxWidth())
                        right(Modifier.fillMaxWidth())
                    }
                }
            }
            state.error?.let { BasicText(it, style = TextStyle(color = Theme.room.danger, fontSize = 12.sp)) }
        }
        GifExportFooter(state, request, basename, dismiss, saved)
    }
}
