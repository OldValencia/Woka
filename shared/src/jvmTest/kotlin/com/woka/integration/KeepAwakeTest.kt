package com.woka.integration

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import com.woka.core.system.AwakeLevel
import com.woka.core.system.KeepAwake
import com.woka.core.system.keepAwakeWhile
import com.woka.support.awaitTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The claims behind RD-802. Integration rather than unit: on Windows every change
 * reaches `SetThreadExecutionState` for real, and each case ends with nothing held,
 * which clears it again.
 */
class KeepAwakeTest {

    @Test
    fun `the strongest claim wins and the last release clears it`() {
        val track = Any()
        val film = Any()
        KeepAwake.hold(track, AwakeLevel.System)
        assertEquals(AwakeLevel.System, KeepAwake.level)
        KeepAwake.hold(film, AwakeLevel.Display)
        assertEquals(AwakeLevel.Display, KeepAwake.level)
        KeepAwake.release(film)
        assertEquals(AwakeLevel.System, KeepAwake.level, "a paused film took the track's hold with it")
        KeepAwake.release(track)
        assertNull(KeepAwake.level)
    }

    @Test
    fun `a player holds while it plays, lets go on pause, and leaves nothing once gone`() = runBlocking {
        val playing = mutableStateOf(true)
        val alive = mutableStateOf(true)
        val job = launch(Dispatchers.Default) {
            keepAwakeWhile(AwakeLevel.Display, playing = { playing.value }, alive = { alive.value })
        }
        awaitTrue("the playing film to hold the screen") { KeepAwake.level == AwakeLevel.Display }

        playing.value = false
        Snapshot.sendApplyNotifications()
        awaitTrue("the pause to release the hold") { KeepAwake.level == null }

        playing.value = true
        Snapshot.sendApplyNotifications()
        awaitTrue("playing again to hold again") { KeepAwake.level == AwakeLevel.Display }

        alive.value = false
        Snapshot.sendApplyNotifications()
        awaitTrue("a replaced player to let go") { KeepAwake.level == null }
        job.join()
    }
}
