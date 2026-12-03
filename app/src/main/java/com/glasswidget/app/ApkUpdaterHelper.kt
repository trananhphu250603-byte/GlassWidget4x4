package com.glasswidget.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

object ApkUpdaterHelper {

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun installFromUri(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }

    fun downloadAndInstallSync(
        context: Context,
        urlString: String,
        onProgress: (String) -> Unit
    ): Result<Unit> {
        return try {
            onProgress("Đang kết nối tải file APK...")
            var currentUrl = urlString.trim()
            var conn: HttpURLConnection? = null
            var redirects = 0

            while (redirects < 6) {
                val url = URL(currentUrl)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 30000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "WidgetProUpdater/4.0")
                }
                val code = conn.responseCode
                if (code in 301..308) {
                    val loc = conn.getHeaderField("Location") ?: break
                    currentUrl = URL(url, loc).toString()
                    conn.disconnect()
                    redirects++
                } else {
                    break
                }
            }

            val activeConn = conn ?: return Result.failure(Exception("Không thể kết nối URL"))
            if (activeConn.responseCode != 200) {
                return Result.failure(Exception("Lỗi máy chủ HTTP ${activeConn.responseCode}"))
            }

            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, "WidgetPro-update.apk")
            if (outFile.exists()) outFile.delete()

            val totalBytes = activeConn.contentLengthLong
            var downloaded = 0L

            activeConn.inputStream.use { input: InputStream ->
                outFile.outputStream().use { output ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            val pct = ((downloaded * 100) / totalBytes).toInt()
                            onProgress("Đang tải bản cập nhật: $pct%")
                        } else {
                            val mb = downloaded / (1024f * 1024f)
                            onProgress(String.format("Đang tải: %.1f MB", mb))
                        }
                    }
                }
            }
            activeConn.disconnect()

            onProgress("Đang mở trình cài đặt cập nhật...")
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            installFromUri(context, contentUri)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
