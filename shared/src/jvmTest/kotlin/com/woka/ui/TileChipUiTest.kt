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
import com.woka.core.system.BundledNatives
import com.woka.core.ui.components.FolderCardData
import com.woka.core.ui.components.FolderCardPreview
import com.woka.core.ui.components.TILE_CHIP_TAG
import com.woka.core.ui.components.rememberFolderCardData
import com.woka.feature.viewer.video.engine.probe.containerLengthMs
import com.woka.feature.viewer.video.formatTime
import com.woka.fixtures.ANIM_GIF
import com.woka.fixtures.ANIM_WEBP
import com.woka.fixtures.BURST_FRAME_COUNT
import com.woka.fixtures.BURST_HEIC
import com.woka.fixtures.CHAPTERS
import com.woka.fixtures.SampleMedia
import com.woka.fixtures.STILL_JPG
import com.woka.support.PdfFixtures
import com.woka.support.onUi
import com.woka.support.startKoinOnce
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** Long enough for a card's probe to answer: a film's is a container open. */
private const val PROBE_MS = 10_000L

/**
 * The chip on a grid tile (R111-119), top-left: what the cover alone would not say. A PDF and an
 * animation say their format, a film its length, a burst its count, each as the carousel says it;
 * a photograph says nothing.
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

    @Test
    fun `a film says its length`() = onUi {
        val film = SampleMedia.file(CHAPTERS)
        card(film)
        waitUntil(timeoutMillis = PROBE_MS) { onAllNodesWithTag(TILE_CHIP_TAG).fetchSemanticsNodes().isNotEmpty() }

        onNodeWithText(formatTime(containerLengthMs(film))).assertIsDisplayed()
    }

    @Test
    fun `a burst says how many frames it holds`() = onUi {
        card(SampleMedia.file(BURST_HEIC))
        waitUntil(timeoutMillis = PROBE_MS) { onAllNodesWithTag(TILE_CHIP_TAG).fetchSemanticsNodes().isNotEmpty() }

        onNodeWithText("$BURST_FRAME_COUNT").assertIsDisplayed()
    }

    /** It counts no pages, and says why, as `#library/documents` does (R111-127). */
    @Test
    fun `a protected PDF's caption says locked`() = onUi {
        val program = runCatching { BundledNatives.executable("woka_pdf") }.getOrNull()
        assumeTrue("woka_pdf is not built for this machine: run natives/pdf/build.sh", program != null)
        val data = card(PdfFixtures(folder).locked)
        waitUntil(timeoutMillis = PROBE_MS) { data()?.chip != null }
        waitForIdle()

        assertTrue(data()?.meta.orEmpty().startsWith("PDF · locked · "), "caption: ${data()?.meta}")
    }

    /** A JPEG is never opened for a chip: its card resolves with none, at once. */
    @Test
    fun `a photograph has no chip`() = onUi {
        val data = card(SampleMedia.file(STILL_JPG))
        waitUntil(timeoutMillis = PROBE_MS) { data() != null }
        waitForIdle()

        onAllNodesWithTag(TILE_CHIP_TAG).assertCountEquals(0)
    }
}
