package com.smartautoreply.app.ui

import android.Manifest
import android.app.AlarmManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.smartautoreply.app.prayer.LocationHelper
import com.smartautoreply.app.service.AutoReplyNotificationListener
import com.smartautoreply.app.service.WhatsAppNotificationParser

data class PermissionStatus(
    val notificationAccess: Boolean,
    val postNotifications: Boolean,
    val exactAlarms: Boolean,
    val batteryUnrestricted: Boolean,
    val location: Boolean,
    val whatsAppInstalled: Boolean,
    val whatsAppBusinessInstalled: Boolean,
) {
    companion object {
        fun read(context: Context): PermissionStatus {
            val pm = context.packageManager
            fun installed(pkg: String) = runCatching { pm.getPackageInfo(pkg, 0); true }.getOrDefault(false)
            return PermissionStatus(
                notificationAccess = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName),
                postNotifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
                exactAlarms = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                    context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
                batteryUnrestricted = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
                location = LocationHelper.hasPermission(context),
                whatsAppInstalled = installed(WhatsAppNotificationParser.WHATSAPP),
                whatsAppBusinessInstalled = installed(WhatsAppNotificationParser.WHATSAPP_BUSINESS),
            )
        }
    }
}

object SystemIntents {
    fun notificationAccess() = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun appDetails(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

    fun exactAlarms(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        else appDetails(context)

    fun batterySettings() = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun appNotificationSettings(context: Context) =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    /** Opens [intent], falling back to the app's details page if the device lacks that screen. */
    fun open(context: Context, intent: Intent) {
        val i = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(i) }
            .onFailure { runCatching { context.startActivity(appDetails(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }

    /** Asks Android to reconnect the listener if access is granted but the service was killed. */
    fun rebindListener(context: Context) {
        if (!NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)) return
        if (AutoReplyNotificationListener.connected) return
        runCatching {
            NotificationListenerService.requestRebind(ComponentName(context, AutoReplyNotificationListener::class.java))
        }
    }
}
