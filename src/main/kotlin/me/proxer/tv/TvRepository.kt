package me.proxer.tv

import io.reactivex.Flowable
import io.reactivex.Maybe
import io.reactivex.Single
import me.proxer.app.anime.resolver.StreamResolutionResult
import me.proxer.app.anime.resolver.StreamResolverFactory
import me.proxer.app.util.extension.buildSingle
import me.proxer.app.util.extension.toAnimeLanguage
import me.proxer.app.util.extension.toAnimeStream
import me.proxer.library.ProxerApi
import me.proxer.library.enums.AnimeLanguage
import me.proxer.library.enums.Category
import me.proxer.library.enums.MediaLanguage
import me.proxer.library.enums.MediaSearchSortCriteria
import me.proxer.library.enums.MediaType
import me.proxer.library.util.ProxerUrls
import me.proxer.tv.aniskip.AniListApi
import me.proxer.tv.aniskip.AniSkipApi
import me.proxer.tv.aniskip.AniSkipMapping
import me.proxer.tv.aniskip.RelationRuleRange
import me.proxer.tv.aniskip.SkipTime
import me.proxer.tv.aniskip.TitleCandidate
import me.proxer.tv.aniskip.TitleMatcher
import java.util.concurrent.TimeUnit

class TvRepository(
    private val api: ProxerApi,
    private val aniListApi: AniListApi,
    private val aniSkipApi: AniSkipApi
) {

    fun search(query: String, page: Int): Single<List<TvAnime>> = api.list.mediaSearch()
        .sort(MediaSearchSortCriteria.NAME)
        .name(query)
        .type(MediaType.ALL_ANIME)
        .page(page)
        .limit(PAGE_SIZE)
        .buildSingle()
        .map { entries ->
            entries.map { entry ->
                TvAnime(
                    id = entry.id,
                    title = entry.name,
                    episodeAmount = entry.episodeAmount,
                    rating = entry.rating.toFloat(),
                    coverUrl = ProxerUrls.entryImage(entry.id).toString()
                )
            }
        }

    fun bookmarks(page: Int): Single<List<TvBookmark>> = api.ucp.bookmarks()
        .category(Category.ANIME)
        .filterAvailable(true)
        .page(page)
        .limit(PAGE_SIZE)
        .buildSingle()
        .map { entries ->
            entries.map { bookmark ->
                TvBookmark(
                    id = bookmark.id,
                    entryId = bookmark.entryId,
                    title = bookmark.name,
                    episode = bookmark.episode,
                    language = bookmark.language,
                    coverUrl = ProxerUrls.entryImage(bookmark.entryId).toString()
                )
            }
        }

    fun deleteBookmark(id: String) = api.ucp.deleteBookmark(id).buildSingle()

    fun setBookmark(entryId: String, episode: Int, language: MediaLanguage) = api.ucp
        .setBookmark(entryId, episode, language, Category.ANIME)
        .buildSingle()

    fun markAsFinished(entryId: String) = api.info
        .markAsFinished(entryId)
        .buildSingle()

    fun streams(entryId: String, episode: Int, language: AnimeLanguage): Single<List<TvSource>> = api.anime
        .streams(entryId, episode, language)
        .includeProxerStreams(true)
        .buildSingle()
        .map { streams ->
            streams
                .map { stream ->
                    stream.toAnimeStream(StreamResolverFactory.resolverFor(stream.hosterName) != null)
                }
                .filter { stream -> StreamResolverFactory.resolverFor(stream.hosterName)?.ignore != true }
                .map { stream ->
                    TvSource(stream.id, stream.hosterName, stream.isOfficial, stream.isSupported)
                }
        }

    fun resolve(source: TvSource): Single<StreamResolutionResult> =
        StreamResolverFactory.resolverFor(source.hosterName)?.resolve(source.id)
            ?: Single.error(IllegalStateException("Nicht unterstützte Quelle"))

    fun episodes(entryId: String): Single<List<TvEpisode>> = api.info
        .episodeInfo(entryId)
        .limit(Int.MAX_VALUE)
        .buildSingle()
        .map { info ->
            info.episodes
                .groupBy { it.number }
                .map { (number, entries) ->
                    TvEpisode(number, entries.map { it.language.toAnimeLanguage() }.distinct())
                }
                .sortedBy { it.number }
        }

    fun info(entryId: String): Single<TvInfo> = api.info
        .entry(entryId)
        .buildSingle()
        .map { entry ->
            TvInfo(
                title = entry.name,
                description = entry.description,
                state = entry.state.toString(),
                rating = entry.rating,
                genres = entry.genres.map { it.name },
                episodeAmount = entry.episodeAmount
            )
        }

    fun resolveAniSkipMapping(entryId: String): Maybe<AniSkipMapping> {
        return api.info.entry(entryId)
            .buildSingle()
            .flatMapMaybe { entry ->
                val titles = listOf(entry.name) + entry.synonyms.map { it.name }
                aniListApi.search(entry.name)
                    .retrySearch()
                    .onErrorReturnItem(emptyList())
                    .flatMapMaybe { candidates ->
                        val match = TitleMatcher.bestMatch(titles, candidates)
                        if (match == null) {
                            Maybe.empty()
                        } else {
                            aniSkipApi.relationRules(match.malId)
                                .onErrorReturnItem(emptyList())
                                .map { rules -> AniSkipMapping(match.malId, rules) }
                                .toMaybe()
                        }
                    }
            }
            .onErrorResumeNext { _: Throwable -> Maybe.empty() }
    }

    fun skipTimes(mapping: AniSkipMapping, episode: Int, episodeLengthSeconds: Int): Single<List<SkipTime>> {
        val target = mapping.redirectEpisode(episode)
        return aniSkipApi.skipTimes(target.malId, target.episode, episodeLengthSeconds)
    }

    private fun AniSkipMapping.redirectEpisode(episode: Int): AniSkipEpisode {
        val rule = relationRules.firstOrNull { it.from.contains(episode) }
        return when {
            rule == null -> AniSkipEpisode(malId, episode)
            rule.to.end != null && rule.to.start + episode - rule.from.start > rule.to.end -> {
                AniSkipEpisode(malId, episode)
            }
            else -> AniSkipEpisode(rule.to.malId, rule.to.start + episode - rule.from.start)
        }
    }

    private fun RelationRuleRange.contains(episode: Int): Boolean =
        episode >= start && (end == null || episode <= end)

    private fun Single<List<TitleCandidate>>.retrySearch(attempts: Int = 3): Single<List<TitleCandidate>> {
        return retryWhen { errors ->
            errors.zipWith(Flowable.range(1, attempts - 1)) { _, retryCount -> retryCount }
                .flatMap { retryCount ->
                    Flowable.timer(retryCount.toLong() * 2L, TimeUnit.SECONDS)
                }
        }
    }

    private data class AniSkipEpisode(val malId: Long, val episode: Int)

    companion object {
        const val PAGE_SIZE = 30
    }
}
