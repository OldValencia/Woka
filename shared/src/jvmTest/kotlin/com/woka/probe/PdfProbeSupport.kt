package com.woka.probe

import java.awt.image.BufferedImage
import java.io.File
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG
import kotlin.math.abs
import kotlin.math.max

/** What one engine did with one document (R111-001). Times in milliseconds. */
internal data class EngineReport(
    val engine: String,
    val failure: String? = null,
    val openMs: Long = 0,
    val pages: Int = 0,
    val renderMs: List<Long> = emptyList(),
    val thumbMs: Long = 0,
    val textMs: Long = 0,
    val text: String = "",
    val links: Int = 0,
    val outline: Int = 0,
    val firstPage: BufferedImage? = null,
    val lastPage: BufferedImage? = null,
    val throughMs: Long? = null
)

/** One engine, as the probe drives it: open, render [renderPages] pages at 144 DPI, read. */
internal interface ProbeEngine {
    val name: String
    fun measure(file: File, password: String?, renderPages: Int, through: Boolean): EngineReport
}

internal const val RENDER_SCALE = 2f
internal const val THUMB_EDGE = 256f

internal fun <T> timed(block: () -> T): Pair<T, Long> {
    val start = System.nanoTime()
    val value = block()
    return value to (System.nanoTime() - start) / 1_000_000
}

internal fun thumbScale(widthPt: Float, heightPt: Float): Float = THUMB_EDGE / max(widthPt, heightPt)

private const val POLISH = "ąćęłńóśźżĄĆĘŁŃÓŚŹŻ"

internal fun polishLetters(text: String): Int = text.count { it in POLISH }

/**
 * How much of two engines' text is the same, ignoring whitespace and order: the shared share of
 * a character multiset. 100 % with different line breaks is agreement; a font whose glyphs map to
 * nothing in one engine shows up as a drop.
 */
internal fun textAgreement(a: String, b: String): String {
    val left = a.filterNot { it.isWhitespace() }.groupingBy { it }.eachCount()
    val right = b.filterNot { it.isWhitespace() }.groupingBy { it }.eachCount()
    val total = max(left.values.sum(), right.values.sum())
    if (total == 0) return "no text"
    val shared = left.entries.sumOf { (char, count) -> minOf(count, right[char] ?: 0) }
    return "%.1f %%".format(shared * 100.0 / total)
}

/**
 * Share of pixels whose RGB differs by more than 32 on any channel, both images flattened on white
 * as a viewer shows a page. Anti-aliasing stays under a few percent; a missing image or font does not.
 */
internal fun pixelsDiffering(a: BufferedImage?, b: BufferedImage?): String {
    if (a == null || b == null) return "—"
    if (abs(a.width - b.width) > 1 || abs(a.height - b.height) > 1) {
        return "size ${a.width}×${a.height} vs ${b.width}×${b.height}"
    }
    val width = minOf(a.width, b.width)
    val height = minOf(a.height, b.height)
    var differing = 0L
    for (y in 0 until height) for (x in 0 until width) {
        if (differs(onWhite(a.getRGB(x, y)), onWhite(b.getRGB(x, y)))) differing++
    }
    return "%.2f %%".format(differing * 100.0 / (width.toLong() * height))
}

private fun differs(a: Int, b: Int): Boolean =
    (0..16 step 8).any { shift -> abs((a shr shift and 0xFF) - (b shr shift and 0xFF)) > 32 }

private fun onWhite(argb: Int): Int {
    val alpha = argb ushr 24
    fun channel(shift: Int) = ((argb shr shift and 0xFF) * alpha + 255 * (255 - alpha)) / 255
    return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

/** Working set and its peak, in MB, through `K32GetProcessMemoryInfo` — native memory included. */
internal fun workingSetMb(): Pair<Long, Long> = Arena.ofConfined().use { arena ->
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
    val peak = counters.get(JAVA_LONG, 8) / (1024 * 1024)
    val now = counters.get(JAVA_LONG, 16) / (1024 * 1024)
    now to peak
}
