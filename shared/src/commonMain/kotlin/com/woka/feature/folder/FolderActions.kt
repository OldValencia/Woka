package com.woka.feature.folder

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.io.File

/**
 * The filesystem half of the folder's operations. Copy, Move and Duplicate report bytes
 * written to `progress` and stop between chunks on Cancel (R110-008); what each leaves
 * behind on a failure or a Cancel is [copyItem]'s.
 */
object FolderActions {
    /** Whether Delete goes to the Trash — what `DeleteFilesDialog` asks about. */
    val trashAvailable: Boolean
        get() = Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.MOVE_TO_TRASH)

    /** Where a deleted file goes. Tests point it at a plain delete, so a run leaves the Trash alone. */
    internal var moveToTrash: (File) -> Unit = { Desktop.getDesktop().moveToTrash(it) }

    suspend fun deleteFiles(paths: List<String>) = withContext(Dispatchers.IO) {
        val toTrash = trashAvailable
        paths.forEach { path ->
            val file = File(path)
            if (file.exists()) {
                if (toTrash) {
                    moveToTrash(file)
                } else {
                    if (file.isDirectory) file.deleteRecursively() else file.delete()
                }
            }
        }
    }

    suspend fun duplicateFiles(paths: List<String>, progress: (Long) -> Unit = {}) = withContext(Dispatchers.IO) {
        paths.forEach { path ->
            val file = File(path)
            if (file.exists()) {
                // Whole or not at all, so the tile never opens on half a file.
                copyItem(file, copyNameBeside(file.parentFile, file), progress)
            }
        }
    }

    suspend fun createFolder(parentPath: String, name: String) = withContext(Dispatchers.IO) {
        var folderName = name
        var newFile = File(parentPath, folderName)
        var counter = 1
        while (newFile.exists()) {
            folderName = "$name $counter"
            newFile = File(parentPath, folderName)
            counter++
        }
        newFile.mkdirs()
    }

    suspend fun moveFiles(paths: List<String>, destinationPath: String, progress: (Long) -> Unit = {}) =
        withContext(Dispatchers.IO) {
            val destDir = File(destinationPath)
            if (destDir.exists() && destDir.isDirectory) {
                paths.forEach { path ->
                    val file = File(path)
                    // Moving a file into the folder it is already in is nothing to do, and
                    // saying so beats relying on `renameTo` to no-op: the fallback below
                    // copies and then **deletes the source**, which for a self-move is the
                    // same catastrophe `copyFiles` had.
                    if (file.exists() && !isSamePlace(destDir, file)) moveItem(file, destDir, progress)
                }
            }
        }

    suspend fun renameFile(path: String, newName: String) = withContext(Dispatchers.IO) {
        val file = File(path)
        if (file.exists()) {
            val newFile = File(file.parentFile, newName)
            if (!newFile.exists()) {
                file.renameTo(newFile)
            }
        }
    }

    suspend fun copyFiles(paths: List<String>, destinationPath: String, progress: (Long) -> Unit = {}) =
        withContext(Dispatchers.IO) {
            val destDir = File(destinationPath)
            if (destDir.exists() && destDir.isDirectory) {
                paths.forEach { path ->
                    val file = File(path)
                    // `targetFor` has reserved a free name, so there is nothing there to
                    // overwrite — and whole, so the tile never opens on a copy still being written.
                    if (file.exists()) copyItem(file, targetFor(destDir, file), progress)
                }
            }
        }
}

/**
 * A rename where the volume allows it, else a copy and then the source deleted — **only
 * once the whole item is across**, so a failed or cancelled move leaves the source as it was.
 * The name is reserved like a copy's: a file already holding it stays, the moved one becomes
 * `… copy` (R110-008).
 */
private suspend fun moveItem(file: File, destDir: File, progress: (Long) -> Unit) {
    val target = targetFor(destDir, file)
    // A reserved folder is an empty one, and `renameTo` will not land on it.
    if (file.isDirectory) target.delete()
    if (file.renameTo(target)) {
        if (!file.isDirectory) releaseName(target)
        return
    }
    if (file.isDirectory) target.mkdir()
    copyItem(file, target, progress)
    if (file.isDirectory) file.deleteRecursively() else file.delete()
}

/**
 * [file] copied whole into the [target] reserved for it. A failure or Cancel takes the
 * reservation back: a file's temp is gone already (`copyWhole`), and a folder this
 * operation made is deleted with what was copied into it.
 */
private suspend fun copyItem(file: File, target: File, progress: (Long) -> Unit) {
    try {
        copyWhole(file, target, progress)
    } catch (e: Throwable) {
        if (file.isDirectory) target.deleteRecursively() else releaseName(target)
        throw e
    }
}

/** Whether [dir] is the folder [file] already sits in, compared canonically. */
private fun isSamePlace(dir: File, file: File): Boolean =
    runCatching { dir.canonicalFile == file.parentFile?.canonicalFile }.getOrDefault(false)
