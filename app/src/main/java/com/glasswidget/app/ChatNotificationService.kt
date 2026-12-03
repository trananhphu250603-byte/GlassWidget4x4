package com.glasswidget.app

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class ChatNotificationService : NotificationListenerService() {

    companion object {
        const val PKG_MESSENGER = "com.facebook.orca"
        const val PKG_MESSENGER_LITE = "com.facebook.mlite"
        const val PKG_ZALO = "com.zing.zalo"

        private val TARGET_APPS = mapOf(
            PKG_MESSENGER to "MESS",
            PKG_MESSENGER_LITE to "MESS",
            PKG_ZALO to "ZALO"
        )

        fun isPermissionGranted(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val cn = ComponentName(context, ChatNotificationService::class.java)
            return enabled.contains(cn.flattenToString()) || enabled.contains(context.packageName)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        // Đồng bộ các thông báo Mess/Zalo đang có sẵn trên thanh trạng thái
        try {
            activeNotifications?.forEach { sbn ->
                processNotification(sbn)
            }
            GlassWidgetProvider.updateAllWidgets(applicationContext)
        } catch (_: Exception) {
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (processNotification(sbn)) {
            GlassWidgetProvider.updateAllWidgets(applicationContext)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName in TARGET_APPS) {
            MessageStore.removeByKey(applicationContext, sbn.key)
            GlassWidgetProvider.updateAllWidgets(applicationContext)
        }
    }

    private fun processNotification(sbn: StatusBarNotification): Boolean {
        val appTag = TARGET_APPS[sbn.packageName] ?: return false
        val notification = sbn.notification ?: return false

        // Bỏ qua thông báo gộp nhóm, thông báo chạy ngầm (bong bóng chat, đang gọi...)
        val flags = notification.flags
        val isSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isForegroundService = (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
        if (isSummary || isOngoing || isForegroundService) return false

        val extras = notification.extras ?: return false
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
            ?: return false

        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
            ?: return false

        if (rawTitle.isEmpty() || rawText.isEmpty()) return false

        // Lọc các thông báo hệ thống không phải tin nhắn
        val lowerText = rawText.lowercase()
        if (lowerText.contains("chat head") ||
            lowerText.contains("bong bóng chat") ||
            lowerText.contains("đang chạy") ||
            lowerText.contains("tap to return")
        ) {
            return false
        }

        val msg = ChatMessage(
            key = sbn.key,
            appTag = appTag,
            packageName = sbn.packageName,
            sender = rawTitle,
            content = rawText,
            timestamp = if (sbn.postTime > 0) sbn.postTime else System.currentTimeMillis()
        )
        MessageStore.putContentIntent(sbn.key, notification.contentIntent)
        MessageStore.addOrUpdate(applicationContext, msg)
        return true
    }
}
