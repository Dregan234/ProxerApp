package me.proxer.tv.ui

import android.content.Context
import me.proxer.app.R
import me.proxer.library.enums.AnimeLanguage
import me.proxer.library.enums.CalendarDay
import me.proxer.library.enums.MediaLanguage
import me.proxer.library.enums.MediaState
import me.proxer.tv.tvLocale
import me.proxer.tv.tvString
import org.threeten.bp.Instant
import org.threeten.bp.ZoneId
import org.threeten.bp.format.DateTimeFormatter

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun CalendarDay.shortLabel(context: Context): String = context.tvString(
    when (this) {
        CalendarDay.MONDAY -> R.string.tv_weekday_short_monday
        CalendarDay.TUESDAY -> R.string.tv_weekday_short_tuesday
        CalendarDay.WEDNESDAY -> R.string.tv_weekday_short_wednesday
        CalendarDay.THURSDAY -> R.string.tv_weekday_short_thursday
        CalendarDay.FRIDAY -> R.string.tv_weekday_short_friday
        CalendarDay.SATURDAY -> R.string.tv_weekday_short_saturday
        CalendarDay.SUNDAY -> R.string.tv_weekday_short_sunday
    }
)

fun CalendarDay.longLabel(context: Context): String = context.tvString(
    when (this) {
        CalendarDay.MONDAY -> R.string.tv_weekday_long_monday
        CalendarDay.TUESDAY -> R.string.tv_weekday_long_tuesday
        CalendarDay.WEDNESDAY -> R.string.tv_weekday_long_wednesday
        CalendarDay.THURSDAY -> R.string.tv_weekday_long_thursday
        CalendarDay.FRIDAY -> R.string.tv_weekday_long_friday
        CalendarDay.SATURDAY -> R.string.tv_weekday_long_saturday
        CalendarDay.SUNDAY -> R.string.tv_weekday_long_sunday
    }
)

fun Instant.formatTime(zoneId: ZoneId = ZoneId.systemDefault()): String =
    atZone(zoneId).format(timeFormatter)

fun Instant.formatDate(context: Context, zoneId: ZoneId = ZoneId.systemDefault()): String =
    atZone(zoneId).format(
        DateTimeFormatter.ofPattern(context.tvString(R.string.tv_date_pattern), context.tvLocale())
    )

fun Instant.formatDateTime(context: Context, zoneId: ZoneId = ZoneId.systemDefault()): String =
    atZone(zoneId).format(
        DateTimeFormatter.ofPattern(context.tvString(R.string.tv_datetime_pattern), context.tvLocale())
    )

fun MediaState.label(context: Context): String = context.tvString(
    when (this) {
        MediaState.PRE_AIRING -> R.string.tv_state_pre_airing
        MediaState.AIRING -> R.string.tv_state_airing
        MediaState.FINISHED -> R.string.tv_state_finished
        MediaState.CANCELLED -> R.string.tv_state_cancelled
        MediaState.CANCELLED_SUB -> R.string.tv_state_cancelled_sub
    }
)

fun MediaLanguage.label(context: Context): String = context.tvString(
    when (this) {
        MediaLanguage.GERMAN -> R.string.tv_media_language_german
        MediaLanguage.ENGLISH -> R.string.tv_media_language_english
        MediaLanguage.GERMAN_SUB -> R.string.tv_media_language_german_sub
        MediaLanguage.GERMAN_DUB -> R.string.tv_media_language_german_dub
        MediaLanguage.ENGLISH_SUB -> R.string.tv_media_language_english_sub
        MediaLanguage.ENGLISH_DUB -> R.string.tv_media_language_english_dub
        MediaLanguage.OTHER -> R.string.tv_media_language_other
    }
)

fun AnimeLanguage.label(context: Context): String = context.tvString(
    when (this) {
        AnimeLanguage.GERMAN_SUB -> R.string.tv_media_language_german_sub
        AnimeLanguage.GERMAN_DUB -> R.string.tv_media_language_german_dub
        AnimeLanguage.ENGLISH_SUB -> R.string.tv_media_language_english_sub
        AnimeLanguage.ENGLISH_DUB -> R.string.tv_media_language_english_dub
        AnimeLanguage.OTHER -> R.string.tv_media_language_other
    }
)

fun ratingLabel(context: Context, rating: Float): String? =
    if (rating > 0f) "★ ${String.format(context.tvLocale(), "%.1f", rating)}" else null
