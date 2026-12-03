package com.glasswidget.app

import android.content.Context

object WidgetPrefs {
    private const val PREFS_NAME = "glass_widget_settings"

    private const val KEY_OPACITY_LEVEL = "opacity_level"      // 0..4 (default 2)
    private const val KEY_STACK_BY_SENDER = "stack_by_sender"  // true = ngăn xếp gộp theo người
    private const val KEY_CUSTOM_DEVICE_NAME = "custom_device_name"

    private const val KEY_WEATHER_CITY = "weather_city"
    private const val KEY_WEATHER_LAT = "weather_lat"
    private const val KEY_WEATHER_LON = "weather_lon"

    // Mặc định TP. Hồ Chí Minh
    private const val DEFAULT_CITY = "TP. Hồ Chí Minh"
    private const val DEFAULT_LAT = 10.8231f
    private const val DEFAULT_LON = 106.6297f

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOpacityLevel(context: Context): Int =
        prefs(context).getInt(KEY_OPACITY_LEVEL, 2).coerceIn(0, 4)

    fun setOpacityLevel(context: Context, level: Int) {
        prefs(context).edit().putInt(KEY_OPACITY_LEVEL, level.coerceIn(0, 4)).apply()
    }

    fun getGlassDrawableRes(context: Context): Int = when (getOpacityLevel(context)) {
        0 -> R.drawable.bg_widget_glass_0
        1 -> R.drawable.bg_widget_glass_1
        2 -> R.drawable.bg_widget_glass_2
        3 -> R.drawable.bg_widget_glass_3
        else -> R.drawable.bg_widget_glass_4
    }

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
}
