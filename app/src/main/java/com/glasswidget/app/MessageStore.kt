package com.glasswidget.app

import android.app.PendingIntent
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

data class ChatMessage(
    val key: String,
    val appTag: String,        // "MESS" hoặc "ZALO"
    val packageName: String,
    val sender: String,
    val content: String,
    val timestamp: Long
)

object MessageStore {
    private const val PREFS_NAME = "glass_widget_msgs"
    private const val KEY_MESSAGES = "messages_json"
    private const val MAX_MESSAGES = 12

    // Lưu tạm PendingIntent trong RAM để chạm vào tin nhắn mở thẳng khung chat
    private val contentIntents = ConcurrentHashMap<String, PendingIntent>()

    fun putContentIntent(key: String, intent: PendingIntent?) {
        if (intent != null) {
            contentIntents[key] = intent
        }
    }

    fun getContentIntent(key: String): PendingIntent? = contentIntents[key]

    @Synchronized
    fun addOrUpdate(context: Context, message: ChatMessage) {
        val list = getAll(context).toMutableList()
        // Xóa bản cũ trùng key hoặc trùng người gửi + app để không bị lặp
        list.removeAll {
            it.key == message.key ||
                (it.appTag == message.appTag && it.sender.equals(message.sender, ignoreCase = true))
        }
        list.add(0, message)
        val trimmed = list.take(MAX_MESSAGES)
        saveAll(context, trimmed)
    }

    @Synchronized
    fun removeByKey(context: Context, key: String) {
        contentIntents.remove(key)
        val list = getAll(context).filterNot { it.key == key }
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
                        key = obj.optString("key"),
                        appTag = obj.optString("appTag"),
                        packageName = obj.optString("packageName"),
                        sender = obj.optString("sender"),
                        content = obj.optString("content"),
                        timestamp = obj.optLong("timestamp")
                    )
                )
            }
        } catch (_: Exception) {
            // Bỏ qua nếu dữ liệu lỗi
        }
        return result
    }

    private fun saveAll(context: Context, list: List<ChatMessage>) {
        val arr = JSONArray()
        list.forEach { msg ->
            val obj = JSONObject().apply {
                put("key", msg.key)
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
