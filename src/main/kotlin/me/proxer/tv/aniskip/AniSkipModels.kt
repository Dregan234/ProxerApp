package me.proxer.tv.aniskip

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AniSkipResponse(
    val found: Boolean,
    val results: List<AniSkipResult> = emptyList()
)

@JsonClass(generateAdapter = true)
data class AniSkipResult(
    val interval: AniSkipInterval,
    @Json(name = "skipType") val skipType: String
)

@JsonClass(generateAdapter = true)
data class AniSkipInterval(
    @Json(name = "startTime") val startTime: Double,
    @Json(name = "endTime") val endTime: Double
)

@JsonClass(generateAdapter = true)
data class RelationRulesResponse(
    val found: Boolean,
    val rules: List<RelationRule> = emptyList()
)

@JsonClass(generateAdapter = true)
data class RelationRule(
    val from: RelationRuleRange,
    val to: RelationRuleTarget
)

@JsonClass(generateAdapter = true)
data class RelationRuleRange(
    val start: Int,
    val end: Int?
)

@JsonClass(generateAdapter = true)
data class RelationRuleTarget(
    @Json(name = "malId") val malId: Long,
    val start: Int,
    val end: Int?
)

@JsonClass(generateAdapter = true)
data class AniSkipMapping(
    val malId: Long,
    val relationRules: List<RelationRule> = emptyList()
)

data class SkipTime(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val type: String
)
