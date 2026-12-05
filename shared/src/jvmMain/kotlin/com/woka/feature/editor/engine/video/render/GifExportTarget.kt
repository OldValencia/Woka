package com.woka.feature.editor.engine.video.render

import com.woka.feature.editor.engine.video.GifExportSource
import java.io.File
import java.nio.file.FileAlreadyExistsException
import java.nio.file.FileSystemException
import java.nio.file.Files

private val windowsName = Regex("(?i)(CON|PRN|AUX|NUL|COM[1-9¹²³]|LPT[1-9¹²³])(?:[.].*)?")
private val gifSuffix = Regex("(?i)([.]gif)+$")
private val invalidNameCharacters = setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

internal fun gifNameWithoutExtension(text: String): String = text.replace(gifSuffix, "")

internal fun gifBasename(text: String): String? {
    val name = gifNameWithoutExtension(text.trim())
    return name.takeIf {
        val units = if (windowsProvider()) it.length else it.encodeToByteArray().size
        it.isNotBlank() && units <= 240 && !it.endsWith('.') && !it.endsWith(' ') &&
            !windowsName.matches(it) && it.none { char -> char in invalidNameCharacters || char.code < 32 }
    }
}

internal fun gifDestination(source: File, basename: String, number: Int = 1): File {
    val suffix = if (number == 1) "" else " $number"
    return File(source.absoluteFile.parentFile, "$basename$suffix.gif")
}

internal fun proposedGifDestination(source: File, basename: String): File =
    generateSequence(1) { it + 1 }.map { gifDestination(source, basename, it) }.first { !it.exists() }

internal fun publishGif(source: GifExportSource, scratch: File, name: String, checkActive: () -> Unit): File {
    val basename = requireNotNull(gifBasename(name)) { "Enter a valid GIF file name." }
    for (number in generateSequence(1) { it + 1 }) {
        checkActive()
        source.checkSource()
        val target = gifDestination(source.file, basename, number)
        try {
            publishWithoutReplacing(scratch, target)
            return target
        } catch (_: FileAlreadyExistsException) {
            continue
        }
    }
    error("No available GIF file name.")
}

private fun publishWithoutReplacing(scratch: File, target: File) {
    try {
        Files.createLink(target.toPath(), scratch.toPath())
    } catch (failure: FileSystemException) {
        if (failure is FileAlreadyExistsException || !windowsProvider()) throw failure
        // On Windows this same-directory move uses the no-replace Windows mover.
        Files.move(scratch.toPath(), target.toPath())
    } catch (failure: UnsupportedOperationException) {
        if (!windowsProvider()) throw failure
        Files.move(scratch.toPath(), target.toPath())
    }
}

/** `.woka-gif-<pid>-…tmp`: the pid says whose it is, so a leftover can be told from a live encode. */
private val scratchName = Regex("""\.woka-gif-(\d+)-.*\.tmp""")

internal fun createGifScratch(folder: File): File =
    Files.createTempFile(folder.toPath(), ".woka-gif-${ProcessHandle.current().pid()}-", ".tmp").toFile()
        .also { it.deleteOnExit() }

/**
 * Removes the GIF scratch files a Woka process left in [folder] when it died mid-encode
 * (a killed process never runs `deleteOnExit`). Only files whose process is gone: another
 * running Woka may be writing its own.
 */
internal fun sweepGifScratch(folder: File) {
    folder.listFiles().orEmpty().forEach { file ->
        val pid = scratchName.matchEntire(file.name)?.groupValues?.get(1)?.toLongOrNull() ?: return@forEach
        if (ProcessHandle.of(pid).isEmpty) file.delete()
    }
}

private fun windowsProvider(): Boolean = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
