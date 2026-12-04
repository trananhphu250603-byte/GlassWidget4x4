package com.glasswidget.app

import android.app.Notification
import android.app.Person
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.io.File
import java.io.FileOutputStream
import java.lang.ref.WeakReference

class ChatNotificationService : NotificationListenerService() {

    companion object {
        const val PKG_MESSENGER = "com.facebook.orca"
        const val PKG_MESSENGER_LITE = "com.facebook.mlite"
        const val PKG_ZALO = "com.zing.zalo"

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
        if (WidgetPrefs.isAppEnabled(applicationContext, sbn.packageName)) {
            MessageStore.removeByNotificationKey(applicationContext, sbn.key)
            GlassWidgetProvider.updateAllWidgets(applicationContext)
        }
    }

    private fun saveBitmapToCache(bmp: Bitmap?, seed: String): String {
        if (bmp == null || bmp.isRecycled || bmp.width <= 1 || bmp.height <= 1) return ""
        return try {
            val dir = File(cacheDir, "notif_pics").apply { mkdirs() }
            val safeName = "pic_${kotlin.math.abs(seed.hashCode())}_${System.currentTimeMillis() % 100000}.jpg"
            val outFile = File(dir, safeName)
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            outFile.absolutePath
        } catch (_: Exception) {
            ""
        }
    }

    private fun drawableToBitmap(dr: Drawable?): Bitmap? {
        if (dr == null) return null
        if (dr is BitmapDrawable && dr.bitmap != null && !dr.bitmap.isRecycled) {
            return dr.bitmap
        }
        val w = dr.intrinsicWidth.coerceAtLeast(1)
        val h = dr.intrinsicHeight.coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        dr.setBounds(0, 0, w, h)
        dr.draw(canvas)
        return bmp
    }

    private fun decodeUriToCache(uriObj: Any?, seed: String): String {
        val uri: Uri = when (uriObj) {
            is Uri -> uriObj
            is String -> if (uriObj.isNotBlank()) Uri.parse(uriObj) else return ""
            else -> return ""
        }
        return try {
            contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input)
                saveBitmapToCache(bmp, seed)
            }.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    @Suppress("DEPRECATION")
    private fun extractPicturePath(notification: Notification, extras: Bundle, seed: String): String {
        // 1. EXTRA_PICTURE / EXTRA_PICTURE_ICON (BigPictureStyle)
        try {
            val picObj = extras.get(Notification.EXTRA_PICTURE)
            if (picObj is Bitmap && !picObj.isRecycled) {
                val saved = saveBitmapToCache(picObj, seed)
                if (saved.isNotEmpty()) return saved
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && picObj is Icon) {
                val bmp = drawableToBitmap(picObj.loadDrawable(applicationContext))
                val saved = saveBitmapToCache(bmp, seed)
                if (saved.isNotEmpty()) return saved
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val picIcon = extras.getParcelable<Icon>(Notification.EXTRA_PICTURE_ICON)
                if (picIcon != null) {
                    val bmp = drawableToBitmap(picIcon.loadDrawable(applicationContext))
                    val saved = saveBitmapToCache(bmp, seed)
                    if (saved.isNotEmpty()) return saved
                }
            }
        } catch (_: Exception) {
        }

        // 2. Check top-level uri / bigLargeIcon if notification is an image message
        try {
            val extraUri = extras.get("android.picture") ?: extras.get("uri")
            val fromUri = decodeUriToCache(extraUri, seed)
            if (fromUri.isNotEmpty()) return fromUri
        } catch (_: Exception) {
        }

        return ""
    }

    @Suppress("DEPRECATION")
    private fun extractBundleImagePath(bundle: Bundle, seed: String): String {
        // MessagingStyle item can carry "uri" (content://...) + "type" ("image/jpeg", "image/png", ...)
        try {
            val mimeType = bundle.getCharSequence("type")?.toString().orEmpty()
            val uriObj = bundle.get("uri")
            if (uriObj != null && (mimeType.isEmpty() || mimeType.startsWith("image/", ignoreCase = true))) {
                val saved = decodeUriToCache(uriObj, seed)
                if (saved.isNotEmpty()) return saved
            }
        } catch (_: Exception) {
        }
        return ""
    }

    @Suppress("DEPRECATION")
    private fun extractFallbackLargeIcon(notification: Notification, extras: Bundle, seed: String): String {
        // Zalo & Messenger sometimes attach the photo thumbnail in largeIcon when text is "[Hình ảnh]"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val largeIcon: Icon? = notification.getLargeIcon()
                if (largeIcon != null) {
                    val bmp = drawableToBitmap(largeIcon.loadDrawable(applicationContext))
                    // Only use if it's a real image (not tiny badge)
                    if (bmp != null && bmp.width >= 64 && bmp.height >= 64) {
                        val saved = saveBitmapToCache(bmp, seed)
                        if (saved.isNotEmpty()) return saved
                    }
                }
            }
            val legacyLarge = extras.getParcelable<Bitmap>(Notification.EXTRA_LARGE_ICON)
            if (legacyLarge != null && !legacyLarge.isRecycled && legacyLarge.width >= 64) {
                val saved = saveBitmapToCache(legacyLarge, seed)
                if (saved.isNotEmpty()) return saved
            }
        } catch (_: Exception) {
        }
        return ""
    }

    private fun looksLikeImageMessage(text: String): Boolean {
        val lower = text.trim().lowercase()
        return lower == "[hình ảnh]" ||
            lower == "[ảnh]" ||
            lower == "[photo]" ||
            lower == "[image]" ||
            lower.contains("đã gửi 1 ảnh") ||
            lower.contains("đã gửi một ảnh") ||
            lower.contains("đã gửi ảnh") ||
            lower.contains("sent a photo") ||
            lower.contains("sent an image")
    }

    @Suppress("DEPRECATION")
    private fun processNotification(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName ?: return false
        if (!WidgetPrefs.isAppEnabled(applicationContext, pkg)) return false

        val appTag = MessageStore.normalizeTag("", pkg)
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
        val bigPicturePath = extractPicturePath(notification, extras, "${sbn.key}_$fallbackTime")
        val extracted = mutableListOf<ChatMessage>()

        val parcelables = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (parcelables != null && parcelables.isNotEmpty()) {
            for ((idx, item) in parcelables.withIndex()) {
                val bundle = item as? Bundle ?: continue
                val bundleImg = extractBundleImagePath(bundle, "${sbn.key}_${fallbackTime}_$idx")
                val rawText = bundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                val text = when {
                    rawText.isNotEmpty() -> rawText
                    bundleImg.isNotEmpty() || bigPicturePath.isNotEmpty() -> "[Hình ảnh]"
                    else -> continue
                }
                if (isNoiseMessage(text)) continue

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

                var resolvedImg = when {
                    bundleImg.isNotEmpty() -> bundleImg
                    idx == parcelables.lastIndex && bigPicturePath.isNotEmpty() -> bigPicturePath
                    else -> ""
                }
                if (resolvedImg.isEmpty() && looksLikeImageMessage(text)) {
                    resolvedImg = extractFallbackLargeIcon(notification, extras, "${sbn.key}_large_$idx")
                }

                extracted.add(
                    ChatMessage(
                        id = "${sbn.key}_${safeTime}_${text.hashCode()}_$idx",
                        notificationKey = sbn.key,
                        appTag = appTag,
                        packageName = pkg,
                        sender = msgSender,
                        content = text,
                        timestamp = safeTime,
                        imageUri = resolvedImg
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
                    var resolvedImg = if (idx == textLines.lastIndex) bigPicturePath else ""
                    if (resolvedImg.isEmpty() && looksLikeImageMessage(line)) {
                        resolvedImg = extractFallbackLargeIcon(notification, extras, "${sbn.key}_line_large_$idx")
                    }
                    extracted.add(
                        ChatMessage(
                            id = "${sbn.key}_line_${safeTime}_${line.hashCode()}_$idx",
                            notificationKey = sbn.key,
                            appTag = appTag,
                            packageName = pkg,
                            sender = defaultTitle,
                            content = line,
                            timestamp = safeTime,
                            imageUri = resolvedImg
                        )
                    )
                }
            }
        }

        if (extracted.isEmpty()) {
            val rawText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
                ?: if (bigPicturePath.isNotEmpty()) "[Hình ảnh]" else return false

            if (rawText.isEmpty() || isNoiseMessage(rawText)) return false
            var resolvedImg = bigPicturePath
            if (resolvedImg.isEmpty() && looksLikeImageMessage(rawText)) {
                resolvedImg = extractFallbackLargeIcon(notification, extras, "${sbn.key}_single_large")
            }
            extracted.add(
                ChatMessage(
                    id = "${sbn.key}_${fallbackTime}_${rawText.hashCode()}",
                    notificationKey = sbn.key,
                    appTag = appTag,
                    packageName = pkg,
                    sender = defaultTitle,
                    content = rawText,
                    timestamp = fallbackTime,
                    imageUri = resolvedImg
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
