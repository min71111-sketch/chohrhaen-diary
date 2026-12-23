package com.chohrhaen.diary.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * v1.5.0 multi-day event helpers.
 *
 * The end date is stored in the third segment of the existing Supabase `color_tag` column
 * ("태그|#RRGGBB|YYYY-MM-DD") — zero SQL migration, 100% backward compatible with
 * 1-part legacy tags and 2-part "태그|#RRGGBB" values.
 */
enum class SpanPosition { SINGLE, START, MIDDLE, END }

/** One event's appearance on a single calendar day (used for continuous multi-day bars). */
data class DayOccurrence(
    val event: DiaryEvent,
    val position: SpanPosition,
    val spanDays: Int
)

/** Effective end date (always >= start date). Returns the start date for single-day/legacy events. */
fun DiaryEvent.endDateOrStart(): String {
    val start = date
    val end = ColorPalette.endDateOf(colorTag) ?: return start
    return if (end > start) end else start
}

fun DiaryEvent.isMultiDay(): Boolean = endDateOrStart() > date

/** Number of days the event covers (inclusive of both start and end). */
fun DiaryEvent.spanDays(): Int {
    val start = parseIsoDateOrNull(date) ?: return 1
    val end = parseIsoDateOrNull(endDateOrStart()) ?: return 1
    val diff = ChronoUnit.DAYS.between(start, end)
    return if (diff < 0L) 1 else (diff + 1L).toInt()
}

/** True when the event covers the given ISO date (between start and end, inclusive). */
fun DiaryEvent.occursOn(day: String): Boolean = day >= date && day <= endDateOrStart()

/** "1/21 ~ 1/24 (4일)" for multi-day events, null for single-day events. */
fun DiaryEvent.rangeBadge(): String? {
    if (!isMultiDay()) return null
    val start = parseIsoDateOrNull(date) ?: return null
    val end = parseIsoDateOrNull(endDateOrStart()) ?: return null
    return "${start.monthValue}/${start.dayOfMonth} ~ ${end.monthValue}/${end.dayOfMonth} (${spanDays()}일)"
}

/** Cute editor summary badge: "4일간 일정 (01.21 ~ 01.24)". */
fun multiDaySummaryBadge(start: LocalDate, end: LocalDate): String? {
    val days = ChronoUnit.DAYS.between(start, end).toInt() + 1
    if (days <= 1) return null
    return "${days}일간 일정 (%02d.%02d ~ %02d.%02d)".format(
        start.monthValue, start.dayOfMonth, end.monthValue, end.dayOfMonth
    )
}

/** Expands events across every day from start through end (max 366 days per event as a safety cap). */
fun expandEventsByDate(events: List<DiaryEvent>, maxSpanDays: Int = 366): Map<String, List<DayOccurrence>> {
    val map = LinkedHashMap<String, MutableList<DayOccurrence>>()
    val sorted = events.filter { !it.deleted }
        .sortedWith(compareBy({ it.date }, { it.time }, { it.title }))
    for (event in sorted) {
        val start = parseIsoDateOrNull(event.date) ?: continue
        val rawEnd = parseIsoDateOrNull(event.endDateOrStart()) ?: start
        val diff = ChronoUnit.DAYS.between(start, rawEnd)
        val total = if (diff < 0L) 1 else (diff + 1L).coerceAtMost(maxSpanDays.toLong()).toInt()
        for (offset in 0 until total) {
            val day = start.plusDays(offset.toLong())
            val position = when {
                total == 1 -> SpanPosition.SINGLE
                offset == 0 -> SpanPosition.START
                offset == total - 1 -> SpanPosition.END
                else -> SpanPosition.MIDDLE
            }
            map.getOrPut(day.toString()) { mutableListOf() }
                .add(DayOccurrence(event = event, position = position, spanDays = total))
        }
    }
    return map
}

private fun parseIsoDateOrNull(value: String?): LocalDate? {
    return try {
        LocalDate.parse(value?.trim().orEmpty())
    } catch (_: Exception) {
        null
    }
}
