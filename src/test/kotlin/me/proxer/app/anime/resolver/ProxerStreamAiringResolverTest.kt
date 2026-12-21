package me.proxer.app.anime.resolver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxerStreamAiringResolverTest {

    @Test
    fun `parses direct mp4 source from airing embed page`() {
        val html = """
            <!doctype html>
            <html><body>
            <video id="player" controls crossorigin>
                <source
                    type="video/mp4"
                    src="https://s5.stream-service.proxer.me/fb/abc123?a=token&amp;t=1799999999">
            </video>
            </body></html>
        """.trimIndent()

        val result = parseProxerStreamAiringSource(html)

        assertNotNull(result)
        assertEquals("video/mp4", result!!.mimeType)
        assertEquals("s5.stream-service.proxer.me", result.url.host)
        assertEquals("/fb/abc123", result.url.encodedPath)
        assertEquals("a=token&t=1799999999", result.url.query)
    }

    @Test
    fun `parses source with single quotes and defaults mime type`() {
        val html = "<source src='https://s1.stream-service.proxer.me/fb/video' />"

        val result = parseProxerStreamAiringSource(html)

        assertNotNull(result)
        assertEquals("video/mp4", result!!.mimeType)
        assertEquals("https://s1.stream-service.proxer.me/fb/video", result.url.toString())
    }

    @Test
    fun `returns null when embed page has no valid source`() {
        assertNull(parseProxerStreamAiringSource("<html><body>no video here</body></html>"))
        assertNull(parseProxerStreamAiringSource("<source type=\"video/mp4\" src=\"/relative\">"))
    }

    @Test
    fun `extracts embed url from html anchor returned by api`() {
        val link = "<a style=\"color: #FFF; text-decoration: none;\" " +
            "href=\"https://stream-service.proxer.me/embed-vu52wtcbzrpg.html\">" +
            "<span>Proxer-Stream Airing</a>"

        val result = extractProxerStreamAiringEmbedUrl(link)

        assertNotNull(result)
        assertEquals(
            "https://stream-service.proxer.me/embed-vu52wtcbzrpg.html",
            result.toString()
        )
    }

    @Test
    fun `extracts plain embed url and unescapes html entities`() {
        assertEquals(
            "https://stream-service.proxer.me/embed-abc.html?x=1&y=2",
            extractProxerStreamAiringEmbedUrl(
                "<a href=\"https://stream-service.proxer.me/embed-abc.html?x=1&amp;y=2\">link</a>"
            ).toString()
        )
        assertEquals(
            "https://stream-service.proxer.me/embed-abc.html",
            extractProxerStreamAiringEmbedUrl(" https://stream-service.proxer.me/embed-abc.html ").toString()
        )
        assertNull(extractProxerStreamAiringEmbedUrl("not a url"))
    }

    @Test
    fun `resolver supports airing hoster name and type`() {
        assertTrue(ProxerStreamAiringResolver.supports("Proxer-Stream Airing"))
        assertTrue(ProxerStreamAiringResolver.supports("proxer-stream airing"))
        assertTrue(ProxerStreamAiringResolver.supports("ps-test"))
        assertFalse(ProxerStreamAiringResolver.supports("Proxer-Stream"))
        assertFalse(ProxerStreamAiringResolver.supports("Nachricht"))
    }
}
