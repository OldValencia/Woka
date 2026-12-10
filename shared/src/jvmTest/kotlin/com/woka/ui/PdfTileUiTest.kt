package com.woka.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.woka.core.system.BundledNatives
import com.woka.core.ui.components.FolderCardPreview
import com.woka.core.ui.components.PAGE_GLYPH_TAG
import com.woka.core.utils.loadStillCover
import com.woka.support.PdfFixtures
import com.woka.support.onUi
import com.woka.support.startKoinOnce
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertNotNull

/** Long enough for a junk file's decode to answer, and for the glyph to have appeared. */
private const val DECODE_MS = 5_000L

/**
 * A PDF's tile in the grid (R111-119): page 1 when the file reads, a torn page when it does
 * not — and the glyph only once the decode has answered, never while it runs.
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

    private fun ComposeUiTest.tile(file: File) {
        setContent {
            FolderCardPreview(
                isDir = false,
                file = file,
                previews = emptyList(),
                modifier = Modifier.size(240.dp, 150.dp)
            )
        }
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
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        assertNotNull(runBlocking { loadStillCover(fixtures.plain) }, "page 1 did not decode")
        tile(fixtures.plain)
        runCatching { waitUntil(timeoutMillis = DECODE_MS) { glyphShows() } }

        onNodeWithTag(PAGE_GLYPH_TAG).assertDoesNotExist()
    }
}
