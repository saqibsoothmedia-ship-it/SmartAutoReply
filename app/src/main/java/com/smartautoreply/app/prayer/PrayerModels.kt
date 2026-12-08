package com.smartautoreply.app.prayer

import androidx.annotation.StringRes
import com.smartautoreply.app.R

enum class Prayer(@StringRes val labelRes: Int, val defaultOffset: Int, val defaultDuration: Int) {
    FAJR(R.string.prayer_fajr, 0, 20),
    DHUHR(R.string.prayer_dhuhr, 10, 25),
    ASR(R.string.prayer_asr, 10, 20),
    MAGHRIB(R.string.prayer_maghrib, 5, 15),
    ISHA(R.string.prayer_isha, 10, 30),
}

/** Calculation conventions. Isha either by angle or a fixed number of minutes after Maghrib. */
enum class CalcMethod(
    @StringRes val labelRes: Int,
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaMinutesAfterMaghrib: Int?,
) {
    KARACHI(R.string.method_karachi, 18.0, 18.0, null),
    MWL(R.string.method_mwl, 18.0, 17.0, null),
    ISNA(R.string.method_isna, 15.0, 15.0, null),
    EGYPT(R.string.method_egypt, 19.5, 17.5, null),
    MAKKAH(R.string.method_makkah, 18.5, null, 90),
}

data class PrayerConfig(
    val enabled: Boolean = true,
    /** Minutes after the prayer time at which Namaz Mode turns on (e.g. Jamaat delay). */
    val offsetMinutes: Int,
    /** How long Namaz Mode stays on. */
    val durationMinutes: Int,
)

data class PrayerSettings(
    val enabled: Boolean = false,
    val latitude: Double = 24.8607,
    val longitude: Double = 67.0011,
    val locationName: String = "Karachi",
    val method: CalcMethod = CalcMethod.KARACHI,
    val asrHanafi: Boolean = true,
    val jumuahDurationMinutes: Int = 60,
    val prayers: Map<Prayer, PrayerConfig> = Prayer.entries.associateWith {
        PrayerConfig(true, it.defaultOffset, it.defaultDuration)
    },
) {
    fun config(p: Prayer): PrayerConfig = prayers[p] ?: PrayerConfig(true, p.defaultOffset, p.defaultDuration)
}
