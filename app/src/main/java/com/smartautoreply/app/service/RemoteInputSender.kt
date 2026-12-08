package com.smartautoreply.app.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle

/**
 * Sends text through a notification's inline-reply action — exactly what happens when the user
 * types into the reply box of a WhatsApp notification. This is a standard Android API.
 */
object RemoteInputSender {
    fun send(context: Context, action: Notification.Action, text: String): Result<Unit> = runCatching {
        val inputs = action.remoteInputs ?: error("Notification has no reply input")
        val intent = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        val results = Bundle()
        inputs.forEach { results.putCharSequence(it.resultKey, text) }
        RemoteInput.addResultsToIntent(inputs, intent, results)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
        }
        action.actionIntent.send(context, 0, intent)
    }
}
