package me.proxer.tv.aniskip

import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import io.reactivex.Single
import me.proxer.app.util.extension.toSingle
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException

class AniListApi(
    private val client: OkHttpClient,
    moshi: Moshi
) {
    private val requestAdapter = moshi.adapter(AniListRequest::class.java)
    private val responseAdapter = moshi.adapter(AniListResponse::class.java)

    fun search(query: String, limit: Int = 8): Single<List<TitleCandidate>> {
        val body = requestAdapter.toJson(AniListRequest(searchQuery, AniListVariables(query, limit)))
            .toRequestBody(JSON)

        return client.newCall(Request.Builder().url("https://graphql.anilist.co").post(body).build())
            .toSingle()
            .map { response -> response.readBody(responseAdapter) }
            .map { it.data?.page?.media.orEmpty() }
            .map { media ->
                media.mapNotNull { entry ->
                    entry.malId?.let { malId -> TitleCandidate(malId, entry.allTitles()) }
                }.take(limit)
            }
    }

    private fun <T> Response.readBody(adapter: JsonAdapter<T>): T {
        use {
            if (!isSuccessful) throw IOException("AniList request failed with HTTP $code")
            return adapter.fromJson(body?.string().orEmpty())
                ?: throw IOException("AniList returned an empty response")
        }
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()

        val searchQuery = """
            query (${'$'}title: String, ${'$'}perPage: Int) {
              Page(page: 1, perPage: ${'$'}perPage) {
                media(search: ${'$'}title, type: ANIME) {
                  idMal
                  title {
                    romaji
                    english
                    native
                    userPreferred
                  }
                  synonyms
                }
              }
            }
        """.trimIndent()
    }
}
