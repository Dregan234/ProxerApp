package me.proxer.tv.ui

import me.proxer.library.enums.AnimeLanguage
import me.proxer.library.enums.CalendarDay
import me.proxer.library.enums.MediaLanguage
import me.proxer.library.enums.MediaState
import org.threeten.bp.Instant
import org.threeten.bp.ZoneId
import org.threeten.bp.format.DateTimeFormatter

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.")
private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM., HH:mm")

fun CalendarDay.shortLabel(): String = when (this) {
    CalendarDay.MONDAY -> "Mo"
    CalendarDay.TUESDAY -> "Di"
    CalendarDay.WEDNESDAY -> "Mi"
    CalendarDay.THURSDAY -> "Do"
    CalendarDay.FRIDAY -> "Fr"
    CalendarDay.SATURDAY -> "Sa"
    CalendarDay.SUNDAY -> "So"
}

fun CalendarDay.longLabel(): String = when (this) {
    CalendarDay.MONDAY -> "Montag"
    CalendarDay.TUESDAY -> "Dienstag"
    CalendarDay.WEDNESDAY -> "Mittwoch"
    CalendarDay.THURSDAY -> "Donnerstag"
    CalendarDay.FRIDAY -> "Freitag"
    CalendarDay.SATURDAY -> "Samstag"
    CalendarDay.SUNDAY -> "Sonntag"
}

fun Instant.formatTime(zoneId: ZoneId = ZoneId.systemDefault()): String =
    atZone(zoneId).format(timeFormatter)

fun Instant.formatDate(zoneId: ZoneId = ZoneId.systemDefault()): String =
    atZone(zoneId).format(dateFormatter)

fun Instant.formatDateTime(zoneId: ZoneId = ZoneId.systemDefault()): String =
    atZone(zoneId).format(dateTimeFormatter)

fun MediaState.label(): String = when (this) {
    MediaState.PRE_AIRING -> "Geplant"
    MediaState.AIRING -> "Airing"
    MediaState.FINISHED -> "Abgeschlossen"
    MediaState.CANCELLED -> "Abgebrochen"
    MediaState.CANCELLED_SUB -> "Abgebrochen (Sub)"
}

fun MediaLanguage.label(): String = when (this) {
    MediaLanguage.GERMAN -> "Deutsch"
    MediaLanguage.ENGLISH -> "Englisch"
    MediaLanguage.GERMAN_SUB -> "Deutscher Sub"
    MediaLanguage.GERMAN_DUB -> "Deutscher Dub"
    MediaLanguage.ENGLISH_SUB -> "Englischer Sub"
    MediaLanguage.ENGLISH_DUB -> "Englischer Dub"
    MediaLanguage.OTHER -> "Andere"
}

fun AnimeLanguage.label(): String = when (this) {
    AnimeLanguage.GERMAN_SUB -> "Deutscher Sub"
    AnimeLanguage.GERMAN_DUB -> "Deutscher Dub"
    AnimeLanguage.ENGLISH_SUB -> "Englischer Sub"
    AnimeLanguage.ENGLISH_DUB -> "Englischer Dub"
    AnimeLanguage.OTHER -> "Andere"
}

fun ratingLabel(rating: Float): String? = if (rating > 0f) "★ ${"%.1f".format(rating)}" else null
