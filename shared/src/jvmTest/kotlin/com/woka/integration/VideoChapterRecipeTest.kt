package com.woka.integration

import com.woka.core.data.SettingsRepositoryImpl
import com.woka.feature.editor.core.EditDocument
import com.woka.feature.editor.core.EditLayers
import com.woka.feature.editor.core.EditSaveResult
import com.woka.feature.editor.core.EditorEngine
import com.woka.feature.editor.core.EditorToolRegistry
import com.woka.feature.editor.core.ParamSet
import com.woka.feature.editor.core.ToolOp
import com.woka.feature.editor.engine.EditorEngineFactoryImpl
import com.woka.feature.editor.tools.trim.ChapterMark
import com.woka.feature.editor.tools.trim.TrimTool
import com.woka.feature.editor.tools.trim.WHOLE_SOURCE_ID
import com.woka.probe.generateClip
import com.woka.support.MainDispatcherRule
import com.woka.support.withTempStorageRoot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Chapters kept in a film's recipe (R110-004): an uncut film's list keeps its op, an emptied
 * list stays emptied, and a chapter-only `Done` keeps where the film was watched to — the
 * result is as long as it was.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VideoChapterRecipeTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(UnconfinedTestDispatcher())

    private val marks = listOf(ChapterMark("a", WHOLE_SOURCE_ID, 0L, "Opening"), ChapterMark("b", WHOLE_SOURCE_ID, 1_500L))

    private fun chaptered(marks: List<ChapterMark>) = EditDocument(listOf(TrimTool.opFor(emptyList(), marks)))

    @Test
    fun `an uncut film's chapters keep their op, and a chapter-only Done keeps the watch record`() = onFilm { film, settings, open ->
        settings.setWatchPosition(film.absolutePath, 2_000L, 3_000L)
        assertIs<EditSaveResult.Saved>(runBlocking { open().save(EditLayers(chaptered(marks))) })
        assertEquals(marks, TrimTool.chaptersIn(open().storedDocument()))
        assertNull(TrimTool.clipsIn(open().storedDocument()), "chapters alone cut nothing")
        assertNotNull(settings.settings.value.watchRecords[film.absolutePath], "a chapter-only Done reset the record")
    }

    @Test
    fun `no list and an emptied list read back as different things`() = onFilm { _, _, open ->
        assertIs<EditSaveResult.Saved>(runBlocking { open().save(EditLayers(chaptered(emptyList()))) })
        assertEquals(emptyList(), TrimTool.chaptersIn(open().storedDocument()), "removing every chapter did not stay removed")
        val look = EditDocument(listOf(ToolOp("adjust", ParamSet())))
        assertIs<EditSaveResult.Saved>(runBlocking { open().save(EditLayers(look)) })
        assertNull(TrimTool.chaptersIn(open().storedDocument()), "a recipe that says nothing must leave the file's own")
    }

    /** A generated 3 s film, its settings, and a fresh engine on it per call, as each sitting is. */
    private fun onFilm(block: (File, SettingsRepositoryImpl, () -> EditorEngine) -> Unit) = withTempStorageRoot {
        val dir = Files.createTempDirectory("woka-chapter-recipe").toFile()
        try {
            val film = File(dir, "clip.mp4")
            generateClip(film, "libopenh264", seconds = 3, gop = 15)
            val settings = SettingsRepositoryImpl()
            val factory = EditorEngineFactoryImpl(EditorToolRegistry(listOf(TrimTool), settings))
            block(film, settings) { assertNotNull(factory.create(film.path, 0)) }
        } finally {
            dir.deleteRecursively()
        }
    }
}
