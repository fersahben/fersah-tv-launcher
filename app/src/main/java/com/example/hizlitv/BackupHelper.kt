package com.example.hizlitv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object BackupHelper {

    private const val FILE_NAME = "hizlitv_backup.json"

    fun getBackupFile(context: Context): File {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        return File(dir, FILE_NAME)
    }

    fun exportBackup(context: Context, prefs: LauncherPrefs): String {
        val root = JSONObject().apply {
            put("version", 1)
            put("user_name", prefs.getUserName())
            put("wallpaper_idx", prefs.getWallpaperIndex())
            put("auto_rotate_wp", prefs.isAutoRotateWallpaper())
            put("show_cards", prefs.isShowCards())
            put("city_idx", prefs.getCityIndex())
            put("dock_rows", prefs.getDockRows())
            put("open_on_start", prefs.getOpenOnStart())
            put("favorites", JSONArray(prefs.getFavorites()))
            put("hidden", JSONArray(prefs.getHidden().toList()))
        }
        val file = getBackupFile(context)
        file.writeText(root.toString(2))
        return file.absolutePath
    }

    fun importBackup(context: Context, prefs: LauncherPrefs): Boolean {
        val file = getBackupFile(context)
        if (!file.exists()) return false
        return try {
            val root = JSONObject(file.readText())
            if (root.has("user_name")) prefs.setUserName(root.getString("user_name"))
            if (root.has("wallpaper_idx")) prefs.setWallpaperIndex(root.getInt("wallpaper_idx"))
            if (root.has("auto_rotate_wp")) prefs.setAutoRotateWallpaper(root.getBoolean("auto_rotate_wp"))
            if (root.has("show_cards")) prefs.setShowCards(root.getBoolean("show_cards"))
            if (root.has("city_idx")) prefs.setCityIndex(root.getInt("city_idx"))
            if (root.has("dock_rows")) prefs.setDockRows(root.getInt("dock_rows"))
            if (root.has("open_on_start")) prefs.setOpenOnStart(root.getString("open_on_start"))
            if (root.has("favorites")) {
                val arr = root.getJSONArray("favorites")
                val list = (0 until arr.length()).map { arr.getString(it) }
                prefs.saveFavorites(list)
            }
            if (root.has("hidden")) {
                val arr = root.getJSONArray("hidden")
                val set = (0 until arr.length()).map { arr.getString(it) }.toSet()
                prefs.saveHidden(set)
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
