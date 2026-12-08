package com.smartautoreply.app.domain

import androidx.annotation.StringRes
import com.smartautoreply.app.R

/**
 * The six reply modes.
 * [priority]: lower wins when several modes are active at once (only possible when
 * "Allow multiple modes" is on). [displayOrder]: order on the dashboard.
 */
enum class ModeType(
    val emoji: String,
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val priority: Int,
    val displayOrder: Int,
) {
    NAMAZ("🕌", R.string.mode_namaz, R.string.mode_namaz_desc, 0, 0),
    BUSY("💼", R.string.mode_busy, R.string.mode_busy_desc, 4, 1),
    SLEEP("😴", R.string.mode_sleep, R.string.mode_sleep_desc, 2, 2),
    DRIVING("🚗", R.string.mode_driving, R.string.mode_driving_desc, 1, 3),
    DND("🔕", R.string.mode_dnd, R.string.mode_dnd_desc, 3, 4),
    CUSTOM("✈️", R.string.mode_custom, R.string.mode_custom_desc, 5, 5);

    companion object {
        fun fromName(name: String?): ModeType? = entries.firstOrNull { it.name == name }
    }
}

enum class ActivationSource { NONE, MANUAL, SCHEDULE, PRAYER }
