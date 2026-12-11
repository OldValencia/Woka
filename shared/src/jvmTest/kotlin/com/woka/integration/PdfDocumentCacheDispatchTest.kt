package com.woka.integration

import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfPriority
import com.woka.support.PdfTestEngines
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** Rounds of the grid's mix; the hang showed in the first few on the author's folder. */
private const val ROUNDS = 30

/** Files per round, past the cache's bound so it closes some while others open. */
private const val FILES = 12

/** Long enough for every round on a slow machine, far short of a hang. */
private const val DEADLINE_MS = 60_000L

/**
 * The cache under the grid's own mix of callers (2026-12-11): on `ImageBitmapCache.ioDispatcher`'s
 * two threads, `PdfStillDecoder` blocks one in `runBlocking` around [PdfDocumentCache.open], while
 * the chip's `chipFor` suspends in it on the same two threads. A coroutine `Mutex` handed its lock
 * to a suspended chip that had no thread to run on, both threads blocked waiting for that lock, and
 * every PDF in the app stopped drawing, without a word in the log.
 */
class PdfDocumentCacheDispatchTest {

    private val engines = PdfTestEngines(Files.createTempDirectory("woka-pdf-dispatch").toFile())
    private val callers = CoroutineScope(SupervisorJob())

    @AfterTest
    fun close() {
        callers.cancel()
        engines.close()
    }

    @Test
    fun `blocking and suspending callers on two threads never wedge the cache`() {
        val twoThreads = Dispatchers.IO.limitedParallelism(2)
        val cache = PdfDocumentCache(engines.fake(threads = 4), capacity = 4)
        val all = callers.launch {
            repeat(ROUNDS) { round ->
                val files = (1..FILES).map { engines.file("r${round}f$it") }
                files.flatMap { file ->
                    listOf(
                        launch(twoThreads) { cache.isProtected(file) },
                        launch(twoThreads) { runBlocking { cache.open(file, PdfPriority.Cover) } }
                    )
                }.joinAll()
            }
        }
        // `join` alone gives up at the deadline: a wedged caller never answers a cancellation.
        val finished = runBlocking { withTimeoutOrNull(DEADLINE_MS) { all.join() } } != null
        assertTrue(finished, "the cache wedged with the grid's callers on two threads")
    }
}
