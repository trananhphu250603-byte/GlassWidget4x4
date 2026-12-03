package com.glasswidget.app

import android.Manifest
import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.LocationManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    companion object {
        private const val REQ_LOCATION = 1001
        private val OPACITY_LABELS = arrayOf(
            "Siêu trong (25%)",
            "Kính nhẹ (40%)",
            "Mặc định (55%)",
            "Kính đậm (70%)",
            "Tối sâu (88%)"
        )
    }

    private lateinit var tvPermissionStatus: TextView
    private lateinit var tvWeatherStatus: TextView
    private lateinit var tvOpacityLabel: TextView
    private lateinit var etCityName: EditText
    private lateinit var etDeviceName: EditText
    private lateinit var sbGlassOpacity: SeekBar
    private lateinit var swStackMode: SwitchCompat

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Hỗ trợ mở trực tiếp khi thêm/chỉnh sửa Widget từ launcher
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(
                RESULT_OK,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            )
        }

        tvPermissionStatus = findViewById(R.id.tv_permission_status)
        tvWeatherStatus = findViewById(R.id.tv_weather_status)
        tvOpacityLabel = findViewById(R.id.tv_opacity_label)
        etCityName = findViewById(R.id.et_city_name)
        etDeviceName = findViewById(R.id.et_device_name)
        sbGlassOpacity = findViewById(R.id.sb_glass_opacity)
        swStackMode = findViewById(R.id.sw_stack_mode)

        // Khởi tạo giá trị hiện tại
        val savedOpacity = WidgetPrefs.getOpacityLevel(this)
        sbGlassOpacity.progress = savedOpacity
        tvOpacityLabel.text = OPACITY_LABELS[savedOpacity]
        swStackMode.isChecked = WidgetPrefs.isStackBySender(this)
        etDeviceName.setText(WidgetPrefs.getCustomDeviceName(this))
        refreshWeatherStatusUi()

        // 1. Quyền đọc thông báo
        findViewById<Button>(R.id.btn_grant_permission).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "Hãy vào Cài đặt -> Truy cập thông báo -> bật Glass Widget 4x4",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        // 2. Thời tiết: Tìm thành phố
        findViewById<Button>(R.id.btn_search_city).setOnClickListener {
            val query = etCityName.text.toString().trim()
            if (query.isEmpty()) {
                Toast.makeText(this, "Hãy nhập tên tỉnh hoặc thành phố", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            tvWeatherStatus.text = "Đang tìm "$query"..."
            Thread {
                val found = WeatherHelper.searchCitySync(query)
                if (found != null) {
                    WidgetPrefs.setWeatherLocation(this, found.name, found.lat, found.lon)
                    val weather = WeatherHelper.fetchAndSaveSync(this)
                    runOnUiThread {
                        if (weather != null) {
                            refreshWeatherStatusUi()
                            GlassWidgetProvider.updateAllWidgets(this)
                            Toast.makeText(
                                this,
                                "Đã cập nhật thời tiết: ${found.name} (${weather.currentTemp}°C)",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            tvWeatherStatus.text = "Đã lưu ${found.name} (lỗi tải mạng, thử lại sau)"
                        }
                    }
                } else {
                    runOnUiThread {
                        refreshWeatherStatusUi()
                        Toast.makeText(
                            this,
                            "Không tìm thấy thành phố "$query". Thử gõ không dấu (VD: Da Nang, Ha Noi).",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }.start()
        }

        // Thời tiết: Lấy GPS
        findViewById<Button>(R.id.btn_use_gps).setOnClickListener {
            requestGpsWeather()
        }

        // Thời tiết: Cập nhật ngay
        findViewById<Button>(R.id.btn_refresh_weather).setOnClickListener {
            triggerWeatherFetch(showToast = true)
        }

        // 3. Chỉnh độ mờ kính trực tiếp
        sbGlassOpacity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvOpacityLabel.text = OPACITY_LABELS[progress.coerceIn(0, 4)]
                if (fromUser) {
                    WidgetPrefs.setOpacityLevel(this@MainActivity, progress)
                    GlassWidgetProvider.updateAllWidgets(this@MainActivity)
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Chỉnh chế độ ngăn xếp tin nhắn
        swStackMode.setOnCheckedChangeListener { _, isChecked ->
            WidgetPrefs.setStackBySender(this, isChecked)
            GlassWidgetProvider.updateAllWidgets(this)
            val msg = if (isChecked) {
                "Đã bật chế độ Ngăn xếp gộp theo người gửi"
            } else {
                "Đã chuyển sang chế độ Hiện từng tin nhắn lẻ"
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        // Lưu tên thiết bị tùy chỉnh
        findViewById<Button>(R.id.btn_save_device_name).setOnClickListener {
            WidgetPrefs.setCustomDeviceName(this, etDeviceName.text.toString())
            GlassWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "Đã lưu tên hiển thị trên Widget!", Toast.LENGTH_SHORT).show()
        }

        // Ghim widget
        findViewById<Button>(R.id.btn_pin_widget).setOnClickListener {
            val appWidgetManager = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, GlassWidgetProvider::class.java)
            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                appWidgetManager.requestPinAppWidget(provider, null, null)
            } else {
                Toast.makeText(
                    this,
                    "Hãy nhấn giữ màn hình chính -> Tiện ích -> chọn Glass Widget 4x4",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        // Test ngăn xếp nhiều tin nhắn từ cùng 1 người
        findViewById<Button>(R.id.btn_test_message).setOnClickListener {
            val now = System.currentTimeMillis()
            MessageStore.addMessages(
                this,
                listOf(
                    ChatMessage(
                        id = "demo_z1_$now",
                        notificationKey = "demo_zalo_thread",
                        appTag = "ZALO",
                        packageName = ChatNotificationService.PKG_ZALO,
                        sender = "Minh Anh",
                        content = "Ê đang rảnh không?",
                        timestamp = now - 180_000
                    ),
                    ChatMessage(
                        id = "demo_z2_$now",
                        notificationKey = "demo_zalo_thread",
                        appTag = "ZALO",
                        packageName = ChatNotificationService.PKG_ZALO,
                        sender = "Minh Anh",
                        content = "Tối nay 8h đi cà phê nhé",
                        timestamp = now - 120_000
                    ),
                    ChatMessage(
                        id = "demo_z3_$now",
                        notificationKey = "demo_zalo_thread",
                        appTag = "ZALO",
                        packageName = ChatNotificationService.PKG_ZALO,
                        sender = "Minh Anh",
                        content = "Qua đón tui lúc 7h45 nha!",
                        timestamp = now - 60_000
                    ),
                    ChatMessage(
                        id = "demo_m1_$now",
                        notificationKey = "demo_mess_thread",
                        appTag = "MESS",
                        packageName = ChatNotificationService.PKG_MESSENGER,
                        sender = "Hùng Nguyễn",
                        content = "Gửi mình tấm ảnh lúc chiều",
                        timestamp = now - 30_000
                    ),
                    ChatMessage(
                        id = "demo_m2_$now",
                        notificationKey = "demo_mess_thread",
                        appTag = "MESS",
                        packageName = ChatNotificationService.PKG_MESSENGER,
                        sender = "Hùng Nguyễn",
                        content = "Nhớ gửi bản HD không nén nha",
                        timestamp = now
                    )
                )
            )
            GlassWidgetProvider.updateAllWidgets(this)
            Toast.makeText(
                this,
                "Đã gửi ngăn xếp 5 tin nhắn mẫu (3 Zalo + 2 Mess) lên Widget!",
                Toast.LENGTH_SHORT
            ).show()
        }

        // Tắt tiết kiệm pin
        findViewById<Button>(R.id.btn_battery_settings).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }

        // Tự tải thời tiết lần đầu nếu chưa có cache
        if (WeatherHelper.getCached(this) == null) {
            triggerWeatherFetch(showToast = false)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionUi()
        refreshWeatherStatusUi()
        GlassWidgetProvider.updateAllWidgets(this)
    }

    private fun refreshPermissionUi() {
        val granted = ChatNotificationService.isPermissionGranted(this)
        if (granted) {
            tvPermissionStatus.text = "Đã bật quyền (Sẵn sàng nhận tin Mess & Zalo)"
            tvPermissionStatus.setTextColor(Color.parseColor("#4ADE80"))
        } else {
            tvPermissionStatus.text = "Chưa bật quyền đọc thông báo"
            tvPermissionStatus.setTextColor(Color.parseColor("#FB923C"))
        }
    }

    private fun refreshWeatherStatusUi() {
        val cached = WeatherHelper.getCached(this)
        if (cached != null) {
            tvWeatherStatus.text =
                "${cached.cityName}: ${cached.currentTemp}°C • ${cached.conditionText} (${cached.todayMin}°/${cached.todayMax}°)"
        } else {
            tvWeatherStatus.text = "Vị trí: ${WidgetPrefs.getWeatherCity(this)} (chưa có dữ liệu)"
        }
    }

    private fun triggerWeatherFetch(showToast: Boolean) {
        tvWeatherStatus.text = "Đang tải dự báo thời tiết..."
        Thread {
            val data = WeatherHelper.fetchAndSaveSync(this)
            runOnUiThread {
                refreshWeatherStatusUi()
                GlassWidgetProvider.updateAllWidgets(this)
                if (showToast) {
                    val text = if (data != null) {
                        "Đã cập nhật: ${data.cityName} ${data.currentTemp}°C (${data.conditionText})"
                    } else {
                        "Không tải được thời tiết. Kiểm tra kết nối mạng!"
                    }
                    Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun requestGpsWeather() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION),
                REQ_LOCATION
            )
            return
        }
        applyLastKnownLocation()
    }

    @SuppressLint("MissingPermission")
    private fun applyLastKnownLocation() {
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        val loc = providers.firstNotNullOfOrNull { p ->
            try {
                lm.getLastKnownLocation(p)
            } catch (_: Exception) {
                null
            }
        }
        if (loc != null) {
            WidgetPrefs.setWeatherLocation(this, "Vị trí của bạn", loc.latitude, loc.longitude)
            triggerWeatherFetch(showToast = true)
        } else {
            Toast.makeText(
                this,
                "Chưa lấy được tọa độ GPS. Hãy bật Vị trí hoặc nhập tên thành phố ở ô trên.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_LOCATION &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            applyLastKnownLocation()
        }
    }
}
