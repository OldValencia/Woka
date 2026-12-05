package com.woka.integration

import androidx.compose.ui.unit.IntSize
import com.woka.core.data.SettingsRepositoryImpl
import com.woka.core.ui.image.AppliedStillEdits
import com.woka.core.utils.drawnImageOf
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditCapability
import com.woka.feature.editor.core.EditLayers
import com.woka.feature.editor.core.EditSaveResult
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.core.ToolOp
import com.woka.feature.editor.core.gifSpeedOp
import com.woka.feature.editor.engine.image.ImageEditorEngine
import com.woka.feature.editor.engine.image.RecipeStillEdits
import com.woka.feature.editor.engine.image.RenderPhoto
import com.woka.feature.editor.recipe.EditRecipe
import com.woka.feature.editor.tools.transform.TransformTool
import com.woka.feature.editor.tools.resize.ResizeTool
import com.woka.feature.viewer.image.stillDecoderFor
import com.woka.fixtures.ANIM_GIF
import com.woka.fixtures.SampleMedia
import com.woka.support.withTempStorageRoot
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import java.awt.datatransfer.DataFlavor
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

/**
 * `Copy` on a GIF hands over a **file**, never a picture, and an edited one is baked frame
 * by frame into a new GIF (2026-11-21): the clipboard's picture is one frame, so a chat
 * would receive a still where the person copied an animation.
 *
 * The clipboard is exercised one step before the system clipboard, as in `CopyImageTest`.
 */
class CopyGifTest {

    private fun quarterTurn() = EditDocument(
        ops = listOf(
            ToolOp("transform", TransformTool.defaults().with(TransformTool.RotateRight, true))
        )
    )

    private fun onGif(block: (File, EditorToolRegistry) -> Unit) = withTempStorageRoot {
        val dir = Files.createTempDirectory("woka-copy-gif").toFile()
        try {
            val registry = EditorToolRegistry(listOf(TransformTool, ResizeTool), SettingsRepositoryImpl())
            AppliedStillEdits.install(RecipeStillEdits(registry))
            val file = File(dir, "anim.gif")
            file.writeBytes(SampleMedia.file(ANIM_GIF).readBytes())
            block(file, registry)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `an untouched GIF goes over as its own file and nothing else`() {
        onGif { file, _ ->
            val contents = drawnImageOf(file.absolutePath, 0)

            assertContentEquals(arrayOf(DataFlavor.javaFileListFlavor), contents.transferDataFlavors)
            assertFalse(contents.isDataFlavorSupported(DataFlavor.imageFlavor))
            assertEquals(listOf(file), contents.getTransferData(DataFlavor.javaFileListFlavor))
        }
    }

    @Test
    fun `an edited GIF is baked into a new animated GIF`() {
        onGif { file, _ ->
            file.withVariedDelays()
            val document = EditDocument(quarterTurn().ops + gifSpeedOp(2f))
            assertEquals(true, EditRecipe.write(file, document).isSuccess)
            val before = file.readBytes()

            val contents = drawnImageOf(file.absolutePath, 0)
            val copied = (contents.getTransferData(DataFlavor.javaFileListFlavor) as List<*>).single() as File
            try {
                assertFalse(contents.isDataFlavorSupported(DataFlavor.imageFlavor))
                assertEquals("anim.gif", copied.name)
                val codec = Codec.makeFromData(Data.makeFromBytes(copied.readBytes()))
                assertEquals(240 to 320, codec.width to codec.height)
                assertEquals(resolvedDelays, codec.framesInfo.map { it.duration })
                assertEquals(-1, codec.repetitionCount)
                assertFalse(EditRecipe.carries(copied))
                assertContentEquals(before, file.readBytes())
            } finally {
                copied.delete()
                copied.parentFile.delete()
            }
        }
    }

    @Test
    fun `create a copy bakes the current speed and chosen size into a fresh GIF`() = onGif { file, registry ->
        val originalDelays = file.withVariedDelays()
        val existing = File(file.parentFile, "anim edited.gif").apply { writeText("existing") }
        assertEquals(true, EditRecipe.write(file, quarterTurn()).isSuccess)
        val engine = ImageEditorEngine(file, 0, registry, EditCapability.Recorded)
        val document = EditDocument(engine.storedDocument().ops + gifSpeedOp(2f))
        val result = runBlocking { engine.export(RenderPhoto.copy(size = IntSize(120, 160)), EditLayers(document)) {} }
        val copy = File(assertIs<EditSaveResult.Saved>(result).path)
        val decoder = stillDecoderFor(copy)

        assertEquals("anim edited 2.gif", copy.name)
        assertEquals("existing", existing.readText())
        assertEquals(IntSize(120, 160), decoder.nativeSize(copy, 0))
        assertEquals(resolvedDelays, decoder.frameSet(copy).frames.map { it.durationMs })
        assertEquals(originalDelays, stillDecoderFor(file).frameSet(file).frames.map { it.durationMs })
        assertFalse(EditRecipe.carries(copy))
    }

    private val resolvedDelays = listOf(40, 20, 50, 80, 40, 70, 60, 50)

    private fun File.withVariedDelays(): List<Int> {
        val ticks = listOf(7, 1, 11, 15, 9, 13, 12, 10)
        val bytes = readBytes()
        // The fixture has eight Graphic Control Extensions, all originally at 120 ms.
        val offsets = (0..bytes.size - 8).filter { i ->
            bytes[i] == 0x21.toByte() && bytes[i + 1] == 0xF9.toByte() &&
                bytes[i + 2] == 4.toByte() && bytes[i + 4] == 12.toByte() && bytes[i + 5] == 0.toByte()
        }
        assertEquals(ticks.size, offsets.size)
        offsets.zip(ticks).forEach { (offset, delay) -> bytes[offset + 4] = delay.toByte() }
        writeBytes(bytes)
        return ticks.map { it * 10 }
    }
}
