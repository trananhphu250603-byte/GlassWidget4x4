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
import android.os.Handler
import android.os.Looper
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar
import java.util.Locale

class GlassWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.glasswidget.app.ACTION_REFRESH"
        const val ACTION_CLEAR_MESSAGES = "com.glasswidget.app.ACTION_CLEAR_MESSAGES"
        const val ACTION_TOGGLE_STACK_EXPAND = "com.glasswidget.app.ACTION_TOGGLE_STACK_EXPAND"

        private val mainHandler = Handler(Looper.getMainLooper())

        private val CLOCK_PACKAGES = arrayOf(
            "com.hihonor.deskclock",
            "com.huawei.deskclock",
            "com.android.deskclock",
            "com.google.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.coloros.alarmclock",
            "com.oneplus.deskclock"
        )

        private val CALENDAR_PACKAGES = arrayOf(
            "com.hihonor.calendar",
            "com.huawei.calendar",
            "com.google.android.calendar",
            "com.android.calendar",
            "com.samsung.android.calendar",
            "com.coloros.calendar"
        )

        private val WEATHER_PACKAGES = arrayOf(
            "com.hihonor.android.totemweather",
            "com.huawei.android.totemweather",
            "com.google.android.apps.weather",
            "com.sec.android.daemonapp",
            "com.miui.weather2",
            "com.coloros.weather2",
            "com.oppo.weather",
            "com.vivo.weather"
        )

        private val SYSTEM_MANAGER_PACKAGES = arrayOf(
            "com.hihonor.systemmanager",
            "com.huawei.systemmanager"
        )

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
            val appCtx = context.applicationContext
            val task = Runnable {
                val manager = AppWidgetManager.getInstance(appCtx)
                val ids = manager.getAppWidgetIds(
                    ComponentName(appCtx, GlassWidgetProvider::class.java)
                )
                if (ids.isEmpty()) return@Runnable
                for (appWidgetId in ids) {
                    updateSingleWidget(appCtx, manager, appWidgetId)
                }
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    @Suppress("DEPRECATION")
                    manager.notifyAppWidgetViewDataChanged(ids, R.id.lv_messages)
                }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) {
                task.run()
            } else {
                mainHandler.post(task)
            }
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

            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                WidgetPrefs.getWidgetBackgroundRes(context)
            )

            // 1. Đồng hồ
            val use24 = WidgetPrefs.isUse24Hour(context)
            val showSec = WidgetPrefs.isShowSeconds(context)
            views.setViewVisibility(R.id.clock_group_24, if (use24) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.clock_group_12, if (use24) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.clock_sec_24, if (showSec) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.clock_sec_12, if (showSec) View.VISIBLE else View.GONE)

            val clockSp = WidgetPrefs.getClockSize(context).toFloat()
            val secSp = (clockSp * 0.38f).coerceAtLeast(10f)
            views.setTextViewTextSize(R.id.clock_hm_24, TypedValue.COMPLEX_UNIT_SP, clockSp)
            views.setTextViewTextSize(R.id.clock_sec_24, TypedValue.COMPLEX_UNIT_SP, secSp)
            views.setTextViewTextSize(R.id.clock_hm_12, TypedValue.COMPLEX_UNIT_SP, clockSp)
            views.setTextViewTextSize(R.id.clock_sec_12, TypedValue.COMPLEX_UNIT_SP, secSp)

            views.setTextColor(R.id.clock_hm_24, primaryColor)
            views.setTextColor(R.id.clock_sec_24, secondaryColor)
            views.setTextColor(R.id.clock_hm_12, primaryColor)
            views.setTextColor(R.id.clock_sec_12, secondaryColor)

            // 2. Ngày dương + Ngày âm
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
            val dateSp = WidgetPrefs.getDateSize(context).toFloat()
            views.setTextViewTextSize(R.id.tv_solar_date, TypedValue.COMPLEX_UNIT_SP, dateSp)
            views.setTextViewTextSize(R.id.tv_lunar_date, TypedValue.COMPLEX_UNIT_SP, (dateSp - 1.5f).coerceAtLeast(8f))
            views.setTextColor(R.id.tv_lunar_date, secondaryColor)

            // 3. Thông số hệ thống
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
            val statsSp = WidgetPrefs.getStatsSize(context).toFloat()
            views.setTextViewTextSize(R.id.tv_device_model, TypedValue.COMPLEX_UNIT_SP, (statsSp + 0.5f).coerceAtLeast(8f))
            for (lblId in intArrayOf(R.id.lbl_battery, R.id.lbl_temp, R.id.lbl_ram, R.id.lbl_storage)) {
                views.setTextViewTextSize(lblId, TypedValue.COMPLEX_UNIT_SP, (statsSp - 1.5f).coerceAtLeast(6.5f))
            }
            for (valId in intArrayOf(R.id.tv_battery_pct, R.id.tv_temp_val, R.id.tv_ram_pct, R.id.tv_storage_pct)) {
                views.setTextViewTextSize(valId, TypedValue.COMPLEX_UNIT_SP, statsSp)
            }
            for (subId in intArrayOf(R.id.tv_battery_state, R.id.tv_temp_label, R.id.tv_ram_detail, R.id.tv_storage_free)) {
                views.setTextColor(subId, mutedColor)
                views.setTextViewTextSize(subId, TypedValue.COMPLEX_UNIT_SP, (statsSp - 2.3f).coerceAtLeast(6f))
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

            // 4. Dự báo thời tiết
            val weather = WeatherHelper.getCached(context)
            views.setInt(
                R.id.box_weather,
                "setBackgroundResource",
                if (isLight) R.drawable.bg_weather_bar_light else R.drawable.bg_weather_bar
            )
            val weatherSp = WidgetPrefs.getWeatherSize(context).toFloat()
            views.setTextViewTextSize(R.id.tv_weather_temp, TypedValue.COMPLEX_UNIT_SP, weatherSp)
            views.setTextViewTextSize(R.id.tv_weather_desc, TypedValue.COMPLEX_UNIT_SP, (weatherSp - 2.8f).coerceAtLeast(7.5f))
            views.setTextViewTextSize(R.id.tv_weather_forecast, TypedValue.COMPLEX_UNIT_SP, (weatherSp - 3.8f).coerceAtLeast(7f))
            views.setTextColor(R.id.tv_weather_temp, primaryColor)
            views.setTextColor(R.id.tv_weather_desc, primaryColor)
            views.setTextColor(R.id.tv_weather_forecast, secondaryColor)

            if (weather != null) {
                views.setImageViewResource(
                    R.id.iv_weather_icon,
                    WeatherHelper.iconResForCode(weather.weatherCode, weather.isDay)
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
                views.setImageViewResource(R.id.iv_weather_icon, R.drawable.ic_wx_partly_day)
                views.setTextViewText(R.id.tv_weather_temp, "--°C")
                views.setTextViewText(
                    R.id.tv_weather_desc,
                    "${WidgetPrefs.getWeatherCity(context)} • Chạm xem thời tiết"
                )
                views.setTextViewText(
                    R.id.tv_weather_forecast,
                    "Bấm nút làm mới ↻ để tải dự báo"
                )
            }

            // 5. Tab tuần
            val showWeekTab = WidgetPrefs.isShowWeekTab(context)
            views.setViewVisibility(R.id.box_week_tab, if (showWeekTab) View.VISIBLE else View.GONE)

            if (showWeekTab) {
                val weekSp = WidgetPrefs.getWeekSize(context).toFloat()
                for (i in 0 until 7) {
                    views.setTextViewTextSize(DAY_DOW_IDS[i], TypedValue.COMPLEX_UNIT_SP, (weekSp - 4.5f).coerceAtLeast(7.5f))
                    views.setTextViewTextSize(DAY_SOLAR_IDS[i], TypedValue.COMPLEX_UNIT_SP, weekSp)
                    views.setTextViewTextSize(DAY_LUNAR_IDS[i], TypedValue.COMPLEX_UNIT_SP, (weekSp - 5f).coerceAtLeast(7.5f))
                }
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

            // 6. Bấm vào mục nào nhảy sang đúng App đó!
            // Đồng hồ -> App Đồng hồ
            views.setOnClickPendingIntent(R.id.box_clock, createOpenClockPendingIntent(context, 401))
            // Ngày dương/âm & Lịch tuần -> App Lịch (hoặc App Thời tiết nếu đang ở chế độ 7 ngày thời tiết)
            val calendarPending = createOpenCalendarPendingIntent(context, 402)
            val weatherPending = createOpenWeatherPendingIntent(context, 403)
            views.setOnClickPendingIntent(R.id.box_date, calendarPending)
            views.setOnClickPendingIntent(R.id.box_weather, weatherPending)
            views.setOnClickPendingIntent(
                R.id.box_week_tab,
                if (WidgetPrefs.isWeekCalendarMode(context)) calendarPending else weatherPending
            )
            // Pin & Nhiệt độ -> Cài đặt Pin
            val batteryPending = createOpenBatteryPendingIntent(context, 404)
            views.setOnClickPendingIntent(R.id.card_battery, batteryPending)
            views.setOnClickPendingIntent(R.id.card_temp, batteryPending)
            // RAM -> Trình quản lý hệ thống / Ứng dụng
            views.setOnClickPendingIntent(R.id.card_ram, createOpenRamPendingIntent(context, 405))
            // Ổ cứng -> Cài đặt Bộ nhớ
            views.setOnClickPendingIntent(R.id.card_storage, createOpenStoragePendingIntent(context, 406))
            // Tên máy -> Giới thiệu điện thoại
            views.setOnClickPendingIntent(R.id.tv_device_model, createOpenAboutPhonePendingIntent(context, 407))
            // Bánh răng ⚙ -> Mở app chỉnh Widget Pro 4x4
            views.setOnClickPendingIntent(R.id.btn_settings, createOpenMainPendingIntent(context, 300))

            // Các nút điều khiển & Mess/Zalo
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

            // 7. Ngăn xếp thông báo + Đếm đồng bộ 100% cùng 1 snapshot (không bao giờ lệch hay đứng số!)
            val hasPermission = ChatNotificationService.isPermissionGranted(context)
            val allMessages = MessageStore.getAll(context)
            val messCount = allMessages.count { it.appTag == "MESS" }
            val zaloCount = allMessages.count { it.appTag == "ZALO" }
            val displayItems = MessageStore.getDisplayItemsFrom(context, allMessages)
            val isStacked = WidgetPrefs.isStackBySender(context)

            val pillsSp = WidgetPrefs.getPillsSize(context).toFloat()
            views.setTextViewTextSize(R.id.btn_expand_toggle, TypedValue.COMPLEX_UNIT_SP, pillsSp)
            views.setTextViewTextSize(R.id.badge_mess_count, TypedValue.COMPLEX_UNIT_SP, pillsSp)
            views.setTextViewTextSize(R.id.badge_zalo_count, TypedValue.COMPLEX_UNIT_SP, pillsSp)
            views.setTextViewTextSize(R.id.badge_third_app, TypedValue.COMPLEX_UNIT_SP, pillsSp)
            views.setTextViewTextSize(R.id.btn_clear_msgs, TypedValue.COMPLEX_UNIT_SP, pillsSp)

            val mCnt = allMessages.count { MessageStore.isMessPackage(it.packageName) }
            val zCnt = allMessages.count { MessageStore.isZaloPackage(it.packageName) }
            val otherMsgs = allMessages.filter { MessageStore.isOtherApp(it.packageName) }
            val otherCnt = otherMsgs.size

            views.setViewVisibility(R.id.badge_mess_count, View.VISIBLE)
            views.setTextViewText(R.id.badge_mess_count, "Mess $mCnt")
            views.setOnClickPendingIntent(
                R.id.badge_mess_count,
                createOpenAppPendingIntent(context, ChatNotificationService.PKG_MESSENGER, 201)
            )

            views.setViewVisibility(R.id.badge_zalo_count, View.VISIBLE)
            views.setTextViewText(R.id.badge_zalo_count, "Zalo $zCnt")
            views.setOnClickPendingIntent(
                R.id.badge_zalo_count,
                createOpenAppPendingIntent(context, ChatNotificationService.PKG_ZALO, 202)
            )

            val targetOtherPkg = otherMsgs.firstOrNull()?.packageName ?: findMessagingPackage(context)
            views.setViewVisibility(R.id.badge_third_app, View.VISIBLE)
            views.setTextViewText(R.id.badge_third_app, "Tin $otherCnt")
            views.setOnClickPendingIntent(
                R.id.badge_third_app,
                createOpenAppPendingIntent(context, targetOtherPkg, 203)
            )

            views.setTextColor(R.id.tv_msg_header, secondaryColor)
            if (pillsSp >= 12.5f) {
                views.setViewVisibility(R.id.tv_msg_header, View.GONE)
            } else {
                views.setViewVisibility(R.id.tv_msg_header, View.VISIBLE)
                val headerText = if (isStacked) "NGĂN" else "TIN"
                views.setTextViewText(R.id.tv_msg_header, headerText)
            }
            views.setTextViewText(
                R.id.btn_expand_toggle,
                if (isStacked) "Bung tất cả" else "Xếp ngăn"
            )

                        // Android 12+ (API 31+): gắn trực tiếp RemoteCollectionItems vào cùng 1 RemoteViews -> cập nhật tức thì!
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val builder = RemoteViews.RemoteCollectionItems.Builder()
                displayItems.forEachIndexed { idx, item ->
                    builder.addItem(idx.toLong(), MessageItemViewBuilder.build(context, item))
                }
                builder.setHasStableIds(false)
                builder.setViewTypeCount(1)
                views.setRemoteAdapter(R.id.lv_messages, builder.build())
            } else {
                val serviceIntent = Intent(context, MessageListWidgetService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                @Suppress("DEPRECATION")
                views.setRemoteAdapter(R.id.lv_messages, serviceIntent)
            }
            views.setEmptyView(R.id.lv_messages, R.id.tv_empty_state)

            val previewIntent = Intent(context, MessagePreviewActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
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

        private fun findLaunchIntentFromPackages(context: Context, packages: Array<String>): Intent? {
            val pm = context.packageManager
            for (pkg in packages) {
                val launch = pm.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    return launch
                }
            }
            return null
        }

        private fun wrapActivityIntent(context: Context, intent: Intent, requestCode: Int): PendingIntent {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createOpenClockPendingIntent(context: Context, requestCode: Int): PendingIntent {
            val intent = findLaunchIntentFromPackages(context, CLOCK_PACKAGES)
                ?: Intent(AlarmClock.ACTION_SHOW_ALARMS)
            return wrapActivityIntent(context, intent, requestCode)
        }

        private fun createOpenCalendarPendingIntent(context: Context, requestCode: Int): PendingIntent {
            val intent = findLaunchIntentFromPackages(context, CALENDAR_PACKAGES)
                ?: Intent(Intent.ACTION_VIEW).apply {
                    data = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
                }
            return wrapActivityIntent(context, intent, requestCode)
        }

        private fun createOpenWeatherPendingIntent(context: Context, requestCode: Int): PendingIntent {
            val intent = findLaunchIntentFromPackages(context, WEATHER_PACKAGES)
                ?: Intent(context, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_OPEN_TAB, 1)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
            return wrapActivityIntent(context, intent, requestCode)
        }

        private fun createOpenBatteryPendingIntent(context: Context, requestCode: Int): PendingIntent {
            val pm = context.packageManager
            val candidates = listOf(
                Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
                Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            val chosen = candidates.firstOrNull { it.resolveActivity(pm) != null }
                ?: Intent(Settings.ACTION_SETTINGS)
            return wrapActivityIntent(context, chosen, requestCode)
        }

        private fun createOpenRamPendingIntent(context: Context, requestCode: Int): PendingIntent {
            val intent = findLaunchIntentFromPackages(context, SYSTEM_MANAGER_PACKAGES)
                ?: Intent(Settings.ACTION_APPLICATION_SETTINGS)
            return wrapActivityIntent(context, intent, requestCode)
        }

        private fun createOpenStoragePendingIntent(context: Context, requestCode: Int): PendingIntent {
            val pm = context.packageManager
            val candidates = listOf(
                Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
                Intent(Settings.ACTION_MEMORY_CARD_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
            val chosen = candidates.firstOrNull { it.resolveActivity(pm) != null }
                ?: Intent(Settings.ACTION_SETTINGS)
            return wrapActivityIntent(context, chosen, requestCode)
        }

        private fun createOpenAboutPhonePendingIntent(context: Context, requestCode: Int): PendingIntent {
            val intent = Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
            return wrapActivityIntent(context, intent, requestCode)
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

        fun findMessagingPackage(context: Context): String {
            val pm = context.packageManager
            val candidates = listOf(
                "com.hihonor.mms",
                "com.android.mms",
                "com.google.android.apps.messaging"
            )
            for (pkg in candidates) {
                if (pm.getLaunchIntentForPackage(pkg) != null) return pkg
            }
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
            val ri = pm.resolveActivity(intent, 0)
            return ri?.activityInfo?.packageName ?: "com.android.mms"
        }

        fun launchChatPackage(context: Context, packageName: String, notifKey: String = ""): Boolean {
            if (notifKey.isNotEmpty()) {
                val pi = MessageStore.getContentIntent(notifKey)
                if (pi != null) {
                    try {
                        pi.send()
                        return true
                    } catch (_: Exception) {
                    }
                }
            }
            val candidates = LinkedHashSet<String>()
            if (packageName.isNotEmpty()) candidates.add(packageName)
            when (packageName) {
                ChatNotificationService.PKG_MESSENGER -> candidates.add(ChatNotificationService.PKG_MESSENGER_LITE)
                ChatNotificationService.PKG_MESSENGER_LITE -> candidates.add(ChatNotificationService.PKG_MESSENGER)
                "com.hihonor.mms", "com.android.mms", "com.google.android.apps.messaging" -> {
                    candidates.add("com.hihonor.mms")
                    candidates.add("com.android.mms")
                    candidates.add("com.google.android.apps.messaging")
                }
            }
            val pm = context.packageManager
            for (pkg in candidates) {
                try {
                    val launch = pm.getLaunchIntentForPackage(pkg)
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        context.startActivity(launch)
                        return true
                    }
                } catch (_: Exception) {
                }
                try {
                    val mainCat = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                        setPackage(pkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val riList = @Suppress("DEPRECATION") pm.queryIntentActivities(mainCat, 0)
                    val first = riList.firstOrNull()?.activityInfo
                    if (first != null) {
                        val compIntent = Intent(Intent.ACTION_MAIN).apply {
                            component = android.content.ComponentName(first.packageName, first.name)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(compIntent)
                        return true
                    }
                } catch (_: Exception) {
                }
            }
            try {
                val smsIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_APP_MESSAGING)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(smsIntent)
                return true
            } catch (_: Exception) {
            }
            return false
        }

        private fun createOpenAppPendingIntent(
            context: Context,
            packageName: String,
            requestCode: Int
        ): PendingIntent {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: Intent(context, MainActivity::class.java)
            return wrapActivityIntent(context, launchIntent, requestCode)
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
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION")
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.lv_messages)
        }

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
                ChatNotificationService.syncActiveNotificationsIfConnected()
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
