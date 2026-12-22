package me.proxer.tv

import me.proxer.app.anime.resolver.StreamResolutionResult
import me.proxer.library.enums.AnimeLanguage

data class WatchPlaybackState(
    val entryId: String? = null,
    val episode: Int = 0,
    val language: AnimeLanguage? = null,
    val isLoading: Boolean = false,
    val sources: List<TvSource> = emptyList(),
    val resolution: StreamResolutionResult? = null,
    val error: String? = null
) {
    fun matches(entryId: String, episode: Int, language: AnimeLanguage): Boolean =
        this.entryId == entryId && this.episode == episode && this.language == language
}

sealed class NextEpisodeEndState {
    object Idle : NextEpisodeEndState()
    object Preparing : NextEpisodeEndState()
    data class Countdown(val prepared: PreparedNextEpisode) : NextEpisodeEndState()
    data class LanguageUnavailable(val episode: Int, val language: AnimeLanguage) : NextEpisodeEndState()
    object LastEpisode : NextEpisodeEndState()
    object LookupFailed : NextEpisodeEndState()
    data class OpenSourceSelection(val prepared: PreparedNextEpisode.SourceChoice) : NextEpisodeEndState()
}

sealed class PreparedNextEpisode {
    abstract val episode: Int
    abstract val language: AnimeLanguage
    abstract val sources: List<TvSource>

    data class Video(
        override val episode: Int,
        override val language: AnimeLanguage,
        override val sources: List<TvSource>,
        val hosterName: String,
        val resolution: StreamResolutionResult.Video
    ) : PreparedNextEpisode()

    data class SourceChoice(
        override val episode: Int,
        override val language: AnimeLanguage,
        override val sources: List<TvSource>,
        val error: String? = null
    ) : PreparedNextEpisode()
}
