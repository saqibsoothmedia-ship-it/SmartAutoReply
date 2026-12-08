package com.smartautoreply.app.scheduling

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.smartautoreply.app.SmartAutoReplyApp
import com.smartautoreply.app.domain.ActivationSource
import com.smartautoreply.app.domain.ModeType
import com.smartautoreply.app.domain.ScheduleMath
import com.smartautoreply.app.prayer.Prayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** Runs [block] off the main thread while keeping the broadcast alive until it finishes. */
private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            block()
        } catch (t: Throwable) {
            Log.e("SmartAutoReply", "Receiver failed", t)
        } finally {
            pending.finish()
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = (context.applicationContext as SmartAutoReplyApp).container
        runAsync {
            c.modeRepo.ensureDefaults()
            val now = System.currentTimeMillis()
            when (intent.action) {
                ACTION_MODE_OFF -> {
                    val type = ModeType.fromName(intent.getStringExtra(EXTRA_MODE)) ?: return@runAsync
                    val m = c.modeRepo.get(type)
                    // Ignore stale alarms (e.g. user extended or re-activated the mode).
                    if (m != null && m.isActive && m.autoOffAt != 0L && m.autoOffAt <= now + 30_000) {
                        c.controller.deactivate(type, allowResume = true)
                    }
                }
                ACTION_SCHEDULE_START -> {
                    val type = ModeType.fromName(intent.getStringExtra(EXTRA_MODE)) ?: return@runAsync
                    val m = c.modeRepo.get(type)
                    if (m != null && m.scheduleEnabled) {
                        val end = ScheduleMath.endFor(ZonedDateTime.now(), m.scheduleEndMinute).toInstant().toEpochMilli()
                        c.controller.activate(type, ActivationSource.SCHEDULE, end)
                    }
                }
                ACTION_PRAYER_START -> {
                    val prayer = runCatching { Prayer.valueOf(intent.getStringExtra(EXTRA_PRAYER) ?: "") }.getOrNull()
                    val endAt = intent.getLongExtra(EXTRA_END_AT, 0L)
                    if (prayer != null && endAt > now && c.settingsRepo.prayerCurrent().enabled) {
                        c.controller.activate(ModeType.NAMAZ, ActivationSource.PRAYER, endAt, prayer.name)
                    }
                }
                ACTION_USER_OFF -> {
                    val type = ModeType.fromName(intent.getStringExtra(EXTRA_MODE))
                    if (type != null) c.controller.deactivate(type, allowResume = false)
                    else c.controller.deactivateAll()
                }
            }
            c.scheduler.rescheduleAll()
        }
    }

    companion object {
        const val ACTION_MODE_OFF = "com.smartautoreply.app.MODE_OFF"
        const val ACTION_SCHEDULE_START = "com.smartautoreply.app.SCHEDULE_START"
        const val ACTION_PRAYER_START = "com.smartautoreply.app.PRAYER_START"
        const val ACTION_USER_OFF = "com.smartautoreply.app.USER_OFF"
        const val EXTRA_MODE = "mode"
        const val EXTRA_PRAYER = "prayer"
        const val EXTRA_END_AT = "end_at"
    }
}

/** Restores alarms after reboot, app update, clock/time-zone change or exact-alarm permission change. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = (context.applicationContext as SmartAutoReplyApp).container
        runAsync {
            c.modeRepo.ensureDefaults()
            c.controller.enforceExpiry()
            c.controller.syncAutomaticWindows()
            c.scheduler.rescheduleAll()
            c.controller.refreshStatusNotification()
        }
    }
}
