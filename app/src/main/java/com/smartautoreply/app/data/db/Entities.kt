package com.smartautoreply.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.smartautoreply.app.domain.ActivationSource
import com.smartautoreply.app.domain.ModeType
import com.smartautoreply.app.domain.ScheduleMath

@Entity(tableName = "modes")
data class ModeEntity(
    @PrimaryKey val type: String,
    val customTitle: String = "",
    val message: String,
    val isActive: Boolean = false,
    val activationSource: String = ActivationSource.NONE.name,
    val activatedAt: Long = 0L,
    /** Epoch millis when the mode turns itself off; 0 = stays on until turned off. */
    val autoOffAt: Long = 0L,
    /** Extra context for the status line, e.g. the prayer name. */
    val activeLabel: String = "",
    /** Mode that was active before this one replaced it automatically; restored afterwards. */
    val resumeType: String? = null,
    val resumeAutoOffAt: Long = 0L,
    val scheduleEnabled: Boolean = false,
    val scheduleStartMinute: Int = 22 * 60,
    val scheduleEndMinute: Int = 6 * 60,
    val scheduleDays: Int = ScheduleMath.ALL_DAYS,
)

fun ModeEntity.modeType(): ModeType = ModeType.valueOf(type)

fun ModeEntity.source(): ActivationSource =
    runCatching { ActivationSource.valueOf(activationSource) }.getOrDefault(ActivationSource.NONE)

fun ModeEntity.deactivated(): ModeEntity = copy(
    isActive = false,
    activationSource = ActivationSource.NONE.name,
    activatedAt = 0L,
    autoOffAt = 0L,
    activeLabel = "",
    resumeType = null,
    resumeAutoOffAt = 0L,
)

enum class ContactListType { SELECTED, EXCLUDED, EMERGENCY }

@Entity(tableName = "contact_rules")
data class ContactRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listType: String,
    /** Name exactly as it appears in WhatsApp notifications (usually your phone-book name). */
    val name: String,
    val phone: String = "",
)

enum class ReplyOutcome {
    REPLIED,
    SKIPPED_GROUP,
    SKIPPED_EXCLUDED,
    SKIPPED_NOT_SELECTED,
    SKIPPED_HOURS,
    EMERGENCY_BYPASS,
    CALL_DETECTED,
    CALL_REPLIED,
    FAILED,
}

/** Activity log. Message contents are never stored — only who, when and what happened. */
@Entity(tableName = "reply_log", indices = [Index("conversationKey"), Index("timestamp")])
data class ReplyLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val conversationKey: String,
    val sender: String,
    val isGroup: Boolean,
    val modeType: String?,
    val outcome: String,
    val detail: String = "",
)
