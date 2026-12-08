package com.smartautoreply.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smartautoreply.app.SmartAutoReplyApp
import com.smartautoreply.app.data.db.ContactListType
import com.smartautoreply.app.data.db.ContactRule
import com.smartautoreply.app.data.db.ModeEntity
import com.smartautoreply.app.data.db.ReplyLogEntry
import com.smartautoreply.app.data.settings.AppSettings
import com.smartautoreply.app.domain.ModeType
import com.smartautoreply.app.prayer.LocationHelper
import com.smartautoreply.app.prayer.PrayerSchedule
import com.smartautoreply.app.prayer.PrayerSettings
import com.smartautoreply.app.prayer.PrayerWindow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val c = (app as SmartAutoReplyApp).container
    private val started = SharingStarted.WhileSubscribed(5_000)

    val modes: StateFlow<List<ModeEntity>> = c.modeRepo.modes.stateIn(viewModelScope, started, emptyList())
    val settings: StateFlow<AppSettings> = c.settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val prayer: StateFlow<PrayerSettings> = c.settingsRepo.prayer.stateIn(viewModelScope, started, PrayerSettings())
    val contacts: StateFlow<List<ContactRule>> = c.db.contactRuleDao().observeAll().stateIn(viewModelScope, started, emptyList())
    val log: StateFlow<List<ReplyLogEntry>> = c.db.replyLogDao().observeRecent(300).stateIn(viewModelScope, started, emptyList())

    val repliesToday: StateFlow<Int> = c.db.replyLogDao()
        .observeRepliesSince(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
        .stateIn(viewModelScope, started, 0)

    val todayPrayers: StateFlow<List<PrayerWindow>> = c.settingsRepo.prayer
        .map { PrayerSchedule.windowsFor(LocalDate.now(), it) }
        .stateIn(viewModelScope, started, emptyList())

    val nextPrayer: StateFlow<PrayerWindow?> = c.settingsRepo.prayer
        .map { if (it.enabled) PrayerSchedule.next(it, System.currentTimeMillis()) else null }
        .stateIn(viewModelScope, started, null)

    init {
        viewModelScope.launch { c.modeRepo.ensureDefaults() }
    }

    fun setModeActive(type: ModeType, on: Boolean) = viewModelScope.launch { c.controller.setManual(type, on) }

    fun saveMessage(type: ModeType, message: String, customTitle: String) = viewModelScope.launch {
        c.modeRepo.saveMessage(type, message.trim(), customTitle.trim())
        c.controller.refreshStatusNotification()
    }

    fun saveSchedule(type: ModeType, enabled: Boolean, start: Int, end: Int, days: Int) = viewModelScope.launch {
        c.modeRepo.saveSchedule(type, enabled, start, end, days)
        if (enabled) c.controller.syncAutomaticWindows(type)
        c.scheduler.rescheduleAll()
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) = viewModelScope.launch {
        c.settingsRepo.updateSettings(transform)
        c.controller.refreshStatusNotification()
    }

    fun updatePrayer(transform: (PrayerSettings) -> PrayerSettings) = viewModelScope.launch {
        val wasEnabled = c.settingsRepo.prayerCurrent().enabled
        c.settingsRepo.updatePrayer(transform)
        if (!wasEnabled && c.settingsRepo.prayerCurrent().enabled) c.controller.syncAutomaticWindows(ModeType.NAMAZ)
        c.scheduler.rescheduleAll()
    }

    /** Fetches the device location and stores it for prayer times. Calls [onDone] with success. */
    fun useCurrentLocation(onDone: (Boolean) -> Unit) = viewModelScope.launch {
        val ctx = getApplication<Application>()
        val loc = LocationHelper.currentLocation(ctx)
        if (loc == null) {
            onDone(false)
            return@launch
        }
        val name = LocationHelper.placeName(ctx, loc.latitude, loc.longitude)
            ?: String.format(Locale.US, "%.3f, %.3f", loc.latitude, loc.longitude)
        updatePrayer { it.copy(latitude = loc.latitude, longitude = loc.longitude, locationName = name) }
        onDone(true)
    }

    fun addContact(type: ContactListType, name: String, phone: String) = viewModelScope.launch {
        if (name.isBlank() && phone.isBlank()) return@launch
        c.db.contactRuleDao().insert(ContactRule(listType = type.name, name = name.trim(), phone = phone.trim()))
    }

    fun removeContact(rule: ContactRule) = viewModelScope.launch { c.db.contactRuleDao().delete(rule) }

    fun clearLog() = viewModelScope.launch { c.db.replyLogDao().clear() }
}
