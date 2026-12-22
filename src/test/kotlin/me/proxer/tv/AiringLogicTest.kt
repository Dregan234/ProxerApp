package me.proxer.tv

import me.proxer.library.enums.AnimeLanguage
import me.proxer.library.enums.CalendarDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.threeten.bp.Instant
import org.threeten.bp.ZoneOffset

class AiringLogicTest {

    private val zone = ZoneOffset.UTC
    private val now = Instant.parse("2026-12-21T12:00:00Z")

    private fun entry(
        entryId: String,
        title: String = "Anime $entryId",
        episode: Int = 1,
        airTime: String,
        weekDay: CalendarDay = CalendarDay.MONDAY,
        rating: Float = 7f
    ) = TvAiringEntry(
        entryId = entryId,
        title = title,
        episode = episode,
        episodeTitle = "",
        airTime = Instant.parse(airTime),
        uploadTime = Instant.parse(airTime),
        weekDay = weekDay,
        genres = emptyList(),
        rating = rating,
        coverUrl = "https://cdn.proxer.me/cover/tmp/$entryId.jpg"
    )

    @Test
    fun `selectUpcomingAiring prefers next upcoming episode per anime`() {
        val entries = listOf(
            entry("1", episode = 1, airTime = "2026-12-20T12:00:00Z"),
            entry("1", episode = 2, airTime = "2026-12-22T12:00:00Z"),
            entry("2", episode = 5, airTime = "2026-12-21T10:00:00Z"),
            entry("3", episode = 9, airTime = "2026-12-19T10:00:00Z")
        )

        val result = selectUpcomingAiring(entries, now)

        assertEquals(listOf("3", "2", "1"), result.map { it.entryId })
        assertEquals(2, result.last().episode)
        // All past episodes for anime 3: latest past one is kept.
        assertEquals(9, result.first().episode)
    }

    @Test
    fun `filterAndSortAiring filters by today and weekday`() {
        val entries = listOf(
            entry("1", airTime = "2026-12-21T09:00:00Z"),
            entry("2", airTime = "2026-12-22T09:00:00Z", weekDay = CalendarDay.TUESDAY),
            entry("3", airTime = "2026-12-21T20:00:00Z")
        )

        val today = filterAndSortAiring(entries, AiringDayFilter.TODAY, AiringSort.AIR_TIME, now, zone)
        assertEquals(listOf("1", "3"), today.map { it.entryId })

        val tuesday = filterAndSortAiring(entries, AiringDayFilter.TUESDAY, AiringSort.AIR_TIME, now, zone)
        assertEquals(listOf("2"), tuesday.map { it.entryId })
    }

    @Test
    fun `filterAndSortAiring sorts by rating and name`() {
        val entries = listOf(
            entry("1", title = "Zeta", airTime = "2026-12-21T09:00:00Z", rating = 6f),
            entry("2", title = "Alpha", airTime = "2026-12-21T10:00:00Z", rating = 9f),
            entry("3", title = "Beta", airTime = "2026-12-21T08:00:00Z", rating = 9f)
        )

        val byRating = filterAndSortAiring(entries, AiringDayFilter.ALL, AiringSort.RATING, now, zone)
        assertEquals(listOf("3", "2", "1"), byRating.map { it.entryId })

        val byName = filterAndSortAiring(entries, AiringDayFilter.ALL, AiringSort.NAME, now, zone)
        assertEquals(listOf("2", "3", "1"), byName.map { it.entryId })

        val byTime = filterAndSortAiring(entries, AiringDayFilter.ALL, AiringSort.AIR_TIME, now, zone)
        assertEquals(listOf("3", "1", "2"), byTime.map { it.entryId })
    }

    @Test
    fun `mergeContinueWatching prefers local progress and drops duplicate history entries`() {
        val local = listOf(
            continueEntry("1", updatedAt = 100L, local = true, episode = 4, fraction = 0.5f),
            continueEntry("2", updatedAt = 300L, local = true, episode = 1, fraction = 0.1f)
        )
        val history = listOf(
            continueEntry("1", updatedAt = 999L, local = false, episode = 2),
            continueEntry("3", updatedAt = 200L, local = false, episode = 7),
            continueEntry("4", updatedAt = 50L, local = false, episode = 1)
        )

        val merged = mergeContinueWatching(local, history)

        assertEquals(listOf("2", "1", "3", "4"), merged.map { it.entryId })
        val first = merged.first { it.entryId == "1" }
        assertTrue(first.isLocal)
        assertEquals(4, first.episode)
        assertFalse(merged.first { it.entryId == "3" }.isLocal)
    }

    @Test
    fun `buildContinueWatching shows available bookmark as next episode`() {
        val history = listOf(
            continueEntry("1", updatedAt = 200L, local = false, episode = 11)
        )

        val result = buildContinueWatching(
            local = emptyList(),
            history = history,
            bookmarks = listOf(bookmark("1", episode = 12, language = AnimeLanguage.ENGLISH_SUB))
        )

        assertEquals(1, result.size)
        val entry = result.single()
        assertEquals(12, entry.episode)
        assertFalse(entry.isLocal)
        assertEquals(AnimeLanguage.ENGLISH_SUB, entry.language)
        assertNull(entry.fraction)
    }

    @Test
    fun `buildContinueWatching hides unavailable bookmark and older episodes`() {
        val local = listOf(
            continueEntry("1", updatedAt = 300L, local = true, episode = 10, fraction = 0.5f)
        )
        val history = listOf(
            continueEntry("1", updatedAt = 250L, local = false, episode = 10)
        )

        val result = buildContinueWatching(
            local = local,
            history = history,
            bookmarks = listOf(bookmark("1", episode = 11, isAvailable = false))
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun `buildContinueWatching prefers local progress on the bookmarked episode`() {
        val local = listOf(
            continueEntry("1", updatedAt = 300L, local = true, episode = 12, fraction = 0.4f)
        )

        val result = buildContinueWatching(
            local = local,
            history = emptyList(),
            bookmarks = listOf(bookmark("1", episode = 12))
        )

        assertEquals(1, result.size)
        assertTrue(result.single().isLocal)
        assertEquals(0.4f, result.single().fraction)
    }

    @Test
    fun `buildContinueWatching replaces local progress behind bookmark with bookmark episode`() {
        val local = listOf(
            continueEntry("1", updatedAt = 300L, local = true, episode = 10, fraction = 0.5f)
        )

        val result = buildContinueWatching(
            local = local,
            history = emptyList(),
            bookmarks = listOf(bookmark("1", episode = 11))
        )

        assertEquals(11, result.single().episode)
        assertFalse(result.single().isLocal)
    }

    @Test
    fun `buildContinueWatching hides completed entries and keeps history fallback`() {
        val history = listOf(
            continueEntry("1", updatedAt = 100L, local = false, episode = 5),
            continueEntry("2", updatedAt = 200L, local = false, episode = 3),
            continueEntry("3", updatedAt = 300L, local = false, episode = 1)
        )

        val result = buildContinueWatching(
            local = emptyList(),
            history = history,
            bookmarks = listOf(bookmark("1", episode = 6, isAvailable = false)),
            completedEntries = setOf("3")
        )

        assertEquals(listOf("2"), result.map { it.entryId })
    }

    @Test
    fun `buildContinueWatching keeps final episode progress and bookmark`() {
        val local = listOf(
            continueEntry("1", updatedAt = 300L, local = true, episode = 12, fraction = 0.6f)
        )
        val history = listOf(
            continueEntry("2", updatedAt = 200L, local = false, episode = 12)
        )

        val result = buildContinueWatching(
            local = local,
            history = history,
            bookmarks = listOf(bookmark("3", episode = 12)),
            episodeAmounts = mapOf("1" to 12, "2" to 12, "3" to 12)
        )

        assertEquals(listOf("1", "3"), result.map { it.entryId })
        assertEquals(12, result.first { it.entryId == "3" }.episode)
    }

    @Test
    fun `buildContinueWatching orders local progress then bookmarks then history`() {
        val local = listOf(
            continueEntry("1", updatedAt = 100L, local = true, episode = 2, fraction = 0.3f)
        )
        val history = listOf(
            continueEntry("2", updatedAt = 500L, local = false, episode = 4),
            continueEntry("3", updatedAt = 400L, local = false, episode = 6)
        )

        val result = buildContinueWatching(
            local = local,
            history = history,
            bookmarks = listOf(bookmark("2", episode = 5), bookmark("3", episode = 7))
        )

        assertEquals(listOf("1", "2", "3"), result.map { it.entryId })
    }

    @Test
    fun `buildContinueWatching hides completed episodes`() {
        val local = listOf(
            continueEntry("1", updatedAt = 300L, local = true, episode = 7, fraction = 0.2f)
        )
        val history = listOf(
            continueEntry("2", updatedAt = 200L, local = false, episode = 11)
        )

        val result = buildContinueWatching(
            local = local,
            history = history,
            bookmarks = listOf(bookmark("2", episode = 11)),
            completedEpisodes = setOf(completedEpisodeKey("1", 7), completedEpisodeKey("2", 11))
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun `mergeContinueWatching caps the number of entries`() {
        val local = (1..25).map { continueEntry("$it", updatedAt = it.toLong(), local = true) }
        val merged = mergeContinueWatching(local, emptyList())

        assertEquals(20, merged.size)
        assertEquals("25", merged.first().entryId)
    }

    private fun bookmark(
        entryId: String,
        episode: Int,
        language: AnimeLanguage? = null,
        isAvailable: Boolean = true
    ) = ContinueBookmark(
        entryId = entryId,
        title = "Anime $entryId",
        coverUrl = "https://cdn.proxer.me/cover/tmp/$entryId.jpg",
        episode = episode,
        language = language,
        isAvailable = isAvailable
    )

    private fun continueEntry(
        entryId: String,
        updatedAt: Long,
        local: Boolean,
        episode: Int = 1,
        fraction: Float? = null
    ) = TvContinueEntry(
        entryId = entryId,
        title = "Anime $entryId",
        coverUrl = "https://cdn.proxer.me/cover/tmp/$entryId.jpg",
        episode = episode,
        language = null,
        positionMs = 0L,
        fraction = fraction,
        updatedAt = updatedAt,
        isLocal = local
    )
}
