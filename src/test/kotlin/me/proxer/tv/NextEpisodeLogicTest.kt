package me.proxer.tv

import me.proxer.library.enums.AnimeLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextEpisodeLogicTest {

    @Test
    fun `nextAvailableEpisode picks the smallest available episode above the current one`() {
        val episodes = listOf(
            TvEpisode(1, listOf(AnimeLanguage.ENGLISH_SUB)),
            TvEpisode(2, listOf(AnimeLanguage.ENGLISH_SUB)),
            TvEpisode(5, listOf(AnimeLanguage.ENGLISH_SUB)),
            TvEpisode(7, listOf(AnimeLanguage.ENGLISH_SUB))
        )

        assertEquals(5, nextAvailableEpisode(episodes, 2)?.number)
        assertEquals(7, nextAvailableEpisode(episodes, 5)?.number)
        assertNull(nextAvailableEpisode(episodes, 7))
    }

    @Test
    fun `offersLanguage accepts listed languages and treats unknown lists as open`() {
        val german = TvEpisode(3, listOf(AnimeLanguage.GERMAN_SUB, AnimeLanguage.GERMAN_DUB))
        val unknown = TvEpisode(4, emptyList())

        assertTrue(german.offersLanguage(AnimeLanguage.GERMAN_DUB))
        assertFalse(german.offersLanguage(AnimeLanguage.ENGLISH_SUB))
        assertTrue(unknown.offersLanguage(AnimeLanguage.ENGLISH_SUB))
    }

    @Test
    fun `findReusableSource matches the current hoster case insensitive and ignores unsupported sources`() {
        val sources = listOf(
            TvSource(
                id = "1",
                hosterName = "Proxer-Stream Airing",
                isOfficial = true,
                isSupported = false
            ),
            TvSource(
                id = "2",
                hosterName = "Proxer-Stream",
                isOfficial = true,
                isSupported = true
            )
        )

        assertEquals("2", findReusableSource(sources, "proxer-stream")?.id)
        assertNull(findReusableSource(sources, "Proxer-Stream Airing"))
        assertNull(findReusableSource(sources, " "))
        assertNull(findReusableSource(sources, null))
    }
}
