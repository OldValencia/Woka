package com.woka.core.pdf

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Documents kept open for the grid and the viewer at once (R111-119), the worker's own bound. */
const val OPEN_DOCUMENTS = 8

/**
 * The documents the grid, the carousel and the viewer draw from, opened once per file (R111-119).
 * Without it every tile, every strip entry and every page would open its file again: an `OPEN` per
 * picture, and a hundred covers a hundred handles.
 *
 * Keyed on path, size and modification time, so an edited file is a new entry; the old one ages
 * out. At most [capacity] are kept, the least recently used is closed. Only an opened document is
 * kept: a password asked for, or a failure, is answered and asked again next time, since a file
 * can be replaced.
 *
 * **A password given to [unlock] is kept until Woka closes** (R111-102), in memory only and per
 * key, so the file opens again without asking and an edited file asks again. [open] passes it.
 *
 * **The open runs in the cache's own scope, not the caller's.** A tile scrolled away cancels its
 * caller, while a second tile may wait on the same open; cancelling the open would fail that one
 * too. The open finishes and is kept, and only the caller's wait is cancelled.
 *
 * **The map is guarded by a plain monitor, not a coroutine `Mutex`** (2026-12-11). Its callers
 * share `ImageBitmapCache.ioDispatcher`'s two threads in two ways: `PdfStillDecoder` blocks one in
 * `runBlocking` around [open], and the chip's `chipFor` suspends in [isProtected]. A `Mutex` hands
 * its lock to the next waiter, and a suspended chip waiter can only take it on one of those two
 * threads, both blocked waiting for that lock: every PDF stopped drawing, with nothing in the log.
 * Nothing suspends while the monitor is held, only map reads and writes, so there is no waiter to
 * hand anything to; the waits that do take time, for the worker's answer, are outside it.
 */
class PdfDocumentCache(private val engine: PdfEngine, private val capacity: Int = OPEN_DOCUMENTS) {

    private data class Key(val path: String, val length: Long, val modified: Long)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    /** In access order: the eldest is the least recently used. */
    private val entries = LinkedHashMap<Key, Deferred<PdfOpen>>(16, 0.75f, true)

    private val passwords = ConcurrentHashMap<Key, String>()

    private fun keyOf(file: File) = Key(file.absolutePath, file.length(), file.lastModified())

    suspend fun open(file: File, priority: PdfPriority): PdfOpen {
        val key = keyOf(file)
        val entry = synchronized(lock) {
            entries.getOrPut(key) {
                scope.async { engine.open(PdfSource.OnDisk(file), passwords[key], priority) }
            }
        }
        val opened = entry.await()
        if (opened !is PdfOpen.Opened) {
            synchronized(lock) { if (entries[key] === entry) entries.remove(key) }
            return opened
        }
        evictBeyondCapacity()
        return opened
    }

    /**
     * Opens [file] with [password]. On `Opened` the password is kept and the document becomes the
     * file's entry; a wrong password keeps nothing. Run in the cache's scope, as [open] runs.
     */
    suspend fun unlock(file: File, password: String): PdfOpen {
        val key = keyOf(file)
        val opened = scope.async { engine.open(PdfSource.OnDisk(file), password, PdfPriority.Visible) }.await()
        if (opened !is PdfOpen.Opened) return opened
        passwords[key] = password
        val replaced = synchronized(lock) { entries.put(key, CompletableDeferred(opened)) }
        (replaced?.takeIf { it.isCompleted }?.await() as? PdfOpen.Opened)?.document?.close()
        evictBeyondCapacity()
        return opened
    }

    /** Whether [file] needs a password: one is kept for it, or an open without one asks (R111-127). */
    suspend fun isProtected(file: File): Boolean =
        unlocked(file) || open(file, PdfPriority.Cover) == PdfOpen.NeedsPassword

    /** Whether [file], as it is now, was opened by a password: what is drawn from it stays off the disk. */
    fun unlocked(file: File): Boolean = passwords.containsKey(keyOf(file))

    /**
     * Closes the least recently used opened documents past [capacity]. One still opening is never
     * closed here: it is not old, and it has nothing to close yet.
     */
    private suspend fun evictBeyondCapacity() {
        val evicted = synchronized(lock) {
            val opened = entries.filterValues { it.isCompleted }
            val excess = opened.size - capacity
            if (excess <= 0) return@synchronized emptyList()
            opened.keys.take(excess).mapNotNull { key -> entries.remove(key) }
        }
        evicted.forEach { entry ->
            val opened = entry.await()
            if (opened is PdfOpen.Opened) opened.document.close()
        }
    }
}
