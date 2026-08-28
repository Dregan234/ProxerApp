package me.proxer.tv.aniskip

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

interface TitleSearchCandidate {
    val malId: Long
    fun allTitles(): List<String>
}

data class TitleCandidate(
    override val malId: Long,
    private val titles: List<String>
) : TitleSearchCandidate {
    override fun allTitles(): List<String> = titles
}

@JsonClass(generateAdapter = true)
data class AniListRequest(
    val query: String,
    val variables: AniListVariables
)

@JsonClass(generateAdapter = true)
data class AniListVariables(
    val title: String,
    val perPage: Int
)

@JsonClass(generateAdapter = true)
data class AniListResponse(
    @Json(name = "data") val data: AniListData? = null
)

@JsonClass(generateAdapter = true)
data class AniListData(
    @Json(name = "Page") val page: AniListPage? = null
)

@JsonClass(generateAdapter = true)
data class AniListPage(
    @Json(name = "media") val media: List<AniListMedia> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AniListMedia(
    @Json(name = "idMal") val malId: Long?,
    @Json(name = "title") val title: AniListTitle? = null,
    @Json(name = "synonyms") val synonyms: List<String> = emptyList()
) {
    fun allTitles(): List<String> = buildList {
        title?.userPreferred?.let(::add)
        title?.romaji?.let(::add)
        title?.english?.let(::add)
        title?.native?.let(::add)
        addAll(synonyms)
    }.filter { it.isNotBlank() }.distinct()
}

@JsonClass(generateAdapter = true)
data class AniListTitle(
    val romaji: String? = null,
    val english: String? = null,
    val native: String? = null,
    @Json(name = "userPreferred") val userPreferred: String? = null
)
