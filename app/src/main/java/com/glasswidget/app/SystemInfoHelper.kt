package com.glasswidget.app

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.util.Locale

data class SystemStats(
    val deviceModel: String,
    val batteryPct: Int,
    val isCharging: Boolean,
    val batteryStateText: String,
    val tempCelsius: Float,
    val tempLabel: String,
    val tempProgress: Int,
    val ramUsedPct: Int,
    val ramDetailText: String,
    val storageUsedPct: Int,
    val storageFreeText: String
)

object SystemInfoHelper {

    fun collect(context: Context): SystemStats {
        val batteryIntent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: 100
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (scale > 0) (level * 100 / scale).coerceIn(0, 100) else 100

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val batteryStateText = when {
            status == BatteryManager.BATTERY_STATUS_FULL -> "Pin đầy"
            isCharging -> "Đang sạc"
            else -> "Xả pin"
        }

        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 350) ?: 350
        val tempC = rawTemp / 10.0f
        val tempLabel = when {
            tempC < 34.0f -> "Mát"
            tempC <= 39.5f -> "Ấm"
            else -> "Nóng"
        }
        val tempProgress = (((tempC - 20f) / 35f) * 100f).toInt().coerceIn(5, 100)

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val usedRamGb = (memInfo.totalMem - memInfo.availMem) / (1024.0 * 1024.0 * 1024.0)
        val ramPct = if (memInfo.totalMem > 0) {
            (((memInfo.totalMem - memInfo.availMem) * 100) / memInfo.totalMem).toInt().coerceIn(0, 100)
        } else 0
        val roundedTotalRam = kotlin.math.ceil(totalRamGb).toInt()
        val ramDetail = String.format(Locale.US, "%.1f/%dG", usedRamGb, roundedTotalRam)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalBytes = statFs.totalBytes
        val availBytes = statFs.availableBytes
        val usedBytes = (totalBytes - availBytes).coerceAtLeast(0L)
        val storagePct = if (totalBytes > 0) {
            ((usedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
        } else 0
        val freeGb = availBytes / (1000.0 * 1000.0 * 1000.0)
        val storageFreeText = if (freeGb >= 100.0) {
            String.format(Locale.US, "%.0fG trống", freeGb)
        } else {
            String.format(Locale.US, "%.1fG trống", freeGb)
        }

        val customName = WidgetPrefs.getCustomDeviceName(context)
        val displayModel = if (customName.isNotEmpty()) {
            customName
        } else {
            Build.MODEL.uppercase(Locale.getDefault())
        }

        return SystemStats(
            deviceModel = displayModel,
            batteryPct = batteryPct,
            isCharging = isCharging,
            batteryStateText = batteryStateText,
            tempCelsius = tempC,
            tempLabel = tempLabel,
            tempProgress = tempProgress,
            ramUsedPct = ramPct,
            ramDetailText = ramDetail,
            storageUsedPct = storagePct,
            storageFreeText = storageFreeText
        )
    }
}
