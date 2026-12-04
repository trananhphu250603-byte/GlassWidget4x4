package com.glasswidget.app

import android.app.AlertDialog
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.Window
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File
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

    private var currentKey: String = ""
    private var currentAppTag: String = "MESS"
    private var currentPkg: String = ""
    private var currentSender: String = ""
    private var lastTapTimeMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.setDimAmount(0.55f)
        setContentView(R.layout.activity_message_preview)

        currentKey = intent?.getStringExtra(EXTRA_NOTIFICATION_KEY).orEmpty()
        currentAppTag = intent?.getStringExtra(EXTRA_APP_TAG).orEmpty().ifEmpty { "MESS" }
        currentPkg = intent?.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        currentSender = intent?.getStringExtra(EXTRA_SENDER).orEmpty()

        val iconView = findViewById<ImageView>(R.id.iv_preview_app_icon)
        val senderView = findViewById<TextView>(R.id.tv_preview_sender)
        val subtitleView = findViewById<TextView>(R.id.tv_preview_subtitle)
        val container = findViewById<LinearLayout>(R.id.preview_messages_container)

        senderView.text = currentSender.ifEmpty { "Tin nhắn mới" }
        val resolvedPkg = when {
            currentPkg.isNotEmpty() -> currentPkg
            currentAppTag == "ZALO" -> ChatNotificationService.PKG_ZALO
            currentAppTag == "TIN" -> GlassWidgetProvider.findMessagingPackage(this)
            else -> ChatNotificationService.PKG_MESSENGER
        }
        val iconBmp = AppIconHelper.getCircularAppIconBitmap(this, resolvedPkg, 96)
        if (iconBmp != null) {
            iconView.setImageBitmap(iconBmp)
        }

        val messages = MessageStore.getMessagesForSender(this, currentPkg, currentAppTag, currentSender)
        val appLabel = AppIconHelper.getAppLabel(this, resolvedPkg)
        subtitleView.text = "$appLabel • ${messages.size} tin • Chạm 2 lần hoặc nhấn giữ xem ảnh"

        container.removeAllViews()
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val density = resources.displayMetrics.density

        if (messages.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Không có tin nhắn nào trong ngăn này."
                setTextColor(Color.parseColor("#B0FFFFFF"))
                textSize = 13f
                setPadding(12, 16, 12, 16)
            }
            container.addView(emptyTv)
        } else {
            messages.forEach { msg ->
                val bubble = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundResource(R.drawable.bg_msg_row)
                    setPadding(
                        (12 * density).toInt(),
                        (9 * density).toInt(),
                        (12 * density).toInt(),
                        (9 * density).toInt()
                    )
                    val lp = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    lp.bottomMargin = (8 * density).toInt()
                    layoutParams = lp
                }

                if (msg.imageUri.isNotEmpty()) {
                    val imgFile = File(msg.imageUri)
                    if (imgFile.exists()) {
                        val bmp = BitmapFactory.decodeFile(imgFile.absolutePath)
                        if (bmp != null) {
                            val ivPic = ImageView(this).apply {
                                setImageBitmap(bmp)
                                adjustViewBounds = true
                                maxHeight = (200 * density).toInt()
                                scaleType = ImageView.ScaleType.FIT_CENTER
                                val imgLp = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.MATCH_PARENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                )
                                imgLp.bottomMargin = (6 * density).toInt()
                                layoutParams = imgLp
                            }
                            bubble.addView(ivPic)
                        }
                    }
                }

                val tvContent = TextView(this).apply {
                    text = msg.content
                    setTextColor(Color.WHITE)
                    textSize = 13.5f
                }

                val tvTime = TextView(this).apply {
                    text = timeFmt.format(Date(msg.timestamp))
                    setTextColor(Color.parseColor("#99FFFFFF"))
                    textSize = 10.5f
                    gravity = Gravity.END
                    val tLp = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    tLp.topMargin = (3 * density).toInt()
                    layoutParams = tLp
                }

                bubble.addView(tvContent)
                bubble.addView(tvTime)

                bubble.setOnClickListener {
                    val now = System.currentTimeMillis()
                    if (now - lastTapTimeMs < 550L) {
                        openTargetChatApp(resolvedPkg, msg.notificationKey.ifEmpty { currentKey })
                    } else {
                        lastTapTimeMs = now
                        Toast.makeText(
                            this,
                            "Chạm thêm 1 lần nữa để mở $appLabel",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                bubble.setOnLongClickListener {
                    showRichMessagePopup(appLabel, currentSender, msg)
                    true
                }

                container.addView(bubble)
            }
        }

        findViewById<TextView>(R.id.btn_preview_close).setOnClickListener {
            finish()
        }

        findViewById<LinearLayout>(R.id.preview_backdrop).setOnClickListener {
            finish()
        }

        findViewById<LinearLayout>(R.id.preview_card).setOnClickListener {
        }

        findViewById<Button>(R.id.btn_preview_dismiss).setOnClickListener {
            MessageStore.removeThread(this, currentPkg, currentAppTag, currentSender)
            GlassWidgetProvider.updateAllWidgets(this)
            finish()
        }

        findViewById<Button>(R.id.btn_preview_open_app).setOnClickListener {
            val latestKey = messages.lastOrNull()?.notificationKey?.ifEmpty { currentKey } ?: currentKey
            openTargetChatApp(resolvedPkg, latestKey)
        }
    }

    private fun showRichMessagePopup(appLabel: String, sender: String, msg: ChatMessage) {
        val density = resources.displayMetrics.density
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#141C2B"))
            setPadding(
                (16 * density).toInt(),
                (14 * density).toInt(),
                (16 * density).toInt(),
                (14 * density).toInt()
            )
        }

        val tvHeader = TextView(this).apply {
            text = "$sender • $appLabel"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 13f
            setPadding(0, 0, 0, (8 * density).toInt())
        }
        box.addView(tvHeader)

        if (msg.imageUri.isNotEmpty()) {
            val imgFile = File(msg.imageUri)
            if (imgFile.exists()) {
                val bmp = BitmapFactory.decodeFile(imgFile.absolutePath)
                if (bmp != null) {
                    val ivFull = ImageView(this).apply {
                        setImageBitmap(bmp)
                        adjustViewBounds = true
                        maxHeight = (340 * density).toInt()
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        val lp = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )
                        lp.bottomMargin = (10 * density).toInt()
                        layoutParams = lp
                    }
                    box.addView(ivFull)
                }
            }
        }

        val tvBody = TextView(this).apply {
            text = msg.content
            setTextColor(Color.WHITE)
            textSize = 15f
        }
        box.addView(tvBody)

        AlertDialog.Builder(this)
            .setView(box)
            .setPositiveButton("Mở app") { _, _ ->
                val pkg = if (currentPkg.isNotEmpty()) currentPkg else msg.packageName
                openTargetChatApp(pkg, msg.notificationKey.ifEmpty { currentKey })
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun openTargetChatApp(packageName: String, notifKey: String) {
        val launched = GlassWidgetProvider.launchChatPackage(this, packageName, notifKey)
        if (!launched) {
            Toast.makeText(
                this,
                "Không mở được ứng dụng, hãy kiểm tra lại ứng dụng đã cài trên máy.",
                Toast.LENGTH_SHORT
            ).show()
        }
        finish()
    }
}
