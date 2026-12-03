package com.glasswidget.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar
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

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, GlassWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            for (appWidgetId in ids) {
                updateSingleWidget(context, manager, appWidgetId)
            }
            manager.notifyAppWidgetViewDataChanged(ids, R.id.lv_messages)
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_glass_4x4)

            // Áp dụng mức độ trong suốt nền kính từ cài đặt
            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                WidgetPrefs.getGlassDrawableRes(context)
            )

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

            // 3. Thông số hệ thống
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

            // 4. Dự báo thời tiết
            val weather = WeatherHelper.getCached(context)
            if (weather != null) {
                views.setImageViewResource(
                    R.id.iv_weather_icon,
                    WeatherHelper.iconResForCode(weather.weatherCode)
                )
                views.setTextViewText(R.id.tv_weather_temp, "${weather.currentTemp}°C")
                views.setTextViewText(
                    R.id.tv_weather_desc,
                    "${weather.conditionText} • ${weather.cityName}"
                )
                val nextPart = if (weather.nextDaysSummary.isNotEmpty()) " • ${weather.nextDaysSummary}" else ""
                views.setTextViewText(
                    R.id.tv_weather_forecast,
                    "${weather.todayMin}°/${weather.todayMax}° • Mưa ${weather.rainChance}%$nextPart"
                )
            } else {
                views.setImageViewResource(R.id.iv_weather_icon, R.drawable.ic_weather_partly)
                views.setTextViewText(R.id.tv_weather_temp, "--°C")
                views.setTextViewText(
                    R.id.tv_weather_desc,
                    "${WidgetPrefs.getWeatherCity(context)} • Đang tải thời tiết..."
                )
                views.setTextViewText(
                    R.id.tv_weather_forecast,
                    "Chạm vào đây để cài thành phố hoặc bấm làm mới"
                )
            }

            // 5. Các nút thao tác trực tiếp trên Widget
            val openSettingsIntent = createOpenMainPendingIntent(context, 300)
            views.setOnClickPendingIntent(R.id.btn_settings, openSettingsIntent)
            views.setOnClickPendingIntent(R.id.box_clock_date, openSettingsIntent)
            views.setOnClickPendingIntent(R.id.box_weather, openSettingsIntent)

            views.setOnClickPendingIntent(
                R.id.btn_refresh,
                createBroadcastPendingIntent(context, ACTION_REFRESH, 101)
            )
            views.setOnClickPendingIntent(
                R.id.btn_clear_msgs,
                createBroadcastPendingIntent(context, ACTION_CLEAR_MESSAGES, 102)
            )
            views.setOnClickPendingIntent(
                R.id.badge_mess_count,
                createOpenAppPendingIntent(context, ChatNotificationService.PKG_MESSENGER, 201)
            )
            views.setOnClickPendingIntent(
                R.id.badge_zalo_count,
                createOpenAppPendingIntent(context, ChatNotificationService.PKG_ZALO, 202)
            )

            // 6. Ngăn xếp tin nhắn Messenger & Zalo (ListView cuộn được)
            val hasPermission = ChatNotificationService.isPermissionGranted(context)
            val allMessages = MessageStore.getAll(context)
            val messCount = allMessages.count { it.appTag == "MESS" }
            val zaloCount = allMessages.count { it.appTag == "ZALO" }

            views.setTextViewText(R.id.badge_mess_count, "Mess $messCount")
            views.setTextViewText(R.id.badge_zalo_count, "Zalo $zaloCount")
            views.setTextViewText(
                R.id.tv_msg_header,
                if (WidgetPrefs.isStackBySender(context)) "NGĂN XẾP TIN NHẮN" else "TIN NHẮN MỚI"
            )

            // Gắn RemoteViewsService cho ListView
            val serviceIntent = Intent(context, MessageListWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.lv_messages, serviceIntent)
            views.setEmptyView(R.id.lv_messages, R.id.tv_empty_state)

            // Template mở đoạn chat khi chạm vào bất kỳ ngăn xếp nào trong ListView
            val launchIntent = Intent(context, ChatLaunchActivity::class.java)
            val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0
            }
            val itemTemplate = PendingIntent.getActivity(
                context,
                500 + appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag
            )
            views.setPendingIntentTemplate(R.id.lv_messages, itemTemplate)

            if (!hasPermission && allMessages.isEmpty()) {
                views.setViewVisibility(R.id.tv_empty_state, View.VISIBLE)
                views.setViewVisibility(R.id.lv_messages, View.GONE)
                views.setTextViewText(
                    R.id.tv_empty_state,
                    "Chạm vào đây để bật quyền đọc thông báo Messenger & Zalo"
                )
                views.setOnClickPendingIntent(
                    R.id.tv_empty_state,
                    createOpenMainPendingIntent(context, 301)
                )
            } else if (allMessages.isEmpty()) {
                views.setViewVisibility(R.id.tv_empty_state, View.VISIBLE)
                views.setViewVisibility(R.id.lv_messages, View.GONE)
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
                views.setViewVisibility(R.id.lv_messages, View.VISIBLE)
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
        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.lv_messages)

        // Tự cập nhật thời tiết nền nếu cache quá 25 phút
        if (WeatherHelper.isCacheStale(context)) {
            val pendingResult = goAsync()
            val appCtx = context.applicationContext
            Thread {
                try {
                    if (WeatherHelper.fetchAndSaveSync(appCtx) != null) {
                        updateAllWidgets(appCtx)
                    }
                } finally {
                    pendingResult.finish()
                }
            }.start()
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH -> {
                updateAllWidgets(context)
                val pendingResult = goAsync()
                val appCtx = context.applicationContext
                Thread {
                    try {
                        WeatherHelper.fetchAndSaveSync(appCtx)
                        updateAllWidgets(appCtx)
                    } finally {
                        pendingResult.finish()
                    }
                }.start()
            }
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
