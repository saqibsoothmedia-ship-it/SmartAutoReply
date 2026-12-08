package com.smartautoreply.app.service

import android.app.Notification
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

enum class EventKind { MESSAGE, INCOMING_CALL, MISSED_CALL }

data class IncomingEvent(
    val packageName: String,
    val kind: EventKind,
    /** Stable per-chat key used for the reply cooldown. */
    val conversationKey: String,
    val sender: String,
    val conversationTitle: String?,
    val isGroup: Boolean,
    /** Digits of the sender's number when WhatsApp exposes it (not guaranteed). */
    val phoneDigits: String?,
    val messageTimestamp: Long,
    val notificationKey: String,
    /** Inline-reply action offered by the notification, if any. */
    val replyAction: Notification.Action?,
)

/**
 * Reads WhatsApp notifications using only public Android notification APIs
 * (MessagingStyle, extras and actions). No WhatsApp internals are touched.
 */
object WhatsAppNotificationParser {

    const val WHATSAPP = "com.whatsapp"
    const val WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    val PACKAGES = setOf(WHATSAPP, WHATSAPP_BUSINESS)

    private const val CATEGORY_MISSED_CALL = "missed_call" // Notification.CATEGORY_MISSED_CALL (API 31)

    fun parse(sbn: StatusBarNotification): IncomingEvent? {
        val n = sbn.notification ?: return null
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null

        val extras = n.extras
        val title = clean(extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        val text = clean(extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
        val replyAction = findReplyAction(n)
        val phone = phoneFromShortcut(n.shortcutId)

        detectCall(n, title, text)?.let { kind ->
            if (title.isBlank()) return null
            return IncomingEvent(
                packageName = sbn.packageName,
                kind = kind,
                conversationKey = n.shortcutId ?: "call:$title",
                sender = title,
                conversationTitle = null,
                isGroup = false,
                phoneDigits = phone,
                messageTimestamp = sbn.postTime,
                notificationKey = sbn.key,
                replyAction = replyAction,
            )
        }

        if (sbn.isOngoing) return null
        // A chat message we can answer always carries a free-form RemoteInput action.
        // Service notifications ("Checking for new messages", backups, WhatsApp Web) do not.
        if (replyAction == null) return null

        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        if (style != null) {
            val last = style.messages.lastOrNull() ?: return null
            val person = last.person ?: return null // null person = message sent by the user (e.g. our own reply)
            val sender = clean(person.name?.toString())
            val userName = clean(style.user.name?.toString())
            if (sender.isEmpty() || (userName.isNotEmpty() && sender == userName)) return null
            val isGroup = style.isGroupConversation
            val convTitle = clean(style.conversationTitle?.toString()).ifEmpty { null }
            val personPhone = person.uri?.takeIf { it.startsWith("tel:") }?.let { digits(it) }
            return IncomingEvent(
                packageName = sbn.packageName,
                kind = EventKind.MESSAGE,
                conversationKey = n.shortcutId ?: (if (isGroup) "group:${convTitle ?: sender}" else "chat:$sender"),
                sender = sender,
                conversationTitle = if (isGroup) convTitle else null,
                isGroup = isGroup,
                phoneDigits = phone ?: personPhone,
                messageTimestamp = if (last.timestamp > 0) last.timestamp else sbn.postTime,
                notificationKey = sbn.key,
                replyAction = replyAction,
            )
        }

        // Fallback for notifications without MessagingStyle.
        if (title.isEmpty() || title.equals("WhatsApp", true) || title.equals("WhatsApp Business", true)) return null
        var isGroup = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
        var sender = title
        var convTitle: String? = null
        when {
            title.contains(" @ ") -> { // legacy "Sender @ Group"
                isGroup = true
                sender = title.substringBefore(" @ ").trim()
                convTitle = title.substringAfter(" @ ").trim()
            }
            isGroup && title.contains(": ") -> { // legacy "Group: Sender"
                convTitle = title.substringBefore(": ").trim()
                sender = title.substringAfter(": ").trim()
            }
        }
        return IncomingEvent(
            packageName = sbn.packageName,
            kind = EventKind.MESSAGE,
            conversationKey = n.shortcutId ?: (if (isGroup) "group:${convTitle ?: sender}" else "chat:$sender"),
            sender = sender,
            conversationTitle = convTitle,
            isGroup = isGroup,
            phoneDigits = phone,
            messageTimestamp = sbn.postTime,
            notificationKey = sbn.key,
            replyAction = replyAction,
        )
    }

    @Suppress("DEPRECATION")
    fun findReplyAction(n: Notification): Notification.Action? {
        fun Notification.Action.isReply() = remoteInputs?.any { it.allowFreeFormInput } == true
        n.actions?.firstOrNull { it.isReply() }?.let { return it }
        return runCatching { Notification.WearableExtender(n).actions.firstOrNull { it.isReply() } }.getOrNull()
    }

    /**
     * Call notifications are recognised by their category or channel only (never by message text,
     * so a chat message containing the word "call" is not mistaken for a call).
     */
    private fun detectCall(n: Notification, title: String, text: String): EventKind? {
        val channel = (n.channelId ?: "").lowercase()
        val category = n.category ?: ""
        val isCall = category == Notification.CATEGORY_CALL || category == CATEGORY_MISSED_CALL ||
            channel.contains("call") || channel.contains("voip")
        if (!isCall) return null
        val hay = "$channel $title $text".lowercase()
        if (hay.contains("ongoing")) return null
        return if (category == CATEGORY_MISSED_CALL || hay.contains("missed")) EventKind.MISSED_CALL else EventKind.INCOMING_CALL
    }

    /** WhatsApp shortcut IDs for 1:1 chats look like "923001234567@s.whatsapp.net". Group/LID IDs are ignored. */
    private fun phoneFromShortcut(id: String?): String? {
        if (id == null || !id.endsWith("@s.whatsapp.net")) return null
        return digits(id.substringBefore('@')).takeIf { it.length >= 7 }
    }

    fun digits(s: String): String = s.filter { it.isDigit() }

    /** Removes bidi/zero-width marks WhatsApp wraps around names and numbers. */
    fun clean(s: String?): String =
        s.orEmpty().replace(Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]"), "").trim()
}
