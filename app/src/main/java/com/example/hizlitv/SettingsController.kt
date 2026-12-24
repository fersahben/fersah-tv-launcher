package com.example.hizlitv

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

class SettingsController(
    private val activity: Activity,
    private val root: View,
    private val prefs: LauncherPrefs,
    private val callbacks: Callbacks
) {
    interface Callbacks {
        fun getClockText(): String
        fun getShortDateText(): String
        fun getWeatherShortText(): String
        fun getGreetingText(): String
        fun getNetworkLabel(): String
        fun getTotalAppCount(): Int
        fun getHiddenAppCount(): Int
        fun onOpenSpeedTest()
        fun onOpenSystemBooster()
        fun onOpenAmbientMode()
        fun onCloseSettings()
        fun onOpenHiddenApps()
        fun onOpenEditName()
        fun onCycleWallpaper()
        fun onToggleAutoRotateWallpaper()
        fun onToggleInfoCards()
        fun onToggleDockRows()
        fun onCycleOpenOnStart()
        fun onCycleSleepTimer()
        fun getSleepTimerLabel(): String
        fun onOpenBluetoothConnect()
        fun onSwitchTvInput(inputId: String)
        fun onExportBackup()
        fun onImportBackup()
        fun onOpenSetupWizard()
        fun onCheckUpdates()
        fun onOpenAmbilight()
        fun onCycleCity()
        fun onLaunchPackage(pkg: String)
        fun onOpenSystemAction(primary: String, fallback: String)
        fun onResetOrder()
    }

    private enum class Category(val title: String, val subtitle: String, val iconRes: Int) {
        NETWORK("Ağ ve İnternet", "Bağlantı ve hız testi", R.drawable.ic_wifi),
        DISPLAY_SOUND("Ekran ve Ses", "Görüntü, ses ve ortam modu", R.drawable.ic_sound),
        APPS("Uygulamalar", "Yönetim, gizleme ve sıralama", R.drawable.ic_apps_grid),
        INPUTS("Girişler / HDMI", "Canlı TV ve medya kaynakları", R.drawable.ic_tv_input),
        HOME("Ana Ekran", "Görünüm ve düzen", R.drawable.ic_sliders),
        DEVICE("Cihaz / Depolama ve RAM", "Hızlandırıcı ve bellek durumu", R.drawable.ic_sparkle),
        BLUETOOTH("Bluetooth ve Kumanda", "Aksesuarlar ve cihaz erişimi", R.drawable.ic_bluetooth),
        ABOUT("Hakkında", "Cihaz ve launcher bilgisi", R.drawable.ic_cloud),
        TV_SETTINGS("TV ayarları", "Android TV sistem menüsü", R.drawable.ic_settings)
    }

    private data class SettingRow(
        val title: String,
        val desc: String,
        val badge: String? = null,
        val toggleState: Boolean? = null,
        val onClick: (() -> Unit)? = null
    )

    private data class DetailRowHolder(
        val root: View,
        val tvTitle: TextView,
        val tvDesc: TextView,
        val tvBadge: TextView,
        val tvChevron: TextView,
        var onClick: (() -> Unit)?
    )

    private val tvTopClock: TextView = root.findViewById(R.id.tvSetTopClock)
    private val tvTopDate: TextView = root.findViewById(R.id.tvSetTopDate)
    private val tvTopWeather: TextView = root.findViewById(R.id.tvSetTopWeather)
    private val tvTopGreeting: TextView = root.findViewById(R.id.tvSetTopGreeting)
    private val tvTopAvatar: TextView = root.findViewById(R.id.tvSetTopAvatar)
    private val tvBreadcrumb: TextView = root.findViewById(R.id.tvSetBreadcrumb)
    private val tvPanelTitle: TextView = root.findViewById(R.id.tvSetPanelTitle)
    private val tvPanelSub: TextView = root.findViewById(R.id.tvSetPanelSub)
    private val navList: LinearLayout = root.findViewById(R.id.settingsNavList)
    private val detailScroll: ScrollView = root.findViewById(R.id.settingsDetailScroll)
    private val detailList: LinearLayout = root.findViewById(R.id.settingsDetailList)

    private val density = activity.resources.displayMetrics.density
    private val trLocale = Locale.forLanguageTag("tr-TR")
    private var selectedCategory: Category = Category.HOME
    private val navViews = LinkedHashMap<Category, View>()
    private val detailRowHolders = mutableListOf<DetailRowHolder>()
    private var renderedCategory: Category? = null
    private var suppressNavFocusChange: Boolean = false
    private var lastFocusedDetailIndex: Int = -1

    init {
        buildSidebar()
    }

    fun open(initialCategory: String? = null) {
        updateTopBar()
        selectedCategory = Category.HOME
        renderCategory(selectedCategory)
        root.visibility = View.VISIBLE
        root.alpha = 0f
        root.animate().alpha(1f).setDuration(150).start()
        navViews[selectedCategory]?.requestFocus()
    }

    fun close() {
        root.visibility = View.GONE
    }

    fun isVisible(): Boolean = root.visibility == View.VISIBLE

    fun refreshIfVisible() {
        if (!isVisible()) return
        updateTopBar()
        val rows = buildRowsFor(selectedCategory)
        if (renderedCategory == selectedCategory && rows.size == detailRowHolders.size) {
            // Update every row IN PLACE — zero view destruction, zero focus loss!
            tvPanelSub.text = "${selectedCategory.subtitle}  •  ${rows.size} ayar"
            rows.forEachIndexed { idx, item ->
                bindDetailRowHolder(detailRowHolders[idx], item)
            }
            return
        }

        val focusedDetailIdx = detailRowHolders.indexOfFirst { it.root.hasFocus() }
        val focusedNav = navViews.entries.firstOrNull { it.value.hasFocus() }?.key
        val savedScrollY = detailScroll.scrollY

        renderCategory(selectedCategory)

        detailScroll.post {
            detailScroll.scrollTo(0, savedScrollY)
            when {
                focusedDetailIdx >= 0 && focusedDetailIdx < detailRowHolders.size -> {
                    detailRowHolders[focusedDetailIdx].root.requestFocus()
                }
                lastFocusedDetailIndex >= 0 && lastFocusedDetailIndex < detailRowHolders.size && focusedNav == null -> {
                    detailRowHolders[lastFocusedDetailIndex].root.requestFocus()
                }
                focusedNav != null -> {
                    navViews[focusedNav]?.requestFocus()
                }
            }
        }
    }

    private fun updateTopBar() {
        tvTopClock.text = callbacks.getClockText()
        tvTopDate.text = callbacks.getShortDateText()
        tvTopWeather.text = callbacks.getWeatherShortText()
        tvTopGreeting.text = callbacks.getGreetingText()
        val name = prefs.getUserName()
        tvTopAvatar.text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "H"
    }

    private fun buildSidebar() {
        navList.removeAllViews()
        navViews.clear()

        for (cat in Category.entries) {
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isFocusable = true
                isClickable = true
                setBackgroundResource(R.drawable.bg_settings_nav_item)
                val hPad = (12 * density).toInt()
                val vPad = (6 * density).toInt()
                setPadding(hPad, vPad, hPad, vPad)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (2 * density).toInt()
                }
            }

            val iconWrap = LinearLayout(activity).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams((26 * density).toInt(), (26 * density).toInt())
                background = makeCircleBg(Color.parseColor("#26FFFFFF"))
            }
            val iv = ImageView(activity).apply {
                setImageResource(cat.iconRes)
                setColorFilter(Color.parseColor("#CBD5E1"))
                layoutParams = LinearLayout.LayoutParams((14 * density).toInt(), (14 * density).toInt())
            }
            iconWrap.addView(iv)

            val tv = TextView(activity).apply {
                text = cat.title
                textSize = 13f
                setTextColor(Color.parseColor("#E2E8F0"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (11 * density).toInt()
                }
            }

            val chevron = TextView(activity).apply {
                text = "›"
                textSize = 16f
                setTextColor(Color.parseColor("#0F172A"))
                visibility = View.INVISIBLE
            }

            row.addView(iconWrap)
            row.addView(tv)
            row.addView(chevron)

            row.setOnFocusChangeListener { _, hasFocus ->
                if (suppressNavFocusChange) return@setOnFocusChangeListener
                if (hasFocus) {
                    iconWrap.background = makeCircleBg(Color.parseColor("#0F172A"))
                    iv.setColorFilter(Color.WHITE)
                    tv.setTextColor(Color.parseColor("#0F172A"))
                    chevron.visibility = View.VISIBLE
                    if (selectedCategory != cat) {
                        selectedCategory = cat
                        lastFocusedDetailIndex = -1
                        renderCategory(cat)
                    }
                    updateSidebarSelectionStyles()
                } else {
                    chevron.visibility = View.INVISIBLE
                    updateSidebarSelectionStyles()
                }
            }

            row.setOnClickListener {
                if (cat == Category.TV_SETTINGS) {
                    callbacks.onOpenSystemAction(Settings.ACTION_SETTINGS, Settings.ACTION_SETTINGS)
                } else {
                    if (selectedCategory != cat) {
                        selectedCategory = cat
                        renderCategory(cat)
                    }
                    lastFocusedDetailIndex = 0
                    detailScroll.scrollTo(0, 0)
                    detailRowHolders.firstOrNull()?.root?.requestFocus()
                }
            }

            row.setOnKeyListener { _, keyCode, event ->
                if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    if (detailRowHolders.isNotEmpty()) {
                        lastFocusedDetailIndex = 0
                        detailRowHolders[0].root.requestFocus()
                        return@setOnKeyListener true
                    }
                }
                false
            }

            navViews[cat] = row
            navList.addView(row)
        }
    }

    private fun updateSidebarSelectionStyles() {
        for ((cat, view) in navViews) {
            val row = view as LinearLayout
            val iconWrap = row.getChildAt(0) as LinearLayout
            val iv = iconWrap.getChildAt(0) as ImageView
            val tv = row.getChildAt(1) as TextView
            val isFocused = row.hasFocus()
            val isSelected = (cat == selectedCategory)
            row.isSelected = isSelected && !isFocused

            if (!isFocused) {
                iconWrap.background = makeCircleBg(
                    if (isSelected) Color.parseColor("#40FFFFFF") else Color.parseColor("#20FFFFFF")
                )
                iv.setColorFilter(if (isSelected) Color.WHITE else Color.parseColor("#CBD5E1"))
                tv.setTextColor(if (isSelected) Color.WHITE else Color.parseColor("#CBD5E1"))
            }
        }
    }

    private fun renderCategory(cat: Category) {
        renderedCategory = cat
        tvBreadcrumb.text = "/ ${cat.title}"
        tvPanelTitle.text = cat.title
        updateSidebarSelectionStyles()

        val rows = buildRowsFor(cat)
        tvPanelSub.text = "${cat.subtitle}  •  ${rows.size} ayar"

        suppressNavFocusChange = true
        try {
            detailList.removeAllViews()
            detailRowHolders.clear()
            rows.forEachIndexed { idx, item ->
                val holder = createDetailRowHolder(idx, item)
                detailRowHolders.add(holder)
                detailList.addView(holder.root)
            }
        } finally {
            suppressNavFocusChange = false
        }
    }

    private fun createDetailRowHolder(index: Int, item: SettingRow): DetailRowHolder {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setBackgroundResource(R.drawable.bg_settings_row)
            val hPad = (16 * density).toInt()
            val vPad = (11 * density).toInt()
            setPadding(hPad, vPad, hPad, vPad)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = (7 * density).toInt()
            }
        }

        val textCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (14 * density).toInt()
            }
        }

        val tvTitle = TextView(activity).apply {
            textSize = 14f
            setTextColor(Color.WHITE)
        }
        val tvDesc = TextView(activity).apply {
            textSize = 11.5f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, (2 * density).toInt(), 0, 0)
        }
        textCol.addView(tvTitle)
        textCol.addView(tvDesc)
        row.addView(textCol)

        val tvBadge = TextView(activity).apply {
            textSize = 11.5f
            val bpH = (12 * density).toInt()
            val bpV = (5 * density).toInt()
            setPadding(bpH, bpV, bpH, bpV)
        }
        val tvChevron = TextView(activity).apply {
            text = "›"
            textSize = 17f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding((8 * density).toInt(), 0, 0, 0)
        }
        row.addView(tvBadge)
        row.addView(tvChevron)

        val holder = DetailRowHolder(row, tvTitle, tvDesc, tvBadge, tvChevron, item.onClick)
        bindDetailRowHolder(holder, item)

        row.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                lastFocusedDetailIndex = index
            }
        }

        row.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                lastFocusedDetailIndex = -1
                navViews[selectedCategory]?.requestFocus()
                return@setOnKeyListener true
            }
            false
        }

        row.setOnClickListener {
            lastFocusedDetailIndex = index
            holder.onClick?.invoke()
            refreshIfVisible()
        }
        return holder
    }

    private fun bindDetailRowHolder(holder: DetailRowHolder, item: SettingRow) {
        holder.onClick = item.onClick
        holder.tvTitle.text = item.title
        holder.tvDesc.text = item.desc

        if (item.toggleState != null) {
            val isOn = item.toggleState
            holder.tvBadge.visibility = View.VISIBLE
            holder.tvBadge.text = if (isOn) "Açık  ●" else "○  Kapalı"
            holder.tvBadge.setTextColor(if (isOn) Color.parseColor("#052E16") else Color.parseColor("#CBD5E1"))
            holder.tvBadge.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 16f * density
                setColor(if (isOn) Color.parseColor("#34D399") else Color.parseColor("#334155"))
            }
            holder.tvChevron.visibility = View.GONE
        } else {
            if (!item.badge.isNullOrEmpty()) {
                holder.tvBadge.visibility = View.VISIBLE
                holder.tvBadge.text = item.badge
                holder.tvBadge.setTextColor(Color.parseColor("#E2E8F0"))
                holder.tvBadge.setBackgroundResource(R.drawable.bg_settings_badge)
            } else {
                holder.tvBadge.visibility = View.GONE
            }
            holder.tvChevron.visibility = if (item.onClick != null) View.VISIBLE else View.GONE
        }
    }

    private fun buildRowsFor(cat: Category): List<SettingRow> = when (cat) {
        Category.HOME -> {
            val isDefaultHome = isCurrentDefaultLauncher()
            listOf(
                SettingRow(
                    title = "Varsayılan ana ekran",
                    desc = "Kumandadan Home tuşuna basınca FeRSaH açılsın",
                    badge = if (isDefaultHome) "FeRSaH" else "Başka launcher",
                    onClick = {
                        callbacks.onOpenSystemAction(Settings.ACTION_HOME_SETTINGS, Settings.ACTION_SETTINGS)
                    }
                ),
                SettingRow(
                    title = "Home tuşu koruması (Kısa / Uzun bas)",
                    desc = "Kısa basma: FeRSaH • Uzun basma: Kontrol Merkezi",
                    badge = if (isHomeServiceEnabled()) "Aktif" else "Kapalı",
                    onClick = {
                        callbacks.onOpenSystemAction(Settings.ACTION_ACCESSIBILITY_SETTINGS, Settings.ACTION_SETTINGS)
                    }
                ),
                SettingRow(
                    title = "Dock satır sayısı",
                    desc = "1 satır (11 ikon, ultra sade) veya 2 satır (22 ikon)",
                    badge = if (prefs.getDockRows() == 1) "1 Satır" else "2 Satır",
                    onClick = { callbacks.onToggleDockRows() }
                ),
                SettingRow(
                    title = "Açılışta otomatik uygulama",
                    desc = "TV ilk açıldığında doğrudan seçili uygulamayı başlat",
                    badge = prefs.getOpenOnStartLabel(),
                    onClick = { callbacks.onCycleOpenOnStart() }
                ),
                SettingRow(
                    title = "Duvar kağıdı",
                    desc = "Ana ekran ve Kontrol Merkezi arka plan temasını değiştir",
                    badge = LauncherPrefs.WALLPAPER_NAMES[prefs.getWallpaperIndex()],
                    onClick = { callbacks.onCycleWallpaper() }
                ),
                SettingRow(
                    title = "Otomatik duvar kağıdı (1 dk)",
                    desc = "6 Mavi Vatan duvar kağıdını her 1 dakikada bir otomatik değiştir",
                    toggleState = prefs.isAutoRotateWallpaper(),
                    onClick = { callbacks.onToggleAutoRotateWallpaper() }
                ),
                SettingRow(
                    title = "Ana ekran bilgi kartları",
                    desc = "Hava durumu, Sözcü Son Dakika ve Sistem/RAM kartlarını ana ekranda göster",
                    toggleState = prefs.isShowCards(),
                    onClick = { callbacks.onToggleInfoCards() }
                ),
                SettingRow(
                    title = "Karşılama ismi",
                    desc = "Üst barda saate göre gösterilen kişisel karşılama metni",
                    badge = prefs.getUserName().ifBlank { "İsimsiz" },
                    onClick = { callbacks.onOpenEditName() }
                ),
                SettingRow(
                    title = "Hava durumu şehri",
                    desc = "Üst bar ve hava durumu kartında gösterilen şehir",
                    badge = WeatherNewsService.CITIES[prefs.getCityIndex()].name,
                    onClick = { callbacks.onCycleCity() }
                ),
                SettingRow(
                    title = "Kurulum sihirbazını tekrar çalıştır",
                    desc = "İlk kurulum adımlarını baştan gözden geçir",
                    badge = "Başlat",
                    onClick = {
                        callbacks.onCloseSettings()
                        callbacks.onOpenSetupWizard()
                    }
                )
            )
        }

        Category.NETWORK -> {
            val net = callbacks.getNetworkLabel()
            val ip = SpeedTestRunner.getLocalIpAddress()
            listOf(
                SettingRow(
                    title = "⚡ İnternet Hız Testi",
                    desc = "Canlı Ping, Jitter, İndirme (Mbps) ve Yükleme hızını ölç",
                    badge = "Başlat",
                    onClick = { callbacks.onOpenSpeedTest() }
                ),
                SettingRow(
                    title = "Bağlantı durumu",
                    desc = "Yerel IP adresi: $ip",
                    badge = net,
                    onClick = { callbacks.onOpenSystemAction(Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_SETTINGS) }
                ),
                SettingRow(
                    title = "Wi-Fi ve Ağ Ayarları",
                    desc = "Kablosuz ağları yönet, proxy ve IP ayarlarını düzenle",
                    badge = "Aç",
                    onClick = { callbacks.onOpenSystemAction(Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_SETTINGS) }
                )
            )
        }

        Category.DISPLAY_SOUND -> {
            val animScale = try {
                Settings.Global.getFloat(activity.contentResolver, Settings.Global.WINDOW_ANIMATION_SCALE, 1.0f)
            } catch (_: Exception) {
                1.0f
            }
            listOf(
                SettingRow(
                    title = "🌈 Philips Ambilight Kontrolü",
                    desc = "Video takibi, ses takibi, sabit ortam renkleri ve aç/kapat",
                    badge = "Aç",
                    onClick = { callbacks.onOpenAmbilight() }
                ),
                SettingRow(
                    title = "Uyku zamanlayıcısı",
                    desc = "Belirlenen süre sonunda otomatik Ortam Modu / uyku başlat",
                    badge = callbacks.getSleepTimerLabel(),
                    onClick = { callbacks.onCycleSleepTimer() }
                ),
                SettingRow(
                    title = "Ortam Modu (Ekran Koruyucu)",
                    desc = "Sadece manzara duvar kağıdı ve büyük saat göster",
                    badge = "Başlat",
                    onClick = {
                        callbacks.onCloseSettings()
                        callbacks.onOpenAmbientMode()
                    }
                ),
                SettingRow(
                    title = "Ses ayarları",
                    desc = "TV hoparlörü, dijital çıkış ve sistem sesleri",
                    badge = "Aç",
                    onClick = { callbacks.onOpenSystemAction(Settings.ACTION_SOUND_SETTINGS, Settings.ACTION_SETTINGS) }
                ),
                SettingRow(
                    title = "Ekran ve görüntü ayarları",
                    desc = "Çözünürlük, parlaklık ve Android görüntü seçenekleri",
                    badge = "Aç",
                    onClick = { callbacks.onOpenSystemAction(Settings.ACTION_DISPLAY_SETTINGS, Settings.ACTION_SETTINGS) }
                ),
                SettingRow(
                    title = "Sistem animasyon ölçeği",
                    desc = "0.5x veya kapalı değerler eski TV'lerde menüleri ciddi hızlandırır",
                    badge = "${animScale}x"
                )
            )
        }

        Category.APPS -> {
            val hidden = callbacks.getHiddenAppCount()
            listOf(
                SettingRow(
                    title = "Gizli uygulamalar",
                    desc = "Dock'tan gizlenen uygulamaları görüntüle veya geri aç",
                    badge = if (hidden == 0) "Yok" else "$hidden gizli",
                    onClick = { callbacks.onOpenHiddenApps() }
                ),
                SettingRow(
                    title = "Tüm uygulamaları yönet",
                    desc = "Android uygulama yöneticisinde önbellek temizle, durdur veya kaldır",
                    badge = "${callbacks.getTotalAppCount()} uygulama",
                    onClick = {
                        callbacks.onOpenSystemAction(
                            Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS,
                            Settings.ACTION_SETTINGS
                        )
                    }
                ),
                SettingRow(
                    title = "Ayarları yedekle (JSON)",
                    desc = "Favoriler, gizli uygulamalar ve tüm tercihleri cihaza kaydet",
                    badge = "Yedekle",
                    onClick = { callbacks.onExportBackup() }
                ),
                SettingRow(
                    title = "Yedekten geri yükle",
                    desc = "Daha önce kaydedilen FeRSaH ayarlarını geri yükle",
                    badge = "Geri Yükle",
                    onClick = { callbacks.onImportBackup() }
                ),
                SettingRow(
                    title = "Favori sırasını varsayılana sıfırla",
                    desc = "Dock üzerindeki sabitlenmiş uygulama sırasını baştan oluşturur",
                    badge = "Sıfırla",
                    onClick = { callbacks.onResetOrder() }
                )
            )
        }

        Category.INPUTS -> {
            val rows = mutableListOf<SettingRow>()
            val hwInputs = TvInputHelper.getHardwareInputs(activity)
            for (src in hwInputs) {
                rows.add(
                    SettingRow(
                        title = src.label,
                        desc = "Doğrudan ${src.label} girişine geç",
                        badge = src.stateLabel,
                        onClick = {
                            callbacks.onCloseSettings()
                            callbacks.onSwitchTvInput(src.id)
                        }
                    )
                )
            }
            rows.add(
                SettingRow(
                    title = "Canlı TV (Philips PlayTV)",
                    desc = "Uydu / anten TV yayınına doğrudan geçiş yap",
                    badge = "Aç",
                    onClick = {
                        callbacks.onCloseSettings()
                        callbacks.onLaunchPackage("org.droidtv.playtv")
                    }
                )
            )
            rows.add(
                SettingRow(
                    title = "USB / Medya Gezgini",
                    desc = "Bağlı USB bellek veya ağ medyalarını görüntüle",
                    badge = "Aç",
                    onClick = {
                        callbacks.onCloseSettings()
                        callbacks.onLaunchPackage("org.droidtv.contentexplorer")
                    }
                )
            )
            rows
        }

        Category.DEVICE -> {
            val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mem = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mem)
            val availMb = mem.availMem / (1024L * 1024L)
            val totalMb = mem.totalMem / (1024L * 1024L)

            val stat = StatFs(Environment.getDataDirectory().path)
            val freeGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
            val totalGb = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)

            listOf(
                SettingRow(
                    title = "🚀 Sistem Hızlandırıcı",
                    desc = "Arka plan servislerini durdur, önbelleği temizle ve RAM kazan",
                    badge = "Optimize Et",
                    onClick = { callbacks.onOpenSystemBooster() }
                ),
                SettingRow(
                    title = "Bellek (RAM) durumu",
                    desc = "Toplam $totalMb MB bellekten şu an $availMb MB boşta",
                    badge = "$availMb MB boş",
                    onClick = { callbacks.onOpenSystemBooster() }
                ),
                SettingRow(
                    title = "Dahili depolama",
                    desc = String.format(trLocale, "%.1f GB boş / %.1f GB toplam", freeGb, totalGb),
                    badge = String.format(trLocale, "%.1f GB boş", freeGb),
                    onClick = {
                        callbacks.onOpenSystemAction(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, Settings.ACTION_SETTINGS)
                    }
                )
            )
        }

        Category.BLUETOOTH -> {
            val pairedCount = BluetoothHelper.getPairedDevices().size
            listOf(
                SettingRow(
                    title = "Hızlı Bluetooth Bağlan / Kes",
                    desc = "Eşleşmiş kulaklık veya hoparlöre tek tıkla bağlan",
                    badge = if (pairedCount > 0) "$pairedCount cihaz" else "Eşleşmiş yok",
                    onClick = { callbacks.onOpenBluetoothConnect() }
                ),
                SettingRow(
                    title = "Bluetooth sistem ayarları",
                    desc = "Yeni kumanda, kulaklık veya hoparlör eşleştir",
                    badge = "Aç",
                    onClick = { callbacks.onOpenSystemAction(Settings.ACTION_BLUETOOTH_SETTINGS, Settings.ACTION_SETTINGS) }
                ),
                SettingRow(
                    title = "Erişilebilirlik",
                    desc = "Home tuşu koruması ve servis izinleri",
                    badge = "Aç",
                    onClick = { callbacks.onOpenSystemAction(Settings.ACTION_ACCESSIBILITY_SETTINGS, Settings.ACTION_SETTINGS) }
                ),
                SettingRow(
                    title = "Tarih ve saat",
                    desc = "Saat dilimi ve otomatik ağ saati ayarları",
                    badge = "Aç",
                    onClick = { callbacks.onOpenSystemAction(Settings.ACTION_DATE_SETTINGS, Settings.ACTION_SETTINGS) }
                )
            )
        }

        Category.ABOUT -> listOf(
            SettingRow(
                title = "Güncellemeleri kontrol et (GitHub)",
                desc = "github.com/${UpdateChecker.GITHUB_OWNER}/${UpdateChecker.GITHUB_REPO} üzerinden yeni sürüm ara",
                badge = "Kontrol Et",
                onClick = { callbacks.onCheckUpdates() }
            ),
            SettingRow(
                title = "FeRSaH Launcher",
                desc = "Saf Android Views tabanlı ultra hafif TV arayüzü",
                badge = "v${UpdateChecker.getCurrentVersionName(activity)}"
            ),
            SettingRow(
                title = "TV Modeli",
                desc = "${Build.BRAND} ${Build.MODEL} (${Build.DEVICE})",
                badge = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm"
            ),
            SettingRow(
                title = "Android Sürümü",
                desc = "Android ${Build.VERSION.RELEASE} • API ${Build.VERSION.SDK_INT}",
                badge = "API ${Build.VERSION.SDK_INT}"
            ),
            SettingRow(
                title = "Ekran Çözünürlüğü",
                desc = "${activity.resources.displayMetrics.widthPixels} × ${activity.resources.displayMetrics.heightPixels}",
                badge = "${activity.resources.displayMetrics.densityDpi} dpi"
            )
        )

        Category.TV_SETTINGS -> listOf(
            SettingRow(
                title = "Android TV Sistem Ayarları",
                desc = "Cihazın yerleşik tüm sistem ayarlarını aç",
                badge = "Aç",
                onClick = { callbacks.onOpenSystemAction(Settings.ACTION_SETTINGS, Settings.ACTION_SETTINGS) }
            )
        )
    }

    private fun isCurrentDefaultLauncher(): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = activity.packageManager.resolveActivity(intent, 0)
        return res?.activityInfo?.packageName == activity.packageName
    }

    private fun isHomeServiceEnabled(): Boolean {
        return try {
            val enabled = Settings.Secure.getString(
                activity.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: ""
            enabled.contains(HomeKeyService::class.java.simpleName)
        } catch (_: Exception) {
            false
        }
    }

    private fun makeCircleBg(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }
}
