package me.proxer.app.anime.resolver

import io.reactivex.Single
import me.proxer.app.TvApplication
import me.proxer.app.exception.StreamResolutionException
import me.proxer.app.util.extension.buildSingle
import me.proxer.app.util.extension.toBodySingle
import me.proxer.app.util.extension.toPrefixedUrlOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request

private val sourceTagRegex = Regex("<source\\b[^>]*>", RegexOption.IGNORE_CASE)
private val attributeRegex = Regex("([a-zA-Z_:][-a-zA-Z0-9_:.]*)\\s*=\\s*[\"']([^\"']*)[\"']")
private val hrefRegex = Regex("href\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)

/**
 * Resolves the newer "Proxer-Stream Airing" hoster (type "ps-test").
 *
 * The API returns the stream link as an HTML anchor (or plain URL); the linked embed page contains a
 * direct, short-lived `<source type="..." src="...">` tag. The URL carries an expiry token, so it has
 * to be resolved freshly for every playback.
 */
object ProxerStreamAiringResolver : StreamResolver() {

    override val name = "Proxer-Stream Airing"

    override fun supports(name: String) = name.equals(this.name, ignoreCase = true) ||
        name.equals(AIRING_HOSTER_TYPE, ignoreCase = true)

    override fun resolve(id: String): Single<StreamResolutionResult> {
        return api.anime.link(id)
            .buildSingle()
            .flatMap { link ->
                val embedUrl = extractProxerStreamAiringEmbedUrl(link) ?: throw StreamResolutionException()

                client.newCall(
                    Request.Builder()
                        .get()
                        .url(embedUrl)
                        .header("User-Agent", TvApplication.USER_AGENT)
                        .header("Connection", "close")
                        .build()
                )
                    .toBodySingle()
            }
            .map { html ->
                val source = parseProxerStreamAiringSource(html) ?: throw StreamResolutionException()

                StreamResolutionResult.Video(source.url, source.mimeType)
            }
    }

    const val AIRING_HOSTER_TYPE = "ps-test"
}

data class AiringStreamSource(
    val url: HttpUrl,
    val mimeType: String
)

fun extractProxerStreamAiringEmbedUrl(link: String): HttpUrl? {
    val trimmed = link.trim()
    val candidate = if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        hrefRegex.find(trimmed)?.groupValues?.get(1)?.let { unescapeHtmlAttribute(it) } ?: trimmed
    }

    return candidate.toPrefixedUrlOrNull()
}

fun parseProxerStreamAiringSource(html: String): AiringStreamSource? =
    sourceTagRegex.findAll(html).mapNotNull { tag ->
        val attributes = attributeRegex
            .findAll(tag.value)
            .associate { match ->
                match.groupValues[1].lowercase() to unescapeHtmlAttribute(match.groupValues[2])
            }
        val src = attributes["src"]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val url = src.toHttpUrlOrNull() ?: return@mapNotNull null
        val type = attributes["type"]
            ?.takeIf { it.startsWith("video/", ignoreCase = true) }
            ?: "video/mp4"

        AiringStreamSource(url, type)
    }.firstOrNull()

private fun unescapeHtmlAttribute(value: String) = value
    .replace("&amp;", "&")
    .replace("&#38;", "&")
    .replace("&#x26;", "&", ignoreCase = true)
