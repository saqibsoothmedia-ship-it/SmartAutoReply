package com.smartautoreply.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.smartautoreply.app.prayer.CalcMethod
import com.smartautoreply.app.prayer.Prayer
import com.smartautoreply.app.prayer.PrayerConfig
import com.smartautoreply.app.prayer.PrayerSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ReplyScope { EVERYONE, SELECTED }
enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val allowMultipleModes: Boolean = false,
    val cooldownMinutes: Int = 30,
    val replyScope: ReplyScope = ReplyScope.EVERYONE,
    val replyToGroups: Boolean = false,
    val workingHoursEnabled: Boolean = false,
    val workingStartMinute: Int = 9 * 60,
    val workingEndMinute: Int = 18 * 60,
    /** Auto-off for modes switched on by hand. 0 = never. */
    val manualAutoOffMinutes: Int = 0,
    val notifyModeChanges: Boolean = true,
    val showStatusNotification: Boolean = true,
    val notifyEachReply: Boolean = false,
    val notifyEmergency: Boolean = true,
    val notifyMissedCalls: Boolean = true,
    val replyToMissedCalls: Boolean = true,
    val enableWhatsApp: Boolean = true,
    val enableWhatsAppBusiness: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

class SettingsRepository(private val context: Context) {

    private object K {
        val allowMultiple = booleanPreferencesKey("allow_multiple")
        val cooldown = intPreferencesKey("cooldown_minutes")
        val scope = stringPreferencesKey("reply_scope")
        val groups = booleanPreferencesKey("reply_groups")
        val whEnabled = booleanPreferencesKey("working_hours_enabled")
        val whStart = intPreferencesKey("working_start")
        val whEnd = intPreferencesKey("working_end")
        val manualOff = intPreferencesKey("manual_auto_off")
        val notifyModes = booleanPreferencesKey("notify_modes")
        val statusNotif = booleanPreferencesKey("status_notification")
        val notifyReply = booleanPreferencesKey("notify_each_reply")
        val notifyEmergency = booleanPreferencesKey("notify_emergency")
        val notifyCalls = booleanPreferencesKey("notify_missed_calls")
        val replyCalls = booleanPreferencesKey("reply_missed_calls")
        val wa = booleanPreferencesKey("enable_wa")
        val wab = booleanPreferencesKey("enable_wa_business")
        val theme = stringPreferencesKey("theme")

        val pEnabled = booleanPreferencesKey("prayer_enabled")
        val pLat = doublePreferencesKey("prayer_lat")
        val pLng = doublePreferencesKey("prayer_lng")
        val pName = stringPreferencesKey("prayer_location_name")
        val pMethod = stringPreferencesKey("prayer_method")
        val pHanafi = booleanPreferencesKey("prayer_hanafi")
        val pJumuah = intPreferencesKey("prayer_jumuah_duration")
        fun pOn(p: Prayer) = booleanPreferencesKey("prayer_${p.name}_on")
        fun pOffset(p: Prayer) = intPreferencesKey("prayer_${p.name}_offset")
        fun pDuration(p: Prayer) = intPreferencesKey("prayer_${p.name}_duration")
    }

    private val prefs: Flow<Preferences> = context.dataStore.data.catch {
        if (it is IOException) emit(emptyPreferences()) else throw it
    }

    val settings: Flow<AppSettings> = prefs.map { it.toSettings() }
    val prayer: Flow<PrayerSettings> = prefs.map { it.toPrayer() }

    suspend fun current(): AppSettings = settings.first()
    suspend fun prayerCurrent(): PrayerSettings = prayer.first()

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p -> p.write(transform(p.toSettings())) }
    }

    suspend fun updatePrayer(transform: (PrayerSettings) -> PrayerSettings) {
        context.dataStore.edit { p -> p.write(transform(p.toPrayer())) }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            allowMultipleModes = this[K.allowMultiple] ?: d.allowMultipleModes,
            cooldownMinutes = this[K.cooldown] ?: d.cooldownMinutes,
            replyScope = enumOr(this[K.scope], d.replyScope),
            replyToGroups = this[K.groups] ?: d.replyToGroups,
            workingHoursEnabled = this[K.whEnabled] ?: d.workingHoursEnabled,
            workingStartMinute = this[K.whStart] ?: d.workingStartMinute,
            workingEndMinute = this[K.whEnd] ?: d.workingEndMinute,
            manualAutoOffMinutes = this[K.manualOff] ?: d.manualAutoOffMinutes,
            notifyModeChanges = this[K.notifyModes] ?: d.notifyModeChanges,
            showStatusNotification = this[K.statusNotif] ?: d.showStatusNotification,
            notifyEachReply = this[K.notifyReply] ?: d.notifyEachReply,
            notifyEmergency = this[K.notifyEmergency] ?: d.notifyEmergency,
            notifyMissedCalls = this[K.notifyCalls] ?: d.notifyMissedCalls,
            replyToMissedCalls = this[K.replyCalls] ?: d.replyToMissedCalls,
            enableWhatsApp = this[K.wa] ?: d.enableWhatsApp,
            enableWhatsAppBusiness = this[K.wab] ?: d.enableWhatsAppBusiness,
            themeMode = enumOr(this[K.theme], d.themeMode),
        )
    }

    private fun MutablePreferences.write(s: AppSettings) {
        this[K.allowMultiple] = s.allowMultipleModes
        this[K.cooldown] = s.cooldownMinutes
        this[K.scope] = s.replyScope.name
        this[K.groups] = s.replyToGroups
        this[K.whEnabled] = s.workingHoursEnabled
        this[K.whStart] = s.workingStartMinute
        this[K.whEnd] = s.workingEndMinute
        this[K.manualOff] = s.manualAutoOffMinutes
        this[K.notifyModes] = s.notifyModeChanges
        this[K.statusNotif] = s.showStatusNotification
        this[K.notifyReply] = s.notifyEachReply
        this[K.notifyEmergency] = s.notifyEmergency
        this[K.notifyCalls] = s.notifyMissedCalls
        this[K.replyCalls] = s.replyToMissedCalls
        this[K.wa] = s.enableWhatsApp
        this[K.wab] = s.enableWhatsAppBusiness
        this[K.theme] = s.themeMode.name
    }

    private fun Preferences.toPrayer(): PrayerSettings {
        val d = PrayerSettings()
        return PrayerSettings(
            enabled = this[K.pEnabled] ?: d.enabled,
            latitude = this[K.pLat] ?: d.latitude,
            longitude = this[K.pLng] ?: d.longitude,
            locationName = this[K.pName] ?: d.locationName,
            method = enumOr(this[K.pMethod], d.method),
            asrHanafi = this[K.pHanafi] ?: d.asrHanafi,
            jumuahDurationMinutes = this[K.pJumuah] ?: d.jumuahDurationMinutes,
            prayers = Prayer.entries.associateWith { p ->
                PrayerConfig(
                    enabled = this[K.pOn(p)] ?: true,
                    offsetMinutes = this[K.pOffset(p)] ?: p.defaultOffset,
                    durationMinutes = this[K.pDuration(p)] ?: p.defaultDuration,
                )
            },
        )
    }

    private fun MutablePreferences.write(s: PrayerSettings) {
        this[K.pEnabled] = s.enabled
        this[K.pLat] = s.latitude
        this[K.pLng] = s.longitude
        this[K.pName] = s.locationName
        this[K.pMethod] = s.method.name
        this[K.pHanafi] = s.asrHanafi
        this[K.pJumuah] = s.jumuahDurationMinutes
        Prayer.entries.forEach { p ->
            val c = s.config(p)
            this[K.pOn(p)] = c.enabled
            this[K.pOffset(p)] = c.offsetMinutes
            this[K.pDuration(p)] = c.durationMinutes
        }
    }

    private inline fun <reified E : Enum<E>> enumOr(value: String?, default: E): E =
        value?.let { v -> enumValues<E>().firstOrNull { it.name == v } } ?: default
}
