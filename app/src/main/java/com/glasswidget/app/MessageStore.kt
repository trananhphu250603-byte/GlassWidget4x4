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
    val previewBody: String,
    val messageCount: Int,
    val timestamp: Long
)

object MessageStore {
    private const val PREFS_NAME = "glass_widget_msgs_v2"
    private const val KEY_MESSAGES = "messages_json"
    private const val MAX_STORED_MESSAGES = 60

    private val contentIntents = ConcurrentHashMap<String, PendingIntent>()

    fun putContentIntent(key: String, intent: PendingIntent?) {
        if (intent != null) {
            contentIntents[key] = intent
        }
    }

    fun getContentIntent(key: String): PendingIntent? = contentIntents[key]

    /**
     * Thêm danh sách tin nhắn từ một thông báo mới mà KHÔNG xóa các tin cũ hơn của cùng người gửi.
     * Tự chống trùng lặp nếu thông báo cập nhật lại cùng nội dung.
     */
    @Synchronized
    fun addMessages(context: Context, incoming: List<ChatMessage>) {
        if (incoming.isEmpty()) return
        val list = getAll(context).toMutableList()

        for (msg in incoming) {
            // Chống trùng lặp chính xác tin nhắn vừa lưu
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

    /**
     * Trả về danh sách hiển thị cho ListView trên Widget theo chế độ người dùng chọn:
     * - stackBySender = true: gộp thành từng ngăn xếp theo người gửi, hiện tối đa 3 dòng tin nhắn mới nhất + số đếm.
     * - stackBySender = false: hiện riêng từng tin nhắn lẻ theo thứ tự mới nhất trước.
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
                // Lấy tối đa 3 tin nhắn gần nhất, xếp theo thứ tự thời gian đọc từ trên xuống
                val top3 = msgs.sortedByDescending { it.timestamp }.take(3).reversed()
                val body = if (msgs.size == 1) {
                    newest.content
                } else {
                    top3.joinToString("
") { "• ${it.content}" }
                }
                DisplayMessageItem(
                    notificationKey = newest.notificationKey,
                    appTag = newest.appTag,
                    packageName = newest.packageName,
                    sender = newest.sender,
                    previewBody = body,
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
                    previewBody = msg.content,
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
