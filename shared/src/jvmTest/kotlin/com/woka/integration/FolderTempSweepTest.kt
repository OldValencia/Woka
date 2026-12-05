package com.woka.integration

import com.woka.feature.folder.ORPHAN_AFTER_MS
import com.woka.feature.folder.openTemp
import com.woka.feature.folder.sweepOrphanedTemps
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Temps a crash left behind go when their folder opens (R110-008); one being written, or one
 * just written and about to be renamed, stays.
 */
class FolderTempSweepTest {

    private val dir: File = Files.createTempDirectory("woka-temp-sweep").toFile()
    private val longAgo = System.currentTimeMillis() - ORPHAN_AFTER_MS * 5

    @AfterTest
    fun clean() {
        dir.deleteRecursively()
    }

    private fun temp(name: String, modified: Long? = longAgo) =
        File(dir, name).apply {
            writeText("partial")
            if (modified != null) setLastModified(modified)
        }

    @Test
    fun `an old temp nobody holds is swept`() {
        val orphan = temp("film copy.mkv.woka-tmp")
        sweepOrphanedTemps(dir)
        assertFalse(orphan.exists())
    }

    @Test
    fun `a fresh temp stays`() {
        val fresh = temp("photo.jpg.woka-tmp", modified = null)
        sweepOrphanedTemps(dir)
        assertTrue(fresh.exists(), "a temp about to be renamed was swept")
    }

    /** Held the way a copy holds it, which is not how a plain stream does on every runtime. */
    @Test
    fun `an old temp still open for writing stays`() {
        val written = File(dir, "big.mkv.woka-tmp")
        openTemp(written).use {
            written.setLastModified(longAgo)
            sweepOrphanedTemps(dir)
            assertTrue(written.exists(), "a copy in flight lost its temp")
        }
    }

    @Test
    fun `media and subfolders are left alone`() {
        val photo = temp("photo.jpg")
        val nested = File(File(dir, "inner").apply { mkdirs() }, "a.woka-tmp")
        nested.writeText("partial")
        nested.setLastModified(longAgo)
        sweepOrphanedTemps(dir)
        assertTrue(photo.exists() && nested.exists())
    }
}
