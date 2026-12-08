package com.smartautoreply.app.data

import com.smartautoreply.app.data.db.modeType
import com.smartautoreply.app.data.settings.SettingsRepository
import com.smartautoreply.app.domain.ActivationSource
import com.smartautoreply.app.domain.ModeType
import com.smartautoreply.app.domain.ScheduleMath
import com.smartautoreply.app.notifications.AppNotifier
import com.smartautoreply.app.prayer.PrayerSchedule
import com.smartautoreply.app.scheduling.AlarmScheduler
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Single entry point for turning modes on/off. Keeps DB, alarms and notifications consistent. */
class ModeController(
    private val modeRepo: ModeRepository,
    private val settingsRepo: SettingsRepository,
    private val scheduler: AlarmScheduler,
    private val notifier: AppNotifier,
) {
    private val mutex = Mutex()

    suspend fun setManual(type: ModeType, on: Boolean) {
        if (on) {
            val minutes = settingsRepo.current().manualAutoOffMinutes
            val off = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
            activate(type, ActivationSource.MANUAL, off)
        } else {
            deactivate(type, allowResume = false)
        }
    }

    suspend fun activate(type: ModeType, source: ActivationSource, autoOffAt: Long, label: String = "") = mutex.withLock {
        val before = activeSet()
        modeRepo.activate(type, source, autoOffAt, label)
        afterChange(before)
    }

    suspend fun deactivate(type: ModeType, allowResume: Boolean) = mutex.withLock {
        val before = activeSet()
        val resume = modeRepo.deactivate(type)
        if (allowResume && resume != null) {
            modeRepo.activate(resume.first, ActivationSource.MANUAL, resume.second)
        }
        afterChange(before)
    }

    suspend fun deactivateAll() = mutex.withLock {
        val before = activeSet()
        modeRepo.activeModes().forEach { modeRepo.deactivate(it.modeType()) }
        afterChange(before)
    }

    /** Turns off modes whose auto-off time has passed (covers late or lost alarms). */
    suspend fun enforceExpiry() {
        val now = System.currentTimeMillis()
        modeRepo.activeModes()
            .filter { it.autoOffAt in 1..now }
            .forEach { deactivate(it.modeType(), allowResume = true) }
    }

    /**
     * Activates modes whose schedule window (or prayer window) is happening right now.
     * Used after boot and when a schedule is saved, so a window that already started isn't missed.
     */
    suspend fun syncAutomaticWindows(onlyType: ModeType? = null) {
        val now = System.currentTimeMillis()
        modeRepo.all()
            .filter { !it.isActive && it.scheduleEnabled && (onlyType == null || it.modeType() == onlyType) }
            .forEach { m ->
                val end = ScheduleMath.currentWindowEnd(m.scheduleStartMinute, m.scheduleEndMinute, m.scheduleDays, now)
                if (end != null) activate(m.modeType(), ActivationSource.SCHEDULE, end)
            }
        if (onlyType == null || onlyType == ModeType.NAMAZ) {
            val prayer = settingsRepo.prayerCurrent()
            val namaz = modeRepo.get(ModeType.NAMAZ)
            if (prayer.enabled && namaz != null && !namaz.isActive) {
                PrayerSchedule.current(prayer, now)?.let {
                    activate(ModeType.NAMAZ, ActivationSource.PRAYER, it.endMillis, it.prayer.name)
                }
            }
        }
    }

    suspend fun refreshStatusNotification() {
        notifier.updateStatus(modeRepo.activeModes(), settingsRepo.current())
    }

    private suspend fun activeSet(): Set<ModeType> = modeRepo.activeModes().map { it.modeType() }.toSet()

    private suspend fun afterChange(before: Set<ModeType>) {
        val active = modeRepo.activeModes()
        val after = active.map { it.modeType() }.toSet()
        val settings = settingsRepo.current()
        if (settings.notifyModeChanges) {
            (after - before).forEach { t -> active.firstOrNull { it.modeType() == t }?.let { notifier.modeActivated(it) } }
            (before - after).forEach { t -> notifier.modeDeactivated(t) }
        }
        notifier.updateStatus(active, settings)
        scheduler.rescheduleAll()
    }
}
