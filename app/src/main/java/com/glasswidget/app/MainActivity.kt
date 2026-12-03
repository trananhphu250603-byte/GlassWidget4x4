package com.glasswidget.app

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var tvPermissionStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvPermissionStatus = findViewById(R.id.tv_permission_status)

        findViewById<Button>(R.id.btn_grant_permission).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "Hãy vào Cài đặt -> Truy cập thông báo -> bật Glass Widget 4x4",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        findViewById<Button>(R.id.btn_pin_widget).setOnClickListener {
            val appWidgetManager = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, GlassWidgetProvider::class.java)
            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                appWidgetManager.requestPinAppWidget(provider, null, null)
            } else {
                Toast.makeText(
                    this,
                    "Hãy nhấn giữ màn hình chính -> Tiện ích -> chọn Glass Widget 4x4",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        findViewById<Button>(R.id.btn_test_message).setOnClickListener {
            val now = System.currentTimeMillis()
            MessageStore.addOrUpdate(
                this,
                ChatMessage(
                    key = "demo_zalo_$now",
                    appTag = "ZALO",
                    packageName = ChatNotificationService.PKG_ZALO,
                    sender = "Minh Anh (Zalo)",
                    content = "Tối nay 8h đi cà phê không?",
                    timestamp = now - 60_000
                )
            )
            MessageStore.addOrUpdate(
                this,
                ChatMessage(
                    key = "demo_mess_$now",
                    appTag = "MESS",
                    packageName = ChatNotificationService.PKG_MESSENGER,
                    sender = "Hùng Nguyễn",
                    content = "Gửi mình file ảnh vừa chụp nhé!",
                    timestamp = now
                )
            )
            GlassWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "Đã gửi 2 tin nhắn mẫu lên Widget 4x4!", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btn_battery_settings).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionUi()
        GlassWidgetProvider.updateAllWidgets(this)
    }

    private fun refreshPermissionUi() {
        val granted = ChatNotificationService.isPermissionGranted(this)
        if (granted) {
            tvPermissionStatus.text = "Đã bật quyền (Sẵn sàng nhận tin Mess & Zalo)"
            tvPermissionStatus.setTextColor(Color.parseColor("#4ADE80"))
        } else {
            tvPermissionStatus.text = "Chưa bật quyền đọc thông báo"
            tvPermissionStatus.setTextColor(Color.parseColor("#FB923C"))
        }
    }
}
