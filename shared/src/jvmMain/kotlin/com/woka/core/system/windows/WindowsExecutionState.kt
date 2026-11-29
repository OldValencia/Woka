package com.woka.core.system.windows

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout
import java.lang.invoke.MethodHandle

/**
 * Kernel32 `SetThreadExecutionState` (RD-802): tells Windows that the system, and
 * optionally the display, is in use, so idle sleep and the screen timeout do not fire.
 *
 * **The state belongs to the calling thread** and holds until that thread changes or
 * clears it, or ends — so every call must come from one long-lived thread, which
 * `KeepAwake` guarantees. Not `PowerCreateRequest`/`PowerSetRequest`: a handle to
 * keep, a reason struct to build and a close to remember, for the same two switches.
 */
internal object WindowsExecutionState {

    private const val ES_CONTINUOUS = 0x80000000.toInt()
    private const val ES_SYSTEM_REQUIRED = 0x00000001
    private const val ES_DISPLAY_REQUIRED = 0x00000002

    private val handle: MethodHandle? by lazy {
        runCatching {
            val kernel32 = SymbolLookup.libraryLookup("Kernel32.dll", Arena.global())
            val symbol = kernel32.find("SetThreadExecutionState").orElseThrow()
            Linker.nativeLinker().downcallHandle(
                symbol,
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT)
            )
        }.onFailure { it.printStackTrace() }.getOrNull()
    }

    /**
     * Keeps the system awake, and the display on as well when [display]; both false
     * clears what this thread asked for. Returns false when the call failed.
     */
    fun set(system: Boolean, display: Boolean): Boolean {
        val call = handle ?: return false
        val flags = ES_CONTINUOUS or
            (if (system) ES_SYSTEM_REQUIRED else 0) or
            (if (display) ES_DISPLAY_REQUIRED else 0)
        // Zero is the documented failure; anything else is the previous state.
        return (call.invokeExact(flags) as Int) != 0
    }
}
