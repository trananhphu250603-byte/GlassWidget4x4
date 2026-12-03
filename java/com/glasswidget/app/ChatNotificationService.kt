package com.glasswidget.app

import android.app.Notification
import android.app.Person
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.lang.ref.WeakReference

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

        @Volatile
        private var instanceRef: WeakReference<ChatNotificationService>? = null

        fun syncActiveNotificationsIfConnected() {
            instanceRef?.get()?.syncActiveNow()
        }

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
        instanceRef = WeakReference(this)
        syncActiveNow()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        instanceRef = null
    }

    private fun syncActiveNow() {
        try {
            activeNotifications?.forEach { sbn ->
                processNotification(sbn)
            }
            GlassWidgetProvider.updateAllWidgets(applicationContext)
        } catch (_: Exception) {
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        instanceRef = WeakReference(this)
        if (processNotification(sbn)) {
            GlassWidgetProvider.updateAllWidgets(applicationContext)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName in TARGET_APPS) {
            MessageStore.removeByNotificationKey(applicationContext, sbn.key)
            GlassWidgetProvider.updateAllWidgets(applicationContext)
        }
    }

    @Suppress("DEPRECATION")
    private fun processNotification(sbn: StatusBarNotification): Boolean {
        val appTag = TARGET_APPS[sbn.packageName] ?: return false
        val notification = sbn.notification ?: return false

        val flags = notification.flags
        val isSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
        val isOngoing = (flags and Notification.FLAG_ONGOING_EVENT) != 0
        val isForegroundService = (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
        if (isSummary || isOngoing || isForegroundService) return false

        val extras = notification.extras ?: return false
        val defaultTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?: return false

        val fallbackTime = if (sbn.postTime > 0) sbn.postTime else System.currentTimeMillis()
        val extracted = mutableListOf<ChatMessage>()

        val parcelables = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (parcelables != null && parcelables.isNotEmpty()) {
            for ((idx, item) in parcelables.withIndex()) {
                val bundle = item as? Bundle ?: continue
                val text = bundle.getCharSequence("text")?.toString()?.trim() ?: continue
                if (text.isEmpty() || isNoiseMessage(text)) continue

                var msgSender = defaultTitle
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val person = bundle.getParcelable<Person>("sender_person")
                    val pName = person?.name?.toString()?.trim()
                    if (!pName.isNullOrEmpty() && defaultTitle.isEmpty()) {
                        msgSender = pName
                    }
                }
                val time = bundle.getLong("time", fallbackTime + idx)
                val safeTime = if (time > 0) time else fallbackTime + idx
                extracted.add(
                    ChatMessage(
                        id = "${sbn.key}_${safeTime}_${text.hashCode()}_$idx",
                        notificationKey = sbn.key,
                        appTag = appTag,
                        packageName = sbn.packageName,
                        sender = msgSender,
                        content = text,
                        timestamp = safeTime
                    )
                )
            }
        }

        if (extracted.isEmpty()) {
            val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            if (textLines != null && textLines.isNotEmpty()) {
                for ((idx, lineCs) in textLines.withIndex()) {
                    val line = lineCs?.toString()?.trim() ?: continue
                    if (line.isEmpty() || isNoiseMessage(line)) continue
                    val safeTime = fallbackTime + idx
                    extracted.add(
                        ChatMessage(
                            id = "${sbn.key}_line_${safeTime}_${line.hashCode()}_$idx",
                            notificationKey = sbn.key,
                            appTag = appTag,
                            packageName = sbn.packageName,
                            sender = defaultTitle,
                            content = line,
                            timestamp = safeTime
                        )
                    )
                }
            }
        }

        if (extracted.isEmpty()) {
            val rawText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
                ?: return false

            if (rawText.isEmpty() || isNoiseMessage(rawText)) return false
            extracted.add(
                ChatMessage(
                    id = "${sbn.key}_${fallbackTime}_${rawText.hashCode()}",
                    notificationKey = sbn.key,
                    appTag = appTag,
                    packageName = sbn.packageName,
                    sender = defaultTitle,
                    content = rawText,
                    timestamp = fallbackTime
                )
            )
        }

        if (extracted.isEmpty()) return false
        MessageStore.putContentIntent(sbn.key, notification.contentIntent)
        MessageStore.addMessages(applicationContext, extracted)
        return true
    }

    private fun isNoiseMessage(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("chat head") ||
            lower.contains("bong bóng chat") ||
            lower.contains("đang chạy") ||
            lower.contains("tap to return")
    }
}
