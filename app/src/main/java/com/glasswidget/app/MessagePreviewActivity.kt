package com.glasswidget.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MessagePreviewActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_NOTIFICATION_KEY = "extra_notification_key"
        const val EXTRA_APP_TAG = "extra_app_tag"
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_SENDER = "extra_sender"

        private const val DOUBLE_TAP_WINDOW_MS = 1500L
        @Volatile
        private var lastTapTimeMs: Long = 0L
        @Volatile
        private var lastTapThreadId: String = ""
    }

    private var currentKey: String = ""
    private var currentAppTag: String = ""
    private var currentPkg: String = ""
    private var currentSender: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (handleIncomingIntent(intent, isNewIntent = false)) {
            return
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent, isNewIntent = true)
    }

    private fun handleIncomingIntent(inIntent: Intent?, isNewIntent: Boolean): Boolean {
        val key = inIntent?.getStringExtra(EXTRA_NOTIFICATION_KEY).orEmpty()
        val appTag = inIntent?.getStringExtra(EXTRA_APP_TAG).orEmpty()
        val pkg = inIntent?.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val sender = inIntent?.getStringExtra(EXTRA_SENDER).orEmpty()

        val threadId = "${appTag}|${sender.lowercase(Locale.getDefault())}"
        val now = System.currentTimeMillis()
        val isRapidDoubleTap =
            threadId.isNotEmpty() &&
                threadId == lastTapThreadId &&
                (now - lastTapTimeMs) <= DOUBLE_TAP_WINDOW_MS

        // Nhấn lần 2 liên tiếp vào thông báo -> nhảy thẳng qua Messenger / Zalo!
        if (isRapidDoubleTap && (isNewIntent || (now - lastTapTimeMs) <= 850L)) {
            lastTapTimeMs = 0L
            lastTapThreadId = ""
            openTargetChatApp(key, appTag, pkg)
            closeCleanly()
            return true
        }

        lastTapTimeMs = now
        lastTapThreadId = threadId

        currentKey = key
        currentAppTag = appTag
        currentPkg = pkg
        currentSender = sender

        renderPreviewUi()
        return false
    }

    private fun renderPreviewUi() {
        setContentView(R.layout.activity_message_preview)

        val iconView = findViewById<ImageView>(R.id.iv_preview_app_icon)
        val senderView = findViewById<TextView>(R.id.tv_preview_sender)
        val subtitleView = findViewById<TextView>(R.id.tv_preview_subtitle)
        val container = findViewById<LinearLayout>(R.id.preview_messages_container)

        senderView.text = currentSender.ifEmpty { "Tin nhắn mới" }
        val resolvedPkg = when {
            currentPkg.isNotEmpty() -> currentPkg
            currentAppTag == "ZALO" -> ChatNotificationService.PKG_ZALO
            else -> ChatNotificationService.PKG_MESSENGER
        }
        val iconBmp = AppIconHelper.getCircularAppIconBitmap(this, resolvedPkg, 96)
        if (iconBmp != null) {
            iconView.setImageBitmap(iconBmp)
        }

        val messages = MessageStore.getMessagesForSender(this, currentPkg, currentAppTag, currentSender)
        val appLabel = AppIconHelper.getAppLabel(this, resolvedPkg)
        subtitleView.text = "$appLabel • ${messages.size} tin nhắn • Chạm lần 2 vào tin để mở app"

        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val padH = (12 * resources.displayMetrics.density).toInt()
        val padV = (9 * resources.displayMetrics.density).toInt()
        val marginB = (8 * resources.displayMetrics.density).toInt()

        container.removeAllViews()
        if (messages.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Không còn tin nhắn nào trong ngăn này."
                setTextColor(Color.parseColor("#99FFFFFF"))
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(padH, padV, padH, padV)
            }
            container.addView(emptyTv)
        } else {
            for (msg in messages) {
                val bubble = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundResource(R.drawable.bg_msg_row)
                    setPadding(padH, padV, padH, padV)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = marginB
                    }
                    // Nhấn lần 2 trực tiếp vào nội dung tin nhắn -> mở ngay ứng dụng chat đó
                    setOnClickListener {
                        openTargetChatApp(currentKey, currentAppTag, currentPkg)
                        closeCleanly()
                    }
                }

                val tvText = TextView(this).apply {
                    text = msg.content
                    setTextColor(Color.WHITE)
                    textSize = 14f
                }

                val tvTime = TextView(this).apply {
                    text = timeFmt.format(Date(msg.timestamp))
                    setTextColor(Color.parseColor("#80FFFFFF"))
                    textSize = 11f
                    gravity = Gravity.END
                }

                bubble.addView(tvText)
                bubble.addView(tvTime)
                container.addView(bubble)
            }
        }

        findViewById<LinearLayout>(R.id.preview_backdrop).setOnClickListener { closeCleanly() }
        findViewById<LinearLayout>(R.id.preview_card).setOnClickListener { }
        findViewById<TextView>(R.id.btn_preview_close).setOnClickListener { closeCleanly() }

        findViewById<Button>(R.id.btn_preview_dismiss).setOnClickListener {
            MessageStore.removeThread(this, currentPkg, currentAppTag, currentSender)
            GlassWidgetProvider.updateAllWidgets(this)
            closeCleanly()
        }

        findViewById<Button>(R.id.btn_preview_open_app).setOnClickListener {
            openTargetChatApp(currentKey, currentAppTag, currentPkg)
            closeCleanly()
        }
    }

    private fun openTargetChatApp(key: String, appTag: String, pkg: String) {
        val directIntent = MessageStore.getContentIntent(key)
        if (directIntent != null) {
            try {
                directIntent.send()
                return
            } catch (_: Exception) {
            }
        }
        val fallbackPkg = when {
            pkg.isNotEmpty() -> pkg
            appTag == "ZALO" -> ChatNotificationService.PKG_ZALO
            else -> ChatNotificationService.PKG_MESSENGER
        }
        val launch = packageManager.getLaunchIntentForPackage(fallbackPkg)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launch)
        }
    }

    private fun closeCleanly() {
        finishAndRemoveTask()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
