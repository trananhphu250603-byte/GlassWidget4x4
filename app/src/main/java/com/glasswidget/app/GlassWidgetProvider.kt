package com.glasswidget.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class GlassWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.glasswidget.app.ACTION_REFRESH"
        const val ACTION_CLEAR_MESSAGES = "com.glasswidget.app.ACTION_CLEAR_MESSAGES"

        private val DAY_COL_IDS = intArrayOf(
            R.id.day_col_0, R.id.day_col_1, R.id.day_col_2, R.id.day_col_3,
            R.id.day_col_4, R.id.day_col_5, R.id.day_col_6
        )
        private val DAY_SOLAR_IDS = intArrayOf(
            R.id.day_solar_0, R.id.day_solar_1, R.id.day_solar_2, R.id.day_solar_3,
            R.id.day_solar_4, R.id.day_solar_5, R.id.day_solar_6
        )
        private val DAY_LUNAR_IDS = intArrayOf(
            R.id.day_lunar_0, R.id.day_lunar_1, R.id.day_lunar_2, R.id.day_lunar_3,
            R.id.day_lunar_4, R.id.day_lunar_5, R.id.day_lunar_6
        )

        private val MSG_ROW_IDS = intArrayOf(
            R.id.msg_row_0, R.id.msg_row_1, R.id.msg_row_2, R.id.msg_row_3
        )
        private val MSG_BADGE_IDS = intArrayOf(
            R.id.msg_badge_0, R.id.msg_badge_1, R.id.msg_badge_2, R.id.msg_badge_3
        )
        private val MSG_SENDER_IDS = intArrayOf(
            R.id.msg_sender_0, R.id.msg_sender_1, R.id.msg_sender_2, R.id.msg_sender_3
        )
        private val MSG_TIME_IDS = intArrayOf(
            R.id.msg_time_0, R.id.msg_time_1, R.id.msg_time_2, R.id.msg_time_3
        )
        private val MSG_CONTENT_IDS = intArrayOf(
            R.id.msg_content_0, R.id.msg_content_1, R.id.msg_content_2, R.id.msg_content_3
        )

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, GlassWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            for (appWidgetId in ids) {
                updateSingleWidget(context, manager, appWidgetId)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_glass_4x4)

            // 1. Ngày dương + Ngày âm hôm nay
            val now = Calendar.getInstance()
            val dayOfMonth = now.get(Calendar.DAY_OF_MONTH)
            val month = now.get(Calendar.MONTH) + 1
            val year = now.get(Calendar.YEAR)
            val dayOfWeekName = when (now.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> "Thứ Hai"
                Calendar.TUESDAY -> "Thứ Ba"
                Calendar.WEDNESDAY -> "Thứ Tư"
                Calendar.THURSDAY -> "Thứ Năm"
                Calendar.FRIDAY -> "Thứ Sáu"
                Calendar.SATURDAY -> "Thứ Bảy"
                else -> "Chủ Nhật"
            }
            views.setTextViewText(R.id.tv_solar_date, "$dayOfWeekName, $dayOfMonth tháng $month")

            val todayLunar = LunarCalendar.solarToLunar(dayOfMonth, month, year)
            val leapSuffix = if (todayLunar.isLeap) " (Nhuận)" else ""
            views.setTextViewText(
                R.id.tv_lunar_date,
                "Âm lịch: ${todayLunar.day} tháng ${todayLunar.month}$leapSuffix"
            )

            // 2. Dãy lịch 7 ngày trong tuần (T2 -> CN)
            val monday = (now.clone() as Calendar).apply {
                val dow = get(Calendar.DAY_OF_WEEK)
                val diffToMonday = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
                add(Calendar.DAY_OF_MONTH, diffToMonday)
            }
            val todayIdx = when (now.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                else -> 6
            }

            for (i in 0 until 7) {
                val cal = (monday.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
                val d = cal.get(Calendar.DAY_OF_MONTH)
                val m = cal.get(Calendar.MONTH) + 1
                val y = cal.get(Calendar.YEAR)
                val lunar = LunarCalendar.solarToLunar(d, m, y)

                views.setTextViewText(DAY_SOLAR_IDS[i], d.toString())
                val lunarText = if (lunar.day == 1) "1/${lunar.month}" else lunar.day.toString()
                views.setTextViewText(DAY_LUNAR_IDS[i], lunarText)

                val bgRes = if (i == todayIdx) R.drawable.bg_day_today else android.R.color.transparent
                views.setInt(DAY_COL_IDS[i], "setBackgroundResource", bgRes)
            }

            // 3. Thông số hệ thống (Pin, Nhiệt độ, RAM, Ổ cứng)
            val stats = SystemInfoHelper.collect(context)
            views.setTextViewText(R.id.tv_device_model, stats.deviceModel)

            views.setTextViewText(R.id.tv_battery_pct, "${stats.batteryPct}%")
            views.setTextViewText(R.id.tv_battery_state, stats.batteryStateText)
            views.setViewVisibility(R.id.iv_charging, if (stats.isCharging) View.VISIBLE else View.GONE)
            views.setProgressBar(R.id.pb_battery, 100, stats.batteryPct, false)

            views.setTextViewText(
                R.id.tv_temp_val,
                String.format(Locale.US, "%.1f°C", stats.tempCelsius)
            )
            views.setTextViewText(R.id.tv_temp_label, stats.tempLabel)
            views.setProgressBar(R.id.pb_temp, 100, stats.tempProgress, false)

            views.setTextViewText(R.id.tv_ram_pct, "${stats.ramUsedPct}%")
            views.setTextViewText(R.id.tv_ram_detail, stats.ramDetailText)
            views.setProgressBar(R.id.pb_ram, 100, stats.ramUsedPct, false)

            views.setTextViewText(R.id.tv_storage_pct, "${stats.storageUsedPct}%")
            views.setTextViewText(R.id.tv_storage_free, stats.storageFreeText)
            views.setProgressBar(R.id.pb_storage, 100, stats.storageUsedPct, false)

            // 4. Sự kiện nút Làm mới & nút Xóa tin nhắn
            views.setOnClickPendingIntent(
                R.id.btn_refresh,
                createBroadcastPendingIntent(context, ACTION_REFRESH, 101)
            )
            views.setOnClickPendingIntent(
                R.id.btn_clear_msgs,
                createBroadcastPendingIntent(context, ACTION_CLEAR_MESSAGES, 102)
            )

            // Chạm vào badge Mess / Zalo để mở app tương ứng
            views.setOnClickPendingIntent(
                R.id.badge_mess_count,
                createOpenAppPendingIntent(context, ChatNotificationService.PKG_MESSENGER, 201)
            )
            views.setOnClickPendingIntent(
                R.id.badge_zalo_count,
                createOpenAppPendingIntent(context, ChatNotificationService.PKG_ZALO, 202)
            )

            // 5. Tin nhắn Messenger & Zalo
            val hasPermission = ChatNotificationService.isPermissionGranted(context)
            val messages = MessageStore.getAll(context)
            val messCount = messages.count { it.appTag == "MESS" }
            val zaloCount = messages.count { it.appTag == "ZALO" }

            views.setTextViewText(R.id.badge_mess_count, "Mess $messCount")
            views.setTextViewText(R.id.badge_zalo_count, "Zalo $zaloCount")

            if (!hasPermission && messages.isEmpty()) {
                views.setViewVisibility(R.id.tv_empty_state, View.VISIBLE)
                views.setViewVisibility(R.id.msg_list_container, View.GONE)
                views.setTextViewText(
                    R.id.tv_empty_state,
                    "Chạm vào đây để bật quyền đọc thông báo Messenger & Zalo"
                )
                views.setOnClickPendingIntent(
                    R.id.tv_empty_state,
                    createOpenMainPendingIntent(context, 301)
                )
            } else if (messages.isEmpty()) {
                views.setViewVisibility(R.id.tv_empty_state, View.VISIBLE)
                views.setViewVisibility(R.id.msg_list_container, View.GONE)
                views.setTextViewText(
                    R.id.tv_empty_state,
                    "Chưa có tin nhắn mới từ Messenger & Zalo"
                )
                views.setOnClickPendingIntent(
                    R.id.tv_empty_state,
                    createOpenMainPendingIntent(context, 302)
                )
            } else {
                views.setViewVisibility(R.id.tv_empty_state, View.GONE)
                views.setViewVisibility(R.id.msg_list_container, View.VISIBLE)
                val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

                for (i in 0 until 4) {
                    if (i < messages.size) {
                        val msg = messages[i]
                        views.setViewVisibility(MSG_ROW_IDS[i], View.VISIBLE)
                        views.setTextViewText(MSG_SENDER_IDS[i], msg.sender)
                        views.setTextViewText(MSG_CONTENT_IDS[i], msg.content)
                        views.setTextViewText(MSG_TIME_IDS[i], timeFmt.format(Date(msg.timestamp)))

                        if (msg.appTag == "ZALO") {
                            views.setTextViewText(MSG_BADGE_IDS[i], "Z")
                            views.setInt(MSG_BADGE_IDS[i], "setBackgroundResource", R.drawable.bg_icon_zalo)
                        } else {
                            views.setTextViewText(MSG_BADGE_IDS[i], "M")
                            views.setInt(MSG_BADGE_IDS[i], "setBackgroundResource", R.drawable.bg_icon_mess)
                        }

                        val directIntent = MessageStore.getContentIntent(msg.key)
                            ?: createOpenAppPendingIntent(context, msg.packageName, 400 + i)
                        views.setOnClickPendingIntent(MSG_ROW_IDS[i], directIntent)
                    } else {
                        views.setViewVisibility(MSG_ROW_IDS[i], View.GONE)
                    }
                }
            }

            manager.updateAppWidget(appWidgetId, views)
        }

        private fun createBroadcastPendingIntent(
            context: Context,
            actionName: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, GlassWidgetProvider::class.java).apply {
                action = actionName
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createOpenMainPendingIntent(context: Context, requestCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createOpenAppPendingIntent(
            context: Context,
            packageName: String,
            requestCode: Int
        ): PendingIntent {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: Intent(context, MainActivity::class.java)
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return PendingIntent.getActivity(
                context,
                requestCode,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_BOOT_COMPLETED -> {
                updateAllWidgets(context)
            }
            ACTION_CLEAR_MESSAGES -> {
                MessageStore.clearAll(context)
                updateAllWidgets(context)
            }
        }
    }
}
