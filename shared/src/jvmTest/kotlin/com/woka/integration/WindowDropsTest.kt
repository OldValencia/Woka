package com.woka.integration

import com.woka.app.AppDependencies
import com.woka.app.navigation.Screen
import com.woka.app.shell.SEVERAL_FILES_DROPPED
import com.woka.app.shell.WindowDrops
import com.woka.support.startKoinOnce
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull

/**
 * Files dropped on the window (SIDE-010), several at once (R111-121).
 *
 * Integration because the drop goes through the real `Router` out of Koin: what it opens,
 * or that it opens nothing, is the router's stack. The files are empty: nothing decodes them.
 */
class WindowDropsTest {

    private val folder = Files.createTempDirectory("woka-drops").toFile()
    private val router get() = AppDependencies.router

    private fun file(name: String) = File(folder, name).apply { writeText("") }

    @BeforeTest
    fun before() {
        startKoinOnce()
        router.start(listOf(Screen.Welcome))
    }

    @AfterTest
    fun after() {
        WindowDrops.notice?.let { WindowDrops.dismiss(it) }
        router.start(listOf(Screen.Welcome))
        folder.deleteRecursively()
    }

    @Test
    fun `two pictures open nothing and say why`() {
        WindowDrops.drop(listOf(file("a.jpg"), file("b.jpg")))
        assertEquals(listOf<Screen>(Screen.Welcome), router.stack.value)
        assertEquals(SEVERAL_FILES_DROPPED, WindowDrops.notice?.message)
    }

    @Test
    fun `a picture and a file Woka does not read are several files too`() {
        WindowDrops.drop(listOf(file("a.jpg"), file("notes.txt")))
        assertEquals(listOf<Screen>(Screen.Welcome), router.stack.value)
        assertEquals(SEVERAL_FILES_DROPPED, WindowDrops.notice?.message)
    }

    @Test
    fun `one picture opens in the viewer over its folder and says nothing`() {
        val picture = file("a.jpg")
        WindowDrops.drop(listOf(picture))
        val shown = router.stack.value.last() as Screen.Folder
        assertEquals(folder.absolutePath, shown.path)
        assertEquals(picture.absolutePath, shown.openViewerForId)
        assertNull(WindowDrops.notice)
    }

    @Test
    fun `a second drop is a notice of its own`() {
        WindowDrops.drop(listOf(file("a.pdf"), file("b.pdf")))
        val first = assertNotNull(WindowDrops.notice)
        WindowDrops.drop(listOf(file("c.pdf"), file("d.pdf")))
        assertNotSame(first, WindowDrops.notice)
        WindowDrops.dismiss(first)
        assertNotNull(WindowDrops.notice, "the first toast's clock does not take the second away")
    }
}
