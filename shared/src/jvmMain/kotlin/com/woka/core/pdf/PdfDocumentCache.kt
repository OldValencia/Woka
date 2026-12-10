package com.woka.core.pdf

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/** Documents kept open for the grid and the viewer at once (R111-119), the worker's own bound. */
const val OPEN_DOCUMENTS = 8

/**
 * The documents the grid, the carousel and the viewer draw from, opened once per file (R111-119).
 * Without it every tile, every strip entry and every page would open its file again: an `OPEN` per
 * picture, and a hundred covers a hundred handles.
 *
 * Keyed on path, size and modification time, so an edited file is a new entry; the old one ages
 * out. At most [capacity] are kept, the least recently used is closed. Only an opened document is
 * kept: a password asked for, or a failure, is answered and asked again next time, since R111-102
 * answers a password and a file can be replaced.
 *
 * **The open runs in the cache's own scope, not the caller's.** A tile scrolled away cancels its
 * caller, while a second tile may wait on the same open; cancelling the open would fail that one
 * too. The open finishes and is kept, and only the caller's wait is cancelled.
 */
class PdfDocumentCache(private val engine: PdfEngine, private val capacity: Int = OPEN_DOCUMENTS) {

    private data class Key(val path: String, val length: Long, val modified: Long)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    /** In access order: the eldest is the least recently used. */
    private val entries = LinkedHashMap<Key, Deferred<PdfOpen>>(16, 0.75f, true)

    suspend fun open(file: File, priority: PdfPriority): PdfOpen {
        val key = Key(file.absolutePath, file.length(), file.lastModified())
        val entry = mutex.withLock {
            entries.getOrPut(key) {
                scope.async { engine.open(PdfSource.OnDisk(file), priority = priority) }
            }
        }
        val opened = entry.await()
        if (opened !is PdfOpen.Opened) {
            mutex.withLock { if (entries[key] === entry) entries.remove(key) }
            return opened
        }
        evictBeyondCapacity()
        return opened
    }

    /**
     * Closes the least recently used opened documents past [capacity]. One still opening is never
     * closed here: it is not old, and it has nothing to close yet.
     */
    private suspend fun evictBeyondCapacity() {
        val evicted = mutex.withLock {
            val opened = entries.filterValues { it.isCompleted }
            val excess = opened.size - capacity
            if (excess <= 0) return@withLock emptyList()
            opened.keys.take(excess).mapNotNull { key -> entries.remove(key) }
        }
        evicted.forEach { entry ->
            val opened = entry.await()
            if (opened is PdfOpen.Opened) opened.document.close()
        }
    }
}
