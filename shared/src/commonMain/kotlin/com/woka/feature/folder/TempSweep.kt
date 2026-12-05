package com.woka.feature.folder

import java.io.File

/** How long a temp has to lie untouched to count as left behind rather than being written. */
internal const val ORPHAN_AFTER_MS = 60_000L

/**
 * Deletes the `*.woka-tmp` in [dir] that a crash or a kill left behind (R110-008): every
 * failure inside the process deletes its own, so only a process that died mid-copy or mid-save
 * leaves one.
 *
 * Run when a folder opens, not on a timer: a timer cannot tell a slow 7 GB copy from a dead
 * one. Two things keep a live temp safe:
 * - one still being written is open, and [openTemp] opens it so that it cannot be deleted;
 * - one `replaceAtomically` has just closed, about to be renamed, is younger than
 *   [ORPHAN_AFTER_MS].
 *
 * Only [dir] itself, not its subfolders: a folder is swept when it is opened.
 */
internal fun sweepOrphanedTemps(dir: File, now: Long = System.currentTimeMillis()) {
    dir.listFiles { file -> file.isFile && file.name.endsWith(TEMP_SUFFIX) }.orEmpty()
        .filter { now - it.lastModified() > ORPHAN_AFTER_MS }
        .forEach { it.delete() }
}
