package com.smartautoreply.app.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.smartautoreply.app.SmartAutoReplyApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Receives notifications after the user grants "Notification access".
 * Only WhatsApp / WhatsApp Business notifications are inspected; everything else is ignored immediately.
 */
class AutoReplyNotificationListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onListenerConnected() {
        connected = true
    }

    override fun onListenerDisconnected() {
        connected = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in WhatsAppNotificationParser.PACKAGES) return
        val event = try {
            WhatsAppNotificationParser.parse(sbn)
        } catch (t: Throwable) {
            Log.w("AutoReplyListener", "Could not parse notification", t)
            null
        } ?: return
        val engine = (application as SmartAutoReplyApp).container.replyEngine
        scope.launch { engine.handle(event) }
    }

    override fun onDestroy() {
        connected = false
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        @Volatile
        var connected: Boolean = false
            private set
    }
}
