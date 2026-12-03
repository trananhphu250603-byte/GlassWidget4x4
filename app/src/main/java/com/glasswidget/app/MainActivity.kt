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
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Locale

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
    private lateinit var tvRefreshIntervalLabel: TextView
    private lateinit var tvUpdateStatus: TextView

    private lateinit var previewWidgetBox: LinearLayout
    private lateinit var previewClock: TextView
    private lateinit var previewSec: TextView
    private lateinit var previewDevice: TextView
    private lateinit var previewStatsLine: TextView
    private lateinit var previewDateLine: TextView

    private lateinit var tabThemeLight: TextView
    private lateinit var tabThemeDark: TextView
    private lateinit var tabThemeGlass: TextView

    private lateinit var cardStyleSystem: LinearLayout
    private lateinit var cardStyleClassic: LinearLayout

    private lateinit var pageCustomize: LinearLayout
    private lateinit var pageWeather: LinearLayout
    private lateinit var pageMessages: LinearLayout
    private lateinit var pagePermissions: LinearLayout

    private lateinit var navPermissions: LinearLayout
    private lateinit var navWeather: LinearLayout
    private lateinit var navCustomize: LinearLayout
    private lateinit var navMessages: LinearLayout

    private lateinit var btnInt5: TextView
    private lateinit var btnInt15: TextView
    private lateinit var btnInt30: TextView
    private lateinit var btnInt60: TextView

    private lateinit var etCityName: EditText
    private lateinit var etDeviceName: EditText
    private lateinit var etCustomMinutes: EditText
    private lateinit var etApkUrl: EditText
    private lateinit var sbGlassOpacity: SeekBar

    private lateinit var swShowSeconds: SwitchCompat
    private lateinit var swUse24h: SwitchCompat
    private lateinit var swShowWeekTab: SwitchCompat
    private lateinit var swWeekCalendarMode: SwitchCompat
    private lateinit var swShowSolar: SwitchCompat
    private lateinit var swShowLunar: SwitchCompat
    private lateinit var swStackMode: SwitchCompat

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingLocalApkUri: Uri? = null

    private val pickApkLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingLocalApkUri = uri
            if (!ApkUpdaterHelper.canInstallPackages(this)) {
                Toast.makeText(
                    this,
                    "Hãy bật quyền Cài đặt ứng dụng không xác định cho Widget Pro 4x4 rồi quay lại!",
                    Toast.LENGTH_LONG
                ).show()
                ApkUpdaterHelper.openInstallPermissionSettings(this)
            } else {
                ApkUpdaterHelper.installFromUri(this, uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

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

        bindViews()
        syncInitialState()
        setupListeners()

        if (WeatherHelper.getCached(this) == null) {
            triggerWeatherFetch(showToast = false)
        }
    }

    private fun bindViews() {
        tvPermissionStatus = findViewById(R.id.tv_permission_status)
        tvWeatherStatus = findViewById(R.id.tv_weather_status)
        tvOpacityLabel = findViewById(R.id.tv_opacity_label)
        tvRefreshIntervalLabel = findViewById(R.id.tv_refresh_interval_label)
        tvUpdateStatus = findViewById(R.id.tv_update_status)

        previewWidgetBox = findViewById(R.id.preview_widget_box)
        previewClock = findViewById(R.id.preview_clock)
        previewSec = findViewById(R.id.preview_sec)
        previewDevice = findViewById(R.id.preview_device)
        previewStatsLine = findViewById(R.id.preview_stats_line)
        previewDateLine = findViewById(R.id.preview_date_line)

        tabThemeLight = findViewById(R.id.tab_theme_light)
        tabThemeDark = findViewById(R.id.tab_theme_dark)
        tabThemeGlass = findViewById(R.id.tab_theme_glass)

        cardStyleSystem = findViewById(R.id.card_style_system)
        cardStyleClassic = findViewById(R.id.card_style_classic)

        pageCustomize = findViewById(R.id.page_customize)
        pageWeather = findViewById(R.id.page_weather)
        pageMessages = findViewById(R.id.page_messages)
        pagePermissions = findViewById(R.id.page_permissions)

        navPermissions = findViewById(R.id.nav_permissions)
        navWeather = findViewById(R.id.nav_weather)
        navCustomize = findViewById(R.id.nav_customize)
        navMessages = findViewById(R.id.nav_messages)

        btnInt5 = findViewById(R.id.btn_int_5)
        btnInt15 = findViewById(R.id.btn_int_15)
        btnInt30 = findViewById(R.id.btn_int_30)
        btnInt60 = findViewById(R.id.btn_int_60)

        etCityName = findViewById(R.id.et_city_name)
        etDeviceName = findViewById(R.id.et_device_name)
        etCustomMinutes = findViewById(R.id.et_custom_minutes)
        etApkUrl = findViewById(R.id.et_apk_url)
        sbGlassOpacity = findViewById(R.id.sb_glass_opacity)

        swShowSeconds = findViewById(R.id.sw_show_seconds)
        swUse24h = findViewById(R.id.sw_use_24h)
        swShowWeekTab = findViewById(R.id.sw_show_week_tab)
        swWeekCalendarMode = findViewById(R.id.sw_week_calendar_mode)
        swShowSolar = findViewById(R.id.sw_show_solar)
        swShowLunar = findViewById(R.id.sw_show_lunar)
        swStackMode = findViewById(R.id.sw_stack_mode)
    }

    private fun syncInitialState() {
        val opacity = WidgetPrefs.getOpacityLevel(this)
        sbGlassOpacity.progress = opacity
        tvOpacityLabel.text = OPACITY_LABELS[opacity]

        swShowSeconds.isChecked = WidgetPrefs.isShowSeconds(this)
        swUse24h.isChecked = WidgetPrefs.isUse24Hour(this)
        swShowWeekTab.isChecked = WidgetPrefs.isShowWeekTab(this)
        swWeekCalendarMode.isChecked = WidgetPrefs.isWeekCalendarMode(this)
        swShowSolar.isChecked = WidgetPrefs.isShowSolar(this)
        swShowLunar.isChecked = WidgetPrefs.isShowLunar(this)
        swStackMode.isChecked = WidgetPrefs.isStackBySender(this)

        etDeviceName.setText(WidgetPrefs.getCustomDeviceName(this))
        etApkUrl.setText(WidgetPrefs.getLastApkUrl(this))

        refreshThemeUi()
        refreshLayoutStyleUi()
        refreshIntervalUi()
        refreshWeatherStatusUi()
        refreshLivePreview()
    }

    private fun setupListeners() {
        tabThemeLight.setOnClickListener {
            WidgetPrefs.setThemeStyle(this, 0)
            applyAndRefreshAll()
        }
        tabThemeDark.setOnClickListener {
            WidgetPrefs.setThemeStyle(this, 1)
            applyAndRefreshAll()
        }
        tabThemeGlass.setOnClickListener {
            WidgetPrefs.setThemeStyle(this, 2)
            applyAndRefreshAll()
        }

        cardStyleSystem.setOnClickListener {
            WidgetPrefs.setLayoutStyle(this, 0)
            applyAndRefreshAll()
        }
        cardStyleClassic.setOnClickListener {
            WidgetPrefs.setLayoutStyle(this, 1)
            applyAndRefreshAll()
        }

        swShowSeconds.setOnCheckedChangeListener { _, v ->
            WidgetPrefs.setShowSeconds(this, v)
            applyAndRefreshAll()
        }
        swUse24h.setOnCheckedChangeListener { _, v ->
            WidgetPrefs.setUse24Hour(this, v)
            applyAndRefreshAll()
        }
        swShowWeekTab.setOnCheckedChangeListener { _, v ->
            WidgetPrefs.setShowWeekTab(this, v)
            applyAndRefreshAll()
        }
        swWeekCalendarMode.setOnCheckedChangeListener { _, v ->
            WidgetPrefs.setWeekCalendarMode(this, v)
            applyAndRefreshAll()
        }
        swShowSolar.setOnCheckedChangeListener { _, v ->
            WidgetPrefs.setShowSolar(this, v)
            applyAndRefreshAll()
        }
        swShowLunar.setOnCheckedChangeListener { _, v ->
            WidgetPrefs.setShowLunar(this, v)
            applyAndRefreshAll()
        }
        swStackMode.setOnCheckedChangeListener { _, v ->
            WidgetPrefs.setStackBySender(this, v)
            GlassWidgetProvider.updateAllWidgets(this)
        }

        sbGlassOpacity.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                tvOpacityLabel.text = OPACITY_LABELS[progress.coerceIn(0, 4)]
                if (fromUser) {
                    WidgetPrefs.setThemeStyle(this@MainActivity, 2)
                    WidgetPrefs.setOpacityLevel(this@MainActivity, progress)
                    applyAndRefreshAll()
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        findViewById<Button>(R.id.btn_save_device_name).setOnClickListener {
            WidgetPrefs.setCustomDeviceName(this, etDeviceName.text.toString())
            applyAndRefreshAll()
            Toast.makeText(this, "Đã cập nhật tên hiển thị!", Toast.LENGTH_SHORT).show()
        }

        navPermissions.setOnClickListener { switchBottomPage(0) }
        navWeather.setOnClickListener { switchBottomPage(1) }
        navCustomize.setOnClickListener { switchBottomPage(2) }
        navMessages.setOnClickListener { switchBottomPage(3) }
        findViewById<LinearLayout>(R.id.nav_add_widget).setOnClickListener { pinWidgetToHome() }

        // Weather
        findViewById<Button>(R.id.btn_search_city).setOnClickListener {
            val query = etCityName.text.toString().trim()
            if (query.isEmpty()) {
                Toast.makeText(this, "Hãy nhập tên tỉnh hoặc thành phố", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            tvWeatherStatus.text = "Đang tìm '$query'..."
            Thread {
                val found = WeatherHelper.searchCitySync(query)
                if (found != null) {
                    WidgetPrefs.setWeatherLocation(this, found.name, found.lat, found.lon)
                    val weather = WeatherHelper.fetchAndSaveSync(this)
                    runOnUiThread {
                        refreshWeatherStatusUi()
                        refreshLivePreview()
                        GlassWidgetProvider.updateAllWidgets(this)
                        if (weather != null) {
                            Toast.makeText(
                                this,
                                "Đã cập nhật: ${found.name} (${weather.currentTemp}°C)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                } else {
                    runOnUiThread {
                        refreshWeatherStatusUi()
                        Toast.makeText(
                            this,
                            "Không tìm thấy thành phố '$query'. Thử gõ không dấu (VD: Ha Noi, Da Nang).",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }.start()
        }

        findViewById<Button>(R.id.btn_use_gps).setOnClickListener { requestGpsWeather() }
        findViewById<Button>(R.id.btn_refresh_weather).setOnClickListener { triggerWeatherFetch(showToast = true) }

        btnInt5.setOnClickListener { setRefreshInterval(5) }
        btnInt15.setOnClickListener { setRefreshInterval(15) }
        btnInt30.setOnClickListener { setRefreshInterval(30) }
        btnInt60.setOnClickListener { setRefreshInterval(60) }

        findViewById<Button>(R.id.btn_apply_minutes).setOnClickListener {
            val mins = etCustomMinutes.text.toString().trim().toIntOrNull()
            if (mins == null || mins !in 5..1440) {
                Toast.makeText(this, "Nhập số phút từ 5 đến 1440", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            setRefreshInterval(mins)
        }

        // Message stack test & clear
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
                "Đã gửi 5 tin mẫu (Mess 2, Zalo 3)! Bấm vào thẻ ngoài Widget để xem trước.",
                Toast.LENGTH_LONG
            ).show()
        }

        findViewById<Button>(R.id.btn_clear_all_app).setOnClickListener {
            MessageStore.clearAll(this)
            GlassWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "Đã xóa sạch ngăn xếp tin nhắn!", Toast.LENGTH_SHORT).show()
        }

        // Permissions & Pin
        findViewById<Button>(R.id.btn_grant_permission).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "Vào Cài đặt -> Truy cập thông báo -> bật Widget Pro 4x4",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        findViewById<Button>(R.id.btn_battery_settings).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }

        findViewById<Button>(R.id.btn_pin_widget).setOnClickListener { pinWidgetToHome() }

        // Direct In-App APK Updater
        findViewById<Button>(R.id.btn_pick_local_apk).setOnClickListener {
            pickApkLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
        }

        findViewById<Button>(R.id.btn_download_install_apk).setOnClickListener {
            val url = etApkUrl.text.toString().trim()
            if (url.isEmpty() || !url.startsWith("http")) {
                Toast.makeText(this, "Dán link tải thẳng file .apk hợp lệ (bắt đầu bằng http)", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!ApkUpdaterHelper.canInstallPackages(this)) {
                Toast.makeText(
                    this,
                    "Hãy bật quyền Cài đặt ứng dụng không xác định cho Widget Pro 4x4 rồi bấm lại!",
                    Toast.LENGTH_LONG
                ).show()
                ApkUpdaterHelper.openInstallPermissionSettings(this)
                return@setOnClickListener
            }
            WidgetPrefs.setLastApkUrl(this, url)
            tvUpdateStatus.text = "Đang chuẩn bị tải bản cập nhật..."
            Thread {
                val res = ApkUpdaterHelper.downloadAndInstallSync(this, url) { statusMsg ->
                    runOnUiThread { tvUpdateStatus.text = statusMsg }
                }
                runOnUiThread {
                    res.onSuccess {
                        tvUpdateStatus.text = "Đã mở trình cài đặt cập nhật đè lên bản hiện tại!"
                    }.onFailure { err ->
                        tvUpdateStatus.text = "Lỗi tải APK: ${err.message}"
                    }
                }
            }.start()
        }
    }

    private fun switchBottomPage(index: Int) {
        pagePermissions.visibility = if (index == 0) View.VISIBLE else View.GONE
        pageWeather.visibility = if (index == 1) View.VISIBLE else View.GONE
        pageCustomize.visibility = if (index == 2) View.VISIBLE else View.GONE
        pageMessages.visibility = if (index == 3) View.VISIBLE else View.GONE

        navPermissions.setBackgroundResource(if (index == 0) R.drawable.bg_nav_item_active else 0)
        navWeather.setBackgroundResource(if (index == 1) R.drawable.bg_nav_item_active else 0)
        navCustomize.setBackgroundResource(if (index == 2) R.drawable.bg_nav_item_active else 0)
        navMessages.setBackgroundResource(if (index == 3) R.drawable.bg_nav_item_active else 0)
    }

    private fun applyAndRefreshAll() {
        refreshThemeUi()
        refreshLayoutStyleUi()
        refreshLivePreview()
        GlassWidgetProvider.updateAllWidgets(this)
    }

    private fun refreshThemeUi() {
        val style = WidgetPrefs.getThemeStyle(this)
        tabThemeLight.setBackgroundResource(if (style == 0) R.drawable.bg_segment_active else 0)
        tabThemeDark.setBackgroundResource(if (style == 1) R.drawable.bg_segment_active else 0)
        tabThemeGlass.setBackgroundResource(if (style == 2) R.drawable.bg_segment_active else 0)
    }

    private fun refreshLayoutStyleUi() {
        val layoutStyle = WidgetPrefs.getLayoutStyle(this)
        cardStyleSystem.setBackgroundResource(
            if (layoutStyle == 0) R.drawable.bg_pro_card_selected else R.drawable.bg_pro_card_unselected
        )
        cardStyleClassic.setBackgroundResource(
            if (layoutStyle == 1) R.drawable.bg_pro_card_selected else R.drawable.bg_pro_card_unselected
        )
    }

    private fun setRefreshInterval(mins: Int) {
        WidgetPrefs.setRefreshMinutes(this, mins)
        refreshIntervalUi()
        Toast.makeText(this, "Đã đặt tự làm mới mỗi $mins phút", Toast.LENGTH_SHORT).show()
    }

    private fun refreshIntervalUi() {
        val mins = WidgetPrefs.getRefreshMinutes(this)
        tvRefreshIntervalLabel.text = "Đang làm mới mỗi $mins phút"
        btnInt5.setBackgroundResource(if (mins == 5) R.drawable.bg_segment_active else R.drawable.bg_btn_secondary)
        btnInt15.setBackgroundResource(if (mins == 15) R.drawable.bg_segment_active else R.drawable.bg_btn_secondary)
        btnInt30.setBackgroundResource(if (mins == 30) R.drawable.bg_segment_active else R.drawable.bg_btn_secondary)
        btnInt60.setBackgroundResource(if (mins == 60) R.drawable.bg_segment_active else R.drawable.bg_btn_secondary)
    }

    private fun refreshLivePreview() {
        val isLight = WidgetPrefs.isLightTheme(this)
        previewWidgetBox.setBackgroundResource(WidgetPrefs.getWidgetBackgroundRes(this))
        val primary = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
        val secondary = if (isLight) Color.parseColor("#475569") else Color.parseColor("#CCFFFFFF")

        previewClock.setTextColor(primary)
        previewSec.setTextColor(secondary)
        previewSec.visibility = if (WidgetPrefs.isShowSeconds(this)) View.VISIBLE else View.GONE
        previewStatsLine.setTextColor(secondary)
        previewDateLine.setTextColor(secondary)

        val stats = SystemInfoHelper.collect(this)
        val weather = WeatherHelper.getCached(this)
        val weatherStr = if (weather != null) {
            " • ${weather.currentTemp}°C ${weather.conditionText}"
        } else {
            " • ${WidgetPrefs.getWeatherCity(this)}"
        }
        previewDevice.text = "• ${stats.deviceModel}$weatherStr"
        previewStatsLine.text = String.format(
            Locale.US,
            "Pin %d%% • Nhiệt %.1f°C • RAM %d%%",
            stats.batteryPct, stats.tempCelsius, stats.ramUsedPct
        )

        val now = Calendar.getInstance()
        val d = now.get(Calendar.DAY_OF_MONTH)
        val m = now.get(Calendar.MONTH) + 1
        val y = now.get(Calendar.YEAR)
        val lunar = LunarCalendar.solarToLunar(d, m, y)
        previewDateLine.text = "Ngày $d tháng $m • Âm lịch: ${lunar.day} tháng ${lunar.month}"
    }

    private fun pinWidgetToHome() {
        val appWidgetManager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, GlassWidgetProvider::class.java)
        if (appWidgetManager.isRequestPinAppWidgetSupported) {
            appWidgetManager.requestPinAppWidget(provider, null, null)
        } else {
            Toast.makeText(
                this,
                "Nhấn giữ màn hình chính -> Tiện ích -> chọn Widget Pro 4x4",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionUi()
        refreshWeatherStatusUi()
        refreshLivePreview()
        GlassWidgetProvider.updateAllWidgets(this)

        val pendingUri = pendingLocalApkUri
        if (pendingUri != null && ApkUpdaterHelper.canInstallPackages(this)) {
            pendingLocalApkUri = null
            ApkUpdaterHelper.installFromUri(this, pendingUri)
        }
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
            tvWeatherStatus.text = "Vị trí: ${WidgetPrefs.getWeatherCity(this)}"
        }
    }

    private fun triggerWeatherFetch(showToast: Boolean) {
        tvWeatherStatus.text = "Đang tải dự báo thời tiết..."
        Thread {
            val data = WeatherHelper.fetchAndSaveSync(this)
            runOnUiThread {
                refreshWeatherStatusUi()
                refreshLivePreview()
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
                "Chưa lấy được tọa độ GPS. Hãy bật Vị trí hoặc nhập tên thành phố.",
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
