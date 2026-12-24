package com.example.hizlitv

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Rect
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {

    companion object {
        const val EXTRA_OPEN_CC = "open_control_center"
        private const val DOCK_COLUMNS = 11
        private const val STATUS_REFRESH_MS = 10_000L
        private const val WALLPAPER_ROTATE_MS = 60_000L
        private const val PHOTO_WALLPAPER_COUNT = 6
        private const val FEED_CACHE_MS = 30 * 60 * 1000L
        private var hasRunOpenOnStart = false
        private val SLEEP_OPTIONS_MIN = intArrayOf(0, 15, 30, 60, 90)
        private val LIVE_TV_PACKAGES = listOf(
            "org.droidtv.playtv",
            "org.droidtv.channels",
            "com.google.android.tv"
        )
        private val WALLPAPER_RES = intArrayOf(
            R.drawable.wp_mv_1,
            R.drawable.wp_mv_2,
            R.drawable.wp_mv_3,
            R.drawable.wp_mv_4,
            R.drawable.wp_mv_5,
            R.drawable.wp_mv_6,
            0 // pure dark gradient
        )
    }

    // Home views
    private lateinit var ivWallpaper: ImageView
    private lateinit var homeContent: View
    private lateinit var tvGreeting: TextView
    private lateinit var tvDateWeather: TextView
    private lateinit var topWeatherAnim: AnimatedWeatherView
    private lateinit var tvClock: TextView
    private lateinit var tvVpnBadge: TextView
    private lateinit var btnTopWallpaper: ImageButton
    private lateinit var btnTopSearch: ImageButton
    private lateinit var btnTopControlCenter: ImageButton

    // Middle glass info cards (3 equal-sized dynamic slots)
    private lateinit var cardsRow: View
    private lateinit var cardWeather: View
    private lateinit var cardWeatherAnim: AnimatedWeatherView
    private lateinit var tvCard1TagLeft: TextView
    private lateinit var tvCardWeatherCity: TextView
    private lateinit var tvCardWeatherMain: TextView
    private lateinit var tvCardWeatherSub: TextView
    private lateinit var cardNews: View
    private lateinit var tvCard2TagLeft: TextView
    private lateinit var tvCard2TagRight: TextView
    private lateinit var tvCardNewsTitle: TextView
    private lateinit var tvCardNewsNext: TextView
    private lateinit var cardSystem: View
    private lateinit var tvCard3TagLeft: TextView
    private lateinit var tvCardSysNet: TextView
    private lateinit var tvCardSysRam: TextView
    private lateinit var tvCardSysSub: TextView

    // Dock & tooltip
    private lateinit var dockContainer: View
    private lateinit var ivDockBlur: ImageView
    private lateinit var tooltipTrack: View
    private lateinit var tvDockTooltip: TextView
    private lateinit var rvDock: RecyclerView

    // Control Center overlay views
    private lateinit var controlCenterOverlay: View
    private lateinit var ivBlurredBg: ImageView
    private lateinit var btnCcClose: TextView
    private lateinit var tvSetWallpaperVal: TextView
    private lateinit var tvSetCardsVal: TextView
    private lateinit var tvSetCityVal: TextView
    private lateinit var tvSetHiddenVal: TextView
    private lateinit var tvCcNetVal: TextView
    private lateinit var tvCcSleepVal: TextView
    private lateinit var ramRingView: RamRingView
    private lateinit var tvCcRamVal: TextView
    private lateinit var ccWeatherAnim: AnimatedWeatherView
    private lateinit var tvCcWeatherNow: TextView
    private lateinit var tvCcWeatherDesc: TextView
    private lateinit var tvCcWeatherTomorrow: TextView
    private lateinit var tvCcWeatherTomorrowDesc: TextView

    // Ambient overlay views
    private lateinit var ambientOverlay: View
    private lateinit var tvAmbientClock: TextView
    private lateinit var tvAmbientDate: TextView

    // Booster modal views
    private lateinit var boosterOverlay: View
    private lateinit var tvBoostTitle: TextView
    private lateinit var tvBoostSubtitle: TextView
    private lateinit var pbBoost: ProgressBar
    private lateinit var boostChecklist: LinearLayout
    private lateinit var tvRamBefore: TextView
    private lateinit var tvRamAfter: TextView
    private lateinit var tvRamGained: TextView
    private lateinit var btnBoostOk: TextView

    // Speed Test modal views
    private lateinit var speedTestOverlay: View
    private lateinit var tvSpeedNetInfo: TextView
    private lateinit var tvSpeedPhase: TextView
    private lateinit var pbSpeed: ProgressBar
    private lateinit var tvSpeedBigVal: TextView
    private lateinit var tvSpeedPing: TextView
    private lateinit var tvSpeedJitter: TextView
    private lateinit var tvSpeedDown: TextView
    private lateinit var tvSpeedUp: TextView
    private lateinit var tvSpeedQuality: TextView
    private lateinit var btnSpeedRetry: TextView
    private lateinit var btnSpeedClose: TextView
    private var speedCancelled = AtomicBoolean(false)

    // Ambilight modal views
    private lateinit var ambilightOverlay: View
    private lateinit var tvAmbiStatus: TextView

    private lateinit var prefs: LauncherPrefs
    private lateinit var appCardsRepo: AppCardsRepository
    private lateinit var dockAdapter: DockAdapter
    private lateinit var settingsController: SettingsController
    private lateinit var setupWizardController: SetupWizardController

    private var focusedDockApp: AppEntry? = null
    private var activeAppCards: List<PreviewCardData>? = null

    private val executor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val trLocale = Locale.forLanguageTag("tr-TR")
    private val timeFormat = SimpleDateFormat("HH:mm", trLocale)
    private val dateFormat = SimpleDateFormat("d MMMM EEEE", trLocale)
    private val shortDateFormat = SimpleDateFormat("d MMMM EEE", trLocale)

    private var allApps: List<AppEntry> = emptyList()
    private var liveTvPackage: String? = null
    private var isReceiverRegistered = false
    private var hasRequestedInitialFocus = false

    private var currentWeather: WeatherInfo? = null
    private var headlines: List<String> = emptyList()
    private var headlineIdx = 0
    private var lastFeedFetchMs = 0L

    private var currentWallpaperBmp: Bitmap? = null
    private var currentBlurredBmp: Bitmap? = null
    private var currentDockBlurBmp: Bitmap? = null
    private var sleepDeadlineMs: Long = 0L
    private var sleepOptionIdx: Int = 0

    private val sleepTimerRunnable = Runnable {
        sleepDeadlineMs = 0L
        sleepOptionIdx = 0
        updateSleepLabels()
        openAmbientMode()
        Toast.makeText(this, "Uyku zamanlayıcısı doldu", Toast.LENGTH_LONG).show()
    }

    private val statusRunnable = object : Runnable {
        override fun run() {
            updateClockAndSystem()
            mainHandler.postDelayed(this, STATUS_REFRESH_MS)
        }
    }

    private val wallpaperRotateRunnable = object : Runnable {
        override fun run() {
            if (prefs.isAutoRotateWallpaper()) {
                val next = prefs.nextPhotoWallpaper(PHOTO_WALLPAPER_COUNT)
                applyWallpaper(next, animate = true)
                updateControlCenterLabels()
                settingsController.refreshIfVisible()
            }
            mainHandler.postDelayed(this, WALLPAPER_ROTATE_MS)
        }
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            loadInstalledApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = LauncherPrefs(this)
        appCardsRepo = AppCardsRepository(this)
        bindViews()
        setupTopBar()
        setupInfoCards()
        setupDock()
        setupControlCenter()
        setupSettingsScreen()
        setupSetupWizard()
        setupAmbientOverlay()
        setupBoosterAndSpeedModals()
        setupAmbilightModal()

        applyWallpaper(prefs.getWallpaperIndex())
        applyCardsVisibility()
        applyDockRows()
        registerPackageReceiver()
        loadInstalledApps()
        refreshWeatherAndNews(force = true)
        checkForUpdates(manual = false)

        if (!prefs.isSetupCompleted()) {
            openSetupWizard()
        } else if (intent?.getBooleanExtra(EXTRA_OPEN_CC, false) == true) {
            mainHandler.postDelayed({ openControlCenter() }, 200)
        } else if (!hasRunOpenOnStart) {
            hasRunOpenOnStart = true
            val startPkg = prefs.getOpenOnStart()
            if (startPkg.isNotBlank()) {
                mainHandler.postDelayed({ launchPackageByName(startPkg) }, 450)
            }
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent?.getBooleanExtra(EXTRA_OPEN_CC, false) == true) {
            openControlCenter()
        }
    }

    private fun bindViews() {
        ivWallpaper = findViewById(R.id.ivWallpaper)
        homeContent = findViewById(R.id.homeContent)
        tvGreeting = findViewById(R.id.tvGreeting)
        tvDateWeather = findViewById(R.id.tvDateWeather)
        topWeatherAnim = findViewById(R.id.topWeatherAnim)
        tvClock = findViewById(R.id.tvClock)
        tvVpnBadge = findViewById(R.id.tvVpnBadge)
        btnTopWallpaper = findViewById(R.id.btnTopWallpaper)
        btnTopSearch = findViewById(R.id.btnTopSearch)
        btnTopControlCenter = findViewById(R.id.btnTopControlCenter)

        cardsRow = findViewById(R.id.cardsRow)
        cardWeather = findViewById(R.id.cardWeather)
        cardWeatherAnim = findViewById(R.id.cardWeatherAnim)
        tvCard1TagLeft = findViewById(R.id.tvCard1TagLeft)
        tvCardWeatherCity = findViewById(R.id.tvCardWeatherCity)
        tvCardWeatherMain = findViewById(R.id.tvCardWeatherMain)
        tvCardWeatherSub = findViewById(R.id.tvCardWeatherSub)
        cardNews = findViewById(R.id.cardNews)
        tvCard2TagLeft = findViewById(R.id.tvCard2TagLeft)
        tvCard2TagRight = findViewById(R.id.tvCard2TagRight)
        tvCardNewsTitle = findViewById(R.id.tvCardNewsTitle)
        tvCardNewsNext = findViewById(R.id.tvCardNewsNext)
        cardSystem = findViewById(R.id.cardSystem)
        tvCard3TagLeft = findViewById(R.id.tvCard3TagLeft)
        tvCardSysNet = findViewById(R.id.tvCardSysNet)
        tvCardSysRam = findViewById(R.id.tvCardSysRam)
        tvCardSysSub = findViewById(R.id.tvCardSysSub)

        dockContainer = findViewById(R.id.dockContainer)
        ivDockBlur = findViewById(R.id.ivDockBlur)
        tooltipTrack = findViewById(R.id.tooltipTrack)
        tvDockTooltip = findViewById(R.id.tvDockTooltip)
        rvDock = findViewById(R.id.rvDock)

        val dockOutline = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val r = view.resources.displayMetrics.density * 26f
                outline.setRoundRect(0, 0, view.width, view.height, r)
            }
        }
        dockContainer.outlineProvider = dockOutline
        dockContainer.clipToOutline = true
        ivDockBlur.outlineProvider = dockOutline
        ivDockBlur.clipToOutline = true

        controlCenterOverlay = findViewById(R.id.controlCenterOverlay)
        ivBlurredBg = controlCenterOverlay.findViewById(R.id.ivBlurredBg)
        btnCcClose = controlCenterOverlay.findViewById(R.id.btnCcClose)
        tvSetWallpaperVal = controlCenterOverlay.findViewById(R.id.tvSetWallpaperVal)
        tvSetCardsVal = controlCenterOverlay.findViewById(R.id.tvSetCardsVal)
        tvSetCityVal = controlCenterOverlay.findViewById(R.id.tvSetCityVal)
        tvSetHiddenVal = controlCenterOverlay.findViewById(R.id.tvSetHiddenVal)
        tvCcNetVal = controlCenterOverlay.findViewById(R.id.tvCcNetVal)
        tvCcSleepVal = controlCenterOverlay.findViewById(R.id.tvCcSleepVal)
        ramRingView = controlCenterOverlay.findViewById(R.id.ramRingView)
        tvCcRamVal = controlCenterOverlay.findViewById(R.id.tvCcRamVal)
        ccWeatherAnim = controlCenterOverlay.findViewById(R.id.ccWeatherAnim)
        tvCcWeatherNow = controlCenterOverlay.findViewById(R.id.tvCcWeatherNow)
        tvCcWeatherDesc = controlCenterOverlay.findViewById(R.id.tvCcWeatherDesc)
        tvCcWeatherTomorrow = controlCenterOverlay.findViewById(R.id.tvCcWeatherTomorrow)
        tvCcWeatherTomorrowDesc = controlCenterOverlay.findViewById(R.id.tvCcWeatherTomorrowDesc)

        ambientOverlay = findViewById(R.id.ambientOverlay)
        tvAmbientClock = findViewById(R.id.tvAmbientClock)
        tvAmbientDate = findViewById(R.id.tvAmbientDate)

        boosterOverlay = findViewById(R.id.boosterOverlay)
        tvBoostTitle = boosterOverlay.findViewById(R.id.tvBoostTitle)
        tvBoostSubtitle = boosterOverlay.findViewById(R.id.tvBoostSubtitle)
        pbBoost = boosterOverlay.findViewById(R.id.pbBoost)
        boostChecklist = boosterOverlay.findViewById(R.id.boostChecklist)
        tvRamBefore = boosterOverlay.findViewById(R.id.tvRamBefore)
        tvRamAfter = boosterOverlay.findViewById(R.id.tvRamAfter)
        tvRamGained = boosterOverlay.findViewById(R.id.tvRamGained)
        btnBoostOk = boosterOverlay.findViewById(R.id.btnBoostOk)

        speedTestOverlay = findViewById(R.id.speedTestOverlay)
        tvSpeedNetInfo = speedTestOverlay.findViewById(R.id.tvSpeedNetInfo)
        tvSpeedPhase = speedTestOverlay.findViewById(R.id.tvSpeedPhase)
        pbSpeed = speedTestOverlay.findViewById(R.id.pbSpeed)
        tvSpeedBigVal = speedTestOverlay.findViewById(R.id.tvSpeedBigVal)
        tvSpeedPing = speedTestOverlay.findViewById(R.id.tvSpeedPing)
        tvSpeedJitter = speedTestOverlay.findViewById(R.id.tvSpeedJitter)
        tvSpeedDown = speedTestOverlay.findViewById(R.id.tvSpeedDown)
        tvSpeedUp = speedTestOverlay.findViewById(R.id.tvSpeedUp)
        tvSpeedQuality = speedTestOverlay.findViewById(R.id.tvSpeedQuality)
        btnSpeedRetry = speedTestOverlay.findViewById(R.id.btnSpeedRetry)
        btnSpeedClose = speedTestOverlay.findViewById(R.id.btnSpeedClose)

        ambilightOverlay = findViewById(R.id.ambilightOverlay)
        tvAmbiStatus = ambilightOverlay.findViewById(R.id.tvAmbiStatus)
    }

    private fun setupTopBar() {
        val circleFocus = View.OnFocusChangeListener { v, hasFocus ->
            val btn = v as ImageButton
            btn.setColorFilter(if (hasFocus) Color.parseColor("#0F172A") else Color.WHITE)
            val s = if (hasFocus) 1.12f else 1.0f
            v.animate().scaleX(s).scaleY(s).setDuration(90).start()
            if (hasFocus) {
                hideTooltip()
                showSystemInfoCards()
            }
        }
        btnTopWallpaper.onFocusChangeListener = circleFocus
        btnTopSearch.onFocusChangeListener = circleFocus
        btnTopControlCenter.onFocusChangeListener = circleFocus

        btnTopWallpaper.setOnClickListener {
            val next = prefs.cycleWallpaper()
            applyWallpaper(next)
            Toast.makeText(this, "Duvar Kağıdı: ${LauncherPrefs.WALLPAPER_NAMES[next]}", Toast.LENGTH_SHORT).show()
        }
        btnTopSearch.setOnClickListener { showSearchDialog() }
        btnTopControlCenter.setOnClickListener { openControlCenter() }
    }

    private fun setupInfoCards() {
        val cardFocus = View.OnFocusChangeListener { v, hasFocus ->
            val s = if (hasFocus) 1.03f else 1.0f
            v.animate().scaleX(s).scaleY(s).setDuration(100).start()
            v.z = if (hasFocus) 6f else 0f
            if (hasFocus) {
                hideTooltip()
                showSystemInfoCards()
            }
        }
        cardWeather.onFocusChangeListener = cardFocus
        cardNews.onFocusChangeListener = cardFocus
        cardSystem.onFocusChangeListener = cardFocus

        cardWeather.setOnClickListener {
            val cards = activeAppCards
            if (cards != null && cards.isNotEmpty()) {
                handlePreviewCardClick(cards[0])
            } else {
                prefs.cycleCity()
                refreshWeatherAndNews(force = true)
            }
        }
        cardWeather.setOnLongClickListener {
            val cards = activeAppCards
            if (cards != null && cards.isNotEmpty() && cards[0].isEditableSlot) {
                showEditPreviewSlotDialog(cards[0])
                true
            } else false
        }

        cardNews.setOnClickListener {
            val cards = activeAppCards
            if (cards != null && cards.size > 1) {
                handlePreviewCardClick(cards[1])
            } else if (headlines.isNotEmpty()) {
                showHeadlinesDialog()
            } else {
                refreshWeatherAndNews(force = true)
            }
        }
        cardNews.setOnLongClickListener {
            val cards = activeAppCards
            if (cards != null && cards.size > 1 && cards[1].isEditableSlot) {
                showEditPreviewSlotDialog(cards[1])
                true
            } else false
        }

        cardSystem.setOnClickListener {
            val cards = activeAppCards
            if (cards != null && cards.size > 2) {
                handlePreviewCardClick(cards[2])
            } else {
                openSystemBooster()
            }
        }
        cardSystem.setOnLongClickListener {
            val cards = activeAppCards
            if (cards != null && cards.size > 2 && cards[2].isEditableSlot) {
                showEditPreviewSlotDialog(cards[2])
                true
            } else false
        }
    }

    private fun setupDock() {
        dockAdapter = DockAdapter(
            pm = packageManager,
            executor = executor,
            onItemClick = { item -> handleDockClick(item) },
            onItemMenu = { appItem -> showAppMenu(appItem) },
            onItemFocused = { itemView, item ->
                showTooltipAbove(itemView, item.label)
                if (item is DockItem.AppShortcut) {
                    showCardsForApp(item.app)
                } else {
                    showSystemInfoCards()
                }
            }
        )

        rvDock.layoutManager = GridLayoutManager(this, DOCK_COLUMNS)
        rvDock.adapter = dockAdapter
        rvDock.setHasFixedSize(true)
        rvDock.setItemViewCacheSize(24)
        rvDock.itemAnimator = null
    }

    private fun setupControlCenter() {
        val tileFocus = View.OnFocusChangeListener { v, hasFocus ->
            val s = if (hasFocus) 1.04f else 1.0f
            v.animate().scaleX(s).scaleY(s).setDuration(90).start()
            v.z = if (hasFocus) 6f else 0f
        }

        val ids = intArrayOf(
            R.id.btnCcClose,
            R.id.settingBooster, R.id.settingSpeedTest,
            R.id.settingWallpaper, R.id.settingInfoCards,
            R.id.settingCity, R.id.settingHiddenApps, R.id.settingAllSettings,
            R.id.ccWifi, R.id.ccBluetooth, R.id.ccMemory, R.id.ccLiveTv,
            R.id.ccSound, R.id.ccDisplay, R.id.ccAmbient, R.id.ccSystemSettings,
            R.id.ccQuickTv, R.id.ccQuickWallpaper, R.id.ccQuickSettings, R.id.ccQuickSearch,
            R.id.ccWeatherPill
        )
        for (id in ids) {
            controlCenterOverlay.findViewById<View>(id)?.onFocusChangeListener = tileFocus
        }

        btnCcClose.setOnClickListener { closeControlCenter() }

        controlCenterOverlay.findViewById<View>(R.id.settingBooster).setOnClickListener {
            openSystemBooster()
        }

        controlCenterOverlay.findViewById<View>(R.id.settingSpeedTest).setOnClickListener {
            openSpeedTest()
        }

        controlCenterOverlay.findViewById<View>(R.id.settingWallpaper).setOnClickListener {
            val next = prefs.cycleWallpaper()
            applyWallpaper(next)
            updateControlCenterLabels()
        }

        controlCenterOverlay.findViewById<View>(R.id.settingInfoCards).setOnClickListener {
            prefs.toggleShowCards()
            applyCardsVisibility()
            updateControlCenterLabels()
        }

        controlCenterOverlay.findViewById<View>(R.id.settingAllSettings).setOnClickListener {
            closeControlCenter()
            openSettingsScreen()
        }

        controlCenterOverlay.findViewById<View>(R.id.settingCity).setOnClickListener {
            prefs.cycleCity()
            updateControlCenterLabels()
            refreshWeatherAndNews(force = true)
        }

        controlCenterOverlay.findViewById<View>(R.id.settingHiddenApps).setOnClickListener {
            showHiddenAppsDialog()
        }

        controlCenterOverlay.findViewById<View>(R.id.ccWifi).setOnClickListener {
            openSystemAction(Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_SETTINGS)
        }
        controlCenterOverlay.findViewById<View>(R.id.ccBluetooth).setOnClickListener {
            showQuickBluetoothDialog()
        }
        controlCenterOverlay.findViewById<View>(R.id.ccMemory).setOnClickListener {
            openSystemBooster()
        }
        controlCenterOverlay.findViewById<View>(R.id.ccLiveTv).setOnClickListener {
            closeControlCenter()
            showInputsQuickDialog()
        }
        controlCenterOverlay.findViewById<View>(R.id.ccSound).setOnClickListener {
            openSystemAction(Settings.ACTION_SOUND_SETTINGS, Settings.ACTION_SETTINGS)
        }
        controlCenterOverlay.findViewById<View>(R.id.ccDisplay).setOnClickListener {
            cycleSleepTimer()
        }
        controlCenterOverlay.findViewById<View>(R.id.ccAmbient).setOnClickListener {
            closeControlCenter()
            openAmbientMode()
        }
        controlCenterOverlay.findViewById<View>(R.id.ccSystemSettings).setOnClickListener {
            openSystemAction(Settings.ACTION_SETTINGS, Settings.ACTION_SETTINGS)
        }

        controlCenterOverlay.findViewById<View>(R.id.ccQuickTv).setOnClickListener {
            closeControlCenter()
            launchLiveTv()
        }
        controlCenterOverlay.findViewById<View>(R.id.ccQuickWallpaper).setOnClickListener {
            openAmbilightModal()
        }
        controlCenterOverlay.findViewById<View>(R.id.ccQuickSettings).setOnClickListener {
            closeControlCenter()
            openSettingsScreen()
        }
        controlCenterOverlay.findViewById<View>(R.id.ccQuickSearch).setOnClickListener {
            closeControlCenter()
            showSearchDialog()
        }
        controlCenterOverlay.findViewById<View>(R.id.ccWeatherPill).setOnClickListener {
            prefs.cycleCity()
            updateControlCenterLabels()
            refreshWeatherAndNews(force = true)
        }
    }

    private fun setupSettingsScreen() {
        val settingsRoot = findViewById<View>(R.id.settingsOverlay)
        settingsController = SettingsController(
            activity = this,
            root = settingsRoot,
            prefs = prefs,
            callbacks = object : SettingsController.Callbacks {
                override fun getClockText(): String = tvClock.text.toString()
                override fun getShortDateText(): String = shortDateFormat.format(Date())
                override fun getWeatherShortText(): String {
                    val w = currentWeather
                    val city = WeatherNewsService.CITIES[prefs.getCityIndex()].name
                    return if (w != null) "${w.currentTemp}° • ${w.cityName}" else "--° • $city"
                }
                override fun getGreetingText(): String = tvGreeting.text.toString()
                override fun getNetworkLabel(): String = this@MainActivity.getNetworkLabel()
                override fun getTotalAppCount(): Int = allApps.size
                override fun getHiddenAppCount(): Int = allApps.count { it.packageName in prefs.getHidden() }
                override fun onOpenSpeedTest() = openSpeedTest()
                override fun onOpenSystemBooster() = openSystemBooster()
                override fun onOpenAmbientMode() = openAmbientMode()
                override fun onCloseSettings() = closeSettingsScreen()
                override fun onOpenHiddenApps() = showHiddenAppsDialog()
                override fun onOpenEditName() = showEditNameDialog()
                override fun onCycleWallpaper() {
                    val next = prefs.cycleWallpaper()
                    applyWallpaper(next, animate = true)
                    updateControlCenterLabels()
                }
                override fun onToggleAutoRotateWallpaper() {
                    prefs.toggleAutoRotateWallpaper()
                    scheduleWallpaperRotation()
                }
                override fun onToggleInfoCards() {
                    prefs.toggleShowCards()
                    applyCardsVisibility()
                    updateControlCenterLabels()
                }
                override fun onToggleDockRows() {
                    prefs.toggleDockRows()
                    applyDockRows()
                }
                override fun onCycleOpenOnStart() {
                    prefs.cycleOpenOnStart()
                }
                override fun onCycleSleepTimer() = cycleSleepTimer()
                override fun getSleepTimerLabel(): String = this@MainActivity.getSleepTimerLabel()
                override fun onOpenBluetoothConnect() = showQuickBluetoothDialog()
                override fun onSwitchTvInput(inputId: String) {
                    if (!TvInputHelper.switchToInput(this@MainActivity, inputId)) {
                        Toast.makeText(this@MainActivity, "Giriş değiştirilemedi", Toast.LENGTH_SHORT).show()
                    }
                }
                override fun onExportBackup() {
                    val path = BackupHelper.exportBackup(this@MainActivity, prefs)
                    Toast.makeText(this@MainActivity, "Yedek kaydedildi: ${path.substringAfterLast('/')}", Toast.LENGTH_LONG).show()
                }
                override fun onImportBackup() {
                    if (BackupHelper.importBackup(this@MainActivity, prefs)) {
                        applyWallpaper(prefs.getWallpaperIndex())
                        applyCardsVisibility()
                        applyDockRows()
                        rebuildDock()
                        updateControlCenterLabels()
                        Toast.makeText(this@MainActivity, "Yedek geri yüklendi", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this@MainActivity, "Kayıtlı yedek bulunamadı", Toast.LENGTH_SHORT).show()
                    }
                }
                override fun onOpenSetupWizard() = openSetupWizard()
                override fun onCheckUpdates() = checkForUpdates(manual = true)
                override fun onOpenAmbilight() = openAmbilightModal()
                override fun onCycleCity() {
                    prefs.cycleCity()
                    updateControlCenterLabels()
                    refreshWeatherAndNews(force = true)
                }
                override fun onLaunchPackage(pkg: String) {
                    val intent = packageManager.getLeanbackLaunchIntentForPackage(pkg)
                        ?: packageManager.getLaunchIntentForPackage(pkg)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(intent)
                    } else {
                        Toast.makeText(this@MainActivity, "Bu kaynak cihazda bulunamadı", Toast.LENGTH_SHORT).show()
                    }
                }
                override fun onOpenSystemAction(primary: String, fallback: String) {
                    openSystemAction(primary, fallback)
                }
                override fun onResetOrder() {
                    prefs.saveFavorites(emptyList())
                    rebuildDock()
                    Toast.makeText(this@MainActivity, "Favori sırası sıfırlandı", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    private fun openSettingsScreen() {
        homeContent.visibility = View.INVISIBLE
        settingsController.open()
    }

    private fun closeSettingsScreen() {
        settingsController.close()
        homeContent.visibility = View.VISIBLE
        rvDock.requestFocus()
    }

    private fun setupSetupWizard() {
        val wizardRoot = findViewById<View>(R.id.setupWizardOverlay)
        setupWizardController = SetupWizardController(
            activity = this,
            root = wizardRoot,
            prefs = prefs,
            callbacks = object : SetupWizardController.Callbacks {
                override fun onApplyVisualChanges() {
                    applyWallpaper(prefs.getWallpaperIndex())
                    applyCardsVisibility()
                    applyDockRows()
                    updateControlCenterLabels()
                    updateClockAndSystem()
                }
                override fun onRefreshWeather() {
                    refreshWeatherAndNews(force = true)
                }
                override fun onOpenSystemAction(primary: String, fallback: String) {
                    openSystemAction(primary, fallback)
                }
                override fun onSetupFinished() {
                    homeContent.visibility = View.VISIBLE
                    scheduleWallpaperRotation()
                    rvDock.requestFocus()
                }
            }
        )
    }

    private fun openSetupWizard() {
        homeContent.visibility = View.INVISIBLE
        setupWizardController.open()
    }

    private fun checkForUpdates(manual: Boolean) {
        if (manual) {
            Toast.makeText(this, "GitHub güncellemeleri kontrol ediliyor...", Toast.LENGTH_SHORT).show()
        }
        executor.execute {
            val release = UpdateChecker.checkLatestRelease(applicationContext)
            mainHandler.post {
                if (release != null) {
                    showUpdateAvailableDialog(release)
                } else if (manual) {
                    val cur = UpdateChecker.getCurrentVersionName(this)
                    Toast.makeText(this, "FeRSaH güncel (v$cur)", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showUpdateAvailableDialog(release: ReleaseInfo) {
        val cur = UpdateChecker.getCurrentVersionName(this)
        val sizeText = if (release.sizeBytes > 0) {
            String.format(trLocale, " (%.2f MB)", release.sizeBytes / (1024.0 * 1024.0))
        } else ""
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Yeni Güncelleme: ${release.versionTag}$sizeText")
            .setMessage("Mevcut sürüm: v$cur\n\n${release.notes}")
            .setPositiveButton("İndir ve Güncelle") { _, _ ->
                startUpdateDownload(release)
            }
            .setNegativeButton("Daha Sonra", null)
            .show()
    }

    private fun startUpdateDownload(release: ReleaseInfo) {
        val tvStatus = TextView(this).apply {
            text = "İndiriliyor... %0"
            setTextColor(Color.WHITE)
            textSize = 15f
            val p = (24 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }
        val dlg = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("FeRSaH ${release.versionTag} İndiriliyor")
            .setView(tvStatus)
            .setCancelable(false)
            .show()

        executor.execute {
            val ok = UpdateChecker.downloadApk(applicationContext, release) { pct ->
                mainHandler.post { tvStatus.text = "İndiriliyor... %$pct" }
            }
            mainHandler.post {
                dlg.dismiss()
                if (ok) {
                    if (!UpdateChecker.launchInstaller(this)) {
                        Toast.makeText(this, "Kurulum ekranı açılamadı", Toast.LENGTH_LONG).show()
                    }
                } else {
                    Toast.makeText(this, "İndirme başarısız, interneti kontrol edin", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun setupAmbientOverlay() {
        ambientOverlay.setOnClickListener { closeAmbientMode() }
        ambientOverlay.setOnKeyListener { _, _, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                closeAmbientMode()
                true
            } else {
                false
            }
        }
    }

    private fun applyWallpaper(index: Int, animate: Boolean = false) {
        val resId = WALLPAPER_RES.getOrElse(index) { WALLPAPER_RES[0] }
        if (resId == 0) {
            ivWallpaper.setImageDrawable(null)
            ivWallpaper.setBackgroundResource(R.drawable.bg_launcher)
            ivBlurredBg.setImageDrawable(null)
            ivBlurredBg.setBackgroundResource(R.drawable.bg_launcher)
            ivDockBlur.setImageDrawable(null)
            currentWallpaperBmp?.recycle()
            currentBlurredBmp?.recycle()
            currentDockBlurBmp?.recycle()
            currentWallpaperBmp = null
            currentBlurredBmp = null
            currentDockBlurBmp = null
            return
        }

        executor.execute {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = BitmapFactory.decodeResource(resources, resId, opts) ?: return@execute
            // Ultra-lightweight frosted blur: tiny 48x27 downscale uses ~2.5 KB RAM & 0ms per frame
            val tiny = Bitmap.createScaledBitmap(bmp, 48, 27, true)
            mainHandler.post {
                val oldWp = currentWallpaperBmp
                val oldBlur = currentBlurredBmp
                currentWallpaperBmp = bmp
                currentBlurredBmp = tiny
                ivWallpaper.background = null
                ivBlurredBg.background = null
                ivBlurredBg.setImageBitmap(tiny)
                updateDockFrostedGlass(bmp)
                if (animate) {
                    ivWallpaper.animate().cancel()
                    ivWallpaper.animate()
                        .alpha(0.35f)
                        .setDuration(220)
                        .withEndAction {
                            ivWallpaper.setImageBitmap(bmp)
                            if (oldWp != null && oldWp != bmp) oldWp.recycle()
                            ivWallpaper.animate().alpha(1f).setDuration(350).start()
                        }
                        .start()
                } else {
                    ivWallpaper.setImageBitmap(bmp)
                    if (oldWp != null && oldWp != bmp) oldWp.recycle()
                }
                if (oldBlur != null && oldBlur != tiny) oldBlur.recycle()
            }
        }
    }

    private fun updateDockFrostedGlass(wallpaper: Bitmap) {
        dockContainer.post {
            val cw = ivWallpaper.width
            val ch = ivWallpaper.height
            if (cw <= 0 || ch <= 0 || dockContainer.width <= 0 || dockContainer.height <= 0) return@post
            val wpLoc = IntArray(2)
            val dockLoc = IntArray(2)
            ivWallpaper.getLocationOnScreen(wpLoc)
            dockContainer.getLocationOnScreen(dockLoc)
            val rect = Rect(
                dockLoc[0] - wpLoc[0],
                dockLoc[1] - wpLoc[1],
                (dockLoc[0] - wpLoc[0]) + dockContainer.width,
                (dockLoc[1] - wpLoc[1]) + dockContainer.height
            )
            executor.execute {
                if (wallpaper.isRecycled) return@execute
                val frosted = GlassBlurHelper.createFrostedBackdrop(wallpaper, cw, ch, rect) ?: return@execute
                mainHandler.post {
                    val oldDock = currentDockBlurBmp
                    currentDockBlurBmp = frosted
                    ivDockBlur.setImageBitmap(frosted)
                    if (oldDock != null && oldDock != frosted) oldDock.recycle()
                }
            }
        }
    }

    private fun scheduleWallpaperRotation() {
        mainHandler.removeCallbacks(wallpaperRotateRunnable)
        if (prefs.isAutoRotateWallpaper()) {
            mainHandler.postDelayed(wallpaperRotateRunnable, WALLPAPER_ROTATE_MS)
        }
    }

    private fun applyCardsVisibility() {
        cardsRow.visibility = if (prefs.isShowCards()) View.VISIBLE else View.GONE
    }

    private fun applyDockRows() {
        val rows = prefs.getDockRows()
        val heightDp = if (rows == 1) 88 else 156
        val lp = dockContainer.layoutParams
        lp.height = (heightDp * resources.displayMetrics.density).toInt()
        dockContainer.layoutParams = lp
        currentWallpaperBmp?.let { if (!it.isRecycled) updateDockFrostedGlass(it) }
    }

    private fun cycleSleepTimer() {
        sleepOptionIdx = (sleepOptionIdx + 1) % SLEEP_OPTIONS_MIN.size
        val mins = SLEEP_OPTIONS_MIN[sleepOptionIdx]
        mainHandler.removeCallbacks(sleepTimerRunnable)
        if (mins == 0) {
            sleepDeadlineMs = 0L
            Toast.makeText(this, "Uyku zamanlayıcısı kapatıldı", Toast.LENGTH_SHORT).show()
        } else {
            sleepDeadlineMs = System.currentTimeMillis() + mins * 60_000L
            mainHandler.postDelayed(sleepTimerRunnable, mins * 60_000L)
            Toast.makeText(this, "Uyku zamanlayıcısı: $mins dk", Toast.LENGTH_SHORT).show()
        }
        updateSleepLabels()
    }

    private fun getSleepTimerLabel(): String {
        if (sleepDeadlineMs <= 0L) return "Kapalı"
        val remMin = ((sleepDeadlineMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1L)
        return "$remMin dk kaldı"
    }

    private fun updateSleepLabels() {
        tvCcSleepVal.text = getSleepTimerLabel()
        settingsController.refreshIfVisible()
    }

    private fun showQuickBluetoothDialog() {
        val devices = BluetoothHelper.getPairedDevices()
        if (devices.isEmpty()) {
            Toast.makeText(this, "Eşleşmiş Bluetooth cihazı yok, ayarlar açılıyor...", Toast.LENGTH_SHORT).show()
            openSystemAction(Settings.ACTION_BLUETOOTH_SETTINGS, Settings.ACTION_SETTINGS)
            return
        }
        val names = devices.map { "${it.name}  (Bağlan / Kes)" }.toTypedArray()
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Bluetooth Hızlı Bağlantı")
            .setItems(names) { _, which ->
                BluetoothHelper.toggleA2dpConnection(this, devices[which].device) { msg ->
                    mainHandler.post { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
                }
            }
            .setNeutralButton("Sistem Ayarları") { _, _ ->
                openSystemAction(Settings.ACTION_BLUETOOTH_SETTINGS, Settings.ACTION_SETTINGS)
            }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun showInputsQuickDialog() {
        val hw = TvInputHelper.getHardwareInputs(this)
        val entries = mutableListOf<Pair<String, () -> Unit>>()
        for (src in hw) {
            entries.add("${src.label}  (${src.stateLabel})" to {
                TvInputHelper.switchToInput(this, src.id)
                Unit
            })
        }
        liveTvPackage?.let { pkg ->
            entries.add("Canlı TV (Philips PlayTV)" to { launchPackageByName(pkg) })
        }
        if (entries.size <= 1) {
            launchLiveTv()
            return
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Girişler / HDMI")
            .setItems(entries.map { it.first }.toTypedArray()) { _, which ->
                entries[which].second.invoke()
            }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun launchPackageByName(pkg: String) {
        val intent = packageManager.getLeanbackLaunchIntentForPackage(pkg)
            ?: packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }
    }

    private fun openControlCenter() {
        updateControlCenterLabels()
        updateClockAndSystem()
        homeContent.visibility = View.INVISIBLE
        controlCenterOverlay.visibility = View.VISIBLE
        controlCenterOverlay.alpha = 0f
        controlCenterOverlay.animate().alpha(1f).setDuration(150).start()
        controlCenterOverlay.findViewById<View>(R.id.settingBooster).requestFocus()
    }

    private fun closeControlCenter() {
        controlCenterOverlay.visibility = View.GONE
        homeContent.visibility = View.VISIBLE
        rvDock.requestFocus()
    }

    private fun openAmbientMode() {
        homeContent.visibility = View.INVISIBLE
        ambientOverlay.visibility = View.VISIBLE
        ambientOverlay.requestFocus()
    }

    private fun closeAmbientMode() {
        ambientOverlay.visibility = View.GONE
        homeContent.visibility = View.VISIBLE
        rvDock.requestFocus()
    }

    private fun updateControlCenterLabels() {
        val wpName = LauncherPrefs.WALLPAPER_NAMES[prefs.getWallpaperIndex()]
        tvSetWallpaperVal.text = wpName

        tvSetCardsVal.text = if (prefs.isShowCards()) "Açık (3 Cam Kart)" else "Kapalı (Sadece Dock)"

        val city = WeatherNewsService.CITIES[prefs.getCityIndex()]
        tvSetCityVal.text = city.name

        val hiddenCount = allApps.count { it.packageName in prefs.getHidden() }
        tvSetHiddenVal.text = if (hiddenCount == 0) {
            "Gizli uygulama yok"
        } else {
            "$hiddenCount gizli uygulama"
        }
    }

    private fun showTooltipAbove(itemView: View, title: String) {
        tvDockTooltip.text = title
        tvDockTooltip.visibility = View.VISIBLE
        tvDockTooltip.post {
            val itemLoc = IntArray(2)
            val trackLoc = IntArray(2)
            itemView.getLocationOnScreen(itemLoc)
            tooltipTrack.getLocationOnScreen(trackLoc)

            val centerX = (itemLoc[0] - trackLoc[0]) + itemView.width / 2f
            val targetX = (centerX - tvDockTooltip.width / 2f)
                .coerceIn(0f, (tooltipTrack.width - tvDockTooltip.width).coerceAtLeast(0).toFloat())
            tvDockTooltip.animate().translationX(targetX).setDuration(85).start()
        }
    }

    private fun hideTooltip() {
        tvDockTooltip.visibility = View.INVISIBLE
    }

    private fun registerPackageReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        registerReceiver(packageReceiver, filter)
        isReceiverRegistered = true
    }

    private fun ensureHomeVisibleIfNoOverlay() {
        val anyFullOverlay = controlCenterOverlay.visibility == View.VISIBLE ||
            settingsController.isVisible() ||
            setupWizardController.isVisible() ||
            ambientOverlay.visibility == View.VISIBLE
        if (!anyFullOverlay && homeContent.visibility != View.VISIBLE) {
            homeContent.visibility = View.VISIBLE
            rvDock.requestFocus()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (ambientOverlay.visibility == View.VISIBLE && event.action == KeyEvent.ACTION_DOWN) {
            closeAmbientMode()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        ensureHomeVisibleIfNoOverlay()
        setupWizardController.refreshIfVisible()
        if (currentWallpaperBmp == null && WALLPAPER_RES.getOrElse(prefs.getWallpaperIndex()) { 0 } != 0) {
            applyWallpaper(prefs.getWallpaperIndex(), animate = false)
        }
        updateClockAndSystem()
        updateSleepLabels()
        topWeatherAnim.setAnimating(true)
        cardWeatherAnim.setAnimating(true)
        ccWeatherAnim.setAnimating(true)
        mainHandler.removeCallbacks(statusRunnable)
        mainHandler.postDelayed(statusRunnable, STATUS_REFRESH_MS)
        scheduleWallpaperRotation()
        if (System.currentTimeMillis() - lastFeedFetchMs > FEED_CACHE_MS) {
            refreshWeatherAndNews(force = false)
        }
    }

    override fun onPause() {
        super.onPause()
        topWeatherAnim.setAnimating(false)
        cardWeatherAnim.setAnimating(false)
        ccWeatherAnim.setAnimating(false)
        mainHandler.removeCallbacks(statusRunnable)
        mainHandler.removeCallbacks(wallpaperRotateRunnable)
    }

    override fun onStop() {
        super.onStop()
        // Smart MemoryTrimPolicy: release wallpaper & blur bitmaps when user watches another app
        releaseVisualBitmaps()
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacks(statusRunnable)
        mainHandler.removeCallbacks(wallpaperRotateRunnable)
        mainHandler.removeCallbacks(sleepTimerRunnable)
        if (isReceiverRegistered) {
            unregisterReceiver(packageReceiver)
            isReceiverRegistered = false
        }
        releaseVisualBitmaps()
        executor.shutdownNow()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            releaseVisualBitmaps()
        }
    }

    private fun releaseVisualBitmaps() {
        dockAdapter.clearCache()
        ivWallpaper.setImageDrawable(null)
        ivBlurredBg.setImageDrawable(null)
        ivDockBlur.setImageDrawable(null)
        currentWallpaperBmp?.recycle(); currentWallpaperBmp = null
        currentBlurredBmp?.recycle(); currentBlurredBmp = null
        currentDockBlurBmp?.recycle(); currentDockBlurBmp = null
    }

    private fun setupBoosterAndSpeedModals() {
        btnBoostOk.setOnClickListener { closeSystemBooster() }
        btnSpeedRetry.setOnClickListener { startSpeedTestRun() }
        btnSpeedClose.setOnClickListener { closeSpeedTest() }
    }

    private fun openSystemBooster() {
        tvBoostTitle.text = "🚀 ${SystemBooster.getDeviceTitle()}"
        tvBoostSubtitle.text = "Arka plan servisleri ve önbellek optimize ediliyor..."
        tvBoostSubtitle.setTextColor(Color.parseColor("#38BDF8"))
        pbBoost.isIndeterminate = true
        boostChecklist.removeAllViews()
        tvRamBefore.text = "Önceki Boş RAM: -- MB"
        tvRamAfter.text = "Şimdiki Boş RAM: -- MB"
        tvRamGained.text = "Optimize ediliyor..."

        boosterOverlay.visibility = View.VISIBLE
        boosterOverlay.alpha = 0f
        boosterOverlay.animate().alpha(1f).setDuration(140).start()
        btnBoostOk.requestFocus()

        executor.execute {
            val result = SystemBooster.runOptimization(applicationContext) {
                dockAdapter.clearCache()
            }
            mainHandler.post {
                if (boosterOverlay.visibility != View.VISIBLE) return@post
                pbBoost.isIndeterminate = false
                pbBoost.progress = 100
                tvBoostSubtitle.text = "✨ Optimizasyon Başarıyla Tamamlandı!"
                tvBoostSubtitle.setTextColor(Color.parseColor("#10B981"))

                boostChecklist.removeAllViews()
                val density = resources.displayMetrics.density
                for (item in result.items) {
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, (5 * density).toInt(), 0, (5 * density).toInt())
                    }
                    val tvCheck = TextView(this).apply {
                        text = "✓"
                        setTextColor(Color.parseColor("#10B981"))
                        textSize = 14f
                        setPadding(0, 0, (12 * density).toInt(), 0)
                    }
                    val tvName = TextView(this).apply {
                        text = item.title
                        setTextColor(Color.parseColor("#E2E8F0"))
                        textSize = 13f
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val tvState = TextView(this).apply {
                        text = item.status
                        setTextColor(if (item.isGood) Color.parseColor("#10B981") else Color.parseColor("#F59E0B"))
                        textSize = 12.5f
                    }
                    row.addView(tvCheck)
                    row.addView(tvName)
                    row.addView(tvState)
                    boostChecklist.addView(row)
                }

                tvRamBefore.text = "Önceki Boş RAM: ${result.ramBeforeMb} MB"
                tvRamAfter.text = "Şimdiki Boş RAM: ${result.ramAfterMb} MB"
                tvRamGained.text = if (result.gainedMb > 0) {
                    "Kazanılan RAM: +${result.gainedMb} MB"
                } else {
                    "Sistem belleği zaten optimize durumda"
                }
                updateClockAndSystem()
                btnBoostOk.requestFocus()
            }
        }
    }

    private fun closeSystemBooster() {
        boosterOverlay.visibility = View.GONE
        when {
            settingsController.isVisible() -> settingsController.refreshIfVisible()
            controlCenterOverlay.visibility == View.VISIBLE -> {
                controlCenterOverlay.findViewById<View>(R.id.settingBooster).requestFocus()
            }
            else -> rvDock.requestFocus()
        }
    }

    private fun openSpeedTest() {
        val net = getNetworkLabel()
        val ip = SpeedTestRunner.getLocalIpAddress()
        tvSpeedNetInfo.text = "$net • $ip"
        speedTestOverlay.visibility = View.VISIBLE
        speedTestOverlay.alpha = 0f
        speedTestOverlay.animate().alpha(1f).setDuration(140).start()
        btnSpeedClose.requestFocus()
        startSpeedTestRun()
    }

    private fun startSpeedTestRun() {
        speedCancelled.set(true)
        val token = AtomicBoolean(false)
        speedCancelled = token

        pbSpeed.progress = 4
        tvSpeedPhase.text = "Sunucuya bağlanılıyor..."
        tvSpeedBigVal.text = "0.0"
        tvSpeedPing.text = "-- ms"
        tvSpeedJitter.text = ""
        tvSpeedDown.text = "-- Mbps"
        tvSpeedUp.text = "-- Mbps"
        tvSpeedQuality.text = "Cloudflare sunucusu ile ölçülüyor..."
        btnSpeedRetry.isEnabled = false
        btnSpeedRetry.alpha = 0.5f

        executor.execute {
            SpeedTestRunner.runTest(token) { progress ->
                mainHandler.post {
                    if (token.get() || speedTestOverlay.visibility != View.VISIBLE) return@post
                    tvSpeedPhase.text = progress.phase
                    pbSpeed.progress = progress.progressPct
                    tvSpeedBigVal.text = String.format(trLocale, "%.1f", progress.liveMbps)

                    progress.pingMs?.let { tvSpeedPing.text = "$it ms" }
                    progress.jitterMs?.let { tvSpeedJitter.text = "Jitter: ${it}ms" }
                    progress.downloadMbps?.let {
                        tvSpeedDown.text = String.format(trLocale, "%.1f Mbps", it)
                    }
                    progress.uploadMbps?.let {
                        tvSpeedUp.text = String.format(trLocale, "%.1f Mbps", it)
                    }

                    if (progress.isFinished) {
                        btnSpeedRetry.isEnabled = true
                        btnSpeedRetry.alpha = 1.0f
                        tvSpeedQuality.text = if (progress.error != null) {
                            progress.error
                        } else {
                            SpeedTestRunner.qualityLabel(progress.downloadMbps ?: 0.0)
                        }
                        btnSpeedRetry.requestFocus()
                    }
                }
            }
        }
    }

    private fun closeSpeedTest() {
        speedCancelled.set(true)
        speedTestOverlay.visibility = View.GONE
        when {
            settingsController.isVisible() -> settingsController.refreshIfVisible()
            controlCenterOverlay.visibility == View.VISIBLE -> {
                controlCenterOverlay.findViewById<View>(R.id.settingSpeedTest).requestFocus()
            }
            else -> rvDock.requestFocus()
        }
    }

    private fun setupAmbilightModal() {
        val bindings = listOf(
            R.id.btnAmbiVidNatural to ("FOLLOW_VIDEO" to "NATURAL"),
            R.id.btnAmbiVidStandard to ("FOLLOW_VIDEO" to "STANDARD"),
            R.id.btnAmbiVidVivid to ("FOLLOW_VIDEO" to "VIVID"),
            R.id.btnAmbiVidGame to ("FOLLOW_VIDEO" to "GAME"),
            R.id.btnAmbiAudBright to ("FOLLOW_AUDIO" to "ENERGY_ADAPTIVE_BRIGHTNESS"),
            R.id.btnAmbiAudColor to ("FOLLOW_AUDIO" to "ENERGY_ADAPTIVE_COLORS"),
            R.id.btnAmbiAudParty to ("FOLLOW_AUDIO" to "PARTY"),
            R.id.btnAmbiAudVu to ("FOLLOW_AUDIO" to "VU_METER"),
            R.id.btnAmbiColBlue to ("FOLLOW_COLOR" to "DEEP_WATER"),
            R.id.btnAmbiColRed to ("FOLLOW_COLOR" to "HOT_LAVA"),
            R.id.btnAmbiColGreen to ("FOLLOW_COLOR" to "FRESH_NATURE"),
            R.id.btnAmbiColWarm to ("FOLLOW_COLOR" to "ISF")
        )
        for ((id, cfg) in bindings) {
            ambilightOverlay.findViewById<View>(id).setOnClickListener {
                applyAmbilightMode(cfg.first, cfg.second)
            }
        }
        ambilightOverlay.findViewById<View>(R.id.btnAmbiOff).setOnClickListener {
            applyAmbilightMode("OFF", null)
        }
        ambilightOverlay.findViewById<View>(R.id.btnAmbiClose).setOnClickListener {
            closeAmbilightModal()
        }
    }

    private fun openAmbilightModal() {
        tvAmbiStatus.text = "Durum okunuyor..."
        ambilightOverlay.visibility = View.VISIBLE
        ambilightOverlay.alpha = 0f
        ambilightOverlay.animate().alpha(1f).setDuration(140).start()
        ambilightOverlay.findViewById<View>(R.id.btnAmbiVidNatural).requestFocus()
        refreshAmbilightStatus()
    }

    private fun closeAmbilightModal() {
        ambilightOverlay.visibility = View.GONE
        when {
            settingsController.isVisible() -> settingsController.refreshIfVisible()
            controlCenterOverlay.visibility == View.VISIBLE -> {
                controlCenterOverlay.findViewById<View>(R.id.ccQuickWallpaper).requestFocus()
            }
            else -> rvDock.requestFocus()
        }
    }

    private fun refreshAmbilightStatus() {
        executor.execute {
            val st = AmbilightService.fetchStatus()
            mainHandler.post {
                if (ambilightOverlay.visibility != View.VISIBLE) return@post
                tvAmbiStatus.text = st.displayLabel()
                tvAmbiStatus.setTextColor(
                    when {
                        !st.available -> Color.parseColor("#F59E0B")
                        st.powerOn -> Color.parseColor("#34D399")
                        else -> Color.parseColor("#94A3B8")
                    }
                )
            }
        }
    }

    private fun applyAmbilightMode(style: String, setting: String?) {
        executor.execute {
            val ok = if (style == "OFF") {
                AmbilightService.setPower(false)
            } else {
                AmbilightService.setStyle(style, setting)
            }
            val st = AmbilightService.fetchStatus()
            mainHandler.post {
                if (ok) {
                    tvAmbiStatus.text = st.displayLabel()
                    tvAmbiStatus.setTextColor(
                        if (st.powerOn) Color.parseColor("#34D399") else Color.parseColor("#94A3B8")
                    )
                } else {
                    Toast.makeText(this, "Ambilight komutu gönderilemedi", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            setupWizardController.isVisible() -> setupWizardController.handleBack()
            ambilightOverlay.visibility == View.VISIBLE -> closeAmbilightModal()
            speedTestOverlay.visibility == View.VISIBLE -> closeSpeedTest()
            boosterOverlay.visibility == View.VISIBLE -> closeSystemBooster()
            ambientOverlay.visibility == View.VISIBLE -> closeAmbientMode()
            settingsController.isVisible() -> closeSettingsScreen()
            controlCenterOverlay.visibility == View.VISIBLE -> closeControlCenter()
            else -> {
                ensureHomeVisibleIfNoOverlay()
                rvDock.smoothScrollToPosition(0)
            }
        }
    }

    private fun showCardsForApp(app: AppEntry) {
        focusedDockApp = app
        if (!prefs.isShowCards()) return
        val pkg = app.packageName
        executor.execute {
            val cards = appCardsRepo.getCardsForApp(app)
            mainHandler.post {
                if (focusedDockApp?.packageName != pkg) return@post
                activeAppCards = cards
                bindThreeCards(cards)
            }
        }
    }

    private fun showSystemInfoCards() {
        focusedDockApp = null
        activeAppCards = null
        tvCard1TagLeft.text = "HAVA DURUMU"
        cardWeatherAnim.visibility = View.VISIBLE
        tvCard2TagLeft.text = "CANLI HABERLER"
        tvCard2TagRight.text = "Sözcü"
        tvCard3TagLeft.text = "SİSTEM & BELLEK"
        currentWeather?.let { updateWeatherUi(it) }
        updateNewsCardUi()
        updateClockAndSystem()
    }

    private fun bindThreeCards(cards: List<PreviewCardData>) {
        if (cards.size < 3) return
        val c1 = cards[0]
        cardWeatherAnim.visibility = View.GONE
        tvCard1TagLeft.text = c1.tagLeft
        tvCardWeatherCity.text = c1.tagRight
        tvCardWeatherMain.text = c1.title
        tvCardWeatherSub.text = c1.subtitle

        val c2 = cards[1]
        tvCard2TagLeft.text = c2.tagLeft
        tvCard2TagRight.text = c2.tagRight
        tvCardNewsTitle.text = c2.title
        tvCardNewsNext.text = c2.subtitle

        val c3 = cards[2]
        tvCard3TagLeft.text = c3.tagLeft
        tvCardSysNet.text = c3.tagRight
        tvCardSysRam.text = c3.title
        tvCardSysSub.text = c3.subtitle
    }

    private fun handlePreviewCardClick(card: PreviewCardData) {
        val pkg = card.targetPackage ?: return
        appCardsRepo.recordAppLaunch(pkg)
        val deep = appCardsRepo.buildLaunchIntent(card)
        if (deep != null) {
            try {
                startActivity(deep)
                return
            } catch (_: Exception) {
            }
        }
        val app = allApps.firstOrNull { it.packageName == pkg }
        if (app != null) {
            launchApp(app)
        }
    }

    private fun showEditPreviewSlotDialog(card: PreviewCardData) {
        val pkg = card.targetPackage ?: return
        val input = EditText(this).apply {
            setText(appCardsRepo.getCustomSlot(pkg, card.slotIndex) ?: "")
            hint = "Örn: beIN Sports 1 veya Dizi Adı"
            setSingleLine(true)
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("${card.tagLeft} • Kısayol Adı")
            .setView(input)
            .setPositiveButton("Kaydet") { _, _ ->
                appCardsRepo.setCustomSlot(pkg, card.slotIndex, input.text.toString())
                focusedDockApp?.let { showCardsForApp(it) }
            }
            .setNeutralButton("Sıfırla") { _, _ ->
                appCardsRepo.setCustomSlot(pkg, card.slotIndex, "")
                focusedDockApp?.let { showCardsForApp(it) }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun updateClockAndSystem() {
        val now = Date()
        val timeStr = timeFormat.format(now)
        val dateStr = dateFormat.format(now)

        tvClock.text = timeStr
        tvAmbientClock.text = timeStr
        tvAmbientDate.text = dateStr

        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greetWord = when (hour) {
            in 5..11 -> "Günaydın"
            in 12..17 -> "İyi günler"
            in 18..22 -> "İyi akşamlar"
            else -> "İyi geceler"
        }
        val name = prefs.getUserName()
        tvGreeting.text = if (name.isBlank()) greetWord else "$greetWord, $name"

        val weatherSuffix = currentWeather?.let { "  •  ${it.currentTemp}° ${it.currentDesc}" } ?: ""
        tvDateWeather.text = "$dateStr$weatherSuffix"

        // RAM & Network
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0)
        val usedPct = if (totalMb > 0) ((usedMb * 100) / totalMb).toInt() else 0

        val netLabel = getNetworkLabel()
        tvVpnBadge.visibility = if (isVpnActive()) View.VISIBLE else View.GONE
        if (activeAppCards == null) {
            tvCardSysNet.text = netLabel
            tvCardSysRam.text = "$availMb MB boş  (%$usedPct dolu)"
            tvCardSysSub.text = String.format(trLocale, "%.1f GB / %.1f GB kullanılıyor", usedMb / 1024f, totalMb / 1024f)
        }

        tvCcNetVal.text = netLabel
        ramRingView.setPercent(usedPct)
        tvCcRamVal.text = String.format(trLocale, "%.1f GB / %.1f GB", usedMb / 1024f, totalMb / 1024f)

        // Rotate Sözcü headline gently every 10s when system cards are active
        if (headlines.isNotEmpty() && activeAppCards == null) {
            headlineIdx = (headlineIdx + 1) % headlines.size
            updateNewsCardUi()
        }
    }

    private fun isVpnActive(): Boolean {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        } catch (_: Exception) {
            false
        }
    }

    private fun getNetworkLabel(): String {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return "Çevrimdışı"
            val caps = cm.getNetworkCapabilities(network) ?: return "Çevrimdışı"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                else -> "Bağlı"
            }
        } catch (_: Exception) {
            "Bağlı"
        }
    }

    private fun refreshWeatherAndNews(force: Boolean) {
        if (!force && System.currentTimeMillis() - lastFeedFetchMs < FEED_CACHE_MS) return
        lastFeedFetchMs = System.currentTimeMillis()

        val city = WeatherNewsService.CITIES[prefs.getCityIndex()]
        tvCardWeatherCity.text = city.name

        executor.execute {
            val weather = WeatherNewsService.fetchWeather(city)
            val news = WeatherNewsService.fetchSozcuHeadlines()
            mainHandler.post {
                if (weather != null) {
                    currentWeather = weather
                    updateWeatherUi(weather)
                    updateClockAndSystem()
                }
                if (news.isNotEmpty()) {
                    headlines = news
                    headlineIdx = 0
                    updateNewsCardUi()
                }
            }
        }
    }

    private fun updateWeatherUi(w: WeatherInfo) {
        topWeatherAnim.setWeatherCode(w.weatherCode)
        cardWeatherAnim.setWeatherCode(w.weatherCode)
        ccWeatherAnim.setWeatherCode(w.weatherCode)

        if (activeAppCards == null) {
            tvCardWeatherCity.text = w.cityName
            tvCardWeatherMain.text = "${w.currentTemp}° ${w.currentDesc}"
            tvCardWeatherSub.text = "Yarın: ${w.tomorrowMax}°/${w.tomorrowMin}° • ${w.windKmh} km/s"
        }

        tvCcWeatherNow.text = "${w.currentTemp}° • ${w.cityName}"
        tvCcWeatherDesc.text = "${w.currentDesc} • ${w.windKmh} km/s"
        tvCcWeatherTomorrow.text = "Yarın ${w.tomorrowMax}°/${w.tomorrowMin}°"
        tvCcWeatherTomorrowDesc.text = w.tomorrowDesc
    }

    private fun updateNewsCardUi() {
        if (headlines.isEmpty() || activeAppCards != null) return
        tvCardNewsTitle.text = headlines[headlineIdx]
        val next = headlines[(headlineIdx + 1) % headlines.size]
        tvCardNewsNext.text = "Sonraki: $next"
    }

    private fun loadInstalledApps() {
        executor.execute {
            val pm = packageManager
            val byPackage = LinkedHashMap<String, AppEntry>()

            val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            for (ri in pm.queryIntentActivities(leanbackIntent, 0)) {
                val pkg = ri.activityInfo.packageName
                if (pkg == packageName) continue
                val isSystem = (ri.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
                byPackage[pkg] = AppEntry(pkg, ri.activityInfo.name, label, isSystem, true, ri)
            }

            val stdIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            for (ri in pm.queryIntentActivities(stdIntent, 0)) {
                val pkg = ri.activityInfo.packageName
                if (pkg == packageName || byPackage.containsKey(pkg)) continue
                val isSystem = (ri.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (!isSystem) {
                    val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
                    byPackage[pkg] = AppEntry(pkg, ri.activityInfo.name, label, false, false, ri)
                }
            }

            val collator = Collator.getInstance(trLocale)
            val sorted = byPackage.values.sortedWith { a, b -> collator.compare(a.label, b.label) }
            val detectedLiveTv = LIVE_TV_PACKAGES.firstOrNull { byPackage.containsKey(it) }

            prefs.seedDefaultsIfNeeded(byPackage.keys)

            mainHandler.post {
                allApps = sorted
                liveTvPackage = detectedLiveTv
                rebuildDock()
            }
        }
    }

    private fun rebuildDock() {
        val hiddenSet = prefs.getHidden()
        val favList = prefs.getFavorites()
        val visible = allApps.filterNot { it.packageName in hiddenSet }
        val byPkg = visible.associateBy { it.packageName }

        val dockItems = mutableListOf<DockItem>()

        // Slot 1: Live TV / Input shortcut (like tvOS dock)
        liveTvPackage?.let { dockItems.add(DockItem.LiveTvShortcut(it)) }

        // Pinned favorites first (in exact user order)
        val pinnedSet = HashSet<String>()
        for (pkg in favList) {
            val app = byPkg[pkg] ?: continue
            dockItems.add(DockItem.AppShortcut(app, isPinned = true))
            pinnedSet.add(pkg)
        }

        // Remaining visible apps alphabetically
        for (app in visible) {
            if (app.packageName !in pinnedSet) {
                dockItems.add(DockItem.AppShortcut(app, isPinned = false))
            }
        }

        // Last slot: Settings shortcut
        dockItems.add(DockItem.SettingsShortcut)

        dockAdapter.submitList(dockItems)

        if (!hasRequestedInitialFocus && dockItems.isNotEmpty()) {
            hasRequestedInitialFocus = true
            val focusIdx = if (dockItems.size > 1 && dockItems[0] is DockItem.LiveTvShortcut) 1 else 0
            rvDock.postDelayed({
                rvDock.findViewHolderForAdapterPosition(focusIdx)?.itemView?.requestFocus()
            }, 150)
        }
    }

    private fun handleDockClick(item: DockItem) {
        when (item) {
            is DockItem.LiveTvShortcut -> showInputsQuickDialog()
            is DockItem.SettingsShortcut -> openSettingsScreen()
            is DockItem.AppShortcut -> launchApp(item.app)
        }
    }

    private fun launchLiveTv() {
        val pkg = liveTvPackage ?: return
        val intent = packageManager.getLeanbackLaunchIntentForPackage(pkg)
            ?: packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        }
    }

    private fun launchApp(app: AppEntry) {
        appCardsRepo.recordAppLaunch(app.packageName)
        try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(if (app.isLeanback) Intent.CATEGORY_LEANBACK_LAUNCHER else Intent.CATEGORY_LAUNCHER)
                component = app.componentName
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            startActivity(intent)
        } catch (_: Exception) {
            val fallback = packageManager.getLeanbackLaunchIntentForPackage(app.packageName)
                ?: packageManager.getLaunchIntentForPackage(app.packageName)
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(fallback)
            } else {
                Toast.makeText(this, "${app.label} açılamadı", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openSystemAction(primaryAction: String, fallbackAction: String) {
        try {
            startActivity(Intent(primaryAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            try {
                startActivity(Intent(fallbackAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                Toast.makeText(this, "Ayarlar açılamadı", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showAppMenu(item: DockItem.AppShortcut) {
        val app = item.app
        val options = mutableListOf<Pair<String, () -> Unit>>()

        if (item.isPinned) {
            options.add("Favorilerden Çıkar" to {
                prefs.toggleFavorite(app.packageName)
                rebuildDock()
            })
            options.add("Sola Taşı" to {
                prefs.moveFavorite(app.packageName, -1)
                rebuildDock()
            })
            options.add("Sağa Taşı" to {
                prefs.moveFavorite(app.packageName, +1)
                rebuildDock()
            })
        } else {
            options.add("Öne Al (Favorilere Ekle)" to {
                prefs.toggleFavorite(app.packageName)
                rebuildDock()
            })
        }

        options.add("Uygulama Bilgisi (Durdur / Önbellek)" to {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${app.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        })

        options.add("Dock'tan Gizle" to {
            prefs.hidePackage(app.packageName)
            rebuildDock()
        })

        if (!app.isSystemApp) {
            options.add("Kaldır" to {
                val intent = Intent(Intent.ACTION_DELETE).apply {
                    data = Uri.parse("package:${app.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            })
        }

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(app.label)
            .setItems(options.map { it.first }.toTypedArray()) { _, which ->
                options[which].second.invoke()
            }
            .show()
    }

    private fun showHiddenAppsDialog() {
        val hiddenSet = prefs.getHidden()
        val hiddenApps = allApps.filter { it.packageName in hiddenSet }
        if (hiddenApps.isEmpty()) {
            Toast.makeText(this, "Gizli uygulama yok", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = hiddenApps.map { "${it.label} (Geri Göster)" }.toTypedArray()
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Gizli Uygulamalar")
            .setItems(labels) { _, which ->
                prefs.unhidePackage(hiddenApps[which].packageName)
                rebuildDock()
                updateControlCenterLabels()
                settingsController.refreshIfVisible()
            }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun showEditNameDialog() {
        val input = EditText(this).apply {
            setText(prefs.getUserName())
            hint = "İsminiz"
            setSingleLine(true)
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Karşılama İsmi")
            .setView(input)
            .setPositiveButton("Kaydet") { _, _ ->
                prefs.setUserName(input.text.toString())
                updateControlCenterLabels()
                updateClockAndSystem()
                settingsController.refreshIfVisible()
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun showHeadlinesDialog() {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Sözcü • Son Dakika")
            .setItems(headlines.toTypedArray(), null)
            .setPositiveButton("Yenile") { _, _ -> refreshWeatherAndNews(force = true) }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun showSearchDialog() {
        val visible = allApps.filterNot { it.packageName in prefs.getHidden() }
        val labels = visible.map { it.label }.toTypedArray()
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Hızlı Uygulama Aç (${visible.size})")
            .setItems(labels) { _, which ->
                launchApp(visible[which])
            }
            .setNegativeButton("Kapat", null)
            .show()
    }
}
