package com.woka.integration

import com.sun.nio.file.ExtendedOpenOption
import com.woka.feature.folder.FolderActions
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What Cancel and a taken name leave behind (R110-008): a cancelled copy takes back the name
 * it reserved — no temp, no target, no half-filled folder — and a move keeps its source until
 * the whole item is across. A move onto a taken name keeps both, as a copy always has.
 */
class FolderCopyCancelTest {

    private val dir: File = Files.createTempDirectory("woka-copy-cancel").toFile()
    private val elsewhere = File(dir, "elsewhere").apply { mkdirs() }

    @AfterTest
    fun clean() {
        dir.deleteRecursively()
    }

    /** Three chunks' worth, so a Cancel after the first lands mid-file. */
    private fun film(parent: File = dir, name: String = "film.mkv"): File =
        File(parent, name).apply { writeBytes(ByteArray(3 shl 20) { (it * 7).toByte() }) }

    private fun leftovers(): List<File> = dir.walkTopDown().filter { it.name.endsWith(".woka-tmp") }.toList()

    /** Runs [operation] and cancels it from its own progress, once the first chunk is written. */
    private fun cancelledMidway(operation: suspend ((Long) -> Unit) -> Unit) = runBlocking {
        lateinit var job: Job
        job = launch(Dispatchers.IO, start = CoroutineStart.LAZY) { operation { job.cancel() } }
        job.start()
        job.join()
    }

    @Test
    fun `a cancelled duplicate leaves neither a temp nor a copy`() {
        val file = film()
        cancelledMidway { FolderActions.duplicateFiles(listOf(file.absolutePath), it) }
        assertFalse(File(dir, "film copy.mkv").exists(), "a cut-off copy is under the name")
        assertEquals(emptyList(), leftovers())
    }

    @Test
    fun `a cancelled folder copy takes back the folder it made`() {
        val shoot = File(dir, "shoot").apply { mkdirs() }
        film(shoot, "a.mkv")
        film(shoot, "b.mkv")
        cancelledMidway { FolderActions.copyFiles(listOf(shoot.absolutePath), elsewhere.absolutePath, it) }
        assertFalse(File(elsewhere, "shoot").exists(), "half a folder was left behind")
        assertEquals(emptyList(), leftovers())
    }

    /**
     * A source held open without delete sharing cannot be renamed on Windows, so the move takes
     * its copy path — the one a move to another volume takes. A plain stream is not enough: on
     * JetBrains Runtime it shares delete, and the rename goes through.
     */
    @Test
    fun `a cancelled move that had to copy keeps the source`() {
        val file = film()
        val bytes = file.readBytes()
        FileChannel.open(file.toPath(), StandardOpenOption.READ, ExtendedOpenOption.NOSHARE_DELETE).use {
            cancelledMidway { FolderActions.moveFiles(listOf(file.absolutePath), elsewhere.absolutePath, it) }
        }
        assertContentEquals(bytes, file.readBytes(), "the source was touched")
        assertFalse(File(elsewhere, "film.mkv").exists())
        assertEquals(emptyList(), leftovers())
    }

    @Test
    fun `a move onto a taken name keeps both`() = runBlocking {
        val theirs = File(elsewhere, "photo.jpg").apply { writeText("theirs") }
        val mine = File(dir, "photo.jpg").apply { writeText("mine") }
        FolderActions.moveFiles(listOf(mine.absolutePath), elsewhere.absolutePath)
        assertEquals("theirs", theirs.readText(), "the file that held the name was replaced")
        assertEquals("mine", File(elsewhere, "photo copy.jpg").readText())
        assertFalse(mine.exists())
        assertEquals(emptyList(), leftovers())
    }

    @Test
    fun `a folder moved onto a taken name keeps both`() = runBlocking {
        File(elsewhere, "shoot").mkdirs()
        val shoot = File(dir, "shoot").apply { mkdirs() }
        File(shoot, "clip.txt").writeText("moved")
        FolderActions.moveFiles(listOf(shoot.absolutePath), elsewhere.absolutePath)
        assertEquals("moved", File(elsewhere, "shoot copy/clip.txt").readText())
        assertTrue(File(elsewhere, "shoot").list().orEmpty().isEmpty(), "the folder that held the name was filled")
        assertFalse(shoot.exists())
    }
}
