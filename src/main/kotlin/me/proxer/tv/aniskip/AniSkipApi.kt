package me.proxer.tv.aniskip

import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import io.reactivex.Single
import io.reactivex.schedulers.Schedulers
import me.proxer.app.util.extension.toSingle
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

class AniSkipApi(
    private val client: OkHttpClient,
    moshi: Moshi
) {
    private val skipTimesAdapter = moshi.adapter(AniSkipResponse::class.java)
    private val relationRulesAdapter = moshi.adapter(RelationRulesResponse::class.java)

    fun skipTimes(malId: Long, episode: Int, episodeLengthSeconds: Int): Single<List<SkipTime>> {
        return requestSkipTimes(malId, episode, episodeLengthSeconds)
            .onErrorResumeNext { error ->
                if (error.isRetryable()) {
                    Single.timer(RETRY_DELAY_MILLIS, TimeUnit.MILLISECONDS)
                        .flatMap { requestSkipTimes(malId, episode, episodeLengthSeconds).subscribeOn(Schedulers.io()) }
                        .onErrorResumeNext { secondError ->
                            if (secondError.isRetryable()) {
                                Single.timer(RETRY_DELAY_MILLIS * 3, TimeUnit.MILLISECONDS)
                                    .flatMap { requestSkipTimes(malId, episode, 0).subscribeOn(Schedulers.io()) }
                            } else {
                                Single.error(secondError)
                            }
                        }
                } else {
                    Single.error(error)
                }
            }
    }

    private fun requestSkipTimes(malId: Long, episode: Int, episodeLengthSeconds: Int): Single<List<SkipTime>> {
        val url = "https://api.aniskip.com/v2/skip-times/$malId/$episode".toHttpUrl().newBuilder()
            .addQueryParameter("types", "op")
            .addQueryParameter("types", "ed")
            .addQueryParameter("episodeLength", episodeLengthSeconds.toString())
            .build()
        return client.newCall(Request.Builder().url(url).get().build())
            .toSingle()
            .flatMap { response ->
                if (response.code == 404) {
                    Single.just(emptyList())
                } else {
                    Single.just(response.readBody(skipTimesAdapter))
                        .map { parsed ->
                            if (!parsed.found) {
                                emptyList()
                            } else {
                                parsed.results.mapNotNull { result ->
                                    val start = (result.interval.startTime * 1_000.0).toLong()
                                    val end = (result.interval.endTime * 1_000.0).toLong()
                                    if (end > start && result.skipType in setOf("op", "ed")) {
                                        SkipTime(start, end, result.skipType)
                                    } else {
                                        null
                                    }
                                }
                            }
                        }
                }
            }
    }

    fun relationRules(malId: Long): Single<List<RelationRule>> {
        val url = "https://api.aniskip.com/v2/relation-rules/$malId".toHttpUrl()
        return client.newCall(Request.Builder().url(url).get().build())
            .toSingle()
            .flatMap { response ->
                if (response.code == 404) {
                    Single.just(emptyList())
                } else {
                    Single.just(response.readBody(relationRulesAdapter))
                        .map { if (it.found) it.rules else emptyList() }
                }
            }
    }

    private fun <T> Response.readBody(adapter: JsonAdapter<T>): T {
        use {
            if (!isSuccessful) throw IOException("AniSkip request failed with HTTP $code")
            return adapter.fromJson(body?.string().orEmpty())
                ?: throw IOException("AniSkip returned an empty response")
        }
    }

    private fun Throwable.isRetryable(): Boolean = this is IOException

    private companion object {
        private const val RETRY_DELAY_MILLIS = 500L
    }
}
