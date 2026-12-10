package com.woka.probe

import java.io.File
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG

private const val MB = 1024L * 1024L

private val OS = System.getProperty("os.name").lowercase()

/**
 * The process's resident memory and its peak, in MB — native memory included, which is where
 * PDFium's pages live. Each OS names it differently:
 * - Windows: working set and peak working set, `K32GetProcessMemoryInfo`;
 * - Linux: `VmRSS` and `VmHWM` from `/proc/self/status`;
 * - macOS: `ps -o rss=` now, `getrusage`'s `ru_maxrss` (bytes there) for the peak.
 */
internal fun workingSetMb(): Pair<Long, Long> = when {
    OS.startsWith("windows") -> windowsWorkingSet()
    OS.startsWith("linux") -> linuxResident()
    OS.startsWith("mac") -> macResident()
    else -> error("no working-set reading for '$OS'")
}

private fun windowsWorkingSet(): Pair<Long, Long> = Arena.ofConfined().use { arena ->
    val kernel = SymbolLookup.libraryLookup("kernel32", arena)
    val linker = Linker.nativeLinker()
    val current = linker.downcallHandle(
        kernel.find("GetCurrentProcess").orElseThrow(),
        FunctionDescriptor.of(ADDRESS)
    )
    val info = linker.downcallHandle(
        kernel.find("K32GetProcessMemoryInfo").orElseThrow(),
        FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT)
    )
    val counters = arena.allocate(72)
    counters.set(JAVA_INT, 0, 72)
    info.invokeWithArguments(current.invokeWithArguments() as MemorySegment, counters, 72)
    val peak = counters.get(JAVA_LONG, 8) / MB
    val now = counters.get(JAVA_LONG, 16) / MB
    now to peak
}

/** `/proc/self/status` gives both in kB: `VmRSS` now, `VmHWM` the high-water mark. */
private fun linuxResident(): Pair<Long, Long> {
    val lines = File("/proc/self/status").readLines()
    fun kb(key: String): Long = lines.first { it.startsWith("$key:") }
        .substringAfter(':')
        .trim()
        .substringBefore(' ')
        .toLong()
    return kb("VmRSS") / 1024 to kb("VmHWM") / 1024
}

private fun macResident(): Pair<Long, Long> {
    val pid = ProcessHandle.current().pid().toString()
    val ps = ProcessBuilder("ps", "-o", "rss=", "-p", pid).start()
    val nowKb = ps.inputStream.bufferedReader().readText().trim().toLong()
    ps.waitFor()
    return nowKb / 1024 to peakResidentBytes() / MB
}

/**
 * `getrusage(RUSAGE_SELF)`'s `ru_maxrss`, which follows two `struct timeval`s (16 bytes each on a
 * 64-bit system). macOS reports it in bytes; Linux would report kB, but Linux reads `/proc`.
 */
private fun peakResidentBytes(): Long = Arena.ofConfined().use { arena ->
    val linker = Linker.nativeLinker()
    val getrusage = linker.downcallHandle(
        linker.defaultLookup().find("getrusage").orElseThrow(),
        FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS)
    )
    val usage = arena.allocate(RUSAGE_BYTES)
    getrusage.invokeWithArguments(RUSAGE_SELF, usage)
    usage.get(JAVA_LONG, MAXRSS_OFFSET)
}

private const val RUSAGE_SELF = 0
private const val RUSAGE_BYTES = 256L
private const val MAXRSS_OFFSET = 32L
