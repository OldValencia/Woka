package com.woka.core.system

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.woka.core.system.windows.WindowsExecutionState
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.takeWhile

/** How much has to stay awake: the machine, or the machine and the screen. */
enum class AwakeLevel { System, Display }

/**
 * Keeps Windows from sleeping while something plays (RD-802). Woka's fullscreen is a
 * borderless window, not exclusive fullscreen, so the OS cannot tell a film is on
 * and slept in the middle of one (author, 1.0.9). A video playing anywhere — the
 * viewer, fullscreen, PiP, the editor — holds [AwakeLevel.Display]; a track holds
 * only [AwakeLevel.System], so the music keeps going while the screen goes dark.
 *
 * **Claims, not a flag.** Each player holds its own key, and the strongest held level
 * is what Windows is told; the last release clears it. A single boolean set and
 * cleared by each player would let a paused track clear the hold of a film playing
 * in PiP. Windows only — elsewhere nothing is asked of the OS.
 *
 * Every native call runs on [thread], because the execution state is per thread and
 * would otherwise land on whichever thread happened to release last.
 */
object KeepAwake {

    private val isWindows = System.getProperty("os.name").lowercase().contains("windows")

    private val thread = Executors.newSingleThreadExecutor { task ->
        Thread(task, "woka-keep-awake").apply { isDaemon = true }
    }

    private val claims = mutableMapOf<Any, AwakeLevel>()
    private var applied: AwakeLevel? = null

    /** The level Windows is told right now, or null with nothing held. */
    val level: AwakeLevel?
        get() = synchronized(claims) { applied }

    fun hold(key: Any, level: AwakeLevel) = update { claims[key] = level }

    fun release(key: Any) = update { claims.remove(key) }

    private fun update(change: () -> Unit) = synchronized(claims) {
        change()
        val wanted = claims.values.maxOrNull()
        if (wanted == applied) return@synchronized
        applied = wanted
        if (isWindows) {
            thread.execute {
                WindowsExecutionState.set(
                    system = wanted != null,
                    display = wanted == AwakeLevel.Display
                )
            }
        }
    }
}

/**
 * Holds [level] for as long as [playing] reads true, and lets go once [alive] reads
 * false or the caller is cancelled. Both read snapshot state.
 */
suspend fun keepAwakeWhile(level: AwakeLevel, playing: () -> Boolean, alive: () -> Boolean = { true }) {
    val key = Any()
    try {
        snapshotFlow { if (alive()) playing() else null }
            .takeWhile { it != null }
            .collect { if (it == true) KeepAwake.hold(key, level) else KeepAwake.release(key) }
    } finally {
        KeepAwake.release(key)
    }
}

/** [keepAwakeWhile] for as long as the caller is composed; nothing while [key] is null. */
@Composable
fun KeepAwakeWhile(level: AwakeLevel, key: Any?, playing: () -> Boolean) {
    LaunchedEffect(key, level) {
        if (key != null) keepAwakeWhile(level, playing)
    }
}
