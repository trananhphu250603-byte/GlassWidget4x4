package com.glasswidget.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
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
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_message_preview)

        val key = intent.getStringExtra(EXTRA_NOTIFICATION_KEY).orEmpty()
        val appTag = intent.getStringExtra(EXTRA_APP_TAG).orEmpty()
        val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val sender = intent.getStringExtra(EXTRA_SENDER).orEmpty()

        val badgeView = findViewById<TextView>(R.id.tv_preview_badge)
        val senderView = findViewById<TextView>(R.id.tv_preview_sender)
        val subtitleView = findViewById<TextView>(R.id.tv_preview_subtitle)
        val container = findViewById<LinearLayout>(R.id.preview_messages_container)

        senderView.text = sender.ifEmpty { "Tin nhắn mới" }
        if (appTag == "ZALO") {
            badgeView.text = "Z"
            badgeView.setBackgroundResource(R.drawable.bg_icon_zalo)
        } else {
            badgeView.text = "M"
            badgeView.setBackgroundResource(R.drawable.bg_icon_mess)
        }

        val messages = MessageStore.getMessagesForSender(this, appTag, sender)
        val appLabel = if (appTag == "ZALO") "Zalo" else "Messenger"
        subtitleView.text = "$appLabel • ${messages.size} tin nhắn trong ngăn xếp"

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

        // Chạm ra vùng tối bên ngoài hoặc nút X để đóng xem trước
        findViewById<LinearLayout>(R.id.preview_backdrop).setOnClickListener { finish() }
        findViewById<LinearLayout>(R.id.preview_card).setOnClickListener { /* chặn đóng nhầm */ }
        findViewById<TextView>(R.id.btn_preview_close).setOnClickListener { finish() }

        // Nút xóa riêng ngăn xếp người gửi này
        findViewById<Button>(R.id.btn_preview_dismiss).setOnClickListener {
            MessageStore.removeThread(this, appTag, sender)
            GlassWidgetProvider.updateAllWidgets(this)
            finish()
        }

        // Nút mở thẳng vào đoạn chat Messenger / Zalo
        findViewById<Button>(R.id.btn_preview_open_app).setOnClickListener {
            val directIntent = MessageStore.getContentIntent(key)
            if (directIntent != null) {
                try {
                    directIntent.send()
                    finish()
                    return@setOnClickListener
                } catch (_: Exception) {
                }
            }
            val launch = if (pkg.isNotEmpty()) {
                packageManager.getLaunchIntentForPackage(pkg)
            } else {
                null
            }
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launch)
            }
            finish()
        }
    }
}
