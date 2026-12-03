package com.glasswidget.app

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale

data class WeatherData(
    val cityName: String,
    val currentTemp: Int,
    val weatherCode: Int,
    val conditionText: String,
    val todayMin: Int,
    val todayMax: Int,
    val rainChance: Int,
    val nextDaysSummary: String,
    val updatedAt: Long
)

data class CitySearchResult(
    val name: String,
    val lat: Double,
    val lon: Double
)

object WeatherHelper {
    private const val PREFS_NAME = "glass_widget_weather_cache"
    private const val KEY_JSON = "weather_json"
    private const val CACHE_TTL_MS = 25 * 60 * 1000L // 25 phút

    fun getCached(context: Context): WeatherData? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null) ?: return null
        return try {
            val o = JSONObject(raw)
            WeatherData(
                cityName = o.optString("cityName", WidgetPrefs.getWeatherCity(context)),
                currentTemp = o.optInt("currentTemp", 0),
                weatherCode = o.optInt("weatherCode", 0),
                conditionText = o.optString("conditionText", "Ít mây"),
                todayMin = o.optInt("todayMin", 0),
                todayMax = o.optInt("todayMax", 0),
                rainChance = o.optInt("rainChance", 0),
                nextDaysSummary = o.optString("nextDaysSummary", ""),
                updatedAt = o.optLong("updatedAt", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun isCacheStale(context: Context): Boolean {
        val cached = getCached(context) ?: return true
        return (System.currentTimeMillis() - cached.updatedAt) > CACHE_TTL_MS
    }

    fun fetchAndSaveSync(context: Context): WeatherData? {
        val city = WidgetPrefs.getWeatherCity(context)
        val lat = WidgetPrefs.getWeatherLat(context)
        val lon = WidgetPrefs.getWeatherLon(context)

        val urlStr = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                "&current=temperature_2m,weather_code" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                "&timezone=auto&forecast_days=3",
            lat, lon
        )

        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
            }
            if (conn.responseCode != 200) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val root = JSONObject(body)
            val current = root.getJSONObject("current")
            val currentTemp = Math.round(current.optDouble("temperature_2m", 28.0)).toInt()
            val weatherCode = current.optInt("weather_code", 1)

            val daily = root.getJSONObject("daily")
            val maxArr = daily.getJSONArray("temperature_2m_max")
            val minArr = daily.getJSONArray("temperature_2m_min")
            val rainArr = daily.getJSONArray("precipitation_probability_max")

            val todayMax = Math.round(maxArr.optDouble(0, currentTemp.toDouble())).toInt()
            val todayMin = Math.round(minArr.optDouble(0, currentTemp.toDouble())).toInt()
            val todayRain = rainArr.optInt(0, 0)

            val cal = Calendar.getInstance()
            val parts = mutableListOf<String>()
            for (idx in 1..2) {
                if (idx < maxArr.length()) {
                    cal.add(Calendar.DAY_OF_MONTH, 1)
                    val dow = shortDow(cal.get(Calendar.DAY_OF_WEEK))
                    val dMax = Math.round(maxArr.optDouble(idx, 0.0)).toInt()
                    val dRain = rainArr.optInt(idx, 0)
                    parts.add("$dow ${dMax}°(${dRain}%)")
                }
            }

            val data = WeatherData(
                cityName = city,
                currentTemp = currentTemp,
                weatherCode = weatherCode,
                conditionText = codeToVietnamese(weatherCode),
                todayMin = todayMin,
                todayMax = todayMax,
                rainChance = todayRain,
                nextDaysSummary = parts.joinToString(" • "),
                updatedAt = System.currentTimeMillis()
            )
            saveCache(context, data)
            data
        } catch (_: Exception) {
            null
        }
    }

    fun searchCitySync(query: String): CitySearchResult? {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val urlStr = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=vi&format=json"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
            }
            if (conn.responseCode != 200) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val root = JSONObject(body)
            val results = root.optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            val first = results.getJSONObject(0)
            val name = first.optString("name", trimmed)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            CitySearchResult(name, lat, lon)
        } catch (_: Exception) {
            null
        }
    }

    fun iconResForCode(code: Int): Int = when (code) {
        0 -> R.drawable.ic_weather_sun
        1, 2 -> R.drawable.ic_weather_partly
        3, 45, 48 -> R.drawable.ic_weather_cloud
        in 51..67, in 80..82 -> R.drawable.ic_weather_rain
        in 95..99 -> R.drawable.ic_weather_storm
        else -> R.drawable.ic_weather_partly
    }

    fun codeToVietnamese(code: Int): String = when (code) {
        0 -> "Trời quang"
        1 -> "Nắng nhẹ"
        2 -> "Ít mây"
        3 -> "Nhiều mây"
        45, 48 -> "Sương mù"
        51, 53, 55 -> "Mưa phùn"
        61, 63 -> "Mưa nhẹ"
        65 -> "Mưa to"
        80, 81, 82 -> "Mưa rào"
        95, 96, 99 -> "Mưa dông"
        else -> "Có mây"
    }

    private fun shortDow(dow: Int): String = when (dow) {
        Calendar.MONDAY -> "T2"
        Calendar.TUESDAY -> "T3"
        Calendar.WEDNESDAY -> "T4"
        Calendar.THURSDAY -> "T5"
        Calendar.FRIDAY -> "T6"
        Calendar.SATURDAY -> "T7"
        else -> "CN"
    }

    private fun saveCache(context: Context, data: WeatherData) {
        val o = JSONObject().apply {
            put("cityName", data.cityName)
            put("currentTemp", data.currentTemp)
            put("weatherCode", data.weatherCode)
            put("conditionText", data.conditionText)
            put("todayMin", data.todayMin)
            put("todayMax", data.todayMax)
            put("rainChance", data.rainChance)
            put("nextDaysSummary", data.nextDaysSummary)
            put("updatedAt", data.updatedAt)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, o.toString())
            .apply()
    }
}
