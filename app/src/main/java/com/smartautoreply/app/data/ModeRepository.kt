package com.smartautoreply.app.data

import androidx.room.withTransaction
import com.smartautoreply.app.data.db.AppDatabase
import com.smartautoreply.app.data.db.ModeEntity
import com.smartautoreply.app.data.db.deactivated
import com.smartautoreply.app.data.db.modeType
import com.smartautoreply.app.data.settings.SettingsRepository
import com.smartautoreply.app.domain.ActivationSource
import com.smartautoreply.app.domain.DefaultMessages
import com.smartautoreply.app.domain.ModeType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ModeRepository(
    private val db: AppDatabase,
    private val settingsRepo: SettingsRepository,
) {
    private val dao = db.modeDao()

    val modes: Flow<List<ModeEntity>> =
        dao.observeAll().map { list -> list.sortedBy { it.modeType().displayOrder } }

    suspend fun ensureDefaults() {
        dao.insertIfMissing(ModeType.entries.map { ModeEntity(type = it.name, message = DefaultMessages.default(it)) })
    }

    suspend fun all(): List<ModeEntity> = dao.getAll()
    suspend fun get(type: ModeType): ModeEntity? = dao.get(type.name)

    /** Active modes, highest priority first. */
    suspend fun activeModes(): List<ModeEntity> = dao.getActive().sortedBy { it.modeType().priority }

    /**
     * Turns a mode on. Unless multiple modes are allowed, every other mode is turned off.
     * When an automatic activation (schedule / prayer) replaces another mode, that mode is remembered
     * and restored when the automatic one ends.
     */
    suspend fun activate(type: ModeType, source: ActivationSource, autoOffAt: Long, label: String = "") {
        val allowMultiple = settingsRepo.current().allowMultipleModes
        db.withTransaction {
            val target = dao.get(type.name) ?: return@withTransaction
            var resumeType: String? = if (target.isActive) target.resumeType else null
            var resumeOff = if (target.isActive) target.resumeAutoOffAt else 0L
            if (!allowMultiple) {
                val others = dao.getActive().filter { it.type != type.name }
                if (source != ActivationSource.MANUAL && resumeType == null) {
                    others.firstOrNull()?.let { prev ->
                        // If the previous mode was itself a temporary replacement, restore what it replaced.
                        resumeType = prev.resumeType ?: prev.type
                        resumeOff = if (prev.resumeType != null) prev.resumeAutoOffAt else prev.autoOffAt
                    }
                }
                others.forEach { dao.update(it.deactivated()) }
            }
            if (source == ActivationSource.MANUAL) {
                resumeType = null
                resumeOff = 0L
            }
            dao.update(
                target.copy(
                    isActive = true,
                    activationSource = source.name,
                    activatedAt = if (target.isActive) target.activatedAt else System.currentTimeMillis(),
                    autoOffAt = autoOffAt,
                    activeLabel = label,
                    resumeType = resumeType,
                    resumeAutoOffAt = resumeOff,
                )
            )
        }
    }

    /** Turns a mode off. Returns the mode to restore (if any) together with its auto-off time. */
    suspend fun deactivate(type: ModeType): Pair<ModeType, Long>? {
        val m = dao.get(type.name) ?: return null
        if (!m.isActive) return null
        dao.update(m.deactivated())
        val resume = ModeType.fromName(m.resumeType) ?: return null
        val now = System.currentTimeMillis()
        if (m.resumeAutoOffAt != 0L && m.resumeAutoOffAt <= now) return null
        return resume to m.resumeAutoOffAt
    }

    suspend fun saveMessage(type: ModeType, message: String, customTitle: String) {
        val m = dao.get(type.name) ?: return
        dao.update(m.copy(message = message, customTitle = customTitle))
    }

    suspend fun saveSchedule(type: ModeType, enabled: Boolean, start: Int, end: Int, days: Int) {
        val m = dao.get(type.name) ?: return
        dao.update(m.copy(scheduleEnabled = enabled, scheduleStartMinute = start, scheduleEndMinute = end, scheduleDays = days))
    }
}
