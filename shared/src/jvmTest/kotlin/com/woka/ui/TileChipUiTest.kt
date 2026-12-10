package com.woka.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.woka.core.ui.components.FolderCardData
import com.woka.core.ui.components.FolderCardPreview
import com.woka.core.ui.components.TILE_CHIP_TAG
import com.woka.core.ui.components.rememberFolderCardData
import com.woka.fixtures.ANIM_GIF
import com.woka.fixtures.ANIM_WEBP
import com.woka.fixtures.MULTIPAGE_TIFF
import com.woka.fixtures.SampleMedia
import com.woka.support.PdfFixtures
import com.woka.support.onUi
import com.woka.support.startKoinOnce
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

/** Long enough for a card's probe to answer. */
private const val PROBE_MS = 5_000L

/**
 * The format chip on a grid tile (R111-119): a PDF and an animation say what they are, top-left,
 * because their cover alone reads as a picture; a multi-page TIFF, which the carousel counts
 * rather than names, says nothing.
 */
@OptIn(ExperimentalTestApi::class)
class TileChipUiTest {

    private val folder = Files.createTempDirectory("woka-tile-chip").toFile()

    @BeforeTest
    fun startEngine() {
        startKoinOnce()
    }

    @AfterTest
    fun deleteFixtures() {
        folder.deleteRecursively()
    }

    /** The card as the grid wires it: its data resolved from the path, then its cover. */
    private fun ComposeUiTest.card(file: File): () -> FolderCardData? {
        var seen by mutableStateOf<FolderCardData?>(null)
        setContent {
            val data = rememberFolderCardData(file.absolutePath)
            seen = data
            FolderCardPreview(false, data.file, emptyList(), Modifier.size(240.dp, 150.dp), chip = data.chip)
        }
        return { seen }
    }

    @Test
    fun `a PDF says PDF`() = onUi {
        card(PdfFixtures(folder).junk)
        waitUntil(timeoutMillis = PROBE_MS) { onAllNodesWithTag(TILE_CHIP_TAG).fetchSemanticsNodes().isNotEmpty() }

        onNodeWithText("PDF").assertIsDisplayed()
    }

    @Test
    fun `an animated GIF says GIF`() = onUi {
        card(SampleMedia.file(ANIM_GIF))
        waitUntil(timeoutMillis = PROBE_MS) { onAllNodesWithTag(TILE_CHIP_TAG).fetchSemanticsNodes().isNotEmpty() }

        onNodeWithText("GIF").assertIsDisplayed()
    }

    /** Named by its format, as the carousel names it (the author, 2026-11-28). */
    @Test
    fun `an animated WebP says WEBP`() = onUi {
        card(SampleMedia.file(ANIM_WEBP))
        waitUntil(timeoutMillis = PROBE_MS) { onAllNodesWithTag(TILE_CHIP_TAG).fetchSemanticsNodes().isNotEmpty() }

        onNodeWithText("WEBP").assertIsDisplayed()
    }

    /** The chip is probed before the frames are counted, so a counted caption means it settled. */
    @Test
    fun `a multi-page TIFF has no chip`() = onUi {
        val data = card(SampleMedia.file(MULTIPAGE_TIFF))
        waitUntil(timeoutMillis = PROBE_MS) { data()?.meta?.contains("frames") == true }
        waitForIdle()

        onAllNodesWithTag(TILE_CHIP_TAG).assertCountEquals(0)
    }
}
