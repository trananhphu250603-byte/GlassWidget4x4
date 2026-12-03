package com.glasswidget.app

import android.content.Context

object WidgetPrefs {
    private const val PREFS_NAME = "glass_widget_settings_v4"

    private const val KEY_THEME_STYLE = "theme_style"
    private const val KEY_OPACITY_LEVEL = "opacity_level"
    private const val KEY_LAYOUT_STYLE = "layout_style"

    private const val KEY_SHOW_SECONDS = "show_seconds"
    private const val KEY_USE_24H = "use_24h"
    private const val KEY_SHOW_WEEK_TAB = "show_week_tab"
    private const val KEY_WEEK_CALENDAR_MODE = "week_calendar_mode"
    private const val KEY_SHOW_SOLAR = "show_solar"
    private const val KEY_SHOW_LUNAR = "show_lunar"

    private const val KEY_STACK_BY_SENDER = "stack_by_sender"
    private const val KEY_CUSTOM_DEVICE_NAME = "custom_device_name"
    private const val KEY_ENABLED_APPS = "v10_enabled_chat_apps"

    private const val KEY_WEATHER_CITY = "weather_city"
    private const val KEY_WEATHER_LAT = "weather_lat"
    private const val KEY_WEATHER_LON = "weather_lon"
    private const val KEY_REFRESH_MINUTES = "refresh_minutes"
    private const val KEY_USE_GPS_AUTO = "use_gps_auto"

    private const val KEY_SIZE_CLOCK = "v7_size_clock"
    private const val KEY_SIZE_DATE = "v7_size_date"
    private const val KEY_SIZE_STATS = "v7_size_stats"
    private const val KEY_SIZE_WEATHER = "v7_size_weather"
    private const val KEY_SIZE_WEEK = "v7_size_week"
    private const val KEY_SIZE_PILLS = "v7_size_pills"
    private const val KEY_SIZE_MSG = "v7_size_msg"
    private const val KEY_CORNER_LEVEL = "v7_corner_level"

    const val MIN_CLOCK = 24
    const val MAX_CLOCK = 52
    const val DEFAULT_CLOCK = 40

    const val MIN_DATE = 9
    const val MAX_DATE = 17
    const val DEFAULT_DATE = 13

    const val MIN_STATS = 7
    const val MAX_STATS = 13
    const val DEFAULT_STATS = 9

    const val MIN_WEATHER = 9
    const val MAX_WEATHER = 16
    const val DEFAULT_WEATHER = 12

    const val MIN_WEEK = 10
    const val MAX_WEEK = 19
    const val DEFAULT_WEEK = 14

    const val MIN_PILLS = 9
    const val MAX_PILLS = 15
    const val DEFAULT_PILLS = 12

    const val MIN_MSG = 8
    const val MAX_MSG = 15
    const val DEFAULT_MSG = 10

    const val DEFAULT_CORNER_LEVEL = 1

    private val DEFAULT_ENABLED_APPS = linkedSetOf(
        "com.facebook.orca",
        "com.facebook.mlite",
        "com.zing.zalo"
    )

    private const val DEFAULT_CITY = "TP. Hồ Chí Minh"
    private const val DEFAULT_LAT = 10.8231f
    private const val DEFAULT_LON = 106.6297f

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getEnabledPackages(context: Context): LinkedHashSet<String> {
        val raw = prefs(context).getString(KEY_ENABLED_APPS, null)
        if (raw == null) {
            return LinkedHashSet(DEFAULT_ENABLED_APPS)
        }
        if (raw.isBlank()) {
            return LinkedHashSet()
        }
        val set = LinkedHashSet<String>()
        for (part in raw.split(",")) {
            val trimmed = part.trim()
            if (trimmed.isNotEmpty()) {
                set.add(trimmed)
            }
        }
        return set
    }

    fun setEnabledPackages(context: Context, packages: Collection<String>) {
        val cleaned = packages.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs(context).edit()
            .putString(KEY_ENABLED_APPS, cleaned.joinToString(","))
            .apply()
    }

    fun isAppEnabled(context: Context, packageName: String): Boolean {
        if (packageName.isEmpty()) return false
        return packageName in getEnabledPackages(context)
    }

    fun setAppEnabled(context: Context, packageName: String, enabled: Boolean) {
        if (packageName.isEmpty()) return
        val current = getEnabledPackages(context)
        if (enabled) {
            current.add(packageName)
        } else {
            current.remove(packageName)
        }
        setEnabledPackages(context, current)
    }

    fun getThemeStyle(context: Context): Int =
        prefs(context).getInt(KEY_THEME_STYLE, 2).coerceIn(0, 2)

    fun setThemeStyle(context: Context, style: Int) {
        prefs(context).edit().putInt(KEY_THEME_STYLE, style.coerceIn(0, 2)).apply()
    }

    fun isLightTheme(context: Context): Boolean = getThemeStyle(context) == 0

    fun getOpacityLevel(context: Context): Int =
        prefs(context).getInt(KEY_OPACITY_LEVEL, 2).coerceIn(0, 4)

    fun setOpacityLevel(context: Context, level: Int) {
        prefs(context).edit().putInt(KEY_OPACITY_LEVEL, level.coerceIn(0, 4)).apply()
    }

    fun getCornerLevel(context: Context): Int =
        prefs(context).getInt(KEY_CORNER_LEVEL, DEFAULT_CORNER_LEVEL).coerceIn(0, 2)

    fun setCornerLevel(context: Context, level: Int) {
        prefs(context).edit().putInt(KEY_CORNER_LEVEL, level.coerceIn(0, 2)).apply()
    }

    fun getWidgetBackgroundRes(context: Context): Int {
        val corner = getCornerLevel(context)
        return when (getThemeStyle(context)) {
            0 -> when (corner) {
                0 -> R.drawable.bg_theme_light_r0
                2 -> R.drawable.bg_theme_light_r2
                else -> R.drawable.bg_theme_light
            }
            1 -> when (corner) {
                0 -> R.drawable.bg_theme_dark_r0
                2 -> R.drawable.bg_theme_dark_r2
                else -> R.drawable.bg_theme_dark
            }
            else -> {
                val op = getOpacityLevel(context)
                when (corner) {
                    0 -> when (op) {
                        0 -> R.drawable.bg_widget_glass_0_r0
                        1 -> R.drawable.bg_widget_glass_1_r0
                        2 -> R.drawable.bg_widget_glass_2_r0
                        3 -> R.drawable.bg_widget_glass_3_r0
                        else -> R.drawable.bg_widget_glass_4_r0
                    }
                    2 -> when (op) {
                        0 -> R.drawable.bg_widget_glass_0_r2
                        1 -> R.drawable.bg_widget_glass_1_r2
                        2 -> R.drawable.bg_widget_glass_2_r2
                        3 -> R.drawable.bg_widget_glass_3_r2
                        else -> R.drawable.bg_widget_glass_4_r2
                    }
                    else -> when (op) {
                        0 -> R.drawable.bg_widget_glass_0
                        1 -> R.drawable.bg_widget_glass_1
                        2 -> R.drawable.bg_widget_glass_2
                        3 -> R.drawable.bg_widget_glass_3
                        else -> R.drawable.bg_widget_glass_4
                    }
                }
            }
        }
    }

    fun getLayoutStyle(context: Context): Int =
        prefs(context).getInt(KEY_LAYOUT_STYLE, 0).coerceIn(0, 1)

    fun setLayoutStyle(context: Context, style: Int) {
        prefs(context).edit().putInt(KEY_LAYOUT_STYLE, style.coerceIn(0, 1)).apply()
    }

    fun isShowSeconds(context: Context): Boolean = prefs(context).getBoolean(KEY_SHOW_SECONDS, true)
    fun setShowSeconds(context: Context, v: Boolean) = prefs(context).edit().putBoolean(KEY_SHOW_SECONDS, v).apply()

    fun isUse24Hour(context: Context): Boolean = prefs(context).getBoolean(KEY_USE_24H, true)
    fun setUse24Hour(context: Context, v: Boolean) = prefs(context).edit().putBoolean(KEY_USE_24H, v).apply()

    fun isShowWeekTab(context: Context): Boolean = prefs(context).getBoolean(KEY_SHOW_WEEK_TAB, true)
    fun setShowWeekTab(context: Context, v: Boolean) = prefs(context).edit().putBoolean(KEY_SHOW_WEEK_TAB, v).apply()

    fun isWeekCalendarMode(context: Context): Boolean = prefs(context).getBoolean(KEY_WEEK_CALENDAR_MODE, true)
    fun setWeekCalendarMode(context: Context, v: Boolean) = prefs(context).edit().putBoolean(KEY_WEEK_CALENDAR_MODE, v).apply()

    fun isShowSolar(context: Context): Boolean = prefs(context).getBoolean(KEY_SHOW_SOLAR, true)
    fun setShowSolar(context: Context, v: Boolean) = prefs(context).edit().putBoolean(KEY_SHOW_SOLAR, v).apply()

    fun isShowLunar(context: Context): Boolean = prefs(context).getBoolean(KEY_SHOW_LUNAR, true)
    fun setShowLunar(context: Context, v: Boolean) = prefs(context).edit().putBoolean(KEY_SHOW_LUNAR, v).apply()

    fun isStackBySender(context: Context): Boolean =
        prefs(context).getBoolean(KEY_STACK_BY_SENDER, true)

    fun setStackBySender(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_STACK_BY_SENDER, enabled).apply()
    }

    fun getCustomDeviceName(context: Context): String =
        prefs(context).getString(KEY_CUSTOM_DEVICE_NAME, "")?.trim().orEmpty()

    fun setCustomDeviceName(context: Context, name: String) {
        prefs(context).edit().putString(KEY_CUSTOM_DEVICE_NAME, name.trim()).apply()
    }

    fun getWeatherCity(context: Context): String =
        prefs(context).getString(KEY_WEATHER_CITY, DEFAULT_CITY) ?: DEFAULT_CITY

    fun getWeatherLat(context: Context): Double =
        prefs(context).getFloat(KEY_WEATHER_LAT, DEFAULT_LAT).toDouble()

    fun getWeatherLon(context: Context): Double =
        prefs(context).getFloat(KEY_WEATHER_LON, DEFAULT_LON).toDouble()

    fun setWeatherLocation(context: Context, city: String, lat: Double, lon: Double) {
        prefs(context).edit()
            .putString(KEY_WEATHER_CITY, city)
            .putFloat(KEY_WEATHER_LAT, lat.toFloat())
            .putFloat(KEY_WEATHER_LON, lon.toFloat())
            .apply()
    }

    fun getRefreshMinutes(context: Context): Int =
        prefs(context).getInt(KEY_REFRESH_MINUTES, 30).coerceIn(5, 1440)

    fun setRefreshMinutes(context: Context, mins: Int) {
        prefs(context).edit().putInt(KEY_REFRESH_MINUTES, mins.coerceIn(5, 1440)).apply()
    }

    fun isUseGpsAuto(context: Context): Boolean =
        prefs(context).getBoolean(KEY_USE_GPS_AUTO, false)

    fun setUseGpsAuto(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_USE_GPS_AUTO, enabled).apply()
    }

    fun getClockSize(context: Context): Int =
        prefs(context).getInt(KEY_SIZE_CLOCK, DEFAULT_CLOCK).coerceIn(MIN_CLOCK, MAX_CLOCK)

    fun setClockSize(context: Context, sp: Int) {
        prefs(context).edit().putInt(KEY_SIZE_CLOCK, sp.coerceIn(MIN_CLOCK, MAX_CLOCK)).apply()
    }

    fun getDateSize(context: Context): Int =
        prefs(context).getInt(KEY_SIZE_DATE, DEFAULT_DATE).coerceIn(MIN_DATE, MAX_DATE)

    fun setDateSize(context: Context, sp: Int) {
        prefs(context).edit().putInt(KEY_SIZE_DATE, sp.coerceIn(MIN_DATE, MAX_DATE)).apply()
    }

    fun getStatsSize(context: Context): Int =
        prefs(context).getInt(KEY_SIZE_STATS, DEFAULT_STATS).coerceIn(MIN_STATS, MAX_STATS)

    fun setStatsSize(context: Context, sp: Int) {
        prefs(context).edit().putInt(KEY_SIZE_STATS, sp.coerceIn(MIN_STATS, MAX_STATS)).apply()
    }

    fun getWeatherSize(context: Context): Int =
        prefs(context).getInt(KEY_SIZE_WEATHER, DEFAULT_WEATHER).coerceIn(MIN_WEATHER, MAX_WEATHER)

    fun setWeatherSize(context: Context, sp: Int) {
        prefs(context).edit().putInt(KEY_SIZE_WEATHER, sp.coerceIn(MIN_WEATHER, MAX_WEATHER)).apply()
    }

    fun getWeekSize(context: Context): Int =
        prefs(context).getInt(KEY_SIZE_WEEK, DEFAULT_WEEK).coerceIn(MIN_WEEK, MAX_WEEK)

    fun setWeekSize(context: Context, sp: Int) {
        prefs(context).edit().putInt(KEY_SIZE_WEEK, sp.coerceIn(MIN_WEEK, MAX_WEEK)).apply()
    }

    fun getPillsSize(context: Context): Int =
        prefs(context).getInt(KEY_SIZE_PILLS, DEFAULT_PILLS).coerceIn(MIN_PILLS, MAX_PILLS)

    fun setPillsSize(context: Context, sp: Int) {
        prefs(context).edit().putInt(KEY_SIZE_PILLS, sp.coerceIn(MIN_PILLS, MAX_PILLS)).apply()
    }

    fun getMsgTextSize(context: Context): Int =
        prefs(context).getInt(KEY_SIZE_MSG, DEFAULT_MSG).coerceIn(MIN_MSG, MAX_MSG)

    fun setMsgTextSize(context: Context, sp: Int) {
        prefs(context).edit().putInt(KEY_SIZE_MSG, sp.coerceIn(MIN_MSG, MAX_MSG)).apply()
    }

    fun resetSizesToDefault(context: Context) {
        prefs(context).edit()
            .putInt(KEY_SIZE_CLOCK, DEFAULT_CLOCK)
            .putInt(KEY_SIZE_DATE, DEFAULT_DATE)
            .putInt(KEY_SIZE_STATS, DEFAULT_STATS)
            .putInt(KEY_SIZE_WEATHER, DEFAULT_WEATHER)
            .putInt(KEY_SIZE_WEEK, DEFAULT_WEEK)
            .putInt(KEY_SIZE_PILLS, DEFAULT_PILLS)
            .putInt(KEY_SIZE_MSG, DEFAULT_MSG)
            .putInt(KEY_CORNER_LEVEL, DEFAULT_CORNER_LEVEL)
            .apply()
    }
}
