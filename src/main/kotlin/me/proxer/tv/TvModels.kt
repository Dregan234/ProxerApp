package me.proxer.tv

import me.proxer.library.enums.AnimeLanguage
import me.proxer.library.enums.CalendarDay
import me.proxer.library.enums.MediaLanguage
import me.proxer.library.enums.MediaState
import org.threeten.bp.Instant

data class TvAnime(
    val id: String,
    val title: String,
    val episodeAmount: Int,
    val rating: Float,
    val coverUrl: String,
    val state: MediaState? = null,
    val genres: List<String> = emptyList()
)

data class TvBookmark(
    val id: String,
    val entryId: String,
    val title: String,
    val episode: Int,
    val language: MediaLanguage,
    val coverUrl: String,
    val isAvailable: Boolean = true
)

data class TvEpisode(
    val number: Int,
    val languages: List<AnimeLanguage>
)

data class TvSource(
    val id: String,
    val hosterName: String,
    val isOfficial: Boolean,
    val isSupported: Boolean,
    val isAiring: Boolean = hosterName.equals(AIRING_HOSTER_NAME, ignoreCase = true)
)

data class TvInfo(
    val title: String,
    val description: String,
    val state: MediaState?,
    val rating: Float,
    val genres: List<String>,
    val episodeAmount: Int,
    val synonyms: List<String> = emptyList(),
    val year: Int? = null,
    val languages: List<MediaLanguage> = emptyList()
)

data class TvRelatedAnime(
    val id: String,
    val title: String,
    val coverUrl: String,
    val episodeAmount: Int,
    val rating: Float
)

data class TvAiringEntry(
    val entryId: String,
    val title: String,
    val episode: Int,
    val episodeTitle: String,
    val airTime: Instant,
    val uploadTime: Instant,
    val weekDay: CalendarDay,
    val genres: List<String>,
    val rating: Float,
    val coverUrl: String
)

data class TvContinueEntry(
    val entryId: String,
    val title: String,
    val coverUrl: String,
    val episode: Int,
    val language: AnimeLanguage?,
    val positionMs: Long,
    val fraction: Float?,
    val updatedAt: Long,
    val isLocal: Boolean
)

data class HomeHero(
    val anime: TvAnime,
    val info: TvInfo?
)

data class TvSectionState<T>(
    val isLoading: Boolean = false,
    val isLoaded: Boolean = false,
    val data: T? = null,
    val error: String? = null
)

enum class AiringSort {
    AIR_TIME,
    RATING,
    NAME
}

enum class AiringDayFilter(val day: CalendarDay?) {
    ALL(null),
    TODAY(null),
    MONDAY(CalendarDay.MONDAY),
    TUESDAY(CalendarDay.TUESDAY),
    WEDNESDAY(CalendarDay.WEDNESDAY),
    THURSDAY(CalendarDay.THURSDAY),
    FRIDAY(CalendarDay.FRIDAY),
    SATURDAY(CalendarDay.SATURDAY),
    SUNDAY(CalendarDay.SUNDAY)
}

const val AIRING_HOSTER_NAME = "Proxer-Stream Airing"
