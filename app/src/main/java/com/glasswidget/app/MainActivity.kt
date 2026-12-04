package com.glasswidget.app

import android.Manifest
import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import java.io.File
import java.io.FileOutputStream
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.provider.Settings
import android.util.TypedValue
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        private const val REQ_LOCATION = 1001
        private const val REQ_BG_LOCATION = 1002
        private val OPACITY_LABELS = arrayOf(
            "Siêu trong (25%)",
            "Kính nhẹ (40%)",
            "Mặc định (55%)",
            "Kính đậm (70%)",
            "Tối sâu (88%)"
        )
        private val CORNER_LABELS = arrayOf(
            "Vuông nhẹ (14dp)",
            "Chuẩn (24dp)",
            "Bo tròn (32dp)"
        )
    }

    private lateinit var tvPermissionStatus: TextView
    private lateinit var tvLocationPermStatus: TextView
    private lateinit var tvWeatherLocPerm: TextView
    private lateinit var btnWeatherAlwaysPerm: Button
    private lateinit var ivPreviewWeather: ImageView
    private var pendingAskBackgroundLocation = false
    private lateinit var tvWeatherStatus: TextView
    private lateinit var tvOpacityLabel: TextView
    private lateinit var tvRefreshIntervalLabel: TextView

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
    private lateinit var sbGlassOpacity: SeekBar
    private lateinit var headerSizesSection: LinearLayout
    private lateinit var bodySizesSection: LinearLayout
    private lateinit var tvSizesArrow: TextView
    private lateinit var tvSizeClockVal: TextView
    private lateinit var tvSizeDateVal: TextView
    private lateinit var tvSizePillsVal: TextView
    private lateinit var tvSizeWeekVal: TextView
    private lateinit var tvSizeStatsVal: TextView
    private lateinit var tvSizeWeatherVal: TextView
    private lateinit var tvSizeMsgVal: TextView
    private lateinit var tvCornerVal: TextView
    private lateinit var sbSizeClock: SeekBar
    private lateinit var sbSizeDate: SeekBar
    private lateinit var sbSizePills: SeekBar
    private lateinit var sbSizeWeek: SeekBar
    private lateinit var sbSizeStats: SeekBar
    private lateinit var sbSizeWeather: SeekBar
    private lateinit var sbSizeMsg: SeekBar
    private lateinit var sbCornerRadius: SeekBar

    private lateinit var swShowSeconds: SwitchCompat
    private lateinit var swUse24h: SwitchCompat
    private lateinit var swShowWeekTab: SwitchCompat
    private lateinit var swWeekCalendarMode: SwitchCompat
    private lateinit var swShowSolar: SwitchCompat
    private lateinit var swShowLunar: SwitchCompat
    private lateinit var swStackMode: SwitchCompat
    private lateinit var tvSelectedAppsSummary: TextView
    private lateinit var etFilterApps: EditText
    private lateinit var containerChatAppsList: LinearLayout
    private var allCandidateApps: List<InstalledChatApp> = emptyList()

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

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

        val requestedTab = intent?.getIntExtra(EXTRA_OPEN_TAB, -1) ?: -1
        if (requestedTab in 0..3) {
            switchBottomPage(requestedTab)
        }

        if (WeatherHelper.getCached(this) == null) {
            triggerWeatherFetch(showToast = false)
        }
    }

    private fun bindViews() {
        tvPermissionStatus = findViewById(R.id.tv_permission_status)
        tvLocationPermStatus = findViewById(R.id.tv_location_perm_status)
        tvWeatherLocPerm = findViewById(R.id.tv_weather_loc_perm)
        btnWeatherAlwaysPerm = findViewById(R.id.btn_weather_always_perm)
        ivPreviewWeather = findViewById(R.id.iv_preview_weather)
        tvWeatherStatus = findViewById(R.id.tv_weather_status)
        tvOpacityLabel = findViewById(R.id.tv_opacity_label)
        tvRefreshIntervalLabel = findViewById(R.id.tv_refresh_interval_label)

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
        sbGlassOpacity = findViewById(R.id.sb_glass_opacity)
        headerSizesSection = findViewById(R.id.header_sizes_section)
        bodySizesSection = findViewById(R.id.body_sizes_section)
        tvSizesArrow = findViewById(R.id.tv_sizes_arrow)
        tvSizeClockVal = findViewById(R.id.tv_size_clock_val)
        tvSizeDateVal = findViewById(R.id.tv_size_date_val)
        tvSizePillsVal = findViewById(R.id.tv_size_pills_val)
        tvSizeWeekVal = findViewById(R.id.tv_size_week_val)
        tvSizeStatsVal = findViewById(R.id.tv_size_stats_val)
        tvSizeWeatherVal = findViewById(R.id.tv_size_weather_val)
        tvSizeMsgVal = findViewById(R.id.tv_size_msg_val)
        tvCornerVal = findViewById(R.id.tv_corner_val)
        sbSizeClock = findViewById(R.id.sb_size_clock)
        sbSizeDate = findViewById(R.id.sb_size_date)
        sbSizePills = findViewById(R.id.sb_size_pills)
        sbSizeWeek = findViewById(R.id.sb_size_week)
        sbSizeStats = findViewById(R.id.sb_size_stats)
        sbSizeWeather = findViewById(R.id.sb_size_weather)
        sbSizeMsg = findViewById(R.id.sb_size_msg)
        sbCornerRadius = findViewById(R.id.sb_corner_radius)

        swShowSeconds = findViewById(R.id.sw_show_seconds)
        swUse24h = findViewById(R.id.sw_use_24h)
        swShowWeekTab = findViewById(R.id.sw_show_week_tab)
        swWeekCalendarMode = findViewById(R.id.sw_week_calendar_mode)
        swShowSolar = findViewById(R.id.sw_show_solar)
        swShowLunar = findViewById(R.id.sw_show_lunar)
        swStackMode = findViewById(R.id.sw_stack_mode)
        tvSelectedAppsSummary = findViewById(R.id.tv_selected_apps_summary)
        etFilterApps = findViewById(R.id.et_filter_apps)
        containerChatAppsList = findViewById(R.id.container_chat_apps_list)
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

        syncSizeSlidersUi()
        populateAppPickerList()
        refreshThemeUi()
        refreshLayoutStyleUi()
        refreshIntervalUi()
        refreshWeatherStatusUi()
        refreshLivePreview()
    }

    private fun syncSizeSlidersUi() {
        val c = WidgetPrefs.getClockSize(this)
        sbSizeClock.progress = c - WidgetPrefs.MIN_CLOCK
        tvSizeClockVal.text = "${c}sp"

        val d = WidgetPrefs.getDateSize(this)
        sbSizeDate.progress = d - WidgetPrefs.MIN_DATE
        tvSizeDateVal.text = "${d}sp"

        val p = WidgetPrefs.getPillsSize(this)
        sbSizePills.progress = p - WidgetPrefs.MIN_PILLS
        tvSizePillsVal.text = "${p}sp"

        val w = WidgetPrefs.getWeekSize(this)
        sbSizeWeek.progress = w - WidgetPrefs.MIN_WEEK
        tvSizeWeekVal.text = "${w}sp"

        val st = WidgetPrefs.getStatsSize(this)
        sbSizeStats.progress = st - WidgetPrefs.MIN_STATS
        tvSizeStatsVal.text = "${st}sp"

        val wt = WidgetPrefs.getWeatherSize(this)
        sbSizeWeather.progress = wt - WidgetPrefs.MIN_WEATHER
        tvSizeWeatherVal.text = "${wt}sp"

        val m = WidgetPrefs.getMsgTextSize(this)
        sbSizeMsg.progress = m - WidgetPrefs.MIN_MSG
        tvSizeMsgVal.text = "${m}sp"

        val corner = WidgetPrefs.getCornerLevel(this)
        sbCornerRadius.progress = corner
        tvCornerVal.text = CORNER_LABELS[corner]
    }

    private fun bindSizeSeekBar(
        seekBar: SeekBar,
        minVal: Int,
        labelView: TextView,
        onSave: (Int) -> Unit
    ) {
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val actual = minVal + progress
                labelView.text = "${actual}sp"
                if (fromUser) {
                    onSave(actual)
                    applyAndRefreshAll()
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
    }

    private fun createSamplePreviewImage(): String {
        return try {
            val dir = File(cacheDir, "notif_pics").apply { mkdirs() }
            val file = File(dir, "sample_preview_card.jpg")
            val w = 640
            val h = 360
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(
                        Color.parseColor("#1D4ED8"),
                        Color.parseColor("#4F46E5"),
                        Color.parseColor("#0EA5E9")
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 30f
                isFakeBoldText = true
            }
            canvas.drawText("Ảnh xem trước trong ngăn xếp V11", 36f, 175f, txtPaint)
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E0F2FE")
                textSize = 20f
            }
            canvas.drawText("Nhấn giữ tin nhắn để xem phóng to + nội dung", 36f, 220f, subPaint)
            FileOutputStream(file).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            file.absolutePath
        } catch (_: Exception) {
            ""
        }
    }

    private fun populateAppPickerList() {
        allCandidateApps = AppIconHelper.listCandidateApps(this)
        renderFilteredApps(etFilterApps.text?.toString().orEmpty())
        refreshSelectedAppsSummary()
    }

    private fun refreshSelectedAppsSummary() {
        val enabled = WidgetPrefs.getEnabledPackages(this)
        if (enabled.isEmpty()) {
            tvSelectedAppsSummary.text = "Đang hiện: Chưa bật ứng dụng nào"
            tvSelectedAppsSummary.setTextColor(Color.parseColor("#FB923C"))
        } else {
            val names = enabled.map { AppIconHelper.getAppLabel(this, it) }
            tvSelectedAppsSummary.text = "Đang hiện (${names.size}): ${names.joinToString(", ")}"
            tvSelectedAppsSummary.setTextColor(Color.parseColor("#4ADE80"))
        }
    }

    private fun renderFilteredApps(query: String) {
        containerChatAppsList.removeAllViews()
        val q = query.trim().lowercase(Locale.getDefault())
        val filtered = if (q.isEmpty()) {
            allCandidateApps
        } else {
            allCandidateApps.filter {
                it.appName.lowercase(Locale.getDefault()).contains(q) ||
                    it.packageName.lowercase(Locale.getDefault()).contains(q)
            }
        }

        val enabledSet = WidgetPrefs.getEnabledPackages(this)
        val density = resources.displayMetrics.density
        val padH = (10 * density).toInt()
        val padV = (7 * density).toInt()
        val iconPx = (32 * density).toInt()
        val marginB = (6 * density).toInt()

        for (app in filtered) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_msg_row)
                setPadding(padH, padV, padH, padV)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = marginB
                }
            }

            val ivIcon = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
                scaleType = ImageView.ScaleType.FIT_CENTER
                if (app.iconBitmap != null) {
                    setImageBitmap(app.iconBitmap)
                }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (10 * density).toInt()
                }
            }

            val tvName = TextView(this).apply {
                text = app.appName
                setTextColor(Color.WHITE)
                textSize = 13.5f
                maxLines = 1
            }

            val tvPkg = TextView(this).apply {
                text = app.packageName
                setTextColor(Color.parseColor("#80FFFFFF"))
                textSize = 10f
                maxLines = 1
            }

            textCol.addView(tvName)
            textCol.addView(tvPkg)

            val sw = SwitchCompat(this).apply {
                isChecked = app.packageName in enabledSet
                setOnCheckedChangeListener { _, isChecked ->
                    WidgetPrefs.setAppEnabled(this@MainActivity, app.packageName, isChecked)
                    refreshSelectedAppsSummary()
                    ChatNotificationService.syncActiveNotificationsIfConnected()
                    GlassWidgetProvider.updateAllWidgets(this@MainActivity)
                }
            }

            row.setOnClickListener { sw.toggle() }
            row.addView(ivIcon)
            row.addView(textCol)
            row.addView(sw)
            containerChatAppsList.addView(row)
        }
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

        // Mở rộng / thu gọn mục KÍCH THƯỚC & GÓC
        headerSizesSection.setOnClickListener {
            val isOpen = bodySizesSection.visibility == View.VISIBLE
            bodySizesSection.visibility = if (isOpen) View.GONE else View.VISIBLE
            tvSizesArrow.text = if (isOpen) "▼" else "▲"
        }

        bindSizeSeekBar(sbSizeClock, WidgetPrefs.MIN_CLOCK, tvSizeClockVal) {
            WidgetPrefs.setClockSize(this, it)
        }
        bindSizeSeekBar(sbSizeDate, WidgetPrefs.MIN_DATE, tvSizeDateVal) {
            WidgetPrefs.setDateSize(this, it)
        }
        bindSizeSeekBar(sbSizePills, WidgetPrefs.MIN_PILLS, tvSizePillsVal) {
            WidgetPrefs.setPillsSize(this, it)
        }
        bindSizeSeekBar(sbSizeWeek, WidgetPrefs.MIN_WEEK, tvSizeWeekVal) {
            WidgetPrefs.setWeekSize(this, it)
        }
        bindSizeSeekBar(sbSizeStats, WidgetPrefs.MIN_STATS, tvSizeStatsVal) {
            WidgetPrefs.setStatsSize(this, it)
        }
        bindSizeSeekBar(sbSizeWeather, WidgetPrefs.MIN_WEATHER, tvSizeWeatherVal) {
            WidgetPrefs.setWeatherSize(this, it)
        }
        bindSizeSeekBar(sbSizeMsg, WidgetPrefs.MIN_MSG, tvSizeMsgVal) {
            WidgetPrefs.setMsgTextSize(this, it)
        }

        sbCornerRadius.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val lvl = progress.coerceIn(0, 2)
                tvCornerVal.text = CORNER_LABELS[lvl]
                if (fromUser) {
                    WidgetPrefs.setCornerLevel(this@MainActivity, lvl)
                    applyAndRefreshAll()
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        findViewById<Button>(R.id.btn_reset_sizes).setOnClickListener {
            WidgetPrefs.resetSizesToDefault(this)
            syncSizeSlidersUi()
            applyAndRefreshAll()
            Toast.makeText(this, "Đã đặt lại kích thước & bo góc mặc định!", Toast.LENGTH_SHORT).show()
        }

        navPermissions.setOnClickListener { switchBottomPage(0) }
        navWeather.setOnClickListener { switchBottomPage(1) }
        navCustomize.setOnClickListener { switchBottomPage(2) }
        navMessages.setOnClickListener { switchBottomPage(3) }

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
                    WidgetPrefs.setUseGpsAuto(this, false)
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
        findViewById<Button>(R.id.btn_weather_always_perm).setOnClickListener { requestAlwaysAllowLocation() }
        findViewById<Button>(R.id.btn_location_always).setOnClickListener { requestAlwaysAllowLocation() }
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

        etFilterApps.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderFilteredApps(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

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
        syncSizeSlidersUi()
        populateAppPickerList()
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

        val clockSp = WidgetPrefs.getClockSize(this).toFloat()
        val dateSp = WidgetPrefs.getDateSize(this).toFloat()
        previewClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, (clockSp * 0.78f).coerceIn(20f, 38f))
        previewSec.setTextSize(TypedValue.COMPLEX_UNIT_SP, (clockSp * 0.32f).coerceIn(10f, 16f))
        previewDateLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, (dateSp * 0.88f).coerceIn(9f, 15f))

        previewClock.setTextColor(primary)
        previewSec.setTextColor(secondary)
        previewSec.visibility = if (WidgetPrefs.isShowSeconds(this)) View.VISIBLE else View.GONE
        previewStatsLine.setTextColor(secondary)
        previewDateLine.setTextColor(secondary)

        val stats = SystemInfoHelper.collect(this)
        val weather = WeatherHelper.getCached(this)
        if (weather != null) {
            ivPreviewWeather.setImageResource(
                WeatherHelper.iconResForCode(weather.weatherCode, weather.isDay)
            )
        } else {
            ivPreviewWeather.setImageResource(R.drawable.ic_wx_partly_day)
        }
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
    }

    private fun refreshPermissionUi() {
        val granted = ChatNotificationService.isPermissionGranted(this)
        if (granted) {
            tvPermissionStatus.text = "Thông báo: Đã bật (Sẵn sàng nhận Mess & Zalo)"
            tvPermissionStatus.setTextColor(Color.parseColor("#4ADE80"))
        } else {
            tvPermissionStatus.text = "Thông báo: Chưa bật quyền đọc tin nhắn"
            tvPermissionStatus.setTextColor(Color.parseColor("#FB923C"))
        }

        val hasFg = WeatherHelper.hasForegroundLocation(this)
        val hasBg = WeatherHelper.hasBackgroundLocation(this)
        when {
            hasBg -> {
                tvLocationPermStatus.text = "Vị trí nền: Đã bật 'Luôn cho phép'"
                tvLocationPermStatus.setTextColor(Color.parseColor("#4ADE80"))
                tvWeatherLocPerm.text = "Quyền vị trí thời tiết: Đã bật 'Luôn cho phép' ✓"
                tvWeatherLocPerm.setTextColor(Color.parseColor("#4ADE80"))
                btnWeatherAlwaysPerm.text = "Đã bật Vị trí 'Luôn cho phép' (Bấm để kiểm tra)"
            }
            hasFg -> {
                tvLocationPermStatus.text = "Vị trí nền: Chỉ khi dùng app (Bấm nút dưới chọn 'Luôn cho phép')"
                tvLocationPermStatus.setTextColor(Color.parseColor("#FACC15"))
                tvWeatherLocPerm.text = "Quyền vị trí thời tiết: Chỉ khi dùng app (Chưa bật nền)"
                tvWeatherLocPerm.setTextColor(Color.parseColor("#FACC15"))
                btnWeatherAlwaysPerm.text = "Mở Quyền Vị trí -> Chọn 'Luôn cho phép'"
            }
            else -> {
                tvLocationPermStatus.text = "Vị trí nền: Chưa cấp quyền vị trí"
                tvLocationPermStatus.setTextColor(Color.parseColor("#FB923C"))
                tvWeatherLocPerm.text = "Quyền vị trí thời tiết: Chưa cấp quyền"
                tvWeatherLocPerm.setTextColor(Color.parseColor("#FB923C"))
                btnWeatherAlwaysPerm.text = "Bật Vị trí 'Luôn cho phép' (Cập nhật thời tiết nền)"
            }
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
        if (!WeatherHelper.hasForegroundLocation(this)) {
            pendingAskBackgroundLocation = false
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                REQ_LOCATION
            )
            return
        }
        applyLastKnownLocation()
    }

    private fun requestAlwaysAllowLocation() {
        if (!WeatherHelper.hasForegroundLocation(this)) {
            pendingAskBackgroundLocation = true
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                REQ_LOCATION
            )
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !WeatherHelper.hasBackgroundLocation(this)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Toast.makeText(
                    this,
                    "Hãy chọn 'Luôn cho phép' trong màn hình Quyền vị trí để tự cập nhật thời tiết khi tắt màn hình!",
                    Toast.LENGTH_LONG
                ).show()
            }
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
                REQ_BG_LOCATION
            )
            return
        }
        WidgetPrefs.setUseGpsAuto(this, true)
        applyLastKnownLocation()
        Toast.makeText(this, "Đã bật quyền Vị trí 'Luôn cho phép'!", Toast.LENGTH_SHORT).show()
    }

    private fun openAppLocationSettings() {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            Toast.makeText(
                this,
                "Vào mục Quyền -> Vị trí -> chọn 'Luôn cho phép'",
                Toast.LENGTH_LONG
            ).show()
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    @SuppressLint("MissingPermission")
    private fun applyLastKnownLocation() {
        val loc = WeatherHelper.getBestLastLocation(this)
        if (loc != null) {
            WidgetPrefs.setUseGpsAuto(this, true)
            tvWeatherStatus.text = "Đang định vị & tải thời tiết..."
            Thread {
                val placeName = WeatherHelper.resolveVietnamesePlaceName(this, loc.latitude, loc.longitude)
                WidgetPrefs.setWeatherLocation(this, placeName, loc.latitude, loc.longitude)
                val data = WeatherHelper.fetchAndSaveSync(this)
                runOnUiThread {
                    refreshWeatherStatusUi()
                    refreshLivePreview()
                    GlassWidgetProvider.updateAllWidgets(this)
                    if (data != null) {
                        Toast.makeText(
                            this,
                            "Đã cập nhật vị trí: ${data.cityName} (${data.currentTemp}°C • ${data.conditionText})",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }.start()
        } else {
            Toast.makeText(
                this,
                "Chưa lấy được tọa độ GPS. Hãy bật Vị trí trên thanh trạng thái hoặc nhập tên thành phố.",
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
        when (requestCode) {
            REQ_LOCATION -> {
                if (WeatherHelper.hasForegroundLocation(this)) {
                    refreshPermissionUi()
                    if (pendingAskBackgroundLocation &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                        !WeatherHelper.hasBackgroundLocation(this)
                    ) {
                        pendingAskBackgroundLocation = false
                        requestAlwaysAllowLocation()
                    } else {
                        pendingAskBackgroundLocation = false
                        applyLastKnownLocation()
                    }
                }
            }
            REQ_BG_LOCATION -> {
                refreshPermissionUi()
                if (WeatherHelper.hasBackgroundLocation(this)) {
                    WidgetPrefs.setUseGpsAuto(this, true)
                    applyLastKnownLocation()
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(
                        this,
                        Manifest.permission.ACCESS_BACKGROUND_LOCATION
                    )
                ) {
                    openAppLocationSettings()
                }
            }
        }
    }
}
