package com.woka.unit

import com.woka.core.data.ReadingPosition
import com.woka.core.data.WokaSettings
import com.woka.core.data.withFolderRestored
import com.woka.core.data.withReadingPosition
import com.woka.core.data.withoutFolder
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

private val json = Json { ignoreUnknownKeys = true }

/** Where a PDF was left (R111-120): written per path, swept with its folder, back with the undo. */
class ReadingPositionTest {

    private val report = ReadingPosition(page = 12, offset = 0.25f, across = 2, pages = 40)

    @Test
    fun `a position is written for its path and leaves the others`() {
        val other = ReadingPosition(page = 3, pages = 9)
        val settings = WokaSettings()
            .withReadingPosition("D:/Docs/b.pdf", other)
            .withReadingPosition("D:/Docs/a.pdf", report)
        assertEquals(mapOf("D:/Docs/b.pdf" to other, "D:/Docs/a.pdf" to report), settings.readingPositions)
    }

    @Test
    fun `a folder's unlink sweeps its positions and the undo brings them back`() {
        val before = WokaSettings(linkedFolders = listOf("D:/Docs"))
            .withReadingPosition("D:/Docs/a.pdf", report)
            .withReadingPosition("E:/Other/c.pdf", report)
        val swept = before.withoutFolder("D:/Docs", '/')
        assertEquals(setOf("E:/Other/c.pdf"), swept.readingPositions.keys)
        val restored = swept.withFolderRestored(before, "D:/Docs", '/')
        assertEquals(before.readingPositions, restored.readingPositions)
    }

    @Test
    fun `settings written before R111-120 read as no positions`() {
        assertEquals(emptyMap(), json.decodeFromString<WokaSettings>("{\"theme\":\"Dark\"}").readingPositions)
        val back = json.decodeFromString<WokaSettings>(json.encodeToString(WokaSettings().withReadingPosition("x", report)))
        assertEquals(report, back.readingPositions["x"])
    }
}
