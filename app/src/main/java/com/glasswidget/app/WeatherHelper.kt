package com.glasswidget.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale

data class DailyForecast(
    val dowLabel: String,
    val maxTemp: Int,
    val minTemp: Int,
    val rainPct: Int
)

data class WeatherData(
    val cityName: String,
    val currentTemp: Int,
    val weatherCode: Int,
    val conditionText: String,
    val todayMin: Int,
    val todayMax: Int,
    val rainChance: Int,
    val nextDaysSummary: String,
    val daily7: List<DailyForecast>,
    val updatedAt: Long
)

data class CitySearchResult(
    val name: String,
    val lat: Double,
    val lon: Double
)

object WeatherHelper {
    private const val PREFS_NAME = "glass_widget_weather_cache_v4"
    private const val KEY_JSON = "weather_json"

    fun getCached(context: Context): WeatherData? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null) ?: return null
        return try {
            val o = JSONObject(raw)
            val dArr = o.optJSONArray("daily7") ?: JSONArray()
            val list7 = mutableListOf<DailyForecast>()
            for (i in 0 until dArr.length()) {
                val item = dArr.getJSONObject(i)
                list7.add(
                    DailyForecast(
                        dowLabel = item.optString("dow", "T2"),
                        maxTemp = item.optInt("max", 30),
                        minTemp = item.optInt("min", 24),
                        rainPct = item.optInt("rain", 0)
                    )
                )
            }
            WeatherData(
                cityName = o.optString("cityName", WidgetPrefs.getWeatherCity(context)),
                currentTemp = o.optInt("currentTemp", 0),
                weatherCode = o.optInt("weatherCode", 0),
                conditionText = o.optString("conditionText", "Ít mây"),
                todayMin = o.optInt("todayMin", 0),
                todayMax = o.optInt("todayMax", 0),
                rainChance = o.optInt("rainChance", 0),
                nextDaysSummary = o.optString("nextDaysSummary", ""),
                daily7 = list7,
                updatedAt = o.optLong("updatedAt", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun isCacheStale(context: Context): Boolean {
        val cached = getCached(context) ?: return true
        val ttlMs = WidgetPrefs.getRefreshMinutes(context) * 60_000L
        return (System.currentTimeMillis() - cached.updatedAt) > ttlMs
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
                "&timezone=auto&forecast_days=7",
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
            val list7 = mutableListOf<DailyForecast>()
            val parts = mutableListOf<String>()

            for (idx in 0 until minOf(7, maxArr.length())) {
                val dow = shortDow(cal.get(Calendar.DAY_OF_WEEK))
                val dMax = Math.round(maxArr.optDouble(idx, 0.0)).toInt()
                val dMin = Math.round(minArr.optDouble(idx, 0.0)).toInt()
                val dRain = rainArr.optInt(idx, 0)
                list7.add(DailyForecast(dow, dMax, dMin, dRain))
                if (idx in 1..2) {
                    parts.add("$dow ${dMax}°(${dRain}%)")
                }
                cal.add(Calendar.DAY_OF_MONTH, 1)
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
                daily7 = list7,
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
            CitySearchResult(
                name = first.optString("name", trimmed),
                lat = first.getDouble("latitude"),
                lon = first.getDouble("longitude")
            )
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
        val dArr = JSONArray()
        data.daily7.forEach { d ->
            dArr.put(JSONObject().apply {
                put("dow", d.dowLabel)
                put("max", d.maxTemp)
                put("min", d.minTemp)
                put("rain", d.rainPct)
            })
        }
        val o = JSONObject().apply {
            put("cityName", data.cityName)
            put("currentTemp", data.currentTemp)
            put("weatherCode", data.weatherCode)
            put("conditionText", data.conditionText)
            put("todayMin", data.todayMin)
            put("todayMax", data.todayMax)
            put("rainChance", data.rainChance)
            put("nextDaysSummary", data.nextDaysSummary)
            put("daily7", dArr)
            put("updatedAt", data.updatedAt)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, o.toString())
            .apply()
    }
}
