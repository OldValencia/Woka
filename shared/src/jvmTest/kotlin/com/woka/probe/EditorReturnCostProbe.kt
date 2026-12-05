package com.woka.probe

import com.woka.core.data.mediaItemOrNull
import com.woka.core.ui.image.ImageBitmapCache
import com.woka.feature.viewer.shell.MediaThumbnails
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.video.engine.seek
import com.woka.support.startKoinOnce
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.math.abs
import kotlin.test.Test

/** Where the editor may have been opened, as `PrerollProbe` takes them. */
private val RETURN_AT = listOf(0.13, 0.32, 0.51, 0.67, 0.86)

/** How near the target a published frame has to be to count as the restored one. */
private const val LANDED_MS = 250L

/**
 * What a return costs once the viewer's player is released under the editor (R110-002):
 * a fresh `VideoPlayerState`, its duration, a seek to where the editor was opened and
 * the first frame there. The seek is asked again until it lands, as `VideoPlayerHolder` does,
 * since one asked before the decode loop starts is absorbed. Asserts nothing.
 *
 *     $env:WOKA_PROBE_VIDEOS = "D:\a.mkv;D:\b.mp4"
 *     ./gradlew.bat :shared:probeTest --tests "com.woka.probe.EditorReturnCostProbe" -i
 */
class EditorReturnCostProbe {

    @Test
    fun `reopen and seek the viewer player`() {
        val files = System.getenv("WOKA_PROBE_VIDEOS").orEmpty()
            .split(';').map(String::trim).filter(String::isNotEmpty).map(::File).filter(File::isFile)
        if (files.isEmpty()) {
            println("EditorReturnCostProbe: set WOKA_PROBE_VIDEOS; nothing measured")
            return
        }
        startKoinOnce()
        for (file in files) for (playing in listOf(false, true)) {
            val rows = RETURN_AT.map { at -> measure(file, at, playing) }
            println("PROBE ${file.name.take(24)} | ${if (playing) "playing" else "paused"} | ${rows.joinToString(" · ")}")
        }
    }

    /** A still's way back: the preview, then the full decode, with nothing cached. */
    @Test
    fun `decode the viewer still again`() = runBlocking {
        val files = System.getenv("WOKA_PROBE_IMAGES").orEmpty()
            .split(';').map(String::trim).filter(String::isNotEmpty).map(::File).filter(File::isFile)
        if (files.isEmpty()) return@runBlocking println("EditorReturnCostProbe: set WOKA_PROBE_IMAGES; nothing measured")
        startKoinOnce()
        for (file in files) {
            val item = mediaItemOrNull(file) ?: continue
            val rows = (1..4).map {
                ImageBitmapCache.removeAllFor(file.absolutePath)
                val start = System.nanoTime()
                MediaThumbnails.loadPreview(item, 0)
                val preview = ms(start)
                val full = MediaThumbnails.loadThumbnail(item, 0)
                "preview $preview ms, full ${ms(start)} ms ${full?.width}x${full?.height}"
            }
            println("PROBE ${file.name.take(24)} | still | ${rows.joinToString(" · ")}")
        }
    }

    private fun measure(file: File, at: Double, playing: Boolean): String {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val start = System.nanoTime()
        val player = VideoPlayerState(scope, file, 0f).apply { isPlaying = playing }
        try {
            while (player.durationMs <= 0L) Thread.sleep(5)
            val durationAt = ms(start)
            val target = (player.durationMs * at).toLong()
            var lastAsk = 0L
            while (!landed(player, target)) {
                if (System.nanoTime() - lastAsk > 100_000_000L) {
                    player.seek(target)
                    lastAsk = System.nanoTime()
                }
                Thread.sleep(2)
                if (ms(start) > 20_000L) return "timeout"
            }
            return "${ms(start)} ms (dur ${durationAt})"
        } finally {
            player.dispose()
            Thread.sleep(800)
            scope.cancel()
        }
    }

    /** The frame on screen is the restored one: its own time, not the play head's. */
    private fun landed(player: VideoPlayerState, target: Long): Boolean =
        player.currentFrame != null && abs(player.edit.shownMs - target) <= LANDED_MS

    private fun ms(start: Long) = (System.nanoTime() - start) / 1_000_000L
}
