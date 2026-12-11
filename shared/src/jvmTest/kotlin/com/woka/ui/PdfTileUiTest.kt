package com.woka.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.woka.core.pdf.PdfDocumentCache
import com.woka.core.pdf.PdfOpen
import com.woka.core.system.BundledNatives
import com.woka.core.ui.components.FolderCardPreview
import com.woka.core.ui.components.LOCK_GLYPH_TAG
import com.woka.core.ui.components.PAGE_GLYPH_TAG
import com.woka.core.ui.components.tileChipOf
import com.woka.core.ui.icons.Icons
import com.woka.core.utils.countFrames
import com.woka.core.utils.loadStillCover
import com.woka.support.PDF_FIXTURE_PASSWORD
import com.woka.support.PdfFixtures
import com.woka.support.onUi
import com.woka.support.startKoinOnce
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.koin.core.context.GlobalContext
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Long enough for a junk file's decode to answer, and for the glyph to have appeared. */
private const val DECODE_MS = 5_000L

/**
 * A PDF's tile in the grid (R111-119): page 1 when the file reads, a torn page when it does
 * not — and the glyph only once the decode has answered, never while it runs. A protected file
 * shows a lock, before and after its password (R111-127).
 */
@OptIn(ExperimentalTestApi::class)
class PdfTileUiTest {

    private val folder = Files.createTempDirectory("woka-pdf-tile").toFile()
    private val fixtures = PdfFixtures(folder)

    @BeforeTest
    fun startEngine() {
        startKoinOnce()
    }

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    /** With the chip the grid probes for it: the glyph follows the chip (R111-127). */
    private fun ComposeUiTest.tile(file: File) {
        val chip = runBlocking { tileChipOf(file) }
        setContent {
            FolderCardPreview(
                isDir = false,
                file = file,
                previews = emptyList(),
                modifier = Modifier.size(240.dp, 150.dp),
                chip = chip
            )
        }
    }

    private fun assumeWorker() {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
    }

    private fun ComposeUiTest.showsLock() {
        waitUntil(timeoutMillis = DECODE_MS) { onAllNodesWithTag(LOCK_GLYPH_TAG).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag(LOCK_GLYPH_TAG).assertIsDisplayed()
        onNodeWithTag(PAGE_GLYPH_TAG).assertDoesNotExist()
    }

    private fun ComposeUiTest.glyphShows(): Boolean =
        onAllNodesWithTag(PAGE_GLYPH_TAG).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `a file that is not a PDF shows a torn page once its decode answered`() = onUi {
        tile(fixtures.junk)
        waitUntil(timeoutMillis = DECODE_MS) { glyphShows() }

        onNodeWithTag(PAGE_GLYPH_TAG).assertIsDisplayed()
    }

    /**
     * A drawn page carries no semantics to wait for, so the page is decoded first: the tile's
     * own decode then answers from the cover cache, and the glyph is given the same time to
     * appear that the junk file needed.
     */
    @Test
    fun `a readable PDF shows its page and no glyph`() = onUi {
        assumeWorker()
        assertNotNull(runBlocking { loadStillCover(fixtures.plain) }, "page 1 did not decode")
        tile(fixtures.plain)
        runCatching { waitUntil(timeoutMillis = DECODE_MS) { glyphShows() } }

        onNodeWithTag(PAGE_GLYPH_TAG).assertDoesNotExist()
    }

    @Test
    fun `a protected PDF shows a lock and its chip says so`() = onUi {
        assumeWorker()
        assertEquals(Icons.Static.Lock, runBlocking { tileChipOf(fixtures.locked) }?.glyph)
        tile(fixtures.locked)
        showsLock()
    }

    @Test
    fun `opened by its password it still shows no page in the grid`() = onUi {
        assumeWorker()
        val documents: PdfDocumentCache = GlobalContext.get().get()
        assertIs<PdfOpen.Opened>(runBlocking { documents.unlock(fixtures.locked, PDF_FIXTURE_PASSWORD) })
        assertNull(runBlocking { loadStillCover(fixtures.locked) }, "page 1 of a protected file")
        assertEquals(1, runBlocking { countFrames(fixtures.locked) }, "its pages counted in the caption")
        tile(fixtures.locked)
        showsLock()
    }
}
