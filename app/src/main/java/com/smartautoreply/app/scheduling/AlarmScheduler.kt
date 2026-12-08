package com.smartautoreply.app.scheduling

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.smartautoreply.app.data.ModeRepository
import com.smartautoreply.app.data.db.modeType
import com.smartautoreply.app.data.settings.SettingsRepository
import com.smartautoreply.app.domain.ModeType
import com.smartautoreply.app.domain.ScheduleMath
import com.smartautoreply.app.prayer.PrayerSchedule

/**
 * Keeps AlarmManager in sync with the database. [rescheduleAll] is idempotent: it recomputes every
 * alarm from the current state and is called after every change, after boot and after each alarm.
 */
class AlarmScheduler(
    private val context: Context,
    private val modeRepo: ModeRepository,
    private val settingsRepo: SettingsRepository,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    suspend fun rescheduleAll() {
        val now = System.currentTimeMillis()
        modeRepo.all().forEach { m ->
            val type = m.modeType()
            val offCode = REQ_OFF_BASE + type.ordinal
            if (m.isActive && m.autoOffAt > 0) {
                set(offCode, maxOf(m.autoOffAt, now + 1_000), intent(AlarmReceiver.ACTION_MODE_OFF, type))
            } else cancel(offCode, intent(AlarmReceiver.ACTION_MODE_OFF, type))

            val startCode = REQ_START_BASE + type.ordinal
            val next = if (m.scheduleEnabled) ScheduleMath.nextStart(m.scheduleStartMinute, m.scheduleDays, now) else null
            if (next != null) set(startCode, next, intent(AlarmReceiver.ACTION_SCHEDULE_START, type))
            else cancel(startCode, intent(AlarmReceiver.ACTION_SCHEDULE_START, type))
        }

        val prayer = settingsRepo.prayerCurrent()
        val prayerIntent = Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_PRAYER_START)
        val window = if (prayer.enabled) PrayerSchedule.next(prayer, now) else null
        if (window != null) {
            prayerIntent.putExtra(AlarmReceiver.EXTRA_PRAYER, window.prayer.name)
            prayerIntent.putExtra(AlarmReceiver.EXTRA_END_AT, window.endMillis)
            set(REQ_PRAYER, window.startMillis, prayerIntent)
        } else cancel(REQ_PRAYER, prayerIntent)
    }

    private fun intent(action: String, type: ModeType) =
        Intent(context, AlarmReceiver::class.java).setAction(action).putExtra(AlarmReceiver.EXTRA_MODE, type.name)

    private fun pending(code: Int, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun set(code: Int, atMillis: Long, intent: Intent) {
        val pi = pending(code, intent)
        try {
            if (canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            } else {
                // Without the exact-alarm permission Android may delay this by several minutes.
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }

    private fun cancel(code: Int, intent: Intent) {
        alarmManager.cancel(pending(code, intent))
    }

    companion object {
        private const val REQ_OFF_BASE = 100
        private const val REQ_START_BASE = 200
        private const val REQ_PRAYER = 300
    }
}
