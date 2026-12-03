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

    private const val KEY_WEATHER_CITY = "weather_city"
    private const val KEY_WEATHER_LAT = "weather_lat"
    private const val KEY_WEATHER_LON = "weather_lon"
    private const val KEY_REFRESH_MINUTES = "refresh_minutes"
    private const val KEY_LAST_APK_URL = "last_apk_url"

    private const val DEFAULT_CITY = "TP. Hồ Chí Minh"
    private const val DEFAULT_LAT = 10.8231f
    private const val DEFAULT_LON = 106.6297f

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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

    fun getWidgetBackgroundRes(context: Context): Int = when (getThemeStyle(context)) {
        0 -> R.drawable.bg_theme_light
        1 -> R.drawable.bg_theme_dark
        else -> when (getOpacityLevel(context)) {
            0 -> R.drawable.bg_widget_glass_0
            1 -> R.drawable.bg_widget_glass_1
            2 -> R.drawable.bg_widget_glass_2
            3 -> R.drawable.bg_widget_glass_3
            else -> R.drawable.bg_widget_glass_4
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

    fun getLastApkUrl(context: Context): String =
        prefs(context).getString(KEY_LAST_APK_URL, "")?.trim().orEmpty()

    fun setLastApkUrl(context: Context, url: String) {
        prefs(context).edit().putString(KEY_LAST_APK_URL, url.trim()).apply()
    }
}
