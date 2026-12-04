package com.glasswidget.app

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class ChatMessage(
    val id: String,
    val notificationKey: String,
    val appTag: String,
    val packageName: String,
    val sender: String,
    val content: String,
    val timestamp: Long,
    val imageUri: String = ""
)

data class DisplayMessageItem(
    val notificationKey: String,
    val appTag: String,
    val packageName: String,
    val sender: String,
    val latestContent: String,
    val messageCount: Int,
    val timestamp: Long,
    val hasImage: Boolean = false
)

object MessageStore {
    private const val PREFS_NAME = "glass_widget_msgs_v4"
    private const val KEY_MESSAGES = "messages_json"
    private const val MAX_STORED_MESSAGES = 120

    private val contentIntents = ConcurrentHashMap<String, PendingIntent>()
    @Volatile
    private var memoryCache: List<ChatMessage>? = null

    fun putContentIntent(key: String, intent: PendingIntent?) {
        if (intent != null) {
            contentIntents[key] = intent
        }
    }

    fun getContentIntent(key: String): PendingIntent? = contentIntents[key]

    fun isMessPackage(pkg: String): Boolean =
        pkg == "com.facebook.orca" || pkg == "com.facebook.mlite"

    fun isZaloPackage(pkg: String): Boolean =
        pkg == "com.zing.zalo" || pkg.contains("zalo", ignoreCase = true)

    fun isOtherApp(pkg: String): Boolean =
        pkg.isNotEmpty() && !isMessPackage(pkg) && !isZaloPackage(pkg)

    fun normalizeTag(rawTag: String, pkg: String): String {
        val up = rawTag.trim().uppercase(Locale.US)
        return when {
            isZaloPackage(pkg) || up == "ZALO" -> "ZALO"
            isMessPackage(pkg) || up == "MESS" -> "MESS"
            else -> "TIN"
        }
    }

    @Synchronized
    fun addMessages(context: Context, incoming: List<ChatMessage>): Boolean {
        if (incoming.isEmpty()) return false
        val list = getAllRaw(context).toMutableList()
        var changed = false

        for (rawMsg in incoming) {
            val tag = normalizeTag(rawMsg.appTag, rawMsg.packageName)
            val msg = rawMsg.copy(appTag = tag)
            val existingIdx = list.indexOfFirst { existing ->
                (existing.id.isNotEmpty() && existing.id == msg.id) ||
                    (
                        existing.packageName == msg.packageName &&
                            existing.sender.equals(msg.sender, ignoreCase = true) &&
                            existing.content == msg.content &&
                            kotlin.math.abs(existing.timestamp - msg.timestamp) < 5_000L
                        )
            }
            if (existingIdx == -1) {
                list.add(0, msg)
                changed = true
            } else if (msg.imageUri.isNotEmpty() && list[existingIdx].imageUri.isEmpty()) {
                list[existingIdx] = list[existingIdx].copy(imageUri = msg.imageUri)
                changed = true
            }
        }

        if (changed) {
            val sorted = list.sortedByDescending { it.timestamp }.take(MAX_STORED_MESSAGES)
            saveAll(context, sorted)
        }
        return changed
    }

    @Synchronized
    fun removeByNotificationKey(context: Context, key: String) {
        contentIntents.remove(key)
        val list = getAllRaw(context).filterNot { it.notificationKey == key }
        saveAll(context, list)
    }

    @Synchronized
    fun removeThread(context: Context, packageName: String, appTag: String, sender: String) {
        val normTag = normalizeTag(appTag, packageName)
        val all = getAllRaw(context)
        all.filter {
            matchesThread(it, packageName, normTag, sender)
        }.forEach { contentIntents.remove(it.notificationKey) }
        val remaining = all.filterNot {
            matchesThread(it, packageName, normTag, sender)
        }
        saveAll(context, remaining)
    }

    private fun matchesThread(
        msg: ChatMessage,
        packageName: String,
        normTag: String,
        sender: String
    ): Boolean {
        val sameApp = if (packageName.isNotEmpty()) {
            msg.packageName == packageName
        } else {
            normalizeTag(msg.appTag, msg.packageName) == normTag
        }
        return sameApp && msg.sender.equals(sender, ignoreCase = true)
    }

    @SuppressLint("ApplySharedPref")
    @Synchronized
    fun clearAll(context: Context) {
        contentIntents.clear()
        memoryCache = emptyList()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_MESSAGES)
            .commit()
    }

    @Synchronized
    private fun getAllRaw(context: Context): List<ChatMessage> {
        memoryCache?.let { return it }
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MESSAGES, null)
        if (raw.isNullOrEmpty()) {
            memoryCache = emptyList()
            return emptyList()
        }
        val result = mutableListOf<ChatMessage>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val pkg = obj.optString("packageName")
                val tag = normalizeTag(obj.optString("appTag"), pkg)
                result.add(
                    ChatMessage(
                        id = obj.optString("id"),
                        notificationKey = obj.optString("notificationKey"),
                        appTag = tag,
                        packageName = pkg,
                        sender = obj.optString("sender"),
                        content = obj.optString("content"),
                        timestamp = obj.optLong("timestamp"),
                        imageUri = obj.optString("imageUri", "")
                    )
                )
            }
        } catch (_: Exception) {
        }
        val sorted = result.sortedByDescending { it.timestamp }
        memoryCache = sorted
        return sorted
    }

    fun getAll(context: Context): List<ChatMessage> {
        val enabledPkgs = WidgetPrefs.getEnabledPackages(context)
        if (enabledPkgs.isEmpty()) return emptyList()
        return getAllRaw(context).filter { msg ->
            msg.packageName.isNotEmpty() && msg.packageName in enabledPkgs
        }
    }

    fun getMessagesForSender(context: Context, packageName: String, appTag: String, sender: String): List<ChatMessage> {
        val normTag = normalizeTag(appTag, packageName)
        return getAll(context)
            .filter { matchesThread(it, packageName, normTag, sender) }
            .sortedBy { it.timestamp }
    }

    fun getDisplayItems(context: Context): List<DisplayMessageItem> =
        getDisplayItemsFrom(context, getAll(context))

    fun getDisplayItemsFrom(context: Context, all: List<ChatMessage>): List<DisplayMessageItem> {
        if (all.isEmpty()) return emptyList()

        return if (WidgetPrefs.isStackBySender(context)) {
            val grouped = LinkedHashMap<String, MutableList<ChatMessage>>()
            for (msg in all) {
                val groupId = "${msg.packageName}|${msg.sender.lowercase(Locale.getDefault())}"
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
                    timestamp = newest.timestamp,
                    hasImage = msgs.any { it.imageUri.isNotEmpty() }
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
                    timestamp = msg.timestamp,
                    hasImage = msg.imageUri.isNotEmpty()
                )
            }
        }
    }

    @SuppressLint("ApplySharedPref")
    private fun saveAll(context: Context, list: List<ChatMessage>) {
        memoryCache = list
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
                put("imageUri", msg.imageUri)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MESSAGES, arr.toString())
            .commit()
    }
}
