package me.proxer.tv.aniskip

import java.util.Locale

object TitleMatcher {
    private const val MINIMUM_SCORE = 0.78

    fun bestMatch(proxerTitles: List<String>, candidates: List<TitleSearchCandidate>): TitleSearchCandidate? {
        return candidates
            .map { candidate -> candidate to score(proxerTitles, candidate.allTitles()) }
            .maxByOrNull { it.second }
            ?.takeIf { it.second >= MINIMUM_SCORE }
            ?.first
    }

    private fun score(left: List<String>, right: List<String>): Double {
        return left.asSequence()
            .map(::normalize)
            .filter(String::isNotEmpty)
            .flatMap { leftTitle ->
                right.asSequence()
                    .map(::normalize)
                    .filter(String::isNotEmpty)
                    .map { rightTitle -> similarity(leftTitle, rightTitle) }
            }
            .maxOrNull() ?: 0.0
    }

    private fun normalize(value: String): String = value
        .lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")

    private fun similarity(left: String, right: String): Double = when {
        left == right -> 1.0
        maxOf(left.length, right.length) == 0 -> 1.0
        else -> {
            val longest = maxOf(left.length, right.length)
            1.0 - levenshteinDistance(left, right).toDouble() / longest
        }
    }

    private fun levenshteinDistance(left: String, right: String): Int {
        var previous = IntArray(right.length + 1) { it }
        for (leftIndex in left.indices) {
            val current = IntArray(right.length + 1)
            current[0] = leftIndex + 1
            for (rightIndex in right.indices) {
                current[rightIndex + 1] = minOf(
                    current[rightIndex] + 1,
                    previous[rightIndex + 1] + 1,
                    previous[rightIndex] + if (left[leftIndex] == right[rightIndex]) 0 else 1
                )
            }
            previous = current
        }
        return previous[right.length]
    }
}
