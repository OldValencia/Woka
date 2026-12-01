package com.woka.feature.editor.shell

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.woka.feature.editor.EditorRenderStatus
import com.woka.feature.editor.core.GifEncodingOptions
import com.woka.feature.editor.core.GifExportRange
import com.woka.feature.editor.engine.video.GifExportSource
import com.woka.feature.editor.engine.video.render.GifProgress
import com.woka.feature.editor.engine.video.render.PreparedGif
import com.woka.feature.editor.engine.video.render.prepareGif
import com.woka.feature.editor.engine.video.render.publishGif
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

internal data class GifExportRequest(val range: GifExportRange, val options: GifEncodingOptions)

/**
 * The dialog's one job and its one finished GIF (ME-296).
 *
 * **One job at a time.** A new one cancels the last and waits for it to let go of the
 * decoder and its scratch file before it starts. Progress is written straight into state
 * from the encoder's thread; [generation] drops what a superseded job still reports.
 */
internal class GifExportState(private val source: GifExportSource, private val scope: CoroutineScope) {
    /** Serialises the range preview's decoders, so a restarted preview never runs two at once. */
    val rangeReader = Mutex()
    private val generation = AtomicInteger()
    private var work: Job? = null
    private var request: GifExportRequest? = null
    private var prepared by mutableStateOf<PreparedGif?>(null)

    var progress by mutableStateOf<GifProgress?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    var publishing by mutableStateOf(false)
        private set
    var stale by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var showGif by mutableStateOf(false)
    var playing by mutableStateOf(false)

    fun previewFor(next: GifExportRequest?) = prepared.takeIf { next != null && request == next }

    /** A different range or setting: the finished GIF no longer answers it. A filename is not part of it. */
    fun update(next: GifExportRequest?) {
        if (request == next || publishing) return
        cancel()
        stale = stale || prepared != null
        discardPreview()
        error = null
        request = next
    }

    fun generate(next: GifExportRequest) = run(next, null) {}

    fun save(next: GifExportRequest, name: String, onSaved: (File) -> Unit) = run(next, name, onSaved)

    fun playbackFailed(reason: String?) {
        playing = false
        error = reason ?: "The preview could not be played."
    }

    fun cancel() {
        if (publishing) return
        generation.incrementAndGet()
        work?.cancel()
        progress = null
        saving = false
        playing = false
    }

    fun close() {
        cancel()
        discardPreview()
    }

    private fun discardPreview() {
        val item = prepared ?: return
        prepared = null
        showGif = false
        EditorRenderStatus.scope.launch(Dispatchers.IO) {
            item.reader.withLock { item.discard() }
        }
    }

    private fun run(next: GifExportRequest, name: String?, onSaved: (File) -> Unit) {
        update(next)
        if (progress != null || publishing) return
        val id = generation.incrementAndGet()
        val previous = work
        saving = name != null
        progress = GifProgress(0f)
        playing = false
        showGif = false
        error = null
        work = scope.launch {
            try {
                previous?.cancelAndJoin()
                val item = prepared?.takeIf { it.file.isFile }
                    ?: prepareGif(source, next.range, next.options) { if (generation.get() == id) progress = it }
                        .also { prepared = it }
                stale = false
                if (name == null) {
                    showGif = true
                    playing = true
                } else {
                    publish(item, name, onSaved)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (generation.get() == id) error = failure.message ?: "The GIF could not be exported."
            } finally {
                if (generation.compareAndSet(id, id + 1)) {
                    publishing = false
                    progress = null
                    saving = false
                }
            }
        }
    }

    private suspend fun publish(item: PreparedGif, name: String, onSaved: (File) -> Unit) = item.reader.withLock {
        publishing = true
        withContext(NonCancellable) {
            val target = withContext(Dispatchers.IO) { publishGif(source, item.file, name) {} }
            discardPreview()
            onSaved(target)
        }
    }
}
