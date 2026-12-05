package com.woka.feature.viewer.video.engine

import java.util.concurrent.ConcurrentHashMap

/**
 * Where a viewer player recreated after the editor starts, in place of its watch record
 * (R110-002). The viewer released the player while the editor covered it and asks for the
 * place it left, on the result's clock as `Done` may have changed it.
 *
 * **Read at the resume point, not seeked from outside.** A seek asked before the decode loop
 * has captured its generation is absorbed (`VideoPlayerDecoder`), and a second seek after the
 * resume one would pay a 4K pre-roll twice. The decoder asks here first, once, and only falls
 * back to the watch record when nothing is waiting for that file.
 *
 * Keyed on the path and claimed by the first player of that path to reach its resume point:
 * the start is put just before the viewer builds that player, and nothing else builds a
 * `VideoPlayerState` of the same file at that moment — the editor's has closed.
 */
internal object PlayerStart {

    private val pending = ConcurrentHashMap<String, (VideoPlayerState) -> Long>()

    /** [at] runs on the decoder's thread, with the stream's duration known. */
    fun put(path: String, at: (VideoPlayerState) -> Long) {
        pending[path] = at
    }

    /** A start nobody claimed — the viewer closed or moved on before the player opened. */
    fun drop(path: String) {
        pending.remove(path)
    }

    fun claim(player: VideoPlayerState): Long? = pending.remove(player.file.absolutePath)?.invoke(player)
}

/** The decoder's first seek: a start the viewer left (R110-002), else the watch record (§4). */
internal fun VideoPlayerState.startPositionMs(): Long? = PlayerStart.claim(this) ?: resumePositionMs()
