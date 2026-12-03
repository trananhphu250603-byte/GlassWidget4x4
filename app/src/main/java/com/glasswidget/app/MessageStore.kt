package com.glasswidget.app

import android.app.PendingIntent
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

data class ChatMessage(
    val id: String,
    val notificationKey: String,
    val appTag: String,        // "MESS" hoặc "ZALO"
    val packageName: String,
    val sender: String,
    val content: String,
    val timestamp: Long
)

data class DisplayMessageItem(
    val notificationKey: String,
    val appTag: String,
    val packageName: String,
    val sender: String,
    val latestContent: String,
    val messageCount: Int,
    val timestamp: Long
)

object MessageStore {
    private const val PREFS_NAME = "glass_widget_msgs_v3"
    private const val KEY_MESSAGES = "messages_json"
    private const val MAX_STORED_MESSAGES = 80

    private val contentIntents = ConcurrentHashMap<String, PendingIntent>()

    fun putContentIntent(key: String, intent: PendingIntent?) {
        if (intent != null) {
            contentIntents[key] = intent
        }
    }

    fun getContentIntent(key: String): PendingIntent? = contentIntents[key]

    @Synchronized
    fun addMessages(context: Context, incoming: List<ChatMessage>) {
        if (incoming.isEmpty()) return
        val list = getAll(context).toMutableList()

        for (msg in incoming) {
            val alreadyExists = list.any { existing ->
                existing.appTag == msg.appTag &&
                    existing.sender.equals(msg.sender, ignoreCase = true) &&
                    existing.content == msg.content &&
                    kotlin.math.abs(existing.timestamp - msg.timestamp) < 120_000L
            }
            if (!alreadyExists) {
                list.add(0, msg)
            }
        }

        val sorted = list.sortedByDescending { it.timestamp }.take(MAX_STORED_MESSAGES)
        saveAll(context, sorted)
    }

    @Synchronized
    fun removeByNotificationKey(context: Context, key: String) {
        contentIntents.remove(key)
        val list = getAll(context).filterNot { it.notificationKey == key }
        saveAll(context, list)
    }

    @Synchronized
    fun removeThread(context: Context, appTag: String, sender: String) {
        val all = getAll(context)
        all.filter { it.appTag == appTag && it.sender.equals(sender, ignoreCase = true) }
            .forEach { contentIntents.remove(it.notificationKey) }
        val remaining = all.filterNot {
            it.appTag == appTag && it.sender.equals(sender, ignoreCase = true)
        }
        saveAll(context, remaining)
    }

    @Synchronized
    fun clearAll(context: Context) {
        contentIntents.clear()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_MESSAGES)
            .apply()
    }

    @Synchronized
    fun getAll(context: Context): List<ChatMessage> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MESSAGES, null) ?: return emptyList()
        val result = mutableListOf<ChatMessage>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                result.add(
                    ChatMessage(
                        id = obj.optString("id"),
                        notificationKey = obj.optString("notificationKey"),
                        appTag = obj.optString("appTag"),
                        packageName = obj.optString("packageName"),
                        sender = obj.optString("sender"),
                        content = obj.optString("content"),
                        timestamp = obj.optLong("timestamp")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun getMessagesForSender(context: Context, appTag: String, sender: String): List<ChatMessage> {
        return getAll(context)
            .filter { it.appTag == appTag && it.sender.equals(sender, ignoreCase = true) }
            .sortedBy { it.timestamp }
    }

    /**
     * Kiểu xếp ngăn giống màn hình khóa iOS:
     * - Khi bật Xếp ngăn (stackBySender = true): mỗi người gửi là một ngăn xếp 3 tầng gọn gàng,
     *   hiện tin nhắn mới nhất + nhãn số lượng ("3 thông báo") + gợi ý chạm để xem trước toàn bộ.
     * - Khi bấm nút "Mở rộng / Xếp ngăn" trên Widget: bung toàn bộ từng tin nhắn lẻ theo thời gian.
     */
    fun getDisplayItems(context: Context): List<DisplayMessageItem> {
        val all = getAll(context)
        if (all.isEmpty()) return emptyList()

        return if (WidgetPrefs.isStackBySender(context)) {
            val grouped = LinkedHashMap<String, MutableList<ChatMessage>>()
            for (msg in all) {
                val groupId = "${msg.appTag}|${msg.sender.lowercase()}"
                grouped.getOrPut(groupId) { mutableListOf() }.add(msg)
            }

            grouped.values.map { msgs ->
                val newest = msgs.maxByOrNull { it.timestamp } ?: msgs.first()
                DisplayMessageItem(
                    notificationKey = newest.notificationKey,
                    appTag = newest.appTag,
                    packageName = newest.packageName,
                    sender = newest.sender,
                    latestContent = newest.content,
                    messageCount = msgs.size,
                    timestamp = newest.timestamp
                )
            }.sortedByDescending { it.timestamp }
        } else {
            all.map { msg ->
                DisplayMessageItem(
                    notificationKey = msg.notificationKey,
                    appTag = msg.appTag,
                    packageName = msg.packageName,
                    sender = msg.sender,
                    latestContent = msg.content,
                    messageCount = 1,
                    timestamp = msg.timestamp
                )
            }
        }
    }

    private fun saveAll(context: Context, list: List<ChatMessage>) {
        val arr = JSONArray()
        list.forEach { msg ->
            val obj = JSONObject().apply {
                put("id", msg.id)
                put("notificationKey", msg.notificationKey)
                put("appTag", msg.appTag)
                put("packageName", msg.packageName)
                put("sender", msg.sender)
                put("content", msg.content)
                put("timestamp", msg.timestamp)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MESSAGES, arr.toString())
            .apply()
    }
}
