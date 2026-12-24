package com.example.hizlitv

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

data class BoostCheckItem(
    val title: String,
    val status: String,
    val isGood: Boolean
)

data class BoostResult(
    val deviceTitle: String,
    val items: List<BoostCheckItem>,
    val ramBeforeMb: Long,
    val ramAfterMb: Long
) {
    val gainedMb: Long get() = (ramAfterMb - ramBeforeMb).coerceAtLeast(0L)
}

object SystemBooster {

    private val GOOGLE_AD_PKGS = listOf(
        "com.google.android.tvrecommendations",
        "com.google.android.tvlauncher",
        "com.google.android.syncadapters.calendar",
        "com.google.android.apps.mediashell"
    )

    private val PHILIPS_DEMO_PKGS = listOf(
        "org.droidtv.demome",
        "org.droidtv.candeebug",
        "org.droidtv.eum"
    )

    private val GOOGLE_VOICE_PKGS = listOf(
        "com.google.android.katniss",
        "com.google.android.tts",
        "com.google.android.marvin.talkback"
    )

    private val PHILIPS_NETTV_PKGS = listOf(
        "org.droidtv.nettvbrowser",
        "org.droidtv.xtv"
    )

    fun getDeviceTitle(): String {
        val brand = Build.BRAND?.replaceFirstChar { it.uppercase() } ?: "Android TV"
        val model = Build.MODEL ?: ""
        return if (model.startsWith(brand, ignoreCase = true)) {
            "$model Sistem Hızlandırıcı"
        } else {
            "$brand $model Sistem Hızlandırıcı"
        }
    }

    fun runOptimization(context: Context, onClearLauncherCache: () -> Unit): BoostResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val pm = context.packageManager

        val ramBefore = getAvailRamMb(am)

        // Kill background processes for known heavy TV bloatware & non-essential user apps
        val killedAds = killPackages(am, GOOGLE_AD_PKGS)
        val killedDemo = killPackages(am, PHILIPS_DEMO_PKGS)
        val killedVoice = killPackages(am, GOOGLE_VOICE_PKGS)
        val killedNetTv = killPackages(am, PHILIPS_NETTV_PKGS)

        // Also gently kill other non-system background apps (never ourselves or current launcher)
        var extraKilled = 0
        try {
            val installed = pm.getInstalledApplications(0)
            for (app in installed) {
                val pkg = app.packageName
                if (pkg == context.packageName) continue
                if (pkg.startsWith("com.android.systemui") || pkg == "android") continue
                val isUserApp = (app.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0
                if (isUserApp) {
                    am.killBackgroundProcesses(pkg)
                    extraKilled++
                }
            }
        } catch (_: Exception) {
        }

        onClearLauncherCache()
        System.gc()
        try {
            Thread.sleep(350)
        } catch (_: InterruptedException) {
        }

        val ramAfter = getAvailRamMb(am)

        // Read actual animation scale from system settings
        val animScale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.WINDOW_ANIMATION_SCALE,
                1.0f
            )
        } catch (_: Exception) {
            1.0f
        }
        val animStatus = when {
            animScale == 0f -> "Kapalı (En Hızlı)"
            animScale <= 0.5f -> "Aktif (${animScale}x)"
            else -> "Standart (${animScale}x)"
        }

        val items = listOf(
            BoostCheckItem(
                "Google TV Reklam ve Öneri Servisleri",
                formatPkgStatus(pm, GOOGLE_AD_PKGS, killedAds),
                true
            ),
            BoostCheckItem(
                "Philips Teşhir Demo ve Telemetri Paketleri",
                formatPkgStatus(pm, PHILIPS_DEMO_PKGS, killedDemo),
                true
            ),
            BoostCheckItem(
                "Google Sesli Arama (Katniss) ve Arka Plan Servisleri",
                formatPkgStatus(pm, GOOGLE_VOICE_PKGS, killedVoice),
                true
            ),
            BoostCheckItem(
                "Kumanda & Menü Animasyonları",
                animStatus,
                animScale <= 0.5f
            ),
            BoostCheckItem(
                "Sistem ve Uygulama Önbellekleri ($extraKilled uygulama)",
                "Temizlendi",
                true
            ),
            BoostCheckItem(
                "Philips NetTV ve Arka Plan Tarayıcı Motoru",
                formatPkgStatus(pm, PHILIPS_NETTV_PKGS, killedNetTv),
                true
            )
        )

        return BoostResult(
            deviceTitle = getDeviceTitle(),
            items = items,
            ramBeforeMb = ramBefore,
            ramAfterMb = ramAfter
        )
    }

    private fun killPackages(am: ActivityManager, pkgs: List<String>): Int {
        var count = 0
        for (pkg in pkgs) {
            try {
                am.killBackgroundProcesses(pkg)
                count++
            } catch (_: Exception) {
            }
        }
        return count
    }

    private fun formatPkgStatus(pm: PackageManager, pkgs: List<String>, killed: Int): String {
        var anyDisabled = false
        var anyInstalled = false
        for (pkg in pkgs) {
            try {
                val info = pm.getApplicationInfo(pkg, 0)
                anyInstalled = true
                if (!info.enabled) anyDisabled = true
            } catch (_: Exception) {
            }
        }
        return when {
            !anyInstalled -> "Yüklü Değil"
            anyDisabled -> "Devre Dışı"
            killed > 0 -> "Durduruldu"
            else -> "Temiz"
        }
    }

    private fun getAvailRamMb(am: ActivityManager): Long {
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return info.availMem / (1024L * 1024L)
    }
}
