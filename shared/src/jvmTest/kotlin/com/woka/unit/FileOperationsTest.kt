package com.woka.unit

import com.woka.feature.folder.FileOperations
import com.woka.feature.folder.FileVerb
import com.woka.feature.folder.deleteBody
import com.woka.feature.folder.failureLine
import com.woka.support.awaitTrue
import kotlinx.coroutines.awaitCancellation
import java.io.File
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import java.nio.file.FileSystemException as NioFileSystemException

/**
 * The folder's operations queue (R110-008): one at a time and in order, a failure told and
 * survived, Cancel stopping the running one and dropping the rest.
 */
class FileOperationsTest {

    private val clip = File("D:/nowhere/clip.mkv").absolutePath

    @Test
    fun `a failed operation is told, and the next one still runs`() {
        FileOperations.submit(FileVerb.Copy, listOf(clip), after = {}) {
            throw FileSystemException(File(clip), reason = "file is in use")
        }
        awaitTrue("the failure line") { FileOperations.outcome == "Couldn't copy “clip.mkv”: file is in use" }
        val next = AtomicBoolean()
        FileOperations.submit(FileVerb.Copy, listOf(clip), after = { next.set(true) }) {}
        awaitTrue("the operation after the failure") { next.get() }
    }

    @Test
    fun `operations run one at a time, in the order asked`() {
        val order = Collections.synchronizedList(mutableListOf<Int>())
        val busy = AtomicInteger()
        val overlapped = AtomicBoolean()
        (1..3).forEach { n ->
            FileOperations.submit(FileVerb.Duplicate, listOf(clip), after = {}) {
                if (busy.incrementAndGet() > 1) overlapped.set(true)
                Thread.sleep(60)
                order += n
                busy.decrementAndGet()
            }
        }
        awaitTrue("three operations") { order.size == 3 }
        assertEquals(listOf(1, 2, 3), order.toList())
        assertFalse(overlapped.get(), "two operations ran at once")
    }

    @Test
    fun `cancel stops the running operation and drops the queued ones`() {
        val ended = AtomicInteger()
        val queuedRan = AtomicBoolean()
        FileOperations.submit(FileVerb.Copy, listOf(clip), after = { ended.incrementAndGet() }) { awaitCancellation() }
        FileOperations.submit(FileVerb.Move, listOf(clip), after = { ended.incrementAndGet() }) { queuedRan.set(true) }
        awaitTrue("one running, one queued") { FileOperations.running != null && FileOperations.queued == 1 }
        FileOperations.cancel()
        awaitTrue("both to end") { ended.get() == 2 }
        assertFalse(queuedRan.get(), "a queued operation ran after Cancel")
    }

    @Test
    fun `a failure names the reason the exception carries, and only that`() {
        assertEquals(
            "Couldn't delete “a.jpg”: Access is denied",
            failureLine(FileVerb.Delete, "“a.jpg”", NioFileSystemException("a.jpg", null, "Access is denied"))
        )
        assertEquals("Couldn't move 3 items", failureLine(FileVerb.Move, "3 items", IllegalStateException("D:/x -> E:/y")))
    }

    @Test
    fun `the question says where the files go`() {
        assertEquals(
            "“clip.mkv” will be moved to the Trash. You can restore it from there.",
            deleteBody(listOf(clip), toTrash = true)
        )
        assertEquals(
            "2 items will be deleted for good. This can't be undone.",
            deleteBody(listOf(clip, clip), toTrash = false)
        )
    }
}
