package com.example.hizlitv

import android.content.Context
import android.content.SharedPreferences

class LauncherPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("hizli_tv_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_FAVORITES = "favorites_ordered"
        private const val KEY_HIDDEN = "hidden_packages"
        private const val KEY_INITIALIZED = "initialized_v2"
        private const val KEY_WALLPAPER = "wallpaper_idx"
        private const val KEY_SHOW_CARDS = "show_info_cards"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_CITY_IDX = "city_idx"
        private const val KEY_AUTO_ROTATE_WP = "auto_rotate_wallpaper"
        private const val KEY_DOCK_ROWS = "dock_rows"
        private const val KEY_OPEN_ON_START = "open_on_start"
        private const val KEY_SETUP_COMPLETED = "setup_completed_v1"

        val OPEN_ON_START_OPTIONS = listOf(
            "" to "Kapalı (FeRSaH)",
            "com.rectv.shot" to "REC TV",
            "org.droidtv.playtv" to "Canlı TV",
            "com.google.android.youtube.tv" to "YouTube",
            "ru.iptvremote.android.iptv.pro" to "IPTV Pro"
        )

        val WALLPAPER_NAMES = listOf(
            "Mavi Vatan 1",
            "Mavi Vatan 2",
            "Mavi Vatan 3",
            "Mavi Vatan 4",
            "Mavi Vatan 5",
            "Mavi Vatan 6",
            "Saf Siyah (En Hızlı)"
        )

        private val DEFAULT_FAV_CANDIDATES = listOf(
            "com.rectv.shot",
            "com.lagradost.cloudstream3.prerelease",
            "ru.iptvremote.android.iptv.pro",
            "com.google.android.youtube.tv",
            "com.alphainventor.filemanager",
            "com.trt.tabii.android",
            "com.internet.tvbrowser",
            "com.android.vending"
        )
    }

    fun seedDefaultsIfNeeded(installedPackages: Set<String>) {
        if (prefs.getBoolean(KEY_INITIALIZED, false)) return
        val seeded = DEFAULT_FAV_CANDIDATES.filter { it in installedPackages }
        saveFavorites(seeded)
        prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
    }

    fun getFavorites(): List<String> {
        val raw = prefs.getString(KEY_FAVORITES, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(",").filter { it.isNotBlank() }
    }

    fun saveFavorites(list: List<String>) {
        prefs.edit().putString(KEY_FAVORITES, list.distinct().joinToString(",")).apply()
    }

    fun toggleFavorite(packageName: String): Boolean {
        val current = getFavorites().toMutableList()
        val added = if (current.contains(packageName)) {
            current.remove(packageName)
            false
        } else {
            current.add(0, packageName)
            true
        }
        saveFavorites(current)
        return added
    }

    fun moveFavorite(packageName: String, delta: Int) {
        val current = getFavorites().toMutableList()
        val idx = current.indexOf(packageName)
        if (idx < 0) return
        val newIdx = (idx + delta).coerceIn(0, current.lastIndex)
        if (newIdx != idx) {
            current.removeAt(idx)
            current.add(newIdx, packageName)
            saveFavorites(current)
        }
    }

    fun getHidden(): Set<String> =
        prefs.getStringSet(KEY_HIDDEN, emptySet())?.toSet() ?: emptySet()

    fun hidePackage(packageName: String) {
        val hidden = getHidden().toMutableSet()
        hidden.add(packageName)
        val favs = getFavorites().filterNot { it == packageName }
        prefs.edit()
            .putStringSet(KEY_HIDDEN, hidden)
            .putString(KEY_FAVORITES, favs.joinToString(","))
            .apply()
    }

    fun unhidePackage(packageName: String) {
        val hidden = getHidden().toMutableSet()
        hidden.remove(packageName)
        prefs.edit().putStringSet(KEY_HIDDEN, hidden).apply()
    }

    fun saveHidden(set: Set<String>) {
        prefs.edit().putStringSet(KEY_HIDDEN, set).apply()
    }

    fun getWallpaperIndex(): Int =
        prefs.getInt(KEY_WALLPAPER, 0).coerceIn(0, WALLPAPER_NAMES.lastIndex)

    fun setWallpaperIndex(idx: Int) {
        prefs.edit().putInt(KEY_WALLPAPER, idx.coerceIn(0, WALLPAPER_NAMES.lastIndex)).apply()
    }

    fun cycleWallpaper(): Int {
        val next = (getWallpaperIndex() + 1) % WALLPAPER_NAMES.size
        prefs.edit().putInt(KEY_WALLPAPER, next).apply()
        return next
    }

    fun nextPhotoWallpaper(photoCount: Int): Int {
        val current = getWallpaperIndex()
        val next = if (current >= photoCount) 0 else (current + 1) % photoCount
        prefs.edit().putInt(KEY_WALLPAPER, next).apply()
        return next
    }

    fun isAutoRotateWallpaper(): Boolean = prefs.getBoolean(KEY_AUTO_ROTATE_WP, true)

    fun setAutoRotateWallpaper(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_ROTATE_WP, enabled).apply()
    }

    fun toggleAutoRotateWallpaper(): Boolean {
        val next = !isAutoRotateWallpaper()
        setAutoRotateWallpaper(next)
        return next
    }

    fun isShowCards(): Boolean = prefs.getBoolean(KEY_SHOW_CARDS, true)

    fun setShowCards(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_CARDS, show).apply()
    }

    fun toggleShowCards(): Boolean {
        val next = !isShowCards()
        setShowCards(next)
        return next
    }

    fun getUserName(): String = prefs.getString(KEY_USER_NAME, "Fersah") ?: "Fersah"

    fun setUserName(name: String) {
        prefs.edit().putString(KEY_USER_NAME, name.trim()).apply()
    }

    fun getCityIndex(): Int =
        prefs.getInt(KEY_CITY_IDX, 0).coerceIn(0, WeatherNewsService.CITIES.lastIndex)

    fun setCityIndex(idx: Int) {
        prefs.edit().putInt(KEY_CITY_IDX, idx.coerceIn(0, WeatherNewsService.CITIES.lastIndex)).apply()
    }

    fun cycleCity(): Int {
        val next = (getCityIndex() + 1) % WeatherNewsService.CITIES.size
        setCityIndex(next)
        return next
    }

    fun getDockRows(): Int = prefs.getInt(KEY_DOCK_ROWS, 2).coerceIn(1, 2)

    fun setDockRows(rows: Int) {
        prefs.edit().putInt(KEY_DOCK_ROWS, rows.coerceIn(1, 2)).apply()
    }

    fun toggleDockRows(): Int {
        val next = if (getDockRows() == 2) 1 else 2
        setDockRows(next)
        return next
    }

    fun getOpenOnStart(): String = prefs.getString(KEY_OPEN_ON_START, "") ?: ""

    fun setOpenOnStart(pkg: String) {
        prefs.edit().putString(KEY_OPEN_ON_START, pkg).apply()
    }

    fun cycleOpenOnStart(): String {
        val cur = getOpenOnStart()
        val idx = OPEN_ON_START_OPTIONS.indexOfFirst { it.first == cur }
        val next = OPEN_ON_START_OPTIONS[(idx + 1) % OPEN_ON_START_OPTIONS.size].first
        setOpenOnStart(next)
        return next
    }

    fun getOpenOnStartLabel(): String {
        val cur = getOpenOnStart()
        return OPEN_ON_START_OPTIONS.firstOrNull { it.first == cur }?.second ?: "Kapalı (FeRSaH)"
    }

    fun isSetupCompleted(): Boolean = prefs.getBoolean(KEY_SETUP_COMPLETED, false)

    fun setSetupCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_SETUP_COMPLETED, completed).apply()
    }
}
