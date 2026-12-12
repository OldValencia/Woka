package com.woka.unit

import com.woka.core.pdf.PdfLink
import com.woka.core.pdf.PdfLinkTarget
import com.woka.feature.viewer.document.DocumentLinks
import com.woka.feature.viewer.document.LinkBack
import com.woka.feature.viewer.document.hintOf
import com.woka.feature.viewer.document.isWebLink
import com.woka.feature.viewer.document.linkAt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A PDF's links as the viewer follows them (R111-130). */
class DocumentLinksTest {

    private val toPage3 = PdfLink(10f, 10f, 100f, 30f, PdfLinkTarget.Place(2, 142f))
    private val web = PdfLink(50f, 20f, 150f, 40f, PdfLinkTarget.Uri("https://example.com/woka"))

    @Test
    fun `the link at a point is the last drawn of those that hold it`() {
        val links = listOf(toPage3, web)
        assertEquals(toPage3, links.linkAt(20f, 15f))
        assertEquals(web, links.linkAt(60f, 25f), "both hold it: the later one is on top")
        assertEquals(web, links.linkAt(140f, 35f))
        assertNull(links.linkAt(5f, 15f))
        assertNull(links.linkAt(60f, 45f))
    }

    @Test
    fun `only web and mail links are opened`() {
        assertTrue(isWebLink("https://example.com"))
        assertTrue(isWebLink("HTTP://EXAMPLE.COM"))
        assertTrue(isWebLink("mailto:someone@example.com"))
        assertFalse(isWebLink("file:///C:/Windows/System32/calc.exe"))
        assertFalse(isWebLink("javascript:alert(1)"))
        assertFalse(isWebLink("chapter2.html"))
    }

    @Test
    fun `the hint names the page or the URI, cut when long`() {
        assertEquals("Page 3", hintOf(toPage3.target))
        assertEquals("https://example.com/woka", hintOf(web.target))
        val long = hintOf(PdfLinkTarget.Uri("https://example.com/" + "a".repeat(100)))
        assertEquals(80, long.length)
        assertTrue(long.endsWith("…"))
    }

    @Test
    fun `following a place raises a jump and a URI goes to the browser`() {
        val opened = mutableListOf<String>()
        val links = DocumentLinks(read = { null }, browse = { opened += it })
        links.follow(toPage3)
        assertEquals(PdfLinkTarget.Place(2, 142f), links.jump?.target)
        val first = links.jump
        links.follow(toPage3)
        assertTrue(first !== links.jump, "the same link followed again scrolls again")
        links.follow(web)
        assertEquals(listOf("https://example.com/woka"), opened)
    }

    @Test
    fun `a link or a Contents jump remembers, the presentation's way out does not (R111-134)`() {
        val links = DocumentLinks(read = { null }, browse = {})
        links.follow(toPage3)
        assertTrue(links.jump?.remembers == true)
        links.jumpTo(PdfLinkTarget.Place(1, null), remembers = true)
        assertTrue(links.jump?.remembers == true)
        links.jumpTo(PdfLinkTarget.Place(1, null))
        assertFalse(links.jump?.remembers == true)
    }

    @Test
    fun `going back jumps to where the jump left from, once`() {
        val links = DocumentLinks(read = { null }, browse = {})
        links.goBack()
        assertNull(links.jump, "nothing to go back to")
        val from = PdfLinkTarget.Place(4, 120f)
        links.back = LinkBack(from, 5)
        links.goBack()
        assertEquals(from, links.jump?.target)
        assertFalse(links.jump?.remembers == true, "going back is not a jump to come back from")
        assertNull(links.back)
    }
}
