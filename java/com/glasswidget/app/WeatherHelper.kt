package com.glasswidget.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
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
    val isDay: Boolean,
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

    fun hasForegroundLocation(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasBackgroundLocation(context: Context): Boolean {
        if (!hasForegroundLocation(context)) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun getBestLastLocation(context: Context): Location? {
        if (!hasForegroundLocation(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (p in providers) {
            val loc = try {
                lm.getLastKnownLocation(p)
            } catch (_: Exception) {
                null
            }
            if (loc != null && (best == null || loc.time > best.time)) {
                best = loc
            }
        }
        return best
    }

    @Suppress("DEPRECATION")
    fun resolveVietnamesePlaceName(context: Context, lat: Double, lon: Double): String {
        return try {
            val geocoder = Geocoder(context, Locale("vi", "VN"))
            val results = geocoder.getFromLocation(lat, lon, 1)
            val addr = results?.firstOrNull()
            val district = addr?.subAdminArea?.trim().orEmpty()
            val city = addr?.locality?.trim().orEmpty()
            val province = addr?.adminArea?.trim().orEmpty()
            when {
                district.isNotEmpty() -> district
                city.isNotEmpty() -> city
                province.isNotEmpty() -> province
                else -> "Vị trí của bạn"
            }
        } catch (_: Exception) {
            "Vị trí của bạn"
        }
    }

    fun refreshGpsLocationIfPermitted(context: Context): Boolean {
        if (!WidgetPrefs.isUseGpsAuto(context) || !hasForegroundLocation(context)) return false
        val loc = getBestLastLocation(context) ?: return false
        val placeName = resolveVietnamesePlaceName(context, loc.latitude, loc.longitude)
        WidgetPrefs.setWeatherLocation(context, placeName, loc.latitude, loc.longitude)
        return true
    }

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
            val fallbackIsDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY) in 6..17
            WeatherData(
                cityName = o.optString("cityName", WidgetPrefs.getWeatherCity(context)),
                currentTemp = o.optInt("currentTemp", 0),
                weatherCode = o.optInt("weatherCode", 0),
                isDay = if (o.has("isDay")) o.optBoolean("isDay", fallbackIsDay) else fallbackIsDay,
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
        // Nếu bật tự động GPS + đã cấp quyền vị trí -> cập nhật tọa độ mới nhất trước khi gọi thời tiết
        refreshGpsLocationIfPermitted(context)

        val city = WidgetPrefs.getWeatherCity(context)
        val lat = WidgetPrefs.getWeatherLat(context)
        val lon = WidgetPrefs.getWeatherLon(context)

        val urlStr = String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                "&current=temperature_2m,weather_code,is_day" +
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
            val fallbackDay = if (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) in 6..17) 1 else 0
            val isDay = current.optInt("is_day", fallbackDay) == 1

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
                isDay = isDay,
                conditionText = codeToVietnamese(weatherCode, isDay),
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

    fun iconResForCode(code: Int, isDay: Boolean = true): Int = when (code) {
        0 -> if (isDay) R.drawable.ic_wx_clear_day else R.drawable.ic_wx_clear_night
        1 -> if (isDay) R.drawable.ic_wx_mostly_clear_day else R.drawable.ic_wx_mostly_clear_night
        2 -> if (isDay) R.drawable.ic_wx_partly_day else R.drawable.ic_wx_partly_night
        3 -> R.drawable.ic_wx_overcast
        45, 48 -> R.drawable.ic_wx_fog
        in 51..57 -> R.drawable.ic_wx_drizzle
        61, 80 -> if (isDay) R.drawable.ic_wx_rain_day else R.drawable.ic_wx_rain_heavy
        63, 65, 66, 67, 81, 82 -> R.drawable.ic_wx_rain_heavy
        in 95..99 -> R.drawable.ic_wx_storm
        else -> if (isDay) R.drawable.ic_wx_partly_day else R.drawable.ic_wx_partly_night
    }

    fun codeToVietnamese(code: Int, isDay: Boolean = true): String = when (code) {
        0 -> if (isDay) "Trời quang" else "Đêm quang"
        1 -> if (isDay) "Nắng nhẹ" else "Ít mây đêm"
        2 -> "Có mây"
        3 -> "Nhiều mây"
        45, 48 -> "Sương mù"
        51, 53, 55, 56, 57 -> "Mưa phùn"
        61 -> "Mưa nhẹ"
        63 -> "Mưa vừa"
        65, 66, 67 -> "Mưa to"
        80 -> "Mưa rào nhẹ"
        81, 82 -> "Mưa rào lớn"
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
            put("isDay", data.isDay)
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
