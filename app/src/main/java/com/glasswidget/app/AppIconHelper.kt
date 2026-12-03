package com.glasswidget.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class InstalledChatApp(
    val packageName: String,
    val appName: String,
    val iconBitmap: Bitmap?,
    val isPopular: Boolean
)

object AppIconHelper {
    private val iconCache = ConcurrentHashMap<String, Bitmap>()

    private val POPULAR_CHAT_PACKAGES = linkedSetOf(
        "com.facebook.orca",
        "com.facebook.mlite",
        "com.zing.zalo",
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.discord",
        "com.instagram.android",
        "com.viber.voip",
        "jp.naver.line.android",
        "com.Slack",
        "com.google.android.apps.messaging"
    )

    private val EXCLUDED_SYSTEM_PREFIXES = listOf(
        "com.android.",
        "com.google.android.inputmethod",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.hihonor.android.launcher",
        "com.huawei.android.launcher",
        "com.glasswidget.app"
    )

    fun shortLabelForPackage(context: Context, packageName: String): String {
        if (packageName == "com.facebook.orca" || packageName == "com.facebook.mlite") return "Mess"
        if (packageName == "com.zing.zalo") return "Zalo"
        if (packageName.contains("telegram")) return "Tele"
        if (packageName.contains("whatsapp")) return "WA"
        if (packageName.contains("discord")) return "DC"
        if (packageName.contains("instagram")) return "IG"
        if (packageName.contains("viber")) return "Viber"
        if (packageName.contains("line.android")) return "LINE"
        val label = try {
            val pm = context.packageManager
            val ai = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(ai)?.toString()?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (label.isEmpty()) return "App"
        val firstWord = label.split(" ", "-").firstOrNull { it.isNotEmpty() } ?: label
        return if (firstWord.length > 7) firstWord.take(6) else firstWord
    }

    fun getAppLabel(context: Context, packageName: String): String {
        return try {
            val pm = context.packageManager
            val ai = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(ai)?.toString()?.trim().takeUnless { it.isNullOrEmpty() }
                ?: packageName
        } catch (_: Exception) {
            packageName
        }
    }

    fun getAppDrawable(context: Context, packageName: String): Drawable? {
        if (packageName.isEmpty()) return null
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: Exception) {
            null
        }
    }

    fun getCircularAppIconBitmap(context: Context, packageName: String, pxSize: Int = 96): Bitmap? {
        if (packageName.isEmpty()) return null
        val cacheKey = "${packageName}_$pxSize"
        iconCache[cacheKey]?.let { if (!it.isRecycled) return it }

        val drawable = getAppDrawable(context, packageName) ?: return null
        val rawBitmap = drawableToBitmap(drawable, pxSize) ?: return null

        val output = Bitmap.createBitmap(pxSize, pxSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val half = pxSize / 2f
        canvas.drawCircle(half, half, half, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        val srcRect = Rect(0, 0, rawBitmap.width, rawBitmap.height)
        val dstRect = Rect(0, 0, pxSize, pxSize)
        canvas.drawBitmap(rawBitmap, srcRect, dstRect, paint)
        paint.xfermode = null

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (pxSize * 0.04f).coerceAtLeast(1.5f)
            color = Color.parseColor("#55FFFFFF")
        }
        canvas.drawCircle(half, half, half - ringPaint.strokeWidth / 2f, ringPaint)

        iconCache[cacheKey] = output
        return output
    }

    private fun drawableToBitmap(drawable: Drawable, pxSize: Int): Bitmap? {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            return Bitmap.createScaledBitmap(drawable.bitmap, pxSize, pxSize, true)
        }
        val bmp = Bitmap.createBitmap(pxSize, pxSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, pxSize, pxSize)
        drawable.draw(canvas)
        return bmp
    }

    fun listCandidateApps(context: Context): List<InstalledChatApp> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = try {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        } catch (_: Exception) {
            emptyList()
        }

        val seenPkgs = LinkedHashSet<String>()
        for (pkg in POPULAR_CHAT_PACKAGES) {
            if (pm.getLaunchIntentForPackage(pkg) != null) {
                seenPkgs.add(pkg)
            }
        }
        for (ri in resolveInfos) {
            val pkg = ri.activityInfo?.packageName?.trim().orEmpty()
            if (pkg.isEmpty() || pkg in seenPkgs) continue
            if (EXCLUDED_SYSTEM_PREFIXES.any { pkg.startsWith(it) }) continue
            seenPkgs.add(pkg)
        }

        val enabledSet = WidgetPrefs.getEnabledPackages(context)
        for (pkg in enabledSet) {
            if (pkg.isNotEmpty() && pkg !in seenPkgs) {
                seenPkgs.add(pkg)
            }
        }

        return seenPkgs.map { pkg ->
            InstalledChatApp(
                packageName = pkg,
                appName = getAppLabel(context, pkg),
                iconBitmap = getCircularAppIconBitmap(context, pkg, 72),
                isPopular = pkg in POPULAR_CHAT_PACKAGES
            )
        }.sortedWith(
            compareByDescending<InstalledChatApp> { it.packageName in enabledSet }
                .thenByDescending { it.isPopular }
                .thenBy { it.appName.lowercase(Locale.getDefault()) }
        )
    }
}
