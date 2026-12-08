package com.smartautoreply.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Pure time helpers for weekly mode schedules. Minutes are minutes-of-day (0..1439). Days bitmask: bit0 = Monday … bit6 = Sunday. */
object ScheduleMath {

    const val ALL_DAYS = 0b1111111

    fun dayEnabled(days: Int, date: LocalDate): Boolean =
        days and (1 shl (date.dayOfWeek.value - 1)) != 0

    private fun at(date: LocalDate, minute: Int, zone: ZoneId): ZonedDateTime =
        date.atTime(minute / 60, minute % 60).atZone(zone)

    /** End of a window that started at [start]: same day at [endMinute], or next day if that is not after start. */
    fun endFor(start: ZonedDateTime, endMinute: Int): ZonedDateTime {
        var end = at(start.toLocalDate(), endMinute, start.zone)
        if (!end.isAfter(start)) end = end.plusDays(1)
        return end
    }

    /** Next start strictly after [nowMillis], or null if no days are selected. */
    fun nextStart(startMinute: Int, days: Int, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (days and ALL_DAYS == 0) return null
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        for (offset in 0..7) {
            val date = today.plusDays(offset.toLong())
            if (!dayEnabled(days, date)) continue
            val candidate = at(date, startMinute, zone).toInstant().toEpochMilli()
            if (candidate > nowMillis) return candidate
        }
        return null
    }

    /** If [nowMillis] falls inside a scheduled window, returns that window's end (millis), else null. */
    fun currentWindowEnd(startMinute: Int, endMinute: Int, days: Int, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (startMinute == endMinute) return null
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        for (offset in listOf(0L, -1L)) {
            val date = today.plusDays(offset)
            if (!dayEnabled(days, date)) continue
            val start = at(date, startMinute, zone)
            val end = endFor(start, endMinute)
            val s = start.toInstant().toEpochMilli()
            val e = end.toInstant().toEpochMilli()
            if (nowMillis in s until e) return e
        }
        return null
    }

    /** True if [minute] is within [start, end) — supports overnight ranges like 22:00–06:00. */
    fun isWithin(start: Int, end: Int, minute: Int): Boolean =
        if (start == end) true
        else if (start < end) minute in start until end
        else minute >= start || minute < end

    fun minuteOfDay(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        val t = Instant.ofEpochMilli(nowMillis).atZone(zone)
        return t.hour * 60 + t.minute
    }
}
