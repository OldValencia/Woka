package com.woka.feature.folder

import com.sun.nio.file.ExtendedOpenOption
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.OutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.OpenOption
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/** What a file is written under until it is whole; no reader takes it for media. */
internal const val TEMP_SUFFIX = ".woka-tmp"

/** How much is copied between two looks at Cancel: stopping takes at most one chunk. */
private const val CHUNK_BYTES = 1 shl 20

internal fun tempOf(target: File) = File(target.parentFile, "${target.name}$TEMP_SUFFIX")

/**
 * [source] copied to [target] so that **no one sees the copy before it is whole**.
 *
 * `copyTo` wrote straight under the final name, and the folder's watch put the tile up the
 * moment the file appeared. A 4 GB `mkv` duplicated and opened at once was read while still
 * short: its header declares the whole Segment, the file did not yet hold it, and the editor
 * refused it as a stream it cannot keep an edit in (reported 2026-11-10). The player would
 * have played it cut off the same way.
 *
 * So a file is written as `<name>.woka-tmp` beside the target — the temp `replaceAtomically`
 * uses, and the one `targetFor` reserves — and moved onto its name when complete. A folder is
 * filled file by file the same way, so each file in it appears whole. The temp is deleted on
 * every failure, including Cancel.
 *
 * **In chunks rather than `copyTo`** (R110-008): [progress] hears every chunk written, for the
 * status pill, and Cancel is looked at between chunks.
 */
internal suspend fun copyWhole(source: File, target: File, progress: (Long) -> Unit = {}) {
    if (source.isDirectory) {
        target.mkdirs()
        source.listFiles().orEmpty().forEach { child -> copyWhole(child, File(target, child.name), progress) }
        return
    }
    val temp = tempOf(target)
    try {
        copyBytes(source, temp, progress)
        moveOnto(temp, target)
    } catch (e: Throwable) {
        temp.delete()
        throw e
    }
}

private val onWindows = System.getProperty("os.name").lowercase().startsWith("windows")

/**
 * [temp] opened for writing so that **no one deletes or renames it while it is open** — what
 * keeps a copy in flight safe from [sweepOrphanedTemps]. Windows' classic file API denies both
 * by itself, and GraalVM's runtime uses it; JetBrains Runtime opens `java.io` streams through
 * NIO, which allows both (measured 2026-12-05), so the denial is asked for by name.
 */
internal fun openTemp(temp: File): OutputStream {
    val options = listOfNotNull<OpenOption>(
        StandardOpenOption.CREATE,
        StandardOpenOption.TRUNCATE_EXISTING,
        StandardOpenOption.WRITE,
        ExtendedOpenOption.NOSHARE_DELETE.takeIf { onWindows }
    )
    return Files.newOutputStream(temp.toPath(), *options.toTypedArray())
}

private suspend fun copyBytes(source: File, temp: File, progress: (Long) -> Unit) {
    val context = currentCoroutineContext()
    val buffer = ByteArray(CHUNK_BYTES)
    source.inputStream().use { input ->
        openTemp(temp).use { output ->
            while (true) {
                context.ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                progress(read.toLong())
            }
        }
    }
}

/**
 * One step where the filesystem allows it — it does within a folder — else a plain rename.
 * `ATOMIC_MOVE` replaces a file that holds the name on Windows (checked 2026-12-05), which is
 * why every caller reserves the name first.
 */
private fun moveOnto(temp: File, target: File) {
    try {
        Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(temp.toPath(), target.toPath())
    }
}

/** What a copy of [file] will write: a folder's files, walked. */
internal fun bytesOf(file: File): Long =
    if (file.isDirectory) file.walkTopDown().filter { it.isFile }.sumOf { it.length() } else file.length()
