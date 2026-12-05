package com.woka.feature.folder

import java.io.File
import java.io.IOException

/**
 * Where a copy of [file] lands in [dir] — **its own name, unless something is already
 * there** — reserved before it is returned.
 *
 * This is a data-loss guard, not a naming convenience, and it covers two cases with one
 * rule because they were two ways to lose a photograph:
 *
 * - **Copying onto itself.** `File.copyTo(overwrite = true)` deleted the target *before*
 *   it opened the source, so for the file's own folder the original was removed and the
 *   read then failed (reported 2026-09-03).
 * - **Landing on someone else's file.** A copy silently replaced a different photograph
 *   that shared its name. A move did the same until R110-008: on Windows its fallback's
 *   `ATOMIC_MOVE` replaces whatever holds the name, then the source was deleted.
 *
 * The guard lives here rather than in the context menu because the menu is not the only
 * caller and the next one will not remember.
 */
internal fun targetFor(dir: File, file: File): File =
    reserveName(dir, file, sequenceOf(file.name) + copyNames(file))

/**
 * `photo copy.jpg`, then `photo copy 1.jpg` — the name Duplicate has always given, reserved
 * like [targetFor]'s.
 */
internal fun copyNameBeside(dir: File, file: File): File = reserveName(dir, file, copyNames(file))

private fun copyNames(file: File): Sequence<String> {
    val stem = file.nameWithoutExtension
    val ext = file.extension
    fun named(suffix: String) = if (ext.isNotEmpty()) "$stem copy$suffix.$ext" else "$stem copy$suffix"
    return sequenceOf(named("")) + generateSequence(1) { it + 1 }.map { named(" $it") }
}

/**
 * The first of [names] in [dir] that nobody holds, **taken before anyone else can pick it**
 * (R110-008).
 *
 * Checking that a name was free was not enough: a second Duplicate of a 7 GB film, pressed
 * while the first was still writing `… copy.mkv.woka-tmp`, found `… copy.mkv` free, took
 * it, and failed to overwrite the first one's open temp. So the name is claimed with a
 * filesystem call that is atomic — the temp made with `createNewFile`, a folder with `mkdir`
 * — and two copies cannot claim one name, in one Woka or in two.
 *
 * For a file the temp comes first and the final name is checked after it. A copy in flight
 * holds either its temp or, once renamed, its final name — the rename is atomic — so a claim
 * that wins the temp and then finds the final name free has it to itself.
 *
 * **Rejected: a unique temp name** (a UUID, a time). Both copies would still pick
 * `copy.mkv`, and the second rename would replace the first copy rather than fail: the temp
 * named after its target *is* the lock on that name.
 */
private fun reserveName(dir: File, file: File, names: Sequence<String>): File =
    names.map { File(dir, it) }.first { target -> if (file.isDirectory) claimFolder(target) else claimFile(target) }

private fun claimFile(target: File): Boolean {
    val temp = tempOf(target)
    if (!temp.createNewFile()) return false
    if (!target.exists()) return true
    temp.delete()
    return false
}

/** `mkdir` says false both for a taken name and for a folder it cannot make; only one moves on. */
private fun claimFolder(target: File): Boolean {
    if (target.mkdir()) return true
    if (target.exists()) return false
    throw IOException("Couldn't create the folder ${target.absolutePath}")
}

/** Gives up what [targetFor] or [copyNameBeside] reserved and nothing was written into. */
internal fun releaseName(target: File) {
    if (target.isDirectory) target.delete() else tempOf(target).delete()
}
