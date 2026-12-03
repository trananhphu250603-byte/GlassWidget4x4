package com.glasswidget.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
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
        const val ACTION_TOGGLE_STACK_EXPAND = "com.glasswidget.app.ACTION_TOGGLE_STACK_EXPAND"

        private val DAY_COL_IDS = intArrayOf(
            R.id.day_col_0, R.id.day_col_1, R.id.day_col_2, R.id.day_col_3,
            R.id.day_col_4, R.id.day_col_5, R.id.day_col_6
        )
        private val DAY_DOW_IDS = intArrayOf(
            R.id.day_dow_0, R.id.day_dow_1, R.id.day_dow_2, R.id.day_dow_3,
            R.id.day_dow_4, R.id.day_dow_5, R.id.day_dow_6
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
            val isLight = WidgetPrefs.isLightTheme(context)
            val primaryColor = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
            val secondaryColor = if (isLight) Color.parseColor("#475569") else Color.parseColor("#CCFFFFFF")
            val mutedColor = if (isLight) Color.parseColor("#64748B") else Color.parseColor("#B0FFFFFF")

            // 1. Nền Widget (Chuẩn Sáng / Chuẩn Tối / Liquid Glass)
            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                WidgetPrefs.getWidgetBackgroundRes(context)
            )

            // 2. Đồng hồ (24h / 12h + Hiện/Ẩn giây)
            val use24 = WidgetPrefs.isUse24Hour(context)
            val showSec = WidgetPrefs.isShowSeconds(context)
            views.setViewVisibility(R.id.clock_group_24, if (use24) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.clock_group_12, if (use24) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.clock_sec_24, if (showSec) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.clock_sec_12, if (showSec) View.VISIBLE else View.GONE)

            views.setTextColor(R.id.clock_hm_24, primaryColor)
            views.setTextColor(R.id.clock_sec_24, secondaryColor)
            views.setTextColor(R.id.clock_hm_12, primaryColor)
            views.setTextColor(R.id.clock_sec_12, secondaryColor)

            // 3. Ngày dương + Ngày âm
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

            views.setViewVisibility(
                R.id.tv_solar_date,
                if (WidgetPrefs.isShowSolar(context)) View.VISIBLE else View.GONE
            )
            views.setTextViewText(R.id.tv_solar_date, "$dayOfWeekName, $dayOfMonth tháng $month")
            views.setTextColor(R.id.tv_solar_date, primaryColor)

            val todayLunar = LunarCalendar.solarToLunar(dayOfMonth, month, year)
            val leapSuffix = if (todayLunar.isLeap) " (Nhuận)" else ""
            views.setViewVisibility(
                R.id.tv_lunar_date,
                if (WidgetPrefs.isShowLunar(context)) View.VISIBLE else View.GONE
            )
            views.setTextViewText(
                R.id.tv_lunar_date,
                "Âm lịch: ${todayLunar.day} tháng ${todayLunar.month}$leapSuffix"
            )
            views.setTextColor(R.id.tv_lunar_date, secondaryColor)

            // 4. Thông số hệ thống & Bố cục (Kiểu mới 4 ô vs Kiểu cổ điển 2 ô)
            val stats = SystemInfoHelper.collect(context)
            views.setTextViewText(R.id.tv_device_model, stats.deviceModel)
            views.setTextColor(R.id.tv_device_model, primaryColor)

            val statCardBg = if (isLight) R.drawable.bg_stat_card_light else R.drawable.bg_stat_card
            for (cardId in intArrayOf(R.id.card_battery, R.id.card_temp, R.id.card_ram, R.id.card_storage)) {
                views.setInt(cardId, "setBackgroundResource", statCardBg)
            }
            for (lblId in intArrayOf(R.id.lbl_battery, R.id.lbl_temp, R.id.lbl_ram, R.id.lbl_storage)) {
                views.setTextColor(lblId, secondaryColor)
            }
            for (valId in intArrayOf(R.id.tv_battery_pct, R.id.tv_temp_val, R.id.tv_ram_pct, R.id.tv_storage_pct)) {
                views.setTextColor(valId, primaryColor)
            }
            for (subId in intArrayOf(R.id.tv_battery_state, R.id.tv_temp_label, R.id.tv_ram_detail, R.id.tv_storage_free)) {
                views.setTextColor(subId, mutedColor)
            }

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

            val showRamStorage = WidgetPrefs.getLayoutStyle(context) == 0
            views.setViewVisibility(R.id.row_ram_storage, if (showRamStorage) View.VISIBLE else View.GONE)
            views.setTextViewText(R.id.tv_ram_pct, "${stats.ramUsedPct}%")
            views.setTextViewText(R.id.tv_ram_detail, stats.ramDetailText)
            views.setProgressBar(R.id.pb_ram, 100, stats.ramUsedPct, false)

            views.setTextViewText(R.id.tv_storage_pct, "${stats.storageUsedPct}%")
            views.setTextViewText(R.id.tv_storage_free, stats.storageFreeText)
            views.setProgressBar(R.id.pb_storage, 100, stats.storageUsedPct, false)

            // 5. Thanh Dự báo thời tiết
            val weather = WeatherHelper.getCached(context)
            views.setInt(
                R.id.box_weather,
                "setBackgroundResource",
                if (isLight) R.drawable.bg_weather_bar_light else R.drawable.bg_weather_bar
            )
            views.setTextColor(R.id.tv_weather_temp, primaryColor)
            views.setTextColor(R.id.tv_weather_desc, primaryColor)
            views.setTextColor(R.id.tv_weather_forecast, secondaryColor)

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
                    "${WidgetPrefs.getWeatherCity(context)} • Chạm để tải thời tiết"
                )
                views.setTextViewText(
                    R.id.tv_weather_forecast,
                    "Mở tab Thời tiết hoặc bấm nút làm mới ↻"
                )
            }

            // 6. Tab tuần (Lịch tuần T2->CN HOẶC Thời tiết 7 ngày giống Widget Pro)
            val showWeekTab = WidgetPrefs.isShowWeekTab(context)
            views.setViewVisibility(R.id.box_week_tab, if (showWeekTab) View.VISIBLE else View.GONE)

            if (showWeekTab) {
                val isCalendarMode = WidgetPrefs.isWeekCalendarMode(context)
                val todayBg = if (isLight) R.drawable.bg_day_today_light else R.drawable.bg_day_today

                if (isCalendarMode) {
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
                    val dows = arrayOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

                    for (i in 0 until 7) {
                        val cal = (monday.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
                        val d = cal.get(Calendar.DAY_OF_MONTH)
                        val m = cal.get(Calendar.MONTH) + 1
                        val y = cal.get(Calendar.YEAR)
                        val lunar = LunarCalendar.solarToLunar(d, m, y)

                        views.setTextViewText(DAY_DOW_IDS[i], dows[i])
                        views.setTextViewText(DAY_SOLAR_IDS[i], d.toString())
                        views.setTextViewText(
                            DAY_LUNAR_IDS[i],
                            if (lunar.day == 1) "1/${lunar.month}" else lunar.day.toString()
                        )
                        views.setTextColor(DAY_DOW_IDS[i], secondaryColor)
                        views.setTextColor(DAY_SOLAR_IDS[i], primaryColor)
                        views.setTextColor(DAY_LUNAR_IDS[i], mutedColor)
                        views.setInt(
                            DAY_COL_IDS[i],
                            "setBackgroundResource",
                            if (i == todayIdx) todayBg else android.R.color.transparent
                        )
                    }
                } else {
                    // Chế độ xem Thời tiết 7 ngày
                    val daily7 = weather?.daily7.orEmpty()
                    for (i in 0 until 7) {
                        views.setTextColor(DAY_DOW_IDS[i], secondaryColor)
                        views.setTextColor(DAY_SOLAR_IDS[i], primaryColor)
                        views.setTextColor(DAY_LUNAR_IDS[i], mutedColor)
                        views.setInt(
                            DAY_COL_IDS[i],
                            "setBackgroundResource",
                            if (i == 0) todayBg else android.R.color.transparent
                        )
                        if (i < daily7.size) {
                            val item = daily7[i]
                            views.setTextViewText(DAY_DOW_IDS[i], if (i == 0) "Nay" else item.dowLabel)
                            views.setTextViewText(DAY_SOLAR_IDS[i], "${item.maxTemp}°")
                            views.setTextViewText(DAY_LUNAR_IDS[i], "${item.rainPct}%")
                        } else {
                            views.setTextViewText(DAY_DOW_IDS[i], "--")
                            views.setTextViewText(DAY_SOLAR_IDS[i], "--°")
                            views.setTextViewText(DAY_LUNAR_IDS[i], "--%")
                        }
                    }
                }
            }

            // 7. Sự kiện chạm nút trực tiếp trên Widget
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
                R.id.btn_expand_toggle,
                createBroadcastPendingIntent(context, ACTION_TOGGLE_STACK_EXPAND, 103)
            )
            views.setOnClickPendingIntent(
                R.id.badge_mess_count,
                createOpenAppPendingIntent(context, ChatNotificationService.PKG_MESSENGER, 201)
            )
            views.setOnClickPendingIntent(
                R.id.badge_zalo_count,
                createOpenAppPendingIntent(context, ChatNotificationService.PKG_ZALO, 202)
            )

            // 8. Ngăn xếp thông báo iOS Lock Screen
            val hasPermission = ChatNotificationService.isPermissionGranted(context)
            val allMessages = MessageStore.getAll(context)
            val messCount = allMessages.count { it.appTag == "MESS" }
            val zaloCount = allMessages.count { it.appTag == "ZALO" }
            val isStacked = WidgetPrefs.isStackBySender(context)

            views.setTextColor(R.id.tv_msg_header, secondaryColor)
            views.setTextViewText(R.id.badge_mess_count, "Mess $messCount")
            views.setTextViewText(R.id.badge_zalo_count, "Zalo $zaloCount")
            views.setTextViewText(
                R.id.tv_msg_header,
                if (isStacked) "NGĂN XẾP THÔNG BÁO" else "TẤT CẢ TIN NHẮN"
            )
            views.setTextViewText(
                R.id.btn_expand_toggle,
                if (isStacked) "Bung tất cả" else "Xếp ngăn"
            )

            val serviceIntent = Intent(context, MessageListWidgetService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            @Suppress("DEPRECATION")
            views.setRemoteAdapter(R.id.lv_messages, serviceIntent)
            views.setEmptyView(R.id.lv_messages, R.id.tv_empty_state)

            // Template mở Popup Xem Trước Ngăn Xếp iOS khi chạm vào bất kỳ thẻ tin nào
            val previewIntent = Intent(context, MessagePreviewActivity::class.java)
            val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0
            }
            val itemTemplate = PendingIntent.getActivity(
                context,
                500 + appWidgetId,
                previewIntent,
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
            ACTION_TOGGLE_STACK_EXPAND -> {
                val next = !WidgetPrefs.isStackBySender(context)
                WidgetPrefs.setStackBySender(context, next)
                updateAllWidgets(context)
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
