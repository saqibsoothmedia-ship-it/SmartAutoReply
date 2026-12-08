package com.smartautoreply.app.prayer

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tan

/**
 * On-device prayer time calculation (astronomical method used by PrayTimes.org).
 * No network needed. Results may differ by a minute or two from local mosque timetables;
 * users can shift activation with per-prayer offsets.
 */
object PrayerTimesCalculator {

    fun calculate(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        zone: ZoneId,
        method: CalcMethod,
        asrHanafi: Boolean,
    ): Map<Prayer, ZonedDateTime> {
        val tzHours = zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        val jDate = julian(date.year, date.monthValue, date.dayOfMonth) - longitude / (15.0 * 24.0)

        fun sunPosition(jd: Double): Pair<Double, Double> {
            val d = jd - 2451545.0
            val g = fixAngle(357.529 + 0.98560028 * d)
            val q = fixAngle(280.459 + 0.98564736 * d)
            val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
            val e = 23.439 - 0.00000036 * d
            val ra = fixHour(darctan2(dcos(e) * dsin(l), dcos(l)) / 15.0)
            val eqt = q / 15.0 - ra
            val decl = darcsin(dsin(e) * dsin(l))
            return decl to eqt
        }

        fun midDay(t: Double): Double = fixHour(12 - sunPosition(jDate + t).second)

        fun sunAngleTime(angle: Double, t: Double, beforeNoon: Boolean): Double {
            val decl = sunPosition(jDate + t).first
            val noon = midDay(t)
            val v = (-dsin(angle) - dsin(decl) * dsin(latitude)) / (dcos(decl) * dcos(latitude))
            if (v < -1.0 || v > 1.0) return Double.NaN
            val diff = darccos(v) / 15.0
            return noon + if (beforeNoon) -diff else diff
        }

        fun asrTime(factor: Double, t: Double): Double {
            val decl = sunPosition(jDate + t).first
            val angle = -darccot(factor + dtan(abs(latitude - decl)))
            return sunAngleTime(angle, t, beforeNoon = false)
        }

        var fajr = sunAngleTime(method.fajrAngle, 5 / 24.0, true)
        val sunrise = sunAngleTime(0.833, 6 / 24.0, true)
        val dhuhr = midDay(12 / 24.0)
        val asr = asrTime(if (asrHanafi) 2.0 else 1.0, 13 / 24.0)
        val sunset = sunAngleTime(0.833, 18 / 24.0, false)
        val maghrib = sunset
        var isha = method.ishaAngle?.let { sunAngleTime(it, 18 / 24.0, false) }
            ?: (maghrib + (method.ishaMinutesAfterMaghrib ?: 90) / 60.0)

        // High-latitude safety (angle-based rule) for days when the sun never reaches the angle.
        if (!sunrise.isNaN() && !sunset.isNaN()) {
            val night = fixHour(sunrise - sunset)
            val fajrPortion = method.fajrAngle / 60.0 * night
            if (fajr.isNaN() || fixHour(sunrise - fajr) > fajrPortion) fajr = sunrise - fajrPortion
            method.ishaAngle?.let { angle ->
                val ishaPortion = angle / 60.0 * night
                if (isha.isNaN() || fixHour(isha - sunset) > ishaPortion) isha = sunset + ishaPortion
            }
        }

        fun toTime(hours: Double): ZonedDateTime? {
            if (hours.isNaN()) return null
            val local = hours + tzHours - longitude / 15.0
            val minutes = (local * 60.0).roundToLong()
            return date.atStartOfDay().plusMinutes(minutes).atZone(zone)
        }

        return buildMap {
            toTime(fajr)?.let { put(Prayer.FAJR, it) }
            toTime(dhuhr)?.let { put(Prayer.DHUHR, it) }
            toTime(asr)?.let { put(Prayer.ASR, it) }
            toTime(maghrib)?.let { put(Prayer.MAGHRIB, it) }
            toTime(isha)?.let { put(Prayer.ISHA, it) }
        }
    }

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun rad(d: Double) = d * Math.PI / 180.0
    private fun deg(r: Double) = r * 180.0 / Math.PI
    private fun dsin(d: Double) = sin(rad(d))
    private fun dcos(d: Double) = cos(rad(d))
    private fun dtan(d: Double) = tan(rad(d))
    private fun darcsin(x: Double) = deg(asin(x))
    private fun darccos(x: Double) = deg(acos(x))
    private fun darctan2(y: Double, x: Double) = deg(atan2(y, x))
    private fun darccot(x: Double) = deg(atan(1.0 / x))
    private fun fix(a: Double, b: Double): Double { val r = a - b * floor(a / b); return if (r < 0) r + b else r }
    private fun fixAngle(a: Double) = fix(a, 360.0)
    private fun fixHour(a: Double) = fix(a, 24.0)
}

/** A concrete Namaz Mode window derived from prayer times + user offsets. */
data class PrayerWindow(val prayer: Prayer, val prayerTime: ZonedDateTime, val startMillis: Long, val endMillis: Long)

object PrayerSchedule {

    fun windowsFor(date: LocalDate, s: PrayerSettings, zone: ZoneId = ZoneId.systemDefault()): List<PrayerWindow> {
        val times = PrayerTimesCalculator.calculate(date, s.latitude, s.longitude, zone, s.method, s.asrHanafi)
        return Prayer.entries.mapNotNull { p ->
            val t = times[p] ?: return@mapNotNull null
            val cfg = s.config(p)
            val start = t.plusMinutes(cfg.offsetMinutes.toLong())
            val duration = if (p == Prayer.DHUHR && date.dayOfWeek == DayOfWeek.FRIDAY) s.jumuahDurationMinutes else cfg.durationMinutes
            val startMs = start.toInstant().toEpochMilli()
            PrayerWindow(p, t, startMs, startMs + duration * 60_000L)
        }
    }

    /** Next enabled prayer window whose start is after [nowMillis]. */
    fun next(s: PrayerSettings, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): PrayerWindow? {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        for (offset in 0L..2L) {
            windowsFor(today.plusDays(offset), s, zone)
                .firstOrNull { s.config(it.prayer).enabled && it.startMillis > nowMillis }
                ?.let { return it }
        }
        return null
    }

    /** Enabled prayer window that contains [nowMillis], if any. */
    fun current(s: PrayerSettings, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): PrayerWindow? {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        return (windowsFor(today.minusDays(1), s, zone) + windowsFor(today, s, zone))
            .firstOrNull { s.config(it.prayer).enabled && nowMillis >= it.startMillis && nowMillis < it.endMillis }
    }
}
