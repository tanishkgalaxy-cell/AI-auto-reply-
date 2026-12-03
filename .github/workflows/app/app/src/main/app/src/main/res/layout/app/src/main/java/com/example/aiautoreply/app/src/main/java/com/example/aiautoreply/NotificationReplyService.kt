package com.example.aiautoreply

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationReplyService : NotificationListenerService() {

    private val scope = CoroutineScope(Dispatchers.IO)
    private val lastReplied = mutableMapOf<String, Long>()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return

        val prefs = getSharedPreferences("AIAutoReplyPrefs", Context.MODE_PRIVATE)
        val isEnabled = prefs.getBoolean("enabled", false)
        val apiKey = prefs.getString("api_key", "") ?: ""
        val customPrompt = prefs.getString("prompt", "Reply politely and briefly.") ?: ""

        if (!isEnabled || apiKey.isBlank()) return

        val extras = sbn.notification.extras
        val sender = extras.getString(Notification.EXTRA_TITLE) ?: return
        val messageText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return

        val replyAction = findReplyAction(sbn.notification) ?: return

        val key = "${sbn.packageName}:$sender"
        val now = System.currentTimeMillis()
        if (now - (lastReplied[key] ?: 0L) < 10_000) return
        lastReplied[key] = now

        scope.launch {
            val aiReply = GeminiHelper.generateReply(apiKey, customPrompt, messageText)
            if (!aiReply.isNullOrBlank()) {
                sendReply(replyAction, aiReply)
            }
        }
    }

    private fun findReplyAction(notification: Notification): Notification.Action? {
        val actions = notification.actions ?: return null
        for (action in actions) {
            if (action.remoteInputs != null && action.remoteInputs.isNotEmpty()) {
                return action
            }
        }
        return null
    }

    private fun sendReply(action: Notification.Action, replyText: String) {
        val remoteInputs = action.remoteInputs ?: return
        val intent = Intent()
        val bundle = Bundle()
        for (remoteInput in remoteInputs) {
            bundle.putCharSequence(remoteInput.resultKey, replyText)
        }
        RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
        try {
            action.actionIntent.send(this, 0, intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
