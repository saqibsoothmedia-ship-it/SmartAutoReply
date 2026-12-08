package com.smartautoreply.app.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.smartautoreply.app.R
import com.smartautoreply.app.data.db.ModeEntity
import com.smartautoreply.app.data.db.modeType
import com.smartautoreply.app.data.db.source
import com.smartautoreply.app.data.settings.AppSettings
import com.smartautoreply.app.domain.ActivationSource
import com.smartautoreply.app.domain.ModeType
import com.smartautoreply.app.prayer.Prayer
import com.smartautoreply.app.scheduling.AlarmReceiver
import com.smartautoreply.app.ui.MainActivity
import com.smartautoreply.app.ui.TimeFormat

fun modeTitle(context: Context, mode: ModeEntity): String =
    if (mode.modeType() == ModeType.CUSTOM && mode.customTitle.isNotBlank()) mode.customTitle
    else context.getString(mode.modeType().titleRes)

fun prayerLabel(context: Context, name: String): String =
    runCatching { context.getString(Prayer.valueOf(name).labelRes) }.getOrDefault(name)

class AppNotifier(private val context: Context) {

    private val nm = NotificationManagerCompat.from(context)

    fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java)
        listOf(
            NotificationChannel(CH_STATUS, context.getString(R.string.channel_status), NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(CH_MODES, context.getString(R.string.channel_modes), NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CH_EMERGENCY, context.getString(R.string.channel_emergency), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CH_REPLIES, context.getString(R.string.channel_replies), NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(CH_CALLS, context.getString(R.string.channel_calls), NotificationManager.IMPORTANCE_DEFAULT),
        ).forEach { manager.createNotificationChannel(it) }
    }

    private fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return nm.areNotificationsEnabled()
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun turnOffIntent(type: ModeType?): PendingIntent = PendingIntent.getBroadcast(
        context, 500 + (type?.ordinal ?: 99),
        Intent(context, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_USER_OFF)
            .apply { type?.let { putExtra(AlarmReceiver.EXTRA_MODE, it.name) } },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun base(channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_stat_reply)
        .setColor(0xFF128C7E.toInt())
        .setContentIntent(openAppIntent())

    @SuppressLint("MissingPermission")
    private fun post(id: Int, builder: NotificationCompat.Builder) {
        if (!canPost()) return
        runCatching { nm.notify(id, builder.build()) }
    }

    fun statusLine(mode: ModeEntity): String {
        val until = if (mode.autoOffAt > 0) context.getString(R.string.status_until, TimeFormat.time(context, mode.autoOffAt)) else ""
        val reason = when (mode.source()) {
            ActivationSource.PRAYER -> prayerLabel(context, mode.activeLabel)
            ActivationSource.SCHEDULE -> context.getString(R.string.source_schedule)
            else -> context.getString(R.string.source_manual)
        }
        return listOf(reason, until).filter { it.isNotBlank() }.joinToString(" · ")
    }

    fun modeActivated(mode: ModeEntity) {
        post(
            ID_MODE_CHANGE + mode.modeType().ordinal,
            base(CH_MODES)
                .setContentTitle(context.getString(R.string.notif_mode_on, mode.modeType().emoji, modeTitle(context, mode)))
                .setContentText(statusLine(mode))
                .setAutoCancel(true)
                .setTimeoutAfter(15 * 60_000L),
        )
    }

    fun modeDeactivated(type: ModeType) {
        post(
            ID_MODE_CHANGE + type.ordinal,
            base(CH_MODES)
                .setContentTitle(context.getString(R.string.notif_mode_off, type.emoji, context.getString(type.titleRes)))
                .setAutoCancel(true)
                .setTimeoutAfter(15 * 60_000L),
        )
    }

    fun updateStatus(active: List<ModeEntity>, settings: AppSettings) {
        val top = active.firstOrNull()
        if (top == null || !settings.showStatusNotification) {
            nm.cancel(ID_STATUS)
            return
        }
        val title = active.joinToString(" + ") { "${it.modeType().emoji} ${modeTitle(context, it)}" }
        post(
            ID_STATUS,
            base(CH_STATUS)
                .setContentTitle(context.getString(R.string.notif_status_title, title))
                .setContentText(statusLine(top))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .addAction(0, context.getString(R.string.action_turn_off), turnOffIntent(if (active.size == 1) top.modeType() else null)),
        )
    }

    fun emergency(sender: String, isCall: Boolean) {
        post(
            ID_EMERGENCY + (sender.hashCode() and 0xFFF),
            base(CH_EMERGENCY)
                .setContentTitle(context.getString(R.string.notif_emergency_title))
                .setContentText(context.getString(if (isCall) R.string.notif_emergency_call else R.string.notif_emergency_msg, sender))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setAutoCancel(true),
        )
    }

    fun missedCall(sender: String, replied: Boolean) {
        post(
            ID_CALL + (sender.hashCode() and 0xFFF),
            base(CH_CALLS)
                .setContentTitle(context.getString(R.string.notif_missed_call, sender))
                .setContentText(context.getString(if (replied) R.string.notif_missed_call_replied else R.string.notif_missed_call_no_reply))
                .setAutoCancel(true),
        )
    }

    fun replySent(sender: String, modeName: String) {
        post(
            ID_REPLY,
            base(CH_REPLIES)
                .setContentTitle(context.getString(R.string.notif_reply_sent, sender))
                .setContentText(modeName)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true),
        )
    }

    companion object {
        const val CH_STATUS = "mode_status"
        const val CH_MODES = "mode_changes"
        const val CH_EMERGENCY = "emergency"
        const val CH_REPLIES = "replies"
        const val CH_CALLS = "calls"
        private const val ID_STATUS = 1
        private const val ID_REPLY = 2
        private const val ID_MODE_CHANGE = 10
        private const val ID_EMERGENCY = 0x1000
        private const val ID_CALL = 0x2000
    }
}
