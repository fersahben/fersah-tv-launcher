package com.example.hizlitv

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

class SetupWizardController(
    private val activity: Activity,
    private val root: View,
    private val prefs: LauncherPrefs,
    private val callbacks: Callbacks
) {
    interface Callbacks {
        fun onApplyVisualChanges()
        fun onRefreshWeather()
        fun onOpenSystemAction(primary: String, fallback: String)
        fun onSetupFinished()
    }

    private val tvBadge: TextView = root.findViewById(R.id.tvSetupBadge)
    private val tvDevice: TextView = root.findViewById(R.id.tvSetupDevice)
    private val tvTitle: TextView = root.findViewById(R.id.tvSetupTitle)
    private val tvSubtitle: TextView = root.findViewById(R.id.tvSetupSubtitle)
    private val pbSetup: ProgressBar = root.findViewById(R.id.pbSetup)
    private val content: LinearLayout = root.findViewById(R.id.setupStepContent)
    private val btnSkip: TextView = root.findViewById(R.id.btnSetupSkip)
    private val btnBack: TextView = root.findViewById(R.id.btnSetupBack)
    private val btnNext: TextView = root.findViewById(R.id.btnSetupNext)

    private val density = activity.resources.displayMetrics.density
    private var step = 1

    init {
        btnSkip.setOnClickListener { finishSetup() }
        btnBack.setOnClickListener {
            if (step > 1) {
                step--
                renderStep()
            }
        }
        btnNext.setOnClickListener {
            if (step < 4) {
                step++
                renderStep()
            } else {
                finishSetup()
            }
        }
    }

    fun open() {
        step = 1
        val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mem)
        val totalGb = String.format("%.1f GB RAM", mem.totalMem / (1024.0 * 1024.0 * 1024.0))
        tvDevice.text = "${Build.BRAND} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} • $totalGb"

        root.visibility = View.VISIBLE
        root.alpha = 0f
        root.animate().alpha(1f).setDuration(180).start()
        renderStep()
    }

    fun isVisible(): Boolean = root.visibility == View.VISIBLE

    fun refreshIfVisible() {
        if (isVisible()) renderStep()
    }

    fun handleBack(): Boolean {
        if (!isVisible()) return false
        if (step > 1) {
            step--
            renderStep()
        } else {
            finishSetup()
        }
        return true
    }

    private fun finishSetup() {
        prefs.setSetupCompleted(true)
        root.visibility = View.GONE
        callbacks.onApplyVisualChanges()
        callbacks.onRefreshWeather()
        callbacks.onSetupFinished()
    }

    private fun renderStep() {
        tvBadge.text = "ADIM $step / 4"
        pbSetup.progress = step
        btnBack.visibility = if (step > 1) View.VISIBLE else View.GONE
        btnSkip.visibility = if (step < 4) View.VISIBLE else View.INVISIBLE
        btnNext.text = if (step < 4) "DEVAM ET  ›" else "KURULUMU TAMAMLA  ✓"

        content.removeAllViews()

        when (step) {
            1 -> {
                tvTitle.text = "FeRSaH'a Hoş Geldiniz"
                tvSubtitle.text = "Ultra hafif, reklamsız Android TV arayüzü. İlk olarak karşılama isminizi belirleyelim."

                addOptionRow(
                    title = "Karşılama İsmi",
                    desc = "Ana ekranda 'İyi akşamlar, ...' şeklinde görünür (değiştirmek için OK)",
                    badge = prefs.getUserName().ifBlank { "İsimsiz" }
                ) {
                    showNameInputDialog()
                }

                addOptionRow(
                    title = "Hızlı İsim Önerileri",
                    desc = "Klavye kullanmadan tek tıkla seç: Salon TV • Oturma Odası • Aile • İsimsiz",
                    badge = "Seç"
                ) {
                    val presets = arrayOf("Salon TV", "Oturma Odası", "Aile", "Fersah", "İsimsiz")
                    AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Karşılama İsmi Seç")
                        .setItems(presets) { _, which ->
                            prefs.setUserName(if (which == presets.lastIndex) "" else presets[which])
                            renderStep()
                        }
                        .show()
                }
            }

            2 -> {
                tvTitle.text = "Konum ve Duvar Kağıdı"
                tvSubtitle.text = "Hava durumu şehrinizi ve arka plan stilinizi seçin."

                addOptionRow(
                    title = "Hava Durumu Şehri",
                    desc = "ECMWF canlı hava durumu ve hareketli ikon için konum (OK ile değiştir)",
                    badge = WeatherNewsService.CITIES[prefs.getCityIndex()].name
                ) {
                    prefs.cycleCity()
                    callbacks.onRefreshWeather()
                    renderStep()
                }

                addOptionRow(
                    title = "Duvar Kağıdı",
                    desc = "Mavi Vatan koleksiyonu veya en yüksek hız için Saf Siyah",
                    badge = LauncherPrefs.WALLPAPER_NAMES[prefs.getWallpaperIndex()]
                ) {
                    prefs.cycleWallpaper()
                    callbacks.onApplyVisualChanges()
                    renderStep()
                }

                addOptionRow(
                    title = "Otomatik Duvar Kağıdı (1 dk)",
                    desc = "Duvar kağıtları her 1 dakikada bir yumuşak geçişle değişsin",
                    badge = if (prefs.isAutoRotateWallpaper()) "Açık" else "Kapalı"
                ) {
                    prefs.toggleAutoRotateWallpaper()
                    renderStep()
                }
            }

            3 -> {
                tvTitle.text = "Ana Ekran Düzeni"
                tvSubtitle.text = "Dock görünümünü ve bilgi kartlarını TV'nize göre özelleştirin."

                addOptionRow(
                    title = "Cam Dock Satır Sayısı",
                    desc = "2 Satır (22 uygulama) veya 1 Satır (11 uygulama • ultra sade)",
                    badge = if (prefs.getDockRows() == 1) "1 Satır" else "2 Satır"
                ) {
                    prefs.toggleDockRows()
                    callbacks.onApplyVisualChanges()
                    renderStep()
                }

                addOptionRow(
                    title = "Ana Ekran Bilgi Kartları",
                    desc = "Dock üstünde 3 eşit cam kart (Hava Durumu, Sözcü, Sistem & Uygulama)",
                    badge = if (prefs.isShowCards()) "Açık" else "Kapalı"
                ) {
                    prefs.toggleShowCards()
                    callbacks.onApplyVisualChanges()
                    renderStep()
                }

                addOptionRow(
                    title = "Açılışta Otomatik Uygulama",
                    desc = "TV ilk açıldığında doğrudan başlamasını istediğiniz uygulama",
                    badge = prefs.getOpenOnStartLabel()
                ) {
                    prefs.cycleOpenOnStart()
                    renderStep()
                }
            }

            4 -> {
                tvTitle.text = "Son Adım: Varsayılan Ana Ekran"
                tvSubtitle.text = "Home tuşuna basıldığında her zaman FeRSaH'ın açılması için aşağıdaki izinleri kontrol edin."

                val isDefHome = isCurrentDefaultLauncher()
                addOptionRow(
                    title = "Varsayılan Ana Ekran Uygulaması",
                    desc = "Android ayarlarından ana ekran uygulaması olarak FeRSaH'ı seçin",
                    badge = if (isDefHome) "FeRSaH ✓" else "Seç  ›"
                ) {
                    callbacks.onOpenSystemAction(Settings.ACTION_HOME_SETTINGS, Settings.ACTION_SETTINGS)
                }

                val isHomeGuard = isHomeServiceEnabled()
                addOptionRow(
                    title = "Home Tuşu Koruması (İsteğe Bağlı)",
                    desc = "Kısa basma: FeRSaH • Uzun basma: Kontrol Merkezi",
                    badge = if (isHomeGuard) "Aktif ✓" else "Aç  ›"
                ) {
                    callbacks.onOpenSystemAction(Settings.ACTION_ACCESSIBILITY_SETTINGS, Settings.ACTION_SETTINGS)
                }
            }
        }

        // Focus first interactive option or Next button cleanly
        if (content.childCount > 0) {
            content.getChildAt(0)?.requestFocus()
        } else {
            btnNext.requestFocus()
        }
    }

    private fun addOptionRow(title: String, desc: String, badge: String, onClick: () -> Unit) {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isFocusable = true
            isClickable = true
            setBackgroundResource(R.drawable.bg_glass_card)
            val hPad = (16 * density).toInt()
            val vPad = (12 * density).toInt()
            setPadding(hPad, vPad, hPad, vPad)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = (10 * density).toInt()
            }
        }

        val col = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (12 * density).toInt()
            }
        }
        col.addView(TextView(activity).apply {
            text = title
            textSize = 14f
            setTextColor(Color.WHITE)
        })
        col.addView(TextView(activity).apply {
            text = desc
            textSize = 11.5f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, (2 * density).toInt(), 0, 0)
        })

        val tvB = TextView(activity).apply {
            text = badge
            textSize = 12f
            setTextColor(if (badge.contains("✓")) Color.parseColor("#34D399") else Color.parseColor("#E2E8F0"))
            setBackgroundResource(R.drawable.bg_settings_badge)
            val bpH = (12 * density).toInt()
            val bpV = (5 * density).toInt()
            setPadding(bpH, bpV, bpH, bpV)
        }

        row.addView(col)
        row.addView(tvB)
        row.setOnClickListener { onClick() }
        content.addView(row)
    }

    private fun showNameInputDialog() {
        val input = EditText(activity).apply {
            setText(prefs.getUserName())
            hint = "İsminiz veya TV adı"
            setSingleLine(true)
        }
        AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Karşılama İsmi")
            .setView(input)
            .setPositiveButton("Kaydet") { _, _ ->
                prefs.setUserName(input.text.toString())
                renderStep()
            }
            .setNegativeButton("İptal", null)
            .show()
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
}
